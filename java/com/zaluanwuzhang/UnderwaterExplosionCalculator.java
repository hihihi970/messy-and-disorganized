package com.zaluanwuzhang;

import java.util.Optional;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

/**
 * 水下TNT 专用爆炸抗性计算器：范围内的水不再吃威力。
 * 原版逻辑是「空气格 + 空流体 => 无抗性，否则取 max(方块抗性, 流体抗性)」。
 * 水的流体抗性是 100，水方块自身抗性也是 100，所以原版爆炸在水里几乎炸不动东西。
 * 这里把「水方块」和「空气格里有水」两种情况统一当成无抗性（等同空气），
 * 于是水下TNT 在水中的破坏半径与在空气里一致；其它方块（石头、矿石、水草等）完全沿用原版。
 */
public class UnderwaterExplosionCalculator extends ExplosionDamageCalculator {
	public static final UnderwaterExplosionCalculator INSTANCE = new UnderwaterExplosionCalculator();

	@Override
	public Optional<Float> getBlockExplosionResistance(
		Explosion explosion, BlockGetter reader, BlockPos pos, BlockState state, FluidState fluid
	) {
		if (isWater(fluid) && (state.isAir() || state.is(Blocks.WATER))) {
			return Optional.empty();
		}
		return super.getBlockExplosionResistance(explosion, reader, pos, state, fluid);
	}

	private static boolean isWater(FluidState fluid) {
		if (fluid.isEmpty()) {
			return false;
		}
		return fluid.getType() == Fluids.WATER || fluid.getType() == Fluids.FLOWING_WATER;
	}
}
