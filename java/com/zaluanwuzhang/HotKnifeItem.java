package com.zaluanwuzhang;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * 烧红的小刀：熔炉把小刀烧热得到它。
 *  - 刀里的生物会一直烧着，直到小刀冷却（冷却完自动变回普通小刀）。
 *  - 拿在手里会被烫，获得"烫手"效果。
 *  - 插生物 / 放生 / 甩出 的行为与普通小刀一致。
 */
public class HotKnifeItem extends KnifeItem {
	/** 刀里那只生物放出来时带多少秒火（也会一直续到刀冷却）。 */
	public static final int BURN_TICKS = 15 * 20;
	/** 砍中生物时点燃多少 tick。 */
	public static final int HIT_BURN_TICKS = 8 * 20;

	public HotKnifeItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	public Component getName(ItemStack stack) {
		EntityType<?> captured = KnifeData.getCaptured(stack);
		if (captured == null) {
			return Component.translatable("item.zaluanwuzhang.hot_knife");
		}
		return Component.translatable("item.zaluanwuzhang.hot_knife_with", captured.getDescription());
	}

	/** 砍中的生物也会被烧起来。 */
	@Override
	public void postHurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		super.postHurtEnemy(stack, target, attacker);
		target.igniteForTicks(HIT_BURN_TICKS);
	}

	/** 插进去的生物立刻开始燃烧。 */
	@Override
	public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
		InteractionResult result = super.interactLivingEntity(stack, player, target, hand);
		if (result == InteractionResult.SUCCESS && !player.level().isClientSide()) {
			ItemStack held = player.getItemInHand(hand);
			KnifeData.markBurning(held, BURN_TICKS);
			player.setItemInHand(hand, held);
		}
		return result;
	}
}
