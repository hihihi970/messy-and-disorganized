package com.zaluanwuzhang;

import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * 可装生物烟花：对任意生物右键使用，把一支烟花火箭"装"到它背上
 * （生成一个 FireworkRocketEntity 骑乘在目标上，视觉可见）。
 * 之后再用手持打火石右键该生物，烟花点燃，生物被带飞上天，
 * 5 秒后烟花爆炸（见 FireworkExplosionMixin 的自定义爆炸：周围生物 5 点伤害），
 * 生物随即掉回地面。
 * 合成配方：3 个烟花火箭。
 */
public class BioFireworkItem extends Item {
	public BioFireworkItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity biologic, InteractionHand hand) {
		Level level = biologic.level();
		if (!(level instanceof ServerLevel)) {
			// 客户端先放行，服务端执行实际放置
			return InteractionResult.SUCCESS;
		}
		// 背上已经有烟花则不重复放置
		for (Entity passenger : biologic.getPassengers()) {
			if (passenger instanceof FireworkRocketEntity) {
				return InteractionResult.FAIL;
			}
		}
		// 生成烟花火箭实体（Flight=255 -> 原版 lifetime 约 128 秒，放置期间不会自己爆炸；
		// 点燃时由 FireworkIgniteMixin 把它重置为 100 tick = 5 秒）
		ItemStack firework = new ItemStack(Items.FIREWORK_ROCKET);
		firework.set(DataComponents.FIREWORKS, new Fireworks(255, List.of()));
		Vec3 pos = biologic.position();
		FireworkRocketEntity rocket = new FireworkRocketEntity(level, pos.x, pos.y, pos.z, firework);
		rocket.setDeltaMovement(Vec3.ZERO);
		rocket.startRiding(biologic);
		level.addFreshEntity(rocket);
		if (!player.getAbilities().instabuild) {
			stack.shrink(1);
		}
		return InteractionResult.SUCCESS;
	}
}
