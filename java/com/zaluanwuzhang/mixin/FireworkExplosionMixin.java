package com.zaluanwuzhang.mixin;

import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 背包烟花的自定义爆炸：当烟花是"装在生物背上"的背包烟花时，
 * 不走原版的伤害逻辑（原版伤害可能波及骑乘者），改为：
 *  - 爆炸特效（不破坏方块的爆炸）
 *  - 以背着烟花的生物为中心、半径 4 格内所有其他生物受到 5 点爆炸伤害
 *  - 背着烟花的生物本身不受伤害（随后自然掉回地面）
 * 普通烟花（没有骑乘生物）保持原版行为。
 */
@Mixin(FireworkRocketEntity.class)
public abstract class FireworkExplosionMixin {
	@Inject(method = "dealExplosionDamage", at = @At("HEAD"), cancellable = true)
	private void zaluanwzh_backpack_firework_damage(ServerLevel level, CallbackInfo ci) {
		FireworkRocketEntity self = (FireworkRocketEntity) (Object) this;
		if (!(self.getVehicle() instanceof LivingEntity rider)) {
			return; // 普通烟花：原版行为
		}
		ci.cancel();
		Vec3 pos = rider.position();
		// 爆炸特效（NONE：不破坏方块）
		level.explode(null, pos.x, pos.y, pos.z, 3.0F, Level.ExplosionInteraction.NONE);
		// 半径 4 格内其他生物 5 点爆炸伤害
		AABB box = AABB.ofSize(pos, 8.0, 8.0, 8.0);
		List<LivingEntity> nearby = level.getEntitiesOfClass(
			LivingEntity.class, box, e -> e != rider && e.isAlive());
		for (LivingEntity e : nearby) {
			if (e.distanceToSqr(rider) < 16.0) {
				e.hurt(level.damageSources().explosion(self, rider), 5.0F);
			}
		}
	}
}
