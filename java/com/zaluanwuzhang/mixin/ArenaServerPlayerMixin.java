package com.zaluanwuzhang.mixin;

import com.zaluanwuzhang.ArenaWorlds;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 基岩房对抗世界初始化：
 * 玩家在竞技场维度内 tick 时，首次进入触发——
 *  - 维度：铺基岩房 + 冻结世界时间（静止），只做一次
 *  - 玩家：创造模式 + 清空背包 + 发放 静止表钟/仇恨棒/对抗宝箱/清场物品，每人一次
 */
@Mixin(ServerPlayer.class)
public abstract class ArenaServerPlayerMixin {
	@Inject(method = "tick", at = @At("TAIL"))
	private void zaluanwuzhang$arenaSetup(CallbackInfo ci) {
		ServerPlayer self = (ServerPlayer) (Object) this;
		if (self.level().isClientSide() || !ArenaWorlds.isArena(self.level())) {
			return;
		}
		if (self.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
			ArenaWorlds.initArena(serverLevel);
		}
		ArenaWorlds.initArenaPlayer(self);
	}
}
