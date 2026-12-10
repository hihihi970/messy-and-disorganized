package com.zaluanwuzhang.mixin;

import com.zaluanwuzhang.ZaluanwuzhangMod;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 拳套/刺拳"没有击退"（第二道拦截，最终执行点）。
 *
 * LivingEntity.knockback(...) 是所有击退的最终执行点（玩家近战击退、冲刺击退、
 * 击退附魔等都汇聚到这里）。当伤害源实体是手持拳套/刺拳的玩家时直接取消，
 * 被打的生物不会被推飞。该 mixin 放通用段（服务端+客户端都加载，结算在服务端）。
 */
@Mixin(LivingEntity.class)
public class ZaluanKnockbackCancelMixin {
	@Inject(method = "knockback", at = @At("HEAD"), cancellable = true)
	private void zaluan$cancelKnockback(
		double power, double xd, double zd, DamageSource source, float damage, boolean comesFromEffect,
		CallbackInfo ci
	) {
		if (source != null && source.getEntity() instanceof Player attacker) {
			Item held = attacker.getMainHandItem().getItem();
			if (held == ZaluanwuzhangMod.KNUCKLES || held == ZaluanwuzhangMod.SPIKED_KNUCKLES) {
				ci.cancel();
			}
		}
	}
}
