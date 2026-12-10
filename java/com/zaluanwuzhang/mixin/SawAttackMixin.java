package com.zaluanwuzhang.mixin;

import com.zaluanwuzhang.ZaluanwuzhangMod;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 锯子"血量减半"：手持锯子攻击时，如果目标的最大血量小于 50，
 * 就直接造成"当前血量一半"的伤害（也就是把目标血量砍成一半），并取消原版那一下攻击，
 * 避免普通武器伤害再叠一次、砍过头。
 *
 * 目标最大血量 ≥ 50 时什么都不做，照原版正常打。
 */
@Mixin(Player.class)
public class SawAttackMixin {
	@Inject(method = "attack", at = @At("HEAD"), cancellable = true)
	private void zaluan$sawHalfHealth(Entity target, CallbackInfo ci) {
		Player self = (Player) (Object) this;
		if (self.level().isClientSide()) {
			return;
		}
		if (self.getMainHandItem().getItem() != ZaluanwuzhangMod.SAW) {
			return;
		}
		if (!(target instanceof LivingEntity living) || !living.isAlive()) {
			return;
		}
		if (living.getMaxHealth() >= 50.0F) {
			return;
		}
		float health = living.getHealth();
		float half = health / 2.0F;
		if (half <= 0.0F) {
			return;
		}
		living.hurt(self.damageSources().playerAttack(self), half);
		boolean hurt = living.isAlive() && living.getHealth() < health;
		if (hurt) {
			// 护甲/减伤会把这一下压低，补一次让血量精确停在"原本的一半"
			living.setHealth(half);
		}
		if (Boolean.getBoolean("zlw.diag.saw")) {
			System.out.println("[ZLW-DIAG-SAW] attack target=" + living.getType()
				+ " maxHealth=" + living.getMaxHealth() + " before=" + health
				+ " halfDamage=" + half + " after=" + living.getHealth() + " alive=" + living.isAlive());
		}
		if (hurt) {
			self.getMainHandItem().hurtAndBreak(1, self, EquipmentSlot.MAINHAND);
			// 取消原版攻击：这一下只算"砍半"，不再叠加武器本身的伤害
			ci.cancel();
		}
	}
}
