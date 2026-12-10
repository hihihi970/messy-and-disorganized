package com.zaluanwuzhang.mixin;

import com.zaluanwuzhang.ZaluanwuzhangMod;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 轻锤被动：玩家手持轻锤攻击时——
 * - 坠落速度越高伤害越高（下落速度 × 2 附加伤害）；
 * - 命中后把敌人送上天（垂直速度 1.2）。
 */
@Mixin(LivingEntity.class)
public abstract class LightHammerMixin {
	@Unique
	private boolean zaluanwzh_hammering = false;

	@Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
	private void zaluanwzh_light_hammer(ServerLevel level, DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
		if (this.zaluanwzh_hammering) {
			return;
		}
		if (!(source.getEntity() instanceof Player player)) {
			return;
		}
		if (!player.getMainHandItem().is(ZaluanwuzhangMod.LIGHT_HAMMER)) {
			return;
		}
		// 坠落速度加成：下落越快，伤害越高
		float fallSpeed = (float) (-player.getDeltaMovement().y);
		float bonus = Math.max(0.0F, fallSpeed) * 2.0F;
		float total = amount + bonus;
		this.zaluanwzh_hammering = true;
		boolean result = ((LivingEntity) (Object) this).hurtServer(level, source, total);
		this.zaluanwzh_hammering = false;
		if (result) {
			// 把敌人送上天：伤害越高飞得越高（最高 3.5）
			float launchY = (float) (0.5 + total * 0.1);
			launchY = Math.min(launchY, 3.5F);
			LivingEntity self = (LivingEntity) (Object) this;
			self.setDeltaMovement(self.getDeltaMovement().x * 0.5, launchY, self.getDeltaMovement().z * 0.5);
		}
		cir.setReturnValue(result);
	}
}
