package com.zaluanwuzhang;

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
 * 装瓶烟花火箭：右键朝准星方向扔出一个"烟花瓶"（雪球实体 + 自定义物品栈），
 * 落地/命中即爆炸（由 SnowballBombMixin 处理），像手雷一样。
 */
public class BottledFireworkItem extends Item {
	public BottledFireworkItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!(level instanceof ServerLevel)) {
			return InteractionResult.SUCCESS;
		}
		ItemStack bomb = new ItemStack(ZaluanwuzhangMod.BOTTLED_FIREWORK);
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
