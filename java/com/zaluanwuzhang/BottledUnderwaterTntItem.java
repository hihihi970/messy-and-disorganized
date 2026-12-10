package com.zaluanwuzhang;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * 装瓶水下TNT：和瓶装TNT 一样是投掷手雷——右键朝准星扔出一个"水下TNT 瓶"
 * （雪球实体 + 自定义物品栈），落地/命中即爆炸（由 SnowballBombMixin 处理）。
 * 区别：爆炸走 {@link UnderwaterExplosionCalculator}，范围内的水不吃威力，
 * 所以在水里炸起来和在空中一样狠（瓶装TNT 在水里几乎炸不动）。
 * 合成配方：玻璃瓶 + 水下TNT。
 */
public class BottledUnderwaterTntItem extends Item {
	public BottledUnderwaterTntItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	public Component getName(ItemStack stack) {
		return Component.translatable("item.zaluanwuzhang.bottled_underwater_tnt");
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!(level instanceof ServerLevel)) {
			return InteractionResult.SUCCESS;
		}
		ItemStack bomb = new ItemStack(ZaluanwuzhangMod.BOTTLED_UNDERWATER_TNT);
		Snowball snowball = new Snowball(level, player, bomb);
		Vec3 dir = player.getLookAngle().scale(1.5);
		snowball.setDeltaMovement(dir);
		level.addFreshEntity(snowball);
		if (!player.getAbilities().instabuild) {
			player.getItemInHand(hand).shrink(1);
		}
		return InteractionResult.SUCCESS;
	}
}
