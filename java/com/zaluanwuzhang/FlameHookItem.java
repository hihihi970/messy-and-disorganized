package com.zaluanwuzhang;

import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * 焰火钩索：右键朝准星方向射出钩索（一枚标记过的烟花火箭）。
 * - 碰到生物：爆炸（特效），并把生物拽向玩家；
 * - 勾住方块：把玩家拉过去，方块变成黑石"灰烬"（基岩/屏障/命令方块等不可破坏方块除外）；
 * - 使用后 2 秒冷却。
 */
public class FlameHookItem extends Item {
	public FlameHookItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!(level instanceof ServerLevel)) {
			// 客户端先放行，服务端发射
			return InteractionResult.SUCCESS;
		}
		ItemStack hookStack = new ItemStack(Items.FIREWORK_ROCKET);
		CompoundTag tag = new CompoundTag();
		tag.putInt("zaluanwzh_hook", 1);
		hookStack.set(DataComponents.FIREWORKS, new Fireworks(255, List.of()));
		hookStack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));

		Vec3 dir = player.getLookAngle().scale(2.2);
		FireworkRocketEntity rocket = new FireworkRocketEntity(
			level, player, player.getX(), player.getEyeY() - 0.2, player.getZ(), hookStack);
		rocket.setDeltaMovement(dir);
		rocket.setNoGravity(true);
		level.addFreshEntity(rocket);

		player.getCooldowns().addCooldown(player.getItemInHand(hand), 40);
		if (!player.getAbilities().instabuild) {
			player.getItemInHand(hand).shrink(1);
		}
		return InteractionResult.SUCCESS;
	}
}
