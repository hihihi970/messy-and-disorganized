package com.zaluanwuzhang.mixin;

import com.zaluanwuzhang.ZaluanwuzhangMod;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 红/蓝阵营仇恨驱动：
 * 被仇恨棒标记过阵营（TEAM attachment：1=红，2=蓝）的生物，
 * 每隔 10 tick 扫描周围 12 格内"敌对阵营"的生物并 setTarget，
 * 让红蓝两派互相对打（电子斗蛐蛐）。
 * 被打的一方原版 HurtByTargetGoal 会自动反击，形成连锁互殴。
 */
@Mixin(Mob.class)
public abstract class TeamHateMixin {
	@Inject(method = "tick", at = @At("TAIL"))
	private void zaluanwuzhang$teamHateTick(CallbackInfo ci) {
		Mob self = (Mob) (Object) this;
		if (self.level().isClientSide()) {
			return;
		}
		Integer team = ((AttachmentTarget) self).getAttached(ZaluanwuzhangMod.TEAM_ATTACHMENT);
		if (team == null) {
			return;
		}
		if (self.tickCount % 10 != 0) {
			return;
		}
		// 找 12 格内最近的敌对阵营生物
		AABB box = self.getBoundingBox().inflate(12.0);
		Mob best = null;
		double bestSq = 12.0 * 12.0;
		for (Entity e : self.level().getEntities(self, box, x -> x instanceof Mob)) {
			Mob m = (Mob) e;
			if (m == self || !m.isAlive() || m.isInvulnerable()) {
				continue;
			}
			Integer other = ((AttachmentTarget) m).getAttached(ZaluanwuzhangMod.TEAM_ATTACHMENT);
			if (other == null || other.intValue() == team.intValue()) {
				continue;
			}
			double d = self.distanceToSqr(m);
			if (d < bestSq) {
				bestSq = d;
				best = m;
			}
		}
		if (best != null) {
			LivingEntity current = self.getTarget();
			if (current == null || !current.isAlive() || self.distanceToSqr(current) > bestSq) {
				self.setTarget(best);
			}
		}
	}
}
