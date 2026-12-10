package com.zaluanwuzhang;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.hurtingprojectile.windcharge.WindCharge;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
/**
 * 封闭袋：一种能装东西的袋子，四种状态（空袋 / 装岩浆 / 装水 / 装空气），都能 16 个一堆。
 *
 *  - 空袋：右键岩浆源 → 变岩浆袋；右键水源 → 变水袋；右键空气（没看着方块）→ 变空气袋。
 *  - 装满的袋子：右键就扔出去。岩浆袋/水袋是实体飞出去，撞到方块或生物就在那儿生成一格岩浆/水；
 *    空气袋扔出去直接生成一个旋风弹（原版风弹，撞到东西会把周围生物弹开）。
 *  - 岩浆袋还能当燃料（700 个物品的燃烧量，属性在 ZaluanwuzhangMod 里挂）。
 */
public class SealedBagItem extends Item {
	/** 每一种封闭袋都是 16 个一堆。 */
	public static final int STACK_SIZE = 16;
	/** 扔出去的速度（格/tick）。 */
	public static final float THROW_SPEED = 1.5F;
	/** 右键装空气时的射线长度（格）。 */
	private static final double AIR_REACH = 5.0;

	/** 袋子里装的是什么。 */
	public enum Kind {
		EMPTY, LAVA, WATER, AIR
	}

	private final Kind kind;

	public SealedBagItem(Item.Properties properties, Kind kind) {
		super(properties);
		this.kind = kind;
	}

	public Kind kind() {
		return kind;
	}

	/** 右键方块：只有空袋会在这里装液体，装满的袋子交给 use() 去扔。 */
	@Override
	public InteractionResult useOn(UseOnContext context) {
		if (kind != Kind.EMPTY) {
			return InteractionResult.PASS;
		}
		Level level = context.getLevel();
		BlockPos pos = context.getClickedPos();
		FluidState fluid = level.getFluidState(pos);
		if (Boolean.getBoolean("zlw.diag.bag")) {
			System.out.println("[ZLW-BAG] useOn kind=" + kind + " pos=" + pos + " fluid=" + fluid
				+ " client=" + level.isClientSide() + " hand=" + context.getItemInHand());
		}
		// 岩浆/水的流动格也算（不然点在岩浆湖边缘、瀑布上就装不了）
		if (fluid.is(net.minecraft.tags.FluidTags.LAVA)) {
			return fill(context, Kind.LAVA);
		}
		if (fluid.is(net.minecraft.tags.FluidTags.WATER)) {
			return fill(context, Kind.WATER);
		}
		return InteractionResult.PASS;
	}

	/** 右键空气：空袋装空气；装满的袋子扔出去。 */
	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack held = player.getItemInHand(hand);
		if (Boolean.getBoolean("zlw.diag.bag")) {
			System.out.println("[ZLW-BAG] use kind=" + kind + " client=" + level.isClientSide()
				+ " hand=" + held + " rot=" + player.getXRot());
		}
		if (kind == Kind.EMPTY) {
			// 先看视线里有没有岩浆/水：游戏瞄准液体时经常拿不到"液体那一格"（液体没有方块轮廓，
			// 点下去常常命中液体后面的石头或者干脆空），所以这里自己拉一条射线把液体找出来
			Vec3 eye = player.getEyePosition();
			Vec3 end = eye.add(player.getLookAngle().scale(AIR_REACH));
			BlockHitResult fluidHit = level.clip(new ClipContext(eye, end,
				ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, player));
			if (fluidHit.getType() == HitResult.Type.BLOCK) {
				BlockPos fluidPos = fluidHit.getBlockPos();
				FluidState fluid = level.getFluidState(fluidPos);
				if (Boolean.getBoolean("zlw.diag.bag")) {
					System.out.println("[ZLW-BAG] use-fluid-ray pos=" + fluidPos + " fluid=" + fluid
						+ " client=" + level.isClientSide());
				}
				if (fluid.is(FluidTags.LAVA)) {
					return fillAt(level, player, hand, Kind.LAVA, fluidPos);
				}
				if (fluid.is(FluidTags.WATER)) {
					return fillAt(level, player, hand, Kind.WATER, fluidPos);
				}
			}
			// 视线里没有液体，再确认一下确实是"对着空气"，是才装空气
			HitResult hit = level.clip(new ClipContext(eye, end,
				ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
			if (hit.getType() != HitResult.Type.MISS) {
				return InteractionResult.PASS;
			}
			if (level.isClientSide()) {
				return InteractionResult.SUCCESS;
			}
			swapBag(level, player, hand, kind, Kind.AIR, player.blockPosition());
			return InteractionResult.SUCCESS;
		}

		// 装满的袋子：扔出去
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (kind == Kind.AIR) {
			// 空气袋：直接放一个旋风弹出去（原版风弹自带撞墙爆开 + 弹飞生物）
			WindCharge windCharge = new WindCharge(player, level, player.getX(),
				player.getEyeY() - 0.1, player.getZ());
			Vec3 dir = player.getLookAngle();
			windCharge.shoot(dir.x, dir.y, dir.z, THROW_SPEED, 0.5F);
			level.addFreshEntity(windCharge);
			level.playSound(null, player.blockPosition(), SoundEvents.WIND_CHARGE_THROW,
				SoundSource.PLAYERS, 1.0F, 1.0F);
		} else {
			BagProjectile bag = new BagProjectile(ZaluanwuzhangMod.SEALED_BAG_PROJECTILE, level, player,
				held.copyWithCount(1), THROW_SPEED);
			level.addFreshEntity(bag);
			level.playSound(null, player.blockPosition(), SoundEvents.SNOWBALL_THROW,
				SoundSource.PLAYERS, 1.0F, 1.0F);
		}
		if (!player.getAbilities().instabuild) {
			held.shrink(1);
		}
		return InteractionResult.SUCCESS;
	}

	/** 从液体源装一格液体（空袋 → 岩浆袋 / 水袋）。 */
	private InteractionResult fill(UseOnContext context, Kind target) {
		Level level = context.getLevel();
		if (Boolean.getBoolean("zlw.diag.bag")) {
			System.out.println("[ZLW-BAG] fill->" + target + " client=" + level.isClientSide()
				+ " player=" + context.getPlayer() + " hand=" + context.getHand());
		}
		Player player = context.getPlayer();
		if (player == null) {
			return InteractionResult.PASS;
		}
		return fillAt(level, player, context.getHand(), target, context.getClickedPos());
	}

	/** 真正换袋子（客户端只回 SUCCESS，服务端才改物品）。 */
	private InteractionResult fillAt(Level level, Player player, InteractionHand hand, Kind target, BlockPos at) {
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		swapBag(level, player, hand, kind, target, at);
		return InteractionResult.SUCCESS;
	}

	/**
	 * 把手里这一个袋子换成另一种袋子：
	 * 手里不止一个就只扣掉一个、把装好的塞进背包（绝不会把整堆一起替换掉）；
	 * 创造模式不扣手上的袋子，直接往背包里再塞一个。
	 */
	private static void swapBag(Level level, Player player, InteractionHand hand, Kind from, Kind to, BlockPos at) {
		ItemStack filled = new ItemStack(itemOf(to));
		ItemStack held = player.getItemInHand(hand);
		if (player.getAbilities().instabuild) {
			if (!player.getInventory().add(filled)) {
				player.drop(filled, false, net.minecraft.util.Prediction.SERVER_ONLY);
			}
		} else if (held.getCount() <= 1) {
			player.setItemInHand(hand, filled);
		} else {
			held.shrink(1);
			if (!player.getInventory().add(filled)) {
				player.drop(filled, false, net.minecraft.util.Prediction.SERVER_ONLY);
			}
		}
		if (to == Kind.LAVA) {
			level.playSound(null, at, SoundEvents.BUCKET_FILL_LAVA, SoundSource.PLAYERS, 1.0F, 1.0F);
		} else if (to == Kind.WATER) {
			level.playSound(null, at, SoundEvents.BUCKET_FILL, SoundSource.PLAYERS, 1.0F, 1.0F);
		} else {
			level.playSound(null, at, SoundEvents.BUNDLE_INSERT, SoundSource.PLAYERS, 1.0F, 1.0F);
		}
	}

	/** 袋子种类 → 对应物品。 */
	private static Item itemOf(Kind kind) {
		return switch (kind) {
			case EMPTY -> ZaluanwuzhangMod.SEALED_BAG;
			case LAVA -> ZaluanwuzhangMod.LAVA_SEALED_BAG;
			case WATER -> ZaluanwuzhangMod.WATER_SEALED_BAG;
			case AIR -> ZaluanwuzhangMod.AIR_SEALED_BAG;
		};
	}
}
