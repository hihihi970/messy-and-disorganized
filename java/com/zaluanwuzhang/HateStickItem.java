package com.zaluanwuzhang;

import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * 仇恨棒（Hate Stick）：
 * - 按 L 键切换当前阵营（红 / 蓝），切换的是玩家自己的"模式"（HATE_MODE attachment）
 * - 右键点击生物：把该生物标记为当前阵营（TEAM attachment：1=红，2=蓝）
 * - 红 / 蓝两个阵营的生物会互相仇恨、互相攻击（由 TeamHateMixin 驱动），
 *   可以用来"电子斗蛐蛐"。
 */
public class HateStickItem extends Item {
	public HateStickItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	public Component getName(ItemStack stack) {
		return Component.translatable("item.zaluanwuzhang.hate_stick");
	}

	@Override
	public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity entity, InteractionHand hand) {
		if (!player.level().isClientSide() && player instanceof ServerPlayer sp) {
			// 当前模式（未设置过默认红 = 1）
			Integer mode = ((AttachmentTarget) player).getAttached(ZaluanwuzhangMod.HATE_MODE);
			// HATE_MODE 与标记阵营一致：1=红 2=蓝，null 默认红
			int team = (mode != null && mode == 2) ? 2 : 1;
			Integer cur = ((AttachmentTarget) entity).getAttached(ZaluanwuzhangMod.TEAM_ATTACHMENT);
			String teamName = team == 1 ? "红" : "蓝";
			if (cur != null && cur.intValue() == team) {
				sp.sendOverlayMessage(Component.literal(entity.getName().getString() + " 已经是" + teamName + "阵营"));
			} else {
				((AttachmentTarget) entity).setAttached(ZaluanwuzhangMod.TEAM_ATTACHMENT, team); // syncWith 已配置，自动同步到客户端
				entity.setGlowingTag(true); // 开启发光轮廓（颜色由 TeamGlowColorMixin 染成红/蓝）
				((ServerLevel) player.level()).playSound(null, player, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 1.0F, 1.4F);
				sp.sendOverlayMessage(Component.literal("已把 " + entity.getName().getString() + " 标记为" + teamName + "阵营，它会发" + teamName + "光"));
			}
		}
		return InteractionResult.SUCCESS;
	}
}
