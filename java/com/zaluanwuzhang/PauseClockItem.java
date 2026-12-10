package com.zaluanwuzhang;

import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.TickRateManager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * 暂停表钟（Pause Clock）：
 * 普通世界：右键暂停整个世界（所有实体、方块、时间、天气都停住），
 * 玩家自己不受影响（原版 TickRateManager 冻结时玩家豁免），再右键一次恢复。
 * 基岩房对抗世界：初始世界是静止的，右键表钟解冻开战（点亮红蓝血量 UI），
 * 之后随时再右键暂停、再右键继续，战斗状态不受影响。
 */
public class PauseClockItem extends Item {
	public PauseClockItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	public Component getName(ItemStack stack) {
		return Component.translatable("item.zaluanwuzhang.pause_clock");
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!level.isClientSide() && level instanceof ServerLevel serverLevel) {
			if (ArenaWorlds.isArena(level)) {
				// 基岩房对抗：随时可暂停/继续，不绑定战斗状态
				TickRateManager tickRate = serverLevel.tickRateManager();
				boolean wasFrozen = tickRate.isFrozen();
				tickRate.setFrozen(!wasFrozen);
				if (wasFrozen) {
					// 解冻 = 开战/继续战斗；首次解冻点亮红蓝血量 UI
					Boolean battle = ((AttachmentTarget) serverLevel).getAttached(ZaluanwuzhangMod.ARENA_BATTLE);
					if (battle == null || !battle) {
						((AttachmentTarget) serverLevel).setAttached(ZaluanwuzhangMod.ARENA_BATTLE, true);
						serverLevel.playSound(null, player, SoundEvents.NOTE_BLOCK_PLING, SoundSource.PLAYERS, 1.0F, 1.6F);
						player.sendOverlayMessage(Component.literal("开战！红蓝阵营开始互殴！"));
					} else {
						serverLevel.playSound(null, player, SoundEvents.NOTE_BLOCK_PLING, SoundSource.PLAYERS, 1.0F, 1.6F);
						player.sendOverlayMessage(Component.literal("时间恢复！战斗继续"));
					}
				} else {
					serverLevel.playSound(null, player, SoundEvents.NOTE_BLOCK_PLING, SoundSource.PLAYERS, 1.0F, 0.6F);
					player.sendOverlayMessage(Component.literal("时间暂停！"));
				}
				return InteractionResult.SUCCESS;
			}
			TickRateManager tickRate = serverLevel.tickRateManager();
			boolean wasFrozen = tickRate.isFrozen();
			tickRate.setFrozen(!wasFrozen);
			if (wasFrozen) {
				serverLevel.playSound(null, player, SoundEvents.NOTE_BLOCK_PLING, SoundSource.PLAYERS, 1.0F, 1.6F);
				player.sendOverlayMessage(Component.literal("时间恢复！"));
			} else {
				serverLevel.playSound(null, player, SoundEvents.NOTE_BLOCK_PLING, SoundSource.PLAYERS, 1.0F, 0.6F);
				player.sendOverlayMessage(Component.literal("时间暂停！"));
			}
		}
		return InteractionResult.SUCCESS;
	}
}

