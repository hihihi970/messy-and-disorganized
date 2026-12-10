package com.zaluanwuzhang;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;

/**
 * 粘液盾牌：右键举起后进入格挡姿态（isBlocking 生效），
 * 实际的「弹开生物 / 反弹子弹」逻辑在 ZaluanwuzhangMod 的服务端 tick 里结算。
 */
public class SlimeShieldItem extends Item {
	public SlimeShieldItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	public ItemUseAnimation getUseAnimation(ItemStack stack) {
		return ItemUseAnimation.BLOCK;
	}

	@Override
	public net.minecraft.world.InteractionResult use(net.minecraft.world.level.Level level,
			net.minecraft.world.entity.player.Player player,
			net.minecraft.world.InteractionHand hand) {
		player.startUsingItem(hand);
		return net.minecraft.world.InteractionResult.CONSUME;
	}

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity entity) {
		return 72000;
	}
}
