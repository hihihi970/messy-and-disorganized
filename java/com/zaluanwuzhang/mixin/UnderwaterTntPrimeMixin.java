package com.zaluanwuzhang.mixin;

import com.zaluanwuzhang.UnderwaterTntBlock;
import com.zaluanwuzhang.ZaluanwuzhangMod;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.TntBlock;
import net.minecraft.world.level.block.state.pattern.BlockInWorld;
import net.minecraft.world.level.gamerules.GameRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 把所有「点燃 TNT」的入口（打火石/火焰弹右键、红石激活、被玩家破坏、放置即通电…）
 * 全部接住：如果被点燃的方块是水下TNT，就生成「水下TNT形态」的激活 TNT，而不是普通 TNT。
 *
 * 这里拦的是原版 {@link TntBlock#prime} 的 4 参数版本（2 参数版本内部也会调它），
 * 所以判定顺序、TNT_EXPLODES 游戏规则、冒险模式权限检查都照抄原版，保证行为一致。
 */
@Mixin(TntBlock.class)
public class UnderwaterTntPrimeMixin {
	@Inject(
		method = "prime(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;)Z",
		at = @At("HEAD"),
		cancellable = true
	)
	private static void zaluan$primeUnderwaterTnt(
		Level level, BlockPos pos, LivingEntity owner, ItemStack tool,
		CallbackInfoReturnable<Boolean> cir
	) {
		if (!level.getBlockState(pos).is(ZaluanwuzhangMod.UNDERWATER_TNT)) {
			return;
		}
		// 原版要求：服务端 + TNT_EXPLODES 开
		if (!(level instanceof ServerLevel serverLevel)
			|| !serverLevel.getGameRules().get(GameRules.TNT_EXPLODES)) {
			cir.setReturnValue(false);
			return;
		}
		// 冒险模式下不能破坏就别点
		if (owner instanceof Player player && player.gameMode() == GameType.ADVENTURE
			&& !tool.canBreakBlockInAdventureMode(new BlockInWorld(level, pos, false))) {
			cir.setReturnValue(false);
			return;
		}
		PrimedTnt tnt = UnderwaterTntBlock.createPrimed(
			level, pos, owner, ZaluanwuzhangMod.UNDERWATER_TNT.defaultBlockState());
		level.addFreshEntity(tnt);
		UnderwaterTntBlock.playPrimeSound(level, tnt.getX(), tnt.getY(), tnt.getZ());
		level.gameEvent(owner, GameEvent.PRIME_FUSE, pos);
		cir.setReturnValue(true);
	}
}
