package com.zaluanwuzhang;

import java.util.List;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * 狂暴铁傀儡（Berserk Iron Golem）。
 *
 * 由普通铁傀儡在"村庄里所有村民都死了"之后变异而来：
 * 1. 血量 300，屏幕上显示红色 BOSS 血条；
 * 2. 每一下造成 25 点伤害，且无视护甲（自定义伤害类型 berserk_smash 挂在 bypasses_armor 标签上）；
 * 3. 会主动追杀最近的任何生物（村民除外，同类铁傀儡也不打，避免村庄守卫自相残杀）；
 * 4. 把生物打死的瞬间进入"处决"状态：播放处决动画（54 tick ≈ 2.7 秒），期间无敌、不动、不攻击；
 * 5. 死亡掉落 4 个铁块 + 1 个下界岩（不沿用原版铁傀儡的铁锭与罂粟）。
 */
public class BerserkIronGolem extends IronGolem {
	/** 血量上限（同时由属性注册保证）。 */
	public static final float MAX_HP = 300.0F;
	/** 每下伤害：25 点，无视护甲。 */
	public static final float SMASH_DAMAGE = 25.0F;
	/** 处决动画时长：bbmodel 里处决动画 2.70833 秒 ≈ 54 tick。 */
	public static final int EXEC_TICKS = 54;
	/** 处决期间锁住不动，攻击判定也不生效。 */
	private static final double HUNT_RANGE = 24.0;
	/** 目标搜索间隔（tick）。 */
	private static final int HUNT_INTERVAL = 8;

	/** 处决剩余 tick（同步到客户端驱动动画）。 */
	private static final EntityDataAccessor<Integer> DATA_EXEC_TICKS =
		SynchedEntityData.defineId(BerserkIronGolem.class, EntityDataSerializers.INT);
	/** 客户端走路相位同步：0..19 循环（模型里 20 tick 一套走动动作）。 */
	private static final EntityDataAccessor<Integer> DATA_WALK_TICKS =
		SynchedEntityData.defineId(BerserkIronGolem.class, EntityDataSerializers.INT);

	/** BOSS 血条（服务端驱动，玩家进入视野时加入）。 */
	private final ServerBossEvent bossEvent = new ServerBossEvent(
		UUID.randomUUID(),
		Component.translatable("entity.zaluanwuzhang.berserk_iron_golem"),
		BossEvent.BossBarColor.RED,
		BossEvent.BossBarOverlay.PROGRESS);

	private boolean walkInit = false;
	private double lastWX;
	private double lastWZ;
	private int walkTicks = 0;

	public BerserkIronGolem(EntityType<? extends BerserkIronGolem> type, Level level) {
		super(type, level);
		this.xpReward = 50;
		this.setHealth(MAX_HP);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_EXEC_TICKS, 0);
		builder.define(DATA_WALK_TICKS, 0);
	}

	/** 剩余处决 tick（>0 表示正处于处决动画中）。 */
	public int getExecTicks() {
		return this.getEntityData().get(DATA_EXEC_TICKS);
	}

	/** 已播出的走路相位（0..19），渲染器用。 */
	public int getWalkTicks() {
		return this.getEntityData().get(DATA_WALK_TICKS);
	}

	/** 自测用：当前看到 BOSS 血条的玩家数量（0 表示血条没推给任何人）。 */
	public int getBossBarViewers() {
		return this.bossEvent.getPlayers().size();
	}

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide()) {
			return;
		}
		int exec = this.getExecTicks();
		if (exec > 0) {
			this.getEntityData().set(DATA_EXEC_TICKS, exec - 1);
			this.getNavigation().stop();
			this.setDeltaMovement(Vec3.ZERO);
		}
		// 走路相位：完全按本 tick 的真实位移累加，20 tick 一套步态
		if (!this.walkInit) {
			this.walkInit = true;
			this.lastWX = this.getX();
			this.lastWZ = this.getZ();
		}
		double dx = this.getX() - this.lastWX;
		double dz = this.getZ() - this.lastWZ;
		this.lastWX = this.getX();
		this.lastWZ = this.getZ();
		if (dx * dx + dz * dz > 0.0001) {
			this.walkTicks = (this.walkTicks + 1) % 20;
		} else {
			this.walkTicks = 0;
		}
		this.getEntityData().set(DATA_WALK_TICKS, this.walkTicks);
		// BOSS 血条进度
		this.bossEvent.setProgress(this.getHealth() / this.getMaxHealth());
	}

	@Override
	public void aiStep() {
		int exec = this.getExecTicks();
		if (exec > 0) {
			this.getNavigation().stop();
			this.setDeltaMovement(Vec3.ZERO);
			super.aiStep();
			return;
		}
		super.aiStep();
		if (this.level().isClientSide()) {
			return;
		}
		// 每隔几 tick 重新挑一次最近的猎物（当前目标死了/跑太远就换人）
		if (this.tickCount % HUNT_INTERVAL != 0) {
			return;
		}
		LivingEntity current = this.getTarget();
		if (current != null && current.isAlive() && this.canAttack(current)
			&& this.distanceToSqr(current) <= HUNT_RANGE * HUNT_RANGE) {
			return;
		}
		this.setTarget(this.findNearestPrey());
	}

	/** 找最近的猎物：任何生物都行，但村民与铁傀儡（普通/智慧/狂暴）不碰。 */
	private LivingEntity findNearestPrey() {
		AABB box = this.getBoundingBox().inflate(HUNT_RANGE, 12.0, HUNT_RANGE);
		List<LivingEntity> candidates = this.level().getEntitiesOfClass(LivingEntity.class, box,
			e -> e != this && e.isAlive() && !e.isSpectator()
				&& !(e instanceof Villager)
				&& !(e instanceof IronGolem));
		LivingEntity best = null;
		double bestDist = Double.MAX_VALUE;
		for (LivingEntity e : candidates) {
			double d = this.distanceToSqr(e);
			if (d < bestDist) {
				bestDist = d;
				best = e;
			}
		}
		return best;
	}

	/** 允许攻击任何非村民、非铁傀儡的生物。 */
	@Override
	public boolean canAttack(LivingEntity target) {
		if (target == this || target instanceof Villager || target instanceof IronGolem) {
			return false;
		}
		return target.isAlive();
	}

	@Override
	public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
		return this.getExecTicks() > 0 || super.isInvulnerableTo(level, source);
	}

	@Override
	public boolean hurtServer(ServerLevel serverLevel, DamageSource source, float amount) {
		// 处决期间无敌：只播受击音，不掉血
		if (this.getExecTicks() > 0) {
			this.playSound(SoundEvents.IRON_GOLEM_HURT, 1.0F, 1.4F);
			return false;
		}
		return super.hurtServer(serverLevel, source, amount);
	}

	@Override
	public boolean doHurtTarget(ServerLevel serverLevel, Entity target) {
		if (this.getExecTicks() > 0) {
			return false;
		}
		if (!(target instanceof LivingEntity living)) {
			return super.doHurtTarget(serverLevel, target);
		}
		// 播原版铁傀儡的挥臂动作（客户端由实体事件 4 驱动 10 tick 攻击动画）
		this.level().broadcastEntityEvent(this, (byte)4);
		this.playSound(SoundEvents.IRON_GOLEM_ATTACK, 1.0F, 0.8F);
		// 25 点、无视护甲（自定义伤害类型，见 data/zaluanwuzhang/damage_type/berserk_smash.json
		// 与 data/minecraft/tags/damage_type/bypasses_armor.json）
		DamageSource src = this.berserkSmashSource(serverLevel);
		boolean hurt = living.hurtServer(serverLevel, src, SMASH_DAMAGE);
		if (hurt) {
			// 顺手把猎物往后推一点，手感更像"砸飞"
			Vec3 away = living.position().subtract(this.position());
			away = new Vec3(away.x, 0.0, away.z);
			if (away.lengthSqr() > 0.0001) {
				away = away.normalize();
				living.setDeltaMovement(living.getDeltaMovement().add(away.x * 0.6, 0.25, away.z * 0.6));
			}
		}
		// 打死了 -> 进入处决表演（期间无敌）
		if (!living.isAlive() || living.isDeadOrDying() || living.getHealth() <= 0.0F) {
			this.startExecution(living);
		}
		return hurt;
	}

	/** 自定义"狂暴重砸"伤害源：自带攻击者，伤害类型已列入 bypasses_armor。 */
	private DamageSource berserkSmashSource(ServerLevel level) {
		Registry<DamageType> registry = level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE);
		Holder<DamageType> holder = registry.getOrThrow(ResourceKey.create(
			Registries.DAMAGE_TYPE,
			Identifier.fromNamespaceAndPath(ZaluanwuzhangMod.MOD_ID, "berserk_smash")));
		return new DamageSource(holder, this, this);
	}

	/** 进入处决状态：面向被处决者、停步、清目标、开始 54 tick 动画（同步给客户端）。 */
	private void startExecution(Entity victim) {
		// 处决动画的手臂是往正前方推的，所以先把整个身体转向目标
		Vec3 d = victim.position().subtract(this.position());
		float yaw = (float)(Math.atan2(d.z, d.x) * 180.0 / Math.PI) - 90.0F;
		this.setYRot(yaw);
		this.yRotO = yaw;
		this.setYHeadRot(yaw);
		this.setYBodyRot(yaw);
		this.getEntityData().set(DATA_EXEC_TICKS, EXEC_TICKS);
		this.setTarget(null);
		this.getNavigation().stop();
		this.setDeltaMovement(Vec3.ZERO);
		this.playSound(SoundEvents.IRON_GOLEM_ATTACK, 1.2F, 0.45F);
	}

	@Override
	public void die(DamageSource source) {
		this.bossEvent.removeAllPlayers();
		super.die(source);
	}

	/** 只掉 4 个铁块 + 1 个下界岩（跳过原版铁傀儡的 3~5 铁锭与罂粟）。 */
	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
		this.spawnAtLocation(level, new ItemStack(Items.IRON_BLOCK, 4));
		this.spawnAtLocation(level, new ItemStack(Items.NETHERRACK));
	}

	@Override
	public void startSeenByPlayer(ServerPlayer player) {
		super.startSeenByPlayer(player);
		this.bossEvent.addPlayer(player);
	}

	@Override
	public void stopSeenByPlayer(ServerPlayer player) {
		super.stopSeenByPlayer(player);
		this.bossEvent.removePlayer(player);
	}

	/**
	 * 村庄最后一个村民死掉时调用：把附近还没狂暴的铁傀儡全部转成狂暴铁傀儡。
	 * 由 mixin（ZaluanVillagerDeathMixin）在 Villager.die 末尾触发。
	 */
	public static void tryBerserkifyNearby(ServerLevel level, BlockPos pos, double radius) {
		AABB area = new AABB(
			pos.getX() - radius, pos.getY() - radius, pos.getZ() - radius,
			pos.getX() + radius, pos.getY() + radius, pos.getZ() + radius);
		// 还有活着的村民 -> 不触发
		List<Villager> alive = level.getEntitiesOfClass(Villager.class, area, LivingEntity::isAlive);
		if (!alive.isEmpty()) {
			return;
		}
		List<IronGolem> golems = level.getEntitiesOfClass(IronGolem.class, area,
			g -> g.isAlive() && !(g instanceof BerserkIronGolem));
		for (IronGolem old : golems) {
			convertOne(level, old);
		}
	}

	private static void convertOne(ServerLevel level, IronGolem old) {
		BerserkIronGolem golem = ZaluanwuzhangMod.BERSERK_IRON_GOLEM == null
			? null
			: ZaluanwuzhangMod.BERSERK_IRON_GOLEM.create(level, EntitySpawnReason.CONVERSION);
		if (golem == null) {
			return;
		}
		golem.snapTo(old.getX(), old.getY(), old.getZ(), old.getYRot(), old.getXRot());
		golem.setHealth(golem.getMaxHealth());
		golem.setPlayerCreated(old.isPlayerCreated());
		level.addFreshEntity(golem);
		// 变异特效：黑烟 + 低沉吼声
		level.sendParticles(ParticleTypes.LARGE_SMOKE,
			old.getX(), old.getY() + 1.2, old.getZ(), 45, 0.8, 1.3, 0.8, 0.04);
		level.sendParticles(ParticleTypes.CRIT,
			old.getX(), old.getY() + 1.4, old.getZ(), 20, 0.7, 1.1, 0.7, 0.1);
		level.playSound(null, old.getX(), old.getY(), old.getZ(),
			SoundEvents.IRON_GOLEM_HURT, SoundSource.HOSTILE, 1.6F, 0.45F);
		old.discard();
	}
}
