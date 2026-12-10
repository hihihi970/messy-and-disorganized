package com.zaluanwuzhang;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LinearInterpolationHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * 扔出去的封闭袋实体（岩浆袋 / 水袋）。
 *
 *  - 直线飞行 + 轻微下坠，视觉上就是袋子本体图标飞过去（客户端用原版投掷物渲染器画）；
 *  - 撞到生物或方块就在落点生成一格岩浆 / 水（源方块），袋子本身消失；
 *  - 飞太久（10 秒）没撞到东西就自己消失，不会变成掉落物。
 */
public class BagProjectile extends Projectile implements ItemSupplier {
	private static final EntityDataAccessor<ItemStack> DATA_ITEM =
		SynchedEntityData.defineId(BagProjectile.class, EntityDataSerializers.ITEM_STACK);
	/** 每 tick 下坠速度。 */
	private static final double GRAVITY = 0.03;
	/** 寿命上限（tick，10 秒）。 */
	private static final int LIFETIME = 200;

	private int life = 0;

	public BagProjectile(EntityType<BagProjectile> entityType, Level level) {
		super(entityType, level);
	}

	public BagProjectile(EntityType<BagProjectile> entityType, Level level, Player owner, ItemStack stack,
			float speed) {
		this(entityType, level);
		this.setOwner(owner);
		this.getEntityData().set(DATA_ITEM, stack.copyWithCount(1));
		Vec3 eye = owner.getEyePosition();
		this.setPos(eye.x, eye.y - 0.1, eye.z);
		this.xOld = this.getX();
		this.yOld = this.getY();
		this.zOld = this.getZ();
		this.setDeltaMovement(owner.getLookAngle().scale(speed));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(DATA_ITEM, ItemStack.EMPTY);
	}

	/** 客户端帧间插值，不然小袋子高速飞的时候一帧一帧地跳。 */
	@Override
	protected InterpolationHandler createInterpolationHandler() {
		return LinearInterpolationHandler.create(this);
	}

	@Override
	public ItemStack getItem() {
		return this.getEntityData().get(DATA_ITEM);
	}

	@Override
	public void tick() {
		this.xOld = this.getX();
		this.yOld = this.getY();
		this.zOld = this.getZ();
		super.tick();
		if (!(level() instanceof ServerLevel serverLevel)) {
			return;
		}
		if (++life > LIFETIME) {
			discard();
			return;
		}

		Vec3 v = getDeltaMovement();
		v = new Vec3(v.x, v.y - GRAVITY, v.z);

		// 撞到生物：直接在它身下那格倒出来
		AABB box = getBoundingBox().expandTowards(v).inflate(0.3);
		for (Entity target : serverLevel.getEntities(this, box,
				e -> e instanceof LivingEntity living && living.isAlive() && e != getOwner())) {
			impact(serverLevel, target.blockPosition());
			return;
		}

		// 撞到方块：倒在被打中那一面外侧的空气格
		BlockHitResult hit = serverLevel.clip(new ClipContext(
			position(), position().add(v), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		if (hit.getType() == HitResult.Type.BLOCK) {
			impact(serverLevel, hit.getBlockPos().relative(hit.getDirection()));
			return;
		}

		setPos(position().add(v));
		setDeltaMovement(v);
	}

	/**
	 * 落地结算：在落点那一格生成一格岩浆 / 水。
	 * 那一格被实心方块占了就试它上面一格，还是放不下就直接消失。
	 */
	private void impact(ServerLevel level, BlockPos pos) {
		Item item = getItem().getItem();
		boolean lava = item == ZaluanwuzhangMod.LAVA_SEALED_BAG;
		boolean water = item == ZaluanwuzhangMod.WATER_SEALED_BAG;
		if (lava || water) {
			BlockPos target = canPlace(level, pos) ? pos
				: (canPlace(level, pos.above()) ? pos.above() : null);
			if (target != null) {
				BlockState fluid = lava ? Blocks.LAVA.defaultBlockState() : Blocks.WATER.defaultBlockState();
				level.setBlockAndUpdate(target, fluid);
			}
		}
		discard();
	}

	private static boolean canPlace(ServerLevel level, BlockPos pos) {
		if (!level.isLoaded(pos)) {
			return false;
		}
		BlockState state = level.getBlockState(pos);
		return state.isAir() || state.canBeReplaced();
	}
}
