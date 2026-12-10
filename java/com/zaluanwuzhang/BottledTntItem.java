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
 * 瓶装TNT：和装瓶烟花火箭一样是投掷手雷——右键朝准星扔出一个"TNT瓶"
 * （雪球实体 + 自定义物品栈），落地/命中即爆炸（由 SnowballBombMixin 处理）。
 * 区别：爆炸威力更大、范围更大，且会破坏方块（真 TNT 交互），像扔一颗 TNT 出去。
 * 合成配方：玻璃瓶 + TNT。
 */
public class BottledTntItem extends Item {
	public BottledTntItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	public Component getName(ItemStack stack) {
		return Component.translatable("item.zaluanwuzhang.bottled_tnt");
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!(level instanceof ServerLevel)) {
			return InteractionResult.SUCCESS;
		}
		ItemStack bomb = new ItemStack(ZaluanwuzhangMod.BOTTLED_TNT);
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
