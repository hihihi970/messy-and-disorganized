package com.zaluanwuzhang.mixin;

import com.zaluanwuzhang.ZaluanwuzhangMod;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CarvedPumpkinBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 智慧铁傀儡金块召唤：放置雕刻南瓜后，检测下方 T 形金块图案
 * （与铁傀儡召唤结构相同，只是把铁块换成金块）：
 *
 *     P        （南瓜）
 *   GGG        （下一层横 3 个金块，东西或南北朝向）
 *     G        （下两层中心 1 个金块）
 *
 * 图案成立则消耗所有方块并生成智慧铁傀儡。
 */
@Mixin(CarvedPumpkinBlock.class)
public abstract class ZaluanGoldGolemSpawnMixin {
	@Inject(method = "onPlace", at = @At("HEAD"))
	private void zaluanwzh_try_spawn_wisdom(BlockState state, Level level, BlockPos pos,
			BlockState oldState, boolean moved, CallbackInfo ci) {
		if (!(level instanceof ServerLevel serverLevel)) {
			return;
		}
		// 尝试东西 / 南北两种朝向
		if (!tryOrientation(serverLevel, pos, 1, 0)) {
			tryOrientation(serverLevel, pos, 0, 1);
		}
	}

	private static boolean tryOrientation(ServerLevel level, BlockPos head, int dx, int dz) {
		BlockPos row = head.below();
		BlockPos[] golds = {
			row.offset(-dx, 0, -dz),
			row,
			row.offset(dx, 0, dz),
			head.below(2)
		};
		for (BlockPos p : golds) {
			if (!level.getBlockState(p).is(Blocks.GOLD_BLOCK)) {
				return false;
			}
		}
		// 图案成立：生成智慧铁傀儡（出生在 T 形竖块处），并清掉图案方块
		ZaluanwuzhangMod.WISDOM_IRON_GOLEM.spawn(level, head.below(2), EntitySpawnReason.MOB_SUMMONED);
		level.setBlock(head, Blocks.AIR.defaultBlockState(), 3);
		for (BlockPos p : golds) {
			level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
		}
		return true;
	}
}
