package com.zaluanwuzhang;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * 无名之僵（Nameless Zombie）：
 * - 跑得更快（属性注册时加了移动速度）
 * - 攻击带毒（命中后给目标中毒效果）
 * - 被攻击有 40% 几率躲闪（伤害无效并跳开，带躲闪动画），不会摔倒
 * - 会自然刷新（主世界），有刷怪蛋
 */
public class NamelessZombie extends Zombie {
	private static final float DODGE_CHANCE = 0.40F;
	private static final byte EVENT_DODGE = 51;

	/** 客户端躲闪动画计时器（由实体事件驱动，渲染器读取）。 */
	public int dodgeAnimTicks = 0;

	public NamelessZombie(EntityType<? extends NamelessZombie> type, Level level) {
		super(type, level);
	}

	@Override
	public void tick() {
		if (this.dodgeAnimTicks > 0) {
			this.dodgeAnimTicks--;
		}
		super.tick();
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == EVENT_DODGE) {
			this.dodgeAnimTicks = 10;
		} else {
			super.handleEntityEvent(id);
		}
	}

	@Override
	public boolean doHurtTarget(ServerLevel serverLevel, Entity target) {
		boolean hit = super.doHurtTarget(serverLevel, target);
		if (hit && target instanceof LivingEntity living && !living.hasEffect(MobEffects.POISON)) {
			living.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 0));
		}
		return hit;
	}

	@Override
	public boolean hurtServer(ServerLevel serverLevel, DamageSource source, float amount) {
		// 只有实体攻击（玩家/生物打它）才会躲闪；躲闪时本次伤害无效并跳开 + 烟雾粒子
		if (source.getEntity() instanceof LivingEntity attacker && this.random.nextFloat() < DODGE_CHANCE) {
			Vec3 away = this.position().subtract(attacker.position()).normalize();
			if (away.lengthSqr() < 0.001) {
				away = new Vec3(0.0, 0.0, 1.0);
			}
			this.setDeltaMovement(away.x * 1.2, 0.6, away.z * 1.2);
			serverLevel.sendParticles(ParticleTypes.CLOUD,
				this.getX(), this.getY() + 1.0, this.getZ(), 14, 0.4, 0.4, 0.4, 0.1);
			this.playSound(SoundEvents.ZOMBIE_HURT, 1.0F, 1.0F);
			this.level().broadcastEntityEvent(this, EVENT_DODGE);
			return false;
		}
		return super.hurtServer(serverLevel, source, amount);
	}
}
