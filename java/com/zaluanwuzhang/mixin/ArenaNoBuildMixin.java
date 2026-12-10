package com.zaluanwuzhang.mixin;

import com.zaluanwuzhang.ArenaWorlds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayerGameMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 基岩房对抗世界禁止挖掘方块：
 * 竞技场维度内 destroyBlock 直接返回 false（创造模式也挖不了）。
 */
@Mixin(ServerPlayerGameMode.class)
public abstract class ArenaNoBuildMixin {
	@Shadow
	protected net.minecraft.server.level.ServerPlayer player;

	@Inject(method = "destroyBlock", at = @At("HEAD"), cancellable = true)
	private void zaluanwuzhang$noBreak(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
		if (ArenaWorlds.isArena(player.level())) {
			cir.setReturnValue(false);
		}
	}
}
