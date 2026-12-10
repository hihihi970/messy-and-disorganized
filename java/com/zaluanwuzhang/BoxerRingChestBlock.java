package com.zaluanwuzhang;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * 拳击手擂台中央的箱子。
 * <p>玩家手持骨头右键它 → 箱子消失，在原地召唤一只拳击手骷髅。</p>
 * <p>刻意不继承 {@code ChestBlock}：结构生成阶段放置的方块不会有可靠的方块实体，
 * 走「方块 + 右键」这条路可以完全不依赖容器，稳定得多。</p>
 */
public class BoxerRingChestBlock extends Block {

	public BoxerRingChestBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
			Player player, InteractionHand hand, BlockHitResult hit) {
		if (!stack.is(Items.BONE)) {
			return InteractionResult.PASS;
		}
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (!(level instanceof ServerLevel serverLevel)) {
			return InteractionResult.PASS;
		}
		if (player != null && !player.getAbilities().instabuild) {
			stack.shrink(1);
		}
		trigger(serverLevel, pos);
		return InteractionResult.SUCCESS;
	}

	/** 箱子消失、召唤拳击手骷髅。抽出来方便自测与其它触发路径复用。 */
	public static BoxerSkeleton trigger(ServerLevel level, BlockPos pos) {
		level.removeBlock(pos, false);
		level.playSound(null, pos, SoundEvents.STONE_BREAK, SoundSource.BLOCKS, 1.0F, 0.6F);
		level.playSound(null, pos, SoundEvents.SKELETON_AMBIENT, SoundSource.HOSTILE, 1.0F, 0.8F);

		BoxerSkeleton boxer = new BoxerSkeleton(ZaluanwuzhangMod.BOXER_SKELETON, level);
		boxer.setPos(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
		boxer.setYRot(level.getRandom().nextFloat() * 360.0F);
		boxer.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.TRIGGERED, null);
		level.addFreshEntity(boxer);
		return boxer;
	}
}
