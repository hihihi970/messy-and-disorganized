package com.zaluanwuzhang;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * 粘性TNT（Sticky TNT）：特性与"可装生物烟花"一样，只不过不会飞。
 * 右键任意生物 = 把一颗未点燃的 TNT "粘"到它身上（TNT 实体骑乘在生物上，跟生物走）；
 * 再用手持打火石右键该生物 = 点燃，2 秒后原地爆炸（不升空），炸周围一切。
 */
public class StickyTntItem extends Item {
	/** 未点燃状态的 fuse：超长倒计时（约 83 分钟，不会自己爆），打火石点燃时重置为 40 tick（2 秒）。 */
	private static final int UNLIT_FUSE = 100000;

	public StickyTntItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	public Component getName(ItemStack stack) {
		return Component.translatable("item.zaluanwuzhang.sticky_tnt");
	}

	@Override
	public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity biologic, InteractionHand hand) {
		Level level = biologic.level();
		if (!(level instanceof ServerLevel serverLevel)) {
			// 客户端先放行，服务端执行实际粘附
			return InteractionResult.SUCCESS;
		}
		// 生物身上已粘着未点燃 TNT 则不重复粘
		for (Entity passenger : biologic.getPassengers()) {
			if (passenger instanceof PrimedTnt tnt && tnt.getFuse() > 100) {
				return InteractionResult.FAIL;
			}
		}
		// 生成未点燃的 TNT 实体骑乘在生物上（视觉可见，跟生物走）
		PrimedTnt tnt = new PrimedTnt(EntityTypes.TNT, serverLevel);
		tnt.setFuse(UNLIT_FUSE);
		tnt.setPos(biologic.getX(), biologic.getY(), biologic.getZ());
		tnt.setDeltaMovement(Vec3.ZERO);
		tnt.startRiding(biologic);
		serverLevel.addFreshEntity(tnt);
		serverLevel.playSound(null, player, SoundEvents.TNT_PRIMED, SoundSource.BLOCKS, 1.0F, 1.0F);
		if (!player.getAbilities().instabuild) {
			stack.shrink(1);
		}
		return InteractionResult.SUCCESS;
	}
}
