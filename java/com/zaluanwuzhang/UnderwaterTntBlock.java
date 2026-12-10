package com.zaluanwuzhang;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.TntBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;

/**
 * 水下TNT 方块：行为跟原版 TNT 完全一致（打火石/火焰弹点燃、红石激活、被爆炸波及连锁引爆、
 * 火焰箭矢点燃），区别只有两点：
 * 1. 点燃后生成的是「被激活的水下TNT」——实体本体仍是原版 {@link PrimedTnt}，
 *    但它的方块状态被设成水下TNT，所以渲染出来是水下TNT的贴图，爆炸逻辑也被
 *    {@code UnderwaterTntExplodeMixin} 接管；
 * 2. 爆炸时无视范围内的水（水不再吸收爆炸威力），其余威力/引信/伤害与普通 TNT 相同。
 *
 * 点燃入口统一走原版 {@link TntBlock#prime}，由 {@code UnderwaterTntPrimeMixin} 拦下改成生成
 * 自己的实体形态；只有「被别的爆炸炸到」这一条走本类的 {@link #wasExploded}。
 */
public class UnderwaterTntBlock extends TntBlock {
	public UnderwaterTntBlock(BlockBehaviour.Properties properties) {
		super(properties);
	}

	/** 被爆炸波及时连锁引爆：短引信，生成的是水下TNT形态的实体。 */
	@Override
	public void wasExploded(ServerLevel level, BlockPos pos, Explosion explosion) {
		if (!level.getGameRules().get(GameRules.TNT_EXPLODES)) {
			return;
		}
		PrimedTnt tnt = createPrimed(level, pos, explosion.getIndirectSourceEntity(),
			ZaluanwuzhangMod.UNDERWATER_TNT.defaultBlockState());
		level.addFreshEntity(tnt);
	}

	/**
	 * 在指定方块位置生成一颗「水下TNT形态」的激活 TNT（引信 80 tick，和原版一致）。
	 * 位置沿用原版的「方块中心、脚底高度」算法，保证和普通 TNT 的物理表现一致。
	 */
	public static PrimedTnt createPrimed(Level level, BlockPos pos, LivingEntity owner, BlockState state) {
		PrimedTnt tnt = new PrimedTnt(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, owner);
		tnt.setBlockState(state);
		return tnt;
	}

	/** 播放原版点引信的音效（与 {@link TntBlock} 一致）。 */
	public static void playPrimeSound(Level level, double x, double y, double z) {
		level.playSound(null, x, y, z, SoundEvents.TNT_PRIMED, SoundSource.BLOCKS, 1.0F, 1.0F);
	}
}
