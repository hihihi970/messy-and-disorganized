package com.zaluanwuzhang.mixin;

import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 冲锋附魔（zaluanwuzhang:dash，显示名“冲锋”）：
 * 手持带该附魔的武器左键攻击时，玩家朝视线水平方向突进一段距离。
 *
 * 位移以客户端为准（Java 版玩家位置由客户端上报），因此冲量只在客户端施加；
 * 服务端设置 deltaMovement 无法真正推动玩家，反而会被位置包拉回。
 * 附魔等级来自主手物品的 enchantments 组件（客户端已同步），
 * 用 Holder.is(Identifier) 判定，无需反查注册表。
 */
@Mixin(Player.class)
public abstract class DashEnchantmentMixin {
	private static final Identifier DASH_ID = Identifier.fromNamespaceAndPath("zaluanwuzhang", "dash");

	@Inject(method = "attack", at = @At("HEAD"))
	private void zaluanwuzhang$dashOnAttack(Entity target, CallbackInfo ci) {
		Player self = (Player) (Object) this;
		if (!self.level().isClientSide()) {
			return;
		}
		if (self.isSpectator() || self.isPassenger()) {
			return;
		}

		ItemStack stack = self.getMainHandItem();
		ItemEnchantments enchantments = stack.getEnchantments();
		int level = 0;
		for (Holder<Enchantment> holder : enchantments.keySet()) {
			if (holder.is(DASH_ID)) {
				level = enchantments.getLevel(holder);
				break;
			}
		}
		if (level <= 0) {
			return;
		}

		Vec3 look = self.getLookAngle();
		double dx = look.x;
		double dz = look.z;
		double horizontal = Math.sqrt(dx * dx + dz * dz);
		if (horizontal < 1.0e-4) {
			// 视线几乎垂直向下/向上时，改用身体朝向
			float yaw = self.getYRot() * ((float) Math.PI / 180.0F);
			dx = -Math.sin(yaw);
			dz = Math.cos(yaw);
		} else {
			dx /= horizontal;
			dz /= horizontal;
		}

		// 每高一级多冲 0.18：一级约 0.42、三级约 0.78（单位：格/刻）
		double power = 0.42 + 0.18 * (level - 1);
		Vec3 motion = self.getDeltaMovement();
		self.setDeltaMovement(dx * power, motion.y + 0.02, dz * power);
		self.syncVelocity = true;
	}
}
