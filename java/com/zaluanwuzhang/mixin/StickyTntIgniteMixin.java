package com.zaluanwuzhang.mixin;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.FlintAndSteelItem;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 手持打火石右键「身上粘着未点燃粘性TNT」的生物 = 点燃那颗 TNT。
 *
 * 入口选 Entity#interact：玩家右键生物时客户端发包，服务端
 * ServerGamePacketListenerImpl.handleInteract 最终会调用被点实体的 interact，
 * 所以拦在这里对单人/联机、创造/生存都通用，不再依赖竞技场世界判断。
 * 未点燃的粘性TNT 用超长 fuse（100000）识别，点燃后重置为 40 tick（2 秒）。
 */
@Mixin(Entity.class)
public class StickyTntIgniteMixin {
	@Inject(method = "interact", at = @At("HEAD"), cancellable = true)
	private void zaluan$igniteStickyTnt(
		Player player, InteractionHand hand, Vec3 hitVec,
		CallbackInfoReturnable<InteractionResult> cir
	) {
		Entity self = (Entity) (Object) this;
		if (!(self instanceof LivingEntity target) || !target.isAlive()) {
			return;
		}
		if (!(player.getItemInHand(hand).getItem() instanceof FlintAndSteelItem)) {
			return;
		}
		boolean lit = false;
		for (Entity passenger : target.getPassengers()) {
			if (passenger instanceof PrimedTnt tnt && tnt.getFuse() > 100) {
				tnt.setFuse(40);
				lit = true;
			}
		}
		if (!lit) {
			return;
		}
		if (!player.level().isClientSide()) {
			player.playSound(SoundEvents.TNT_PRIMED, 1.0F, 1.0F);
		}
		cir.setReturnValue(InteractionResult.SUCCESS);
	}
}
