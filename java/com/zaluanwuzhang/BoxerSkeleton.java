package com.zaluanwuzhang;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;

/**
 * 拳击手骷髅小白：骷髅的骨架 + 拳击手打法。
 * <p>
 * 和普通骷髅的关键差别：
 * <ul>
 *   <li>不拿弓 —— {@link net.minecraft.world.entity.monster.skeleton.AbstractSkeleton}
 *       的 reassessWeaponGoal 会根据手里有没有弓自动在"射箭"和"近战"之间切换，
 *       只要不给它弓、也不让它捡弓，它就一直用近战拳击。</li>
 *   <li>拳头带击退：命中后把目标沿"自己→目标"方向推出去。</li>
 *   <li>属性在注册时覆盖：伤害 7、血量 30、速度 0.30（比原版骷髅 0.25 快一点）。</li>
 *   <li>出拳时同步一个 10 tick 的倒计时，客户端渲染器据此播"拳击"动画。</li>
 * </ul>
 */
public class BoxerSkeleton extends Skeleton {
	/** 击退强度（水平）与上抛量。 */
	private static final double KNOCKBACK_H = 0.85;
	private static final double KNOCKBACK_V = 0.42;

	/** 出拳动画的倒计时（10 tick = 0.42 秒，正好是 bbmodel 里"拳击"动画长度）。 */
	/** 仅诊断用：>=0 时强制播放指定动画（0 挂机/1 走路/2 拳击/3 受击/4 死亡）。 */
	private static final EntityDataAccessor<Integer> DATA_DIAG_ANIM =
			SynchedEntityData.defineId(BoxerSkeleton.class, EntityDataSerializers.INT);

	public int diagAnim = -1;

	/** 仅服务端诊断用：强制持续朝朝向移动，用来验证走路动画循环。 */
	public boolean forceWalk = false;

	public void setDiagAnim(int a) {
		diagAnim = a;
		this.getEntityData().set(DATA_DIAG_ANIM, a);
	}

	private static final EntityDataAccessor<Float> DATA_DIAG_TIME =
			SynchedEntityData.defineId(BoxerSkeleton.class, EntityDataSerializers.FLOAT);

	public void setDiagTime(float t) {
		this.getEntityData().set(DATA_DIAG_TIME, t);
	}

	public float getDiagTime() {
		return this.getEntityData().get(DATA_DIAG_TIME);
	}

	private static final EntityDataAccessor<Float> DATA_WALK_PHASE =
			SynchedEntityData.defineId(BoxerSkeleton.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> DATA_WALK_SPEED =
			SynchedEntityData.defineId(BoxerSkeleton.class, EntityDataSerializers.FLOAT);

	/** 0..1 的行走相位，由真实位移累加；不吃渲染状态里的 walkAnimationPos。 */
	public float getWalkPhase() {
		return this.getEntityData().get(DATA_WALK_PHASE);
	}

	public float getWalkSpeed() {
		return this.getEntityData().get(DATA_WALK_SPEED);
	}

	public int getDiagAnim() {
		int v = this.getEntityData().get(DATA_DIAG_ANIM);
		return v;
	}

	private static final EntityDataAccessor<Integer> DATA_PUNCH_TICKS =
		SynchedEntityData.defineId(BoxerSkeleton.class, EntityDataSerializers.INT);

	/** 死亡总时长（tick）：前 49 tick 播完 bbmodel 的死亡动画（2.04 秒），之后 15 tick 淡出。 */
	public static final int DEATH_TOTAL_TICKS = 76;
	public static final int DEATH_ANIM_TICKS = 49;

	/** 被玩家打死时：掉 2 颗钻石 + 1 个拳套（被阳光、摔落之类弄死不掉）。 */
	@Override
	protected void dropCustomDeathLoot(ServerLevel level, net.minecraft.world.damagesource.DamageSource source,
			boolean recentlyHit) {
		super.dropCustomDeathLoot(level, source, recentlyHit);
		if (this.getLastHurtByPlayer() == null) {
			return;
		}
		this.spawnAtLocation(level, new ItemStack(net.minecraft.world.item.Items.DIAMOND, 2));
		this.spawnAtLocation(level, new ItemStack(ZaluanwuzhangMod.KNUCKLES));
	}

	@Override
	protected void tickDeath() {
		++this.deathTime;
		if (this.deathTime >= DEATH_TOTAL_TICKS) {
			this.remove(net.minecraft.world.entity.Entity.RemovalReason.KILLED);
		}
	}

	/** 死亡淡出的 0..1 透明度，供渲染器读。 */
	public float fadeAlpha(float partialTick) {
		float d = (float) this.deathTime + partialTick;
		if (d <= 0.0F) {
			return 1.0F;
		}
		return net.minecraft.util.Mth.clamp(
			(DEATH_TOTAL_TICKS - d) / (float) (DEATH_TOTAL_TICKS - DEATH_ANIM_TICKS), 0.0F, 1.0F);
	}

	public BoxerSkeleton(EntityType<? extends BoxerSkeleton> type, Level level) {
		super(type, level);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_DIAG_ANIM, -1);
		builder.define(DATA_DIAG_TIME, -1.0F);
		builder.define(DATA_WALK_PHASE, 0.0F);
		builder.define(DATA_WALK_SPEED, 0.0F);
		builder.define(DATA_PUNCH_TICKS, 0);
	}

	@Override
	public void tick() {
		super.tick();
		// 只在服务端倒数，客户端只读同步值
		if (this.level() instanceof ServerLevel) {
			int left = this.getEntityData().get(DATA_PUNCH_TICKS);
			if (left > 0) {
				this.getEntityData().set(DATA_PUNCH_TICKS, left - 1);
			}
			// 走路相位：完全由本 tick 真实位移累加，不依赖 walkAnimationPos
			if (!this.walkInit) {
				this.walkInit = true;
				this.lastWX = this.getX();
				this.lastWZ = this.getZ();
			}
			double dx = this.getX() - this.lastWX;
			double dz = this.getZ() - this.lastWZ;
			this.lastWX = this.getX();
			this.lastWZ = this.getZ();
			float d = (float) Math.sqrt(dx * dx + dz * dz);
			this.walkSpeedSmooth += (d - this.walkSpeedSmooth) * 0.4F;
			if (d > 0.002F) {
				this.walkPhase += d * 1.6F;
				this.walkPhase -= (float) Math.floor(this.walkPhase);
			}
			this.getEntityData().set(DATA_WALK_PHASE, this.walkPhase);
			this.getEntityData().set(DATA_WALK_SPEED, this.walkSpeedSmooth);
		}
	}

	private boolean walkInit = false;
	private double lastWX, lastWZ;
	private float walkPhase = 0.0F;
	private float walkSpeedSmooth = 0.0F;

	/** 出拳倒计时，客户端渲染器用。 */
	public int getPunchTicks() {
		return this.getEntityData().get(DATA_PUNCH_TICKS);
	}

	/** 不给弓：不配弓就不会进射箭分支。 */
	@Override
	protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {
		// 故意留空
	}

	/** 不捡非近战武器（包括弓），避免它自己把打法切回射箭。 */
	@Override
	public boolean canUseNonMeleeWeapon(ItemStack stack) {
		return false;
	}

	/** 复活/生成后重新判定一次武器，确保用的是近战拳击。 */
	@Override
	public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
			EntitySpawnReason reason, SpawnGroupData spawnData) {
		SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData);
		this.reassessWeaponGoal();
		return data;
	}

	/** 出拳：命中后额外击退目标，并播一记击打音。 */
	@Override
	public boolean doHurtTarget(ServerLevel serverLevel, Entity target) {
		boolean hit = super.doHurtTarget(serverLevel, target);
		if (!hit) {
			return false;
		}
		this.getEntityData().set(DATA_PUNCH_TICKS, 10);
		Vec3 away = target.position().subtract(this.position());
		away = new Vec3(away.x, 0.0, away.z);
		if (away.lengthSqr() > 1.0e-4) {
			away = away.normalize();
		} else {
			away = this.getLookAngle().multiply(1.0, 0.0, 1.0);
			if (away.lengthSqr() > 1.0e-4) {
				away = away.normalize();
			} else {
				away = new Vec3(0.0, 0.0, 1.0);
			}
		}
		// 26.3 没有 hurtMarked 字段：服务端 ServerEntity 每 tick 比对 deltaMovement 自动下发运动包，
		// 所以只要改速度即可同步到客户端。push 还会处理可推性和受伤标记。
		target.push(new Vec3(away.x * KNOCKBACK_H, 0.0, away.z * KNOCKBACK_H));
		target.setDeltaMovement(target.getDeltaMovement().add(0.0, KNOCKBACK_V, 0.0));
		this.playSound(SoundEvents.PLAYER_ATTACK_STRONG, 0.8F, 1.0F);
		return true;
	}
}
