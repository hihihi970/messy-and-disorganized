package com.zaluanwuzhang.mixin;

import com.zaluanwuzhang.ZaluanwuzhangMod;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.zombie.Zombie;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 兜底属性注册（HEAD 短路版）。
 *
 * 26.3 的属性注册表 DefaultAttributes.SUPPLIERS 在静态初始化时是不可变 Map，
 * fabric 的 FabricDefaultAttributeRegistry 依赖 fabric 的 DefaultAttributesMixin
 * 把它换成可变 Map 才能写入；若该 mixin 未生效，注册会静默失败。
 * 更糟的是：26.3 在实体类型构建/注册时可能自动塞入一个"空属性"占位，
 * 导致 DefaultAttributes.getSupplier 返回非 null 但缺 MAX_HEALTH——
 * 疯狂史莱姆构造时 Slime.setSize 读 MAX_HEALTH 直接 NPE 崩服。
 *
 * 这里在本模组实体类型被查询时无条件返回完整属性（HEAD 短路，替换原始返回值），
 * 不依赖 fabric 注册是否生效，也不依赖注册表里已有的是否完整。
 */
@Mixin(DefaultAttributes.class)
public abstract class ZaluanDefaultAttributesMixin {
	private static boolean zaluanwuzhang$logged = false;

	static {
		System.out.println("[ZLW] ZaluanDefaultAttributesMixin loaded");
	}

	@Inject(method = "getSupplier", at = @At("HEAD"), cancellable = true)
	private static void zaluanwuzhang$supply(EntityType<? extends LivingEntity> type, CallbackInfoReturnable<AttributeSupplier> cir) {
		try {
			if (type == ZaluanwuzhangMod.CRAZY_SLIME) {
				if (!zaluanwuzhang$logged) {
					zaluanwuzhang$logged = true;
					System.out.println("[ZLW] DefaultAttributes fallback hit: crazy_slime -> full attributes");
				}
				// 疯狂史莱姆：必须含 MAX_HEALTH（Slime.setSize 会读它，缺失即 NPE）
				cir.setReturnValue(Monster.createMonsterAttributes()
					.add(Attributes.MAX_HEALTH, 20.0)
					.add(Attributes.MOVEMENT_SPEED, 0.2)
					.build());
			} else if (type == ZaluanwuzhangMod.NAMELESS_ZOMBIE) {
				// 无名之僵：僵尸基础属性 + 血量 30 + 跑得更快
				cir.setReturnValue(Zombie.createAttributes()
					.add(Attributes.MOVEMENT_SPEED, 0.35)
					.add(Attributes.MAX_HEALTH, 30.0)
					.build());
			} else if (type == ZaluanwuzhangMod.WISDOM_IRON_GOLEM) {
				// 智慧铁傀儡：与铁傀儡一致
				cir.setReturnValue(IronGolem.createAttributes().build());
			}
		} catch (Throwable t) {
			t.printStackTrace();
		}
	}
}
