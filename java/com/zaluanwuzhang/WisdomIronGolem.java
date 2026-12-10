package com.zaluanwuzhang;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TntBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * 智慧铁傀儡（Wisdom Iron Golem）。
 *
 * 与普通铁傀儡完全相同（继承 IronGolem，模型/音频/行为/属性全复用），除此之外：
 * 1. 追踪目标时，如果目标比自己高太多（够不到），会每隔一段时间往自己脚下放一个
 *    石头方块，把自己垫高去够目标。
 * 2. 被攻击时：有 30% 几率躲闪（本次伤害无效并跳开）；每次躲闪后有 50% 几率摔倒，
 *    摔倒后倒地 5 秒（期间不能动、不能攻击、不再躲闪），然后自己起来。
 */
public class WisdomIronGolem extends IronGolem {
	/** 目标比智慧铁傀儡高出多少格视为"打不到"（铁傀儡身高 2.7，目标高 2 格以上就该垫高够目标）。 */
	private static final double TOO_HIGH_THRESHOLD = 2.0;
	/** 两次垫方块的最小间隔（tick），防止瞬间搭太高。 */
	private static final int PAD_INTERVAL = 20;
	/** 垫脚用的方块：石头（可改）。 */
	private static final BlockState PAD_BLOCK = Blocks.STONE.defaultBlockState();
	/** 躲闪几率：40%。 */
	private static final float DODGE_CHANCE = 0.40F;
	/** 躲闪后摔倒几率：35%。 */
	private static final float FALL_CHANCE = 0.35F;
	/** 摔倒倒地时长：5 秒 = 100 tick。 */
	private static final int FALL_TICKS = 100;
	/** 摔倒后的冷却时间：10 秒内不会再次摔倒（躲闪照常）。 */
	private static final int FALL_COOLDOWN = 200;
	/** 摔倒造成的自伤伤害：3 点。 */
	private static final float FALL_DAMAGE = 3.0F;
	/** 自定义实体事件：躲闪动画（51） / 摔倒动画（52）。 */
	private static final byte EVENT_DODGE = 51;
	private static final byte EVENT_FALL = 52;

	/** 摔倒倒计时：>0 表示正在倒地，期间不能动不能攻击。 */
	private int fallTicks = 0;
	/** 摔倒冷却：>0 表示还在冷却（不触发摔倒，但躲闪照常）。 */
	private int fallCooldown = 0;
	/** 客户端动画计时器（由实体事件驱动，渲染器读取）。 */
	public int dodgeAnimTicks = 0;
	public int fallAnimTicks = 0;

	public WisdomIronGolem(EntityType<? extends WisdomIronGolem> type, Level level) {
		super(type, level);
	}

	public boolean isFallen() {
		return this.fallTicks > 0;
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (this.level() instanceof ServerLevel serverLevel) {
			// 死亡后在脚下放置一个被激活（点燃引信）的 TNT
			TntBlock.prime(serverLevel, this.blockPosition());
			// 手动授予"同归于尽"成就：用最后攻击它的玩家，任何死法（近战/击飞摔死/爆炸）都能解锁
			LivingEntity lastAttacker = this.getLastHurtByMob();
			if (lastAttacker instanceof ServerPlayer player) {
				net.minecraft.advancements.AdvancementHolder holder = serverLevel.getServer().getAdvancements()
					.get(Identifier.fromNamespaceAndPath("zaluanwuzhang", "mutual_destruction"));
				if (holder != null) {
					player.getAdvancements().award(holder, "killed_wisdom_iron_golem");
				}
			}
		}
	}

	@Override
	public void tick() {
		if (this.fallTicks > 0) {
			this.fallTicks--;
			this.setDeltaMovement(Vec3.ZERO);
			this.getNavigation().stop();
			if (this.fallTicks == 0) {
				// 自己起来了
				this.playSound(SoundEvents.IRON_GOLEM_ATTACK, 1.0F, 0.7F);
			}
		}
		if (this.fallCooldown > 0) {
			this.fallCooldown--;
		}
		// 客户端动画计时器递减
		if (this.dodgeAnimTicks > 0) {
			this.dodgeAnimTicks--;
		}
		if (this.fallAnimTicks > 0) {
			this.fallAnimTicks--;
		}
		super.tick();
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == EVENT_DODGE) {
			this.dodgeAnimTicks = 10;
		} else if (id == EVENT_FALL) {
			this.fallAnimTicks = FALL_TICKS;
		} else {
			super.handleEntityEvent(id);
		}
	}

	@Override
	public void aiStep() {
		// 摔倒期间：不做任何 AI（不动、不攻击、不垫方块）
		if (this.isFallen()) {
			return;
		}
		// 血量低于 35：放弃战斗，向远离目标的方向逃跑
		if (this.getHealth() < 35.0F && this.getTarget() != null) {
			LivingEntity danger = this.getTarget();
			this.setTarget(null);
			if (this.tickCount % 40 == 0) {
				Vec3 away = this.position().subtract(danger.position()).normalize();
				if (away.lengthSqr() < 0.01) {
					away = new Vec3(1.0, 0.0, 0.0);
				}
				this.getNavigation().moveTo(
					this.getX() + away.x * 12.0, this.getY(), this.getZ() + away.z * 12.0, 1.3);
			}
		}
		super.aiStep();
		if (this.level().isClientSide()) {
			return;
		}
		LivingEntity target = this.getTarget();
		if (target == null) {
			return;
		}
		// 目标比自己高 3 格以上 = 打不到，且到了垫方块时机
		if (target.getY() - this.getY() > TOO_HIGH_THRESHOLD && this.tickCount % PAD_INTERVAL == 0) {
			// 脚底所在格（blockPosition() 就是脚底）。先跳起再往脚底放方块：
			// 脚下是空气 -> 生成石头顶升自己；站在地面上 -> 原地块替换成石头（位置始终在脚底）。
			BlockPos feet = this.blockPosition();
			BlockState above = this.level().getBlockState(feet.above());
			// 头顶那格空着（别把自己卡死）才放
			if (above.isAir()) {
				this.getJumpControl().jump();
				this.level().setBlock(feet, PAD_BLOCK, 3);
				this.playSound(SoundEvents.STONE_PLACE, 1.0F, 1.0F);
			}
		}
	}

	@Override
	public boolean hurtServer(ServerLevel serverLevel, DamageSource source, float amount) {
		// 只有实体攻击（玩家/生物打它）才会触发躲闪；倒地期间不再躲闪
		if (!this.isFallen() && source.getEntity() instanceof LivingEntity attacker
			&& this.random.nextFloat() < DODGE_CHANCE) {
			// 躲闪：本次伤害无效，并朝攻击者反方向明显跳开 + 白色烟雾粒子
			Vec3 away = this.position().subtract(attacker.position()).normalize();
			if (away.lengthSqr() < 0.001) {
				away = new Vec3(0.0, 0.0, 1.0);
			}
			this.setDeltaMovement(away.x * 1.2, 0.6, away.z * 1.2);
			serverLevel.sendParticles(ParticleTypes.CLOUD,
				this.getX(), this.getY() + 1.0, this.getZ(), 14, 0.4, 0.4, 0.4, 0.1);
			this.playSound(SoundEvents.IRON_GOLEM_HURT, 1.0F, 1.0F);
			this.level().broadcastEntityEvent(this, EVENT_DODGE);
			// 躲闪后有几率摔倒（带 10 秒冷却，避免连续摔倒），倒地 5 秒（摔倒瞬间受到 3 点摔落伤害）
			if (this.fallCooldown <= 0 && this.random.nextFloat() < FALL_CHANCE) {
				this.fallTicks = FALL_TICKS;
				this.fallCooldown = FALL_COOLDOWN;
				this.playSound(SoundEvents.IRON_GOLEM_HURT, 1.0F, 0.5F);
				serverLevel.sendParticles(ParticleTypes.POOF,
					this.getX(), this.getY() + 0.6, this.getZ(), 16, 0.5, 0.3, 0.5, 0.1);
				this.level().broadcastEntityEvent(this, EVENT_FALL);
				this.hurtServer(serverLevel, this.level().damageSources().fall(), FALL_DAMAGE);
			}
			return false;
		}
		return super.hurtServer(serverLevel, source, amount);
	}

	@Override
	public boolean doHurtTarget(ServerLevel serverLevel, Entity target) {
		if (this.isFallen()) {
			return false;
		}
		return super.doHurtTarget(serverLevel, target);
	}
}
