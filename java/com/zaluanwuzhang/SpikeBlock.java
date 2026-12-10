package com.zaluanwuzhang;

import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.BlockPos;

/**
 * 地刺：铺在地面的陷阱方块。
 * <p>碰撞箱留空（noCollision），生物可以直接站进去，脚下被刺扎；
 * 伤害由配套的 {@link SpikeBlockEntity} 每 20 tick 扫一次方块范围统一结算，避免和踩踏逻辑重复触发。
 */
public class SpikeBlock extends Block implements EntityBlock {

	/** 每次结算的单体伤害（用户设定：5 颗心 = 10 点）。 */
	public static final float DAMAGE = 10.0F;
	/** 结算周期（tick）：1 秒一次，站着不动也会持续掉血但不会瞬间暴毙。 */
	public static final int INTERVAL = 20;

	public SpikeBlock(Properties properties) {
		super(properties);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new SpikeBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		if (type == ZaluanwuzhangMod.SPIKE_BE_TYPE) {
			return (lvl, pos, st, be) -> ((SpikeBlockEntity) be).tickServer();
		}
		return null;
	}
}
