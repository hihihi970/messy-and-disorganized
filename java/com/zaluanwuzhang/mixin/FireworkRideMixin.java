package com.zaluanwuzhang.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 飞行推进：背上装有"已点燃"烟花的生物，每 tick 持续向上推进，
 * 同时给烟花火箭持续推力（让它 5 秒内一直向上，不会中途掉落）。
 * 烟花 5 秒后爆炸并消失（见 FireworkExplosionMixin），生物随即自然掉落。
 */
@Mixin(LivingEntity.class)
public abstract class FireworkRideMixin {
	@Inject(method = "tick", at = @At("HEAD"))
	private void zaluanwzh_propel_with_firework(CallbackInfo ci) {
		LivingEntity self = (LivingEntity) (Object) this;
		if (!(self.level() instanceof net.minecraft.server.level.ServerLevel)) {
			return;
		}
		for (Entity passenger : self.getPassengers()) {
			if (passenger instanceof FireworkRocketEntity rocket
				&& rocket.isShotAtAngle()
				&& rocket.getVehicle() == self) {
				self.setDeltaMovement(self.getDeltaMovement().x, 0.4, self.getDeltaMovement().z);
				rocket.setDeltaMovement(0, 0.8, 0);
				return;
			}
		}
	}
}
