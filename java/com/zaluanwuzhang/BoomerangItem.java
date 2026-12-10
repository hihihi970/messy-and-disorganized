package com.zaluanwuzhang;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;

/**
 * 回旋镖：长按右键蓄力，松开按蓄力力度扔出。
 *  - 蓄力越久：初速越快、折返距离越远、飞行时间越长；
 *  - 蓄力有上限（{@link #MAX_CHARGE_TICKS} tick，约 1 秒），再长按也不再增加；
 *  - 非创造模式扔出消耗 1 个；实体由 BoomerangProjectile 负责弧线飞行、命中伤害、反弹与自动飞回接住。
 */
public class BoomerangItem extends Item {
	/** 蓄力上限 tick（20 tick = 1 秒）。 */
	public static final int MAX_CHARGE_TICKS = 20;

	public BoomerangItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	public Component getName(ItemStack stack) {
		return Component.translatable("item.zaluanwuzhang.boomerang");
	}

	@Override
	public ItemUseAnimation getUseAnimation(ItemStack stack) {
		return ItemUseAnimation.BOW;
	}

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity user) {
		return MAX_CHARGE_TICKS;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		// 显式进入使用状态（原版弓同款），松开右键时由 releaseUsing 按蓄力力度扔出
		player.startUsingItem(hand);
		return InteractionResult.CONSUME;
	}

	@Override
	public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remainingTicks) {
		// 蓄满（剩余 tick 降到下限）自动射出，不用再松手；仅服务端生成实体
		if (level.isClientSide() || !(user instanceof Player player)) {
			return;
		}
		if (remainingTicks <= 1) {
			shoot((ServerLevel) level, player, stack, 1.0);
			user.stopUsingItem();
		}
	}

	@Override
	public boolean releaseUsing(ItemStack stack, Level level, LivingEntity user, int timeLeft) {
		if (!(level instanceof ServerLevel serverLevel) || !(user instanceof Player player)) {
			return false;
		}
		int charged = MAX_CHARGE_TICKS - timeLeft;
		double charge = Math.max(0.0, Math.min(1.0, (double) charged / MAX_CHARGE_TICKS));
		shoot(serverLevel, player, stack, charge);
		return true;
	}

	/**
	 * 按指定蓄力等级扔出回旋镖（松开松手 / 蓄满自动射出都走这里）。
	 * 非创造模式消耗 1 个；创造模式不消耗。
	 */
	public void shoot(ServerLevel level, Player player, ItemStack stack, double charge) {
		BoomerangProjectile boomerang = new BoomerangProjectile(level, player, stack, charge);
		level.addFreshEntity(boomerang);
		level.playSound(null, player, SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 1.0F, 1.0F);
		if (!player.getAbilities().instabuild) {
			stack.shrink(1);
		}
	}
}
