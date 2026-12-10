package com.zaluanwuzhang;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * 喷壶：里面装的是原版药水（POTION_CONTENTS 组件），外观用原版药水覆盖层染色。
 *  - 副手拿任意药水右键喷壶 → 把那瓶药水灌进去（消耗药水）。
 *  - 右键喷一下 → 视线前方一片生物全部获得这瓶药水的效果，耐久 -1，有水声和水花。
 */
public class SprayerItem extends Item {
	/** 喷射中心离眼睛多远。 */
	private static final double REACH = 2.2D;
	/** 喷射范围半径。 */
	private static final double RADIUS = 2.5D;

	public SprayerItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!(level instanceof ServerLevel serverLevel)) {
			return InteractionResult.SUCCESS;
		}
		// 灌装：副手拿着任意药水
		if (hand == InteractionHand.MAIN_HAND) {
			ItemStack off = player.getOffhandItem();
			PotionContents source = off.get(DataComponents.POTION_CONTENTS);
			if (source != null && (off.is(Items.POTION) || off.is(Items.SPLASH_POTION) || off.is(Items.LINGERING_POTION))) {
				ItemStack filled = stack.copy();
				filled.set(DataComponents.POTION_CONTENTS, source);
				player.setItemInHand(hand, filled); // 26.3 手持物品是副本，必须写回
				off.shrink(1);
				player.getInventory().setChanged();
				if (player.containerMenu != null) {
					player.containerMenu.broadcastChanges();
				}
				serverLevel.playSound(null, player, SoundEvents.BOTTLE_FILL, SoundSource.PLAYERS, 1.0F, 1.0F);
				return InteractionResult.SUCCESS;
			}
		}
		PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
		if (contents == null) {
			player.sendOverlayMessage(Component.literal("喷壶是空的：副手拿药水右键可以灌装"));
			return InteractionResult.FAIL;
		}
		Vec3 dir = player.getLookAngle();
		Vec3 center = player.getEyePosition().add(dir.scale(REACH));
		AABB box = new AABB(center.x - RADIUS, center.y - RADIUS, center.z - RADIUS,
			center.x + RADIUS, center.y + RADIUS, center.z + RADIUS);
		List<LivingEntity> targets = serverLevel.getEntitiesOfClass(LivingEntity.class, box,
			e -> e != player && e.isAlive());
		for (LivingEntity target : targets) {
			for (MobEffectInstance instance : contents.getAllEffects()) {
				target.addEffect(new MobEffectInstance(instance.getEffect(), instance.getDuration(),
					instance.getAmplifier(), instance.isAmbient(), instance.isVisible(), instance.showIcon()));
			}
		}
		if (!targets.isEmpty() && player instanceof net.minecraft.server.level.ServerPlayer sp) {
			ZaluanwuzhangMod.SPRAY_HIT.fire(sp);
		}
		serverLevel.sendParticles(ParticleTypes.SPLASH, center.x, center.y, center.z, 30, 0.8D, 0.6D, 0.8D, 0.05D);
		level.playSound(null, player, SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 1.0F, 1.3F);
		stack.hurtAndBreak(1, player, hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
		return InteractionResult.SUCCESS;
	}
}
