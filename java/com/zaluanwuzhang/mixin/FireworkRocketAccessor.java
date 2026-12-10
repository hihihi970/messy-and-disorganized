package com.zaluanwuzhang.mixin;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * FireworkRocketEntity 私有字段 accessor：供 FireworkIgniteMixin 在点燃时
 * 重置烟花寿命（life=0, lifetime=100 -> 5 秒）并标记"已发射"（DATA_SHOT_AT_ANGLE）。
 */
@Mixin(FireworkRocketEntity.class)
public interface FireworkRocketAccessor {
	@Accessor("life")
	void zaluanwzh_setLife(int life);

	@Accessor("lifetime")
	void zaluanwzh_setLifetime(int lifetime);

	@Accessor("DATA_SHOT_AT_ANGLE")
	static EntityDataAccessor<Boolean> zaluanwzh_getDataShotAtAngle() {
		throw new AssertionError();
	}
}
