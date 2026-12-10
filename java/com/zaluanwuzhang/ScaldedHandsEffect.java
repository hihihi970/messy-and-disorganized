package com.zaluanwuzhang;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

/**
 * 烫手：手上拿着烧红的小刀时获得。
 * 每 2 秒被烫掉 1 点血（等级每高一级多 1 点）。
 */
public class ScaldedHandsEffect extends MobEffect {
	public ScaldedHandsEffect(MobEffectCategory category, int color) {
		super(category, color);
	}

	@Override
	public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
		return duration % 40 == 0;
	}

	@Override
	public boolean applyEffectTick(ServerLevel level, LivingEntity entity, int amplifier) {
		entity.hurt(level.damageSources().onFire(), 1.0F + amplifier);
		return true;
	}
}
