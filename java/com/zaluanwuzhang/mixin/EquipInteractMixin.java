package com.zaluanwuzhang.mixin;

import com.zaluanwuzhang.ZaluanwuzhangMod;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.FlintAndSteelItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.entity.item.PrimedTnt;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 手持物品/盔甲右键生物，直接给生物穿上装备：
 * - 除方块和模组功能物品外，任何物品都能装备：带 EQUIPPABLE 组件用组件槽（盔甲→对应盔甲槽、剑→主手），
 *   无组件物品一律装主手
 * - 跳过原版 isEquippableInSlot 的实体类型白名单（canBeEquippedBy 会拒绝模组生物），玩家手动装备不受限
 * - 目标必须是存活生物（Mob）；旧装备掉落保留，新装备装上，消耗玩家手持 1 个
 * - 本模组的特殊功能物品（仇恨棒/表钟/清场/拳套/刷怪蛋等）不参与，保留各自的右键逻辑
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class EquipInteractMixin {
	@Shadow
	public ServerPlayer player;

	@Inject(method = "handleInteract", at = @At("HEAD"), cancellable = true)
	private void zaluanwuzhang$equipMobOnInteract(ServerboundInteractPacket packet, CallbackInfo ci) {
		// 只在「基岩房对抗」世界里生效：普通世界右键生物交回原版/物品自身的交互逻辑，
		// 否则会抢走小刀等物品的右键（把刀直接塞进怪物手里）
		if (!com.zaluanwuzhang.ArenaWorlds.isArena(player.level())) {
			return;
		}
		if (packet.hand() != InteractionHand.MAIN_HAND) {
			return;
		}
		ItemStack stack = player.getMainHandItem();
		if (stack.isEmpty()) {
			return;
		}
		Entity target = player.level().getEntity(packet.entityId());
		if (!(target instanceof Mob mob) || !target.isAlive()) {
			return;
		}
		Item item = stack.getItem();
		if (item instanceof BlockItem || isModSpecialItem(item)) {
			return; // 方块走原版放置；模组功能物品走自己的右键逻辑
		}
		// 打火石：目标身上粘着未点燃的粘性TNT → 点燃（2 秒后原地爆炸）；否则不装备、放行原版
		if (item instanceof FlintAndSteelItem) {
			for (Entity passenger : mob.getPassengers()) {
				if (passenger instanceof PrimedTnt tnt && tnt.getFuse() > 100) {
					tnt.setFuse(40);
					player.playSound(SoundEvents.TNT_PRIMED, 1.0F, 1.0F);
					ci.cancel();
					return;
				}
			}
			return;
		}
		// 槽位：带 EQUIPPABLE 组件用组件槽（盔甲→对应盔甲槽、剑→主手）；无组件物品一律主手。
		// 不调用 isEquippableInSlot——它尾部按实体类型白名单（canBeEquippedBy）拒绝模组生物，
		// 玩家手动装备应跳过该限制，任何生物都能穿。
		Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
		EquipmentSlot slot = (equippable != null) ? equippable.slot() : EquipmentSlot.MAINHAND;
		// 旧装备掉落保留，新装备装上
		ItemStack current = mob.getItemBySlot(slot);
		if (!current.isEmpty()) {
			mob.spawnAtLocation((ServerLevel) player.level(), current, 0.0F);
		}
		mob.setItemSlot(slot, stack.copy());
		mob.setDropChance(slot, 1.0F);
		stack.shrink(1);
		if (stack.isEmpty()) {
			player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		}
		player.playSound(SoundEvents.ARMOR_EQUIP_GENERIC.value(), 1.0F, 1.0F);
		ci.cancel(); // 装备成功，拦截原版实体交互
	}

	/** 本模组自带右键逻辑的特殊物品（不参与"给生物穿装备"）。 */
	private static boolean isModSpecialItem(Item item) {
		return item == ZaluanwuzhangMod.PAUSE_CLOCK
			|| item == ZaluanwuzhangMod.HATE_STICK
			|| item == ZaluanwuzhangMod.CLEAR_STAFF
			|| item == ZaluanwuzhangMod.STICKY_TNT
			|| item == ZaluanwuzhangMod.BOTTLED_TNT
			|| item == ZaluanwuzhangMod.BOOMERANG_ITEM
			|| item == ZaluanwuzhangMod.LAPIS_FLAME_SPEAR
			|| item == ZaluanwuzhangMod.KNIFE
			|| item == ZaluanwuzhangMod.KNUCKLES
			|| item == ZaluanwuzhangMod.SPIKED_KNUCKLES
			|| item == ZaluanwuzhangMod.BIO_FIREWORK
			|| item == ZaluanwuzhangMod.FLAME_HOOK
			|| item == ZaluanwuzhangMod.LIGHT_HAMMER
			|| item == ZaluanwuzhangMod.BOTTLED_FIREWORK
			|| item == ZaluanwuzhangMod.LIGHT_SUPPRESSOR_ITEM
			|| item == ZaluanwuzhangMod.WISDOM_GOLEM_SPAWN_EGG
			|| item == ZaluanwuzhangMod.NAMELESS_ZOMBIE_SPAWN_EGG
			|| item == ZaluanwuzhangMod.CRAZY_SLIME_SPAWN_EGG;
	}
}
