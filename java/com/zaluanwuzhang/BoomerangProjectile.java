package com.zaluanwuzhang;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LinearInterpolationHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * 回旋镖实体（Boomerang）：
 *  - 按蓄力等级（0~1）决定初速、折返距离与飞行时间；
 *  - 飞出折返距离后直线朝发射者当前位置飞回；
 *  - 碰到方块按入射方向反弹（最多 {@link #MAX_BOUNCES} 次）；
 *  - 命中生物造成伤害（每个目标只打一次，6 点伤害 = 3 颗心）；
 *  - 飞回玩家身边 2.2 格内自动接住：非创造模式物品回背包（播放拾取音效），
 *    创造模式直接收回；超时 / 发射者离线 / 背包满 → 落地变成可捡拾的物品实体。
 * 物品栈通过 SynchedEntityData 同步到客户端（渲染器读取它画物品）。
 */
public class BoomerangProjectile extends Projectile implements ItemSupplier {
	private static final double ARC_TURN = 0.06;
	private static final double DROP = 0.02;
	private static final double CATCH_DIST = 2.2;
	private static final int LIFETIME = 2400;
	private static final float DAMAGE = 6.0F;
	/** 最多在方块上反弹的次数。 */
	private static final int MAX_BOUNCES = 4;

	/** 同步给客户端的物品栈（渲染器通过 getItem() 读取并绘制）。 */
	private static final EntityDataAccessor<ItemStack> DATA_ITEM =
			SynchedEntityData.defineId(BoomerangProjectile.class, EntityDataSerializers.ITEM_STACK);

	private Vec3 throwOrigin = Vec3.ZERO;
	private boolean returning = false;
	private int life = 0;
	private int bounces = 0;
	/** 蓄力等级 0~1，由 BoomerangItem.releaseUsing 传入。 */
	private double charge = 0.0;
	private final Set<UUID> hitTargets = new HashSet<>();

	public BoomerangProjectile(EntityType<BoomerangProjectile> entityType, Level level) {
		super(entityType, level);
	}

	public BoomerangProjectile(Level level, Player owner, ItemStack stack, double charge) {
		this(ZaluanwuzhangMod.BOOMERANG, level);
		this.charge = Math.max(0.0, Math.min(1.0, charge));
		this.setOwner(owner);
		this.getEntityData().set(DATA_ITEM, stack.copyWithCount(1)); // 固定 1 个：扔出消耗 1、回来还 1，杜绝繁殖
		Vec3 eye = owner.getEyePosition();
		this.setPos(eye.x, eye.y - 0.1, eye.z);
		this.xOld = this.getX();
		this.yOld = this.getY();
		this.zOld = this.getZ();
		this.throwOrigin = position();
		this.setDeltaMovement(owner.getLookAngle().scale(initialSpeed()));
	}

	/** 初速：0.85 起步，满蓄力到 1.6 格/tick。 */
	private double initialSpeed() {
		return 0.85 + charge * 0.75;
	}

	/** 折返距离：12 格起步，满蓄力到 28 格。 */
	private double maxRange() {
		return 12.0 + charge * 16.0;
	}

	/** 飞行寿命：10 秒起步，满蓄力到 20 秒。 */
	private int maxLife() {
		return 200 + (int) (charge * 200);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(DATA_ITEM, ItemStack.EMPTY);
	}

	/**
	 * 客户端位置线性插值处理器（原版经验球同款）。
	 * 不覆盖时基类默认 NO_OP，客户端只被动接收服务端位置包，帧间不插值 → 一帧一帧地跳。
	 */
	@Override
	protected InterpolationHandler createInterpolationHandler() {
		return LinearInterpolationHandler.create(this);
	}

	/** 渲染器通过该接口读取要画的物品（客户端也能读到同步数据）。 */
	@Override
	public ItemStack getItem() {
		return this.getEntityData().get(DATA_ITEM);
	}

	@Override
	public void tick() {
		// 记录上一 tick 位置：基类渲染器按 partialTicks 在 xOld→当前位置间线性插值，
		// 不保存 xOld 会导致帧间不插值、实体一帧一帧地跳。
		this.xOld = this.getX();
		this.yOld = this.getY();
		this.zOld = this.getZ();
		super.tick();
		if (!(level() instanceof ServerLevel serverLevel)) {
			return; // 客户端只渲染，位置由服务端同步 + xOld 插值
		}
		life++;
		if (life > Math.min(LIFETIME, maxLife())) {
			dropAndDiscard(serverLevel);
			return;
		}
		Entity owner = getOwner();
		if (!(owner instanceof Player player) || !owner.isAlive()) {
			dropAndDiscard(serverLevel);
			return;
		}
		if (!returning && position().distanceTo(throwOrigin) >= maxRange()) {
			returning = true;
		}

		Vec3 v;
		if (returning) {
			v = player.getEyePosition().subtract(position()).normalize().scale(initialSpeed());
		} else {
			Vec3 cur = getDeltaMovement();
			double cos = Math.cos(ARC_TURN);
			double sin = Math.sin(ARC_TURN);
			double nx = cur.x * cos - cur.z * sin;
			double nz = cur.x * sin + cur.z * cos;
			v = new Vec3(nx, cur.y - DROP, nz).normalize().scale(initialSpeed());
		}

		// 方块反弹：射线检测到方块后按法线反射，位置贴到交点；超过反弹次数则不再反弹
		Vec3 from = position();
		Vec3 to = from.add(v);
		ClipContext ctx = new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this);
		BlockHitResult hit = level().clip(ctx);
		if (hit.getType() == HitResult.Type.BLOCK && bounces < MAX_BOUNCES) {
			Vec3 n = hit.getDirection().getUnitVec3();
			Vec3 reflected = v.subtract(n.scale(2.0 * v.dot(n))).normalize().scale(initialSpeed());
			setPos(hit.getLocation());
			setDeltaMovement(reflected);
			bounces++;
		} else {
			setPos(from.add(v));
			setDeltaMovement(v);
		}

		// 命中检测：非 owner 的活体生物，每个目标只打一次
		AABB box = getBoundingBox().inflate(0.35);
		for (Entity target : serverLevel.getEntities(this, box, e ->
				e instanceof LivingEntity living && living.isAlive()
					&& e != owner && e != this && !hitTargets.contains(e.getUUID()))) {
			target.hurt(serverLevel.damageSources().mobProjectile(this, player), DAMAGE);
			hitTargets.add(target.getUUID());
		}

		// 飞回玩家身边 → 接住
		if (returning && position().distanceTo(player.position()) < CATCH_DIST) {
			catchBack(player, serverLevel);
		}
	}

	private void catchBack(Player player, ServerLevel serverLevel) {
		// 打中过生物并且接住了 → 记一次成就
		if (!hitTargets.isEmpty() && player instanceof net.minecraft.server.level.ServerPlayer sp) {
			ZaluanwuzhangMod.BOOMERANG_RETURN.fire(sp);
		}
		ItemStack stack = getItem();
		// 创造模式：扔出时不消耗，接住直接收回（不再加回背包，避免越扔越多）
		if (player.getAbilities().instabuild) {
			discard();
			return;
		}
		if (player.getInventory().add(stack)) {
			player.playSound(SoundEvents.ITEM_PICKUP, 1.0F, 1.0F);
			discard();
		} else {
			dropAndDiscard(serverLevel); // 背包满 → 掉地上可捡
		}
	}

	private void dropAndDiscard(ServerLevel serverLevel) {
		ItemStack stack = getItem();
		if (!stack.isEmpty()) {
			ItemEntity itemEntity = new ItemEntity(serverLevel, getX(), getY(), getZ(), stack);
			itemEntity.setPickUpDelay(10);
			serverLevel.addFreshEntity(itemEntity);
		}
		discard();
	}
}
