package com.zaluanwuzhang.mixin;

import com.zaluanwuzhang.UnderwaterExplosionCalculator;
import com.zaluanwuzhang.ZaluanwuzhangMod;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gamerules.GameRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 「被激活的水下TNT」的爆炸逻辑：引信烧完时接管原版 {@link PrimedTnt#explode()}。
 *
 * 判定靠实体携带的方块状态——只有方块状态是水下TNT时才换算法，
 * 其余一切（威力 4.0、引信 80 tick、落地物理、连锁引爆、是否产生火焰=false、
 * 伤害来源与击退）都跟原版 TNT 一模一样。
 * 区别只有一处：爆炸抗性改用 {@link UnderwaterExplosionCalculator}，水不再吸威力。
 */
@Mixin(PrimedTnt.class)
public class UnderwaterTntExplodeMixin {
	@Shadow
	private float explosionPower;

	@Shadow
	private boolean usedPortal;

	@Inject(method = "explode", at = @At("HEAD"), cancellable = true)
	private void zaluan$explodeUnderwaterTnt(CallbackInfo ci) {
		PrimedTnt self = (PrimedTnt) (Object) this;
		if (!self.getBlockState().is(ZaluanwuzhangMod.UNDERWATER_TNT)) {
			return;
		}
		Level level = self.level();
		if (level instanceof ServerLevel serverLevel
			&& serverLevel.getGameRules().get(GameRules.TNT_EXPLODES)) {
			level.explode(
				self,
				Explosion.getDefaultDamageSource(level, self),
				usedPortal ? PrimedTnt.USED_PORTAL_DAMAGE_CALCULATOR : UnderwaterExplosionCalculator.INSTANCE,
				self.getX(), self.getY(0.0625), self.getZ(),
				explosionPower, false, Level.ExplosionInteraction.TNT);
		}
		ci.cancel();
	}
}
