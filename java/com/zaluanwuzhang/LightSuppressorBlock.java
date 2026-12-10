package com.zaluanwuzhang;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 禁止光源：放置后让周围 12 格内的生物陷入黑暗（Darkness 效果）。
 * 只能用指令获取（/give @p zaluanwuzhang:light_suppressor），不在创造栏、没有合成配方。
 */
public class LightSuppressorBlock extends Block implements EntityBlock {

	public LightSuppressorBlock(Properties properties) {
		super(properties);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new LightSuppressorBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		if (type == ZaluanwuzhangMod.LIGHT_SUPPRESSOR_BE_TYPE) {
			return (lvl, pos, st, be) -> ((LightSuppressorBlockEntity) be).tickServer();
		}
		return null;
	}
}
