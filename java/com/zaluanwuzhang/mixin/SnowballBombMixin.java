package com.zaluanwuzhang.mixin;

import com.zaluanwuzhang.ZaluanwuzhangMod;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 装瓶烟花火箭 / 瓶装TNT / 装瓶水下TNT 爆炸：只有这几种物品栈的雪球（手雷）命中时爆炸，
 * 普通雪球完全不受影响。
 * - 装瓶烟花火箭：爆炸不破坏方块，伤害周围生物（半径 2.5 格）。
 * - 瓶装TNT：威力更大、范围更大，且破坏方块（真 TNT 交互）。
 * - 装瓶水下TNT：同上，但爆炸计算器改为无视水，水里也能炸开。
 */
@Mixin(Snowball.class)
public abstract class SnowballBombMixin {
	@Inject(method = "onHit", at = @At("HEAD"), cancellable = true)
	private void zaluanwzh_bottled_firework_explode(HitResult result, CallbackInfo ci) {
		ThrowableItemProjectile self = (ThrowableItemProjectile) (Object) this;
		if (!self.getItem().is(ZaluanwuzhangMod.BOTTLED_FIREWORK)
			&& !self.getItem().is(ZaluanwuzhangMod.BOTTLED_TNT)
			&& !self.getItem().is(ZaluanwuzhangMod.BOTTLED_UNDERWATER_TNT)) {
			return;
		}
		if (!(self.level() instanceof ServerLevel level)) {
			return;
		}
		ci.cancel();
		if (self.getItem().is(ZaluanwuzhangMod.BOTTLED_UNDERWATER_TNT)) {
			// 装瓶水下TNT：威力同瓶装TNT，但水不吃威力
			level.explode(null, net.minecraft.world.level.Explosion.getDefaultDamageSource(level, null),
				com.zaluanwuzhang.UnderwaterExplosionCalculator.INSTANCE,
				self.getX(), self.getY(), self.getZ(), 5.5F, true, Level.ExplosionInteraction.TNT);
		} else if (self.getItem().is(ZaluanwuzhangMod.BOTTLED_TNT)) {
			// 瓶装TNT：威力更大（5.5 半径）、破坏方块，像扔了一颗 TNT
			level.explode(null, self.getX(), self.getY(), self.getZ(), 5.5F, Level.ExplosionInteraction.TNT);
		} else {
			// 装瓶烟花火箭：不破坏方块，伤害周围生物（半径 2.5 格）
			level.explode(null, self.getX(), self.getY(), self.getZ(), 2.5F, Level.ExplosionInteraction.NONE);
		}
		self.discard();
	}
}
