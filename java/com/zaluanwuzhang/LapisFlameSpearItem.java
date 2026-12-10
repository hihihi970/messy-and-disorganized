package com.zaluanwuzhang;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * 青金石烈焰矛：矛类武器（攻击距离 +1 格、伤害 8、攻速慢）。
 * 命中生物时：
 *  - 点燃目标 6 秒（火焰持续伤害）；
 *  - 掉落 4 点经验球（打怪额外得经验）。
 * 属性（伤害/攻速/攻击距离/耐久）在 ZaluanwuzhangMod 注册时配置。
 */
public class LapisFlameSpearItem extends Item {
	public LapisFlameSpearItem(Properties properties) {
		super(properties);
	}

	@Override
	public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		target.igniteForSeconds(6.0F);
		if (target.level() instanceof ServerLevel serverLevel) {
			ExperienceOrb.award(serverLevel, target.position(), 4);
		}
	}
}
