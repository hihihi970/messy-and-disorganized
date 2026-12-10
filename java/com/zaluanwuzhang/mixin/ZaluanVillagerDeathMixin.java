package com.zaluanwuzhang.mixin;

import com.zaluanwuzhang.BerserkIronGolem;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.npc.villager.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 村庄"全村死亡"触发：每个村民死亡后在 Villager.die 末尾检查一次，
 * 如果以死亡点为中心 40 格内已经没有活着的村民，就把附近的普通/智慧铁傀儡
 * 全部变异成狂暴铁傀儡（BerserkIronGolem）。
 */
@Mixin(Villager.class)
public class ZaluanVillagerDeathMixin {
	/** 判定"同一个村庄"的半径（格）。 */
	private static final double VILLAGE_RADIUS = 40.0;

	@Inject(method = "die", at = @At("TAIL"))
	private void zaluan$onVillagerDie(DamageSource source, CallbackInfo ci) {
		Villager self = (Villager) (Object) this;
		if (self.level() instanceof ServerLevel serverLevel) {
			BerserkIronGolem.tryBerserkifyNearby(serverLevel, self.blockPosition(), VILLAGE_RADIUS);
		}
	}
}
