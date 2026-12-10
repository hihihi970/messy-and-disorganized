package com.zaluanwuzhang;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * 地刺的方块实体：每 {@link SpikeBlock#INTERVAL} tick 扫描本格范围，
 * 对站在刺上的生物结算一次 {@link SpikeBlock#DAMAGE} 点伤害。
 */
public class SpikeBlockEntity extends BlockEntity {

	public SpikeBlockEntity(BlockPos pos, BlockState state) {
		super(ZaluanwuzhangMod.SPIKE_BE_TYPE, pos, state);
	}

	public void tickServer() {
		Level level = this.level;
		if (!(level instanceof ServerLevel serverLevel)) {
			return;
		}
		if (level.getGameTime() % SpikeBlock.INTERVAL != 0) {
			return;
		}
		BlockPos p = this.worldPosition;
		// 只扎脚踩在格子里的：竖直范围从方块底部往下 0.2 格到方块顶部，水平铺满整格
		AABB box = new AABB(
			p.getX() + 0.05D, p.getY() - 0.2D, p.getZ() + 0.05D,
			p.getX() + 0.95D, p.getY() + 0.9D, p.getZ() + 0.95D);
		for (LivingEntity living : serverLevel.getEntitiesOfClass(LivingEntity.class, box)) {
			if (living.isSpectator() || living.isInvulnerable()) {
				continue;
			}
			if (living.getY() < p.getY() + 1.0D && living.getY() > p.getY() - 0.3D) {
				boolean hurt = living.hurtServer(serverLevel, serverLevel.damageSources().cactus(), SpikeBlock.DAMAGE);
				// 成就「脚底板中奖了」：玩家被地刺扎到
				if (hurt && living instanceof ServerPlayer sp) {
					ZaluanwuzhangMod.SPIKE_STEP.fire(sp);
				}
			}
		}
	}
}
