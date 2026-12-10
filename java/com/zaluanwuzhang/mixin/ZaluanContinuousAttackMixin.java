package com.zaluanwuzhang.mixin;

import com.zaluanwuzhang.ZaluanwuzhangMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 拳套/刺拳"长按左键持续攻击"。
 *
 * 注入点：Minecraft.handleKeybinds()（每 tick 调用，见 Minecraft.tick()）。
 * 条件：鼠标左键按住 && 主手持拳套/刺拳 && 攻击冷却已满（ATTACK_SPEED 驱动，0.4 秒）
 *       && 准星瞄准实体 -> 发起攻击并挥动。
 */
@Mixin(Minecraft.class)
public class ZaluanContinuousAttackMixin {
	@Inject(method = "handleKeybinds", at = @At("RETURN"))
	private void zaluan$continuousAttack(CallbackInfo ci) {
		Minecraft self = (Minecraft) (Object) this;
		LocalPlayer player = self.player;
		if (player == null) {
			return;
		}
		boolean keyDown = self.options.keyAttack.isDown();
		ItemStack held = player.getMainHandItem();
		boolean isKnuckles = held.getItem() == ZaluanwuzhangMod.KNUCKLES
			|| held.getItem() == ZaluanwuzhangMod.SPIKED_KNUCKLES;
		if (!keyDown || !isKnuckles) {
			return;
		}
		if (player.isUsingItem()) {
			return;
		}
		float scale = player.getAttackStrengthScale(1.0F);
		if (scale < 1.0F) {
			return;
		}
		if (self.hitResult instanceof EntityHitResult entityHit && self.gameMode != null) {
			self.gameMode.attack(player, entityHit.getEntity());
			player.swing(InteractionHand.MAIN_HAND, held.getAttackAnimation(), false);
		}
	}
}
