package com.zaluanwuzhang.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 打火石点燃：玩家手持打火石右键"背上装有烟花"的生物时，
 * 把烟花点燃（重置 5 秒寿命并发射），生物同步获得向上的初速。
 */
@Mixin(Entity.class)
public abstract class FireworkIgniteMixin {
	@Inject(method = "interact", at = @At("HEAD"), cancellable = true)
	private void zaluanwzh_ignite_backpack_firework(Player player, InteractionHand hand, Vec3 pos, CallbackInfoReturnable<InteractionResult> cir) {
		Entity self = (Entity) (Object) this;
		if (!(self.level() instanceof ServerLevel)) {
			return;
		}
		if (!(self instanceof LivingEntity living)) {
			return;
		}
		if (!player.getItemInHand(hand).is(Items.FLINT_AND_STEEL)) {
			return;
		}
		for (Entity passenger : living.getPassengers()) {
			if (passenger instanceof FireworkRocketEntity rocket && rocket.getVehicle() == living) {
				FireworkRocketAccessor acc = (FireworkRocketAccessor) rocket;
				// 点燃：重置寿命为 100 tick（5 秒），标记已发射，给火箭和生物初速
				acc.zaluanwzh_setLife(0);
				acc.zaluanwzh_setLifetime(100);
				rocket.getEntityData().set(FireworkRocketAccessor.zaluanwzh_getDataShotAtAngle(), true);
				rocket.setDeltaMovement(0, 0.8, 0);
				living.setDeltaMovement(living.getDeltaMovement().x, 0.4, living.getDeltaMovement().z);
				living.level().playSound(null, living.getX(), living.getY(), living.getZ(),
					SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
				cir.setReturnValue(InteractionResult.SUCCESS);
				return;
			}
		}
	}
}
