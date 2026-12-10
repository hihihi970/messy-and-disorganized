package com.zaluanwuzhang.mixin;

import com.zaluanwuzhang.ZaluanwuzhangMod;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 拳套/刺拳"没有击退"：拦截 Player.causeExtraKnockback。
 *
 * 26.3 玩家攻击产生的所有击退（基础击退、冲刺击退 0.5、横扫 0.4 等）都汇聚到
 * causeExtraKnockback()，手持拳套/刺拳时直接取消，被打的生物不会被推飞。
 * 该 mixin 放通用段（服务端+客户端都加载），因为实际攻击结算在服务端。
 */
@Mixin(Player.class)
public class ZaluanNoKnockbackMixin {
	@Inject(method = "causeExtraKnockback", at = @At("HEAD"), cancellable = true)
	private void zaluan$noKnockback(
		Entity entity, float knockbackAmount, Vec3 oldMovement,
		DamageSource damageSource, float damage, boolean comesFromEffect,
		CallbackInfo ci
	) {
		Player self = (Player) (Object) this;
		net.minecraft.world.item.Item held = self.getMainHandItem().getItem();
		if (held == ZaluanwuzhangMod.KNUCKLES || held == ZaluanwuzhangMod.SPIKED_KNUCKLES) {
			ci.cancel();
		}
	}
}
