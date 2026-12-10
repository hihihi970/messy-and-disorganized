package com.zaluanwuzhang;

import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * 清场物品（Clear Staff）：
 * 手持右键清除当前世界里所有被仇恨棒标记过阵营（红/蓝）的生物，
 * 若在基岩房对抗世界里，同时清空基岩房内部区域的所有方块（保留基岩墙），用于一轮打完重新摆阵。
 */
public class ClearStaffItem extends Item {
	public ClearStaffItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	public Component getName(ItemStack stack) {
		return Component.translatable("item.zaluanwuzhang.clear_staff");
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!level.isClientSide() && level instanceof ServerLevel serverLevel && player instanceof ServerPlayer sp) {
			int cleared = 0;
			for (Entity entity : serverLevel.getAllEntities()) {
				if (entity instanceof LivingEntity && entity.isAlive()) {
					Integer team = ((AttachmentTarget) entity).getAttached(ZaluanwuzhangMod.TEAM_ATTACHMENT);
					if (team != null && team != 0) {
						entity.discard();
						cleared++;
					}
				}
			}
			// 基岩房对抗世界：同时清空房内方块
			int blocks = 0;
			if (ArenaWorlds.isArena(serverLevel)) {
				blocks = ArenaWorlds.clearArenaInterior(serverLevel);
			}
			sp.playSound(SoundEvents.BLAZE_SHOOT, 1.0F, 1.2F);
			if (blocks > 0) {
				sp.sendOverlayMessage(Component.literal("清场完成：清除 " + cleared + " 只阵营生物，" + blocks + " 个方块"));
			} else {
				sp.sendOverlayMessage(Component.literal("清场完成，清除 " + cleared + " 只阵营生物"));
			}
		}
		return InteractionResult.SUCCESS;
	}
}
