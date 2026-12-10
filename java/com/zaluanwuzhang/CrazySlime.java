package com.zaluanwuzhang;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;
import net.minecraft.world.entity.monster.cubemob.Slime;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.Level.ExplosionInteraction;
import net.minecraft.world.phys.AABB;

/**
 * 疯狂史莱姆（Crazy Slime）：
 * - 纹理和正常史莱姆一样（渲染直接复用原版史莱姆贴图），体型大（size 3）
 * - 手里有烟花火箭：靠近玩家（6 格内）会点燃烟花，1 秒后爆炸（伤害周围，不破坏方块）
 * - 爆炸后 5 秒冷却才能再次点燃
 * - 死亡后分裂成 3 个小疯狂史莱姆（size 1）
 * - 会自然刷新（主世界），有刷怪蛋
 */
public class CrazySlime extends Slime {
	private static final int IGNITE_TICKS = 20;        // 点燃后 1 秒 = 20 tick 爆炸
	private static final int IGNITE_COOLDOWN = 100;    // 爆炸后 5 秒冷却
	private static final double TRIGGER_DISTANCE = 6.0;
	private static final float EXPLOSION_RADIUS = 3.0F;

	private boolean ignited = false;
	private int igniteTicks = 0;
	private int igniteCooldown = 0;

	public CrazySlime(EntityType<? extends CrazySlime> type, Level level) {
		super(type, level);
		// 生成后 2 秒冷静期：刚放出来不会立刻点燃爆炸，先正常跳一跳再靠近玩家
		this.igniteCooldown = 40;
	}

	/**
	 * 出生时固定为大史莱姆（size 3）。
	 * 放在 finalizeSpawn 而不是构造器：构造器阶段直接 setSize 会干扰刷怪蛋放置流程。
	 */
	@Override
	public net.minecraft.world.entity.SpawnGroupData finalizeSpawn(
			net.minecraft.world.level.ServerLevelAccessor level,
			net.minecraft.world.DifficultyInstance difficulty,
			net.minecraft.world.entity.EntitySpawnReason reason,
			net.minecraft.world.entity.SpawnGroupData groupData) {
		net.minecraft.world.entity.SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, groupData);
		this.setSize(3, true);
		return data;
	}

	/**
	 * 26.3 的 Slime.setSize 会读取 MAX_HEALTH 属性，而本模组实体属性的注册链
	 * （fabric FabricDefaultAttributeRegistry / 26.3 DefaultAttributes）并不可靠，
	 * 属性缺失时原版 setSize 直接 NPE 崩服（自然生成刷到就崩）。
	 * 覆写：属性存在时走原版逻辑；属性缺失时降级为只更新 size 的同步数据与
	 * 绑定框，保证生物能正常生成，而不是崩服。
	 */
	@Override
	public void setSize(int size, boolean resetHealth) {
		if (this.getAttribute(Attributes.MAX_HEALTH) != null) {
			super.setSize(size, resetHealth);
		} else {
			this.entityData.set(AbstractCubeMob.ID_SIZE, size);
			this.refreshDimensions();
		}
	}

	public boolean isIgnited() {
		return this.ignited;
	}

	/**
	 * 找点燃目标：只认对史莱姆敌对的生物（和原版史莱姆的敌对目标一致）——
	 * 玩家（生存/冒险模式，创造与旁观不算）+ 铁傀儡。
	 * 猪牛羊、僵尸等不会主动攻击史莱姆的生物都不算目标。
	 */
	private LivingEntity findIgniteTarget() {
		LivingEntity best = null;
		double bestSq = TRIGGER_DISTANCE * TRIGGER_DISTANCE;
		AABB box = this.getBoundingBox().inflate(TRIGGER_DISTANCE);
		for (Entity e : this.level().getEntities(this, box, ent -> ent instanceof LivingEntity)) {
			LivingEntity le = (LivingEntity) e;
			if (le == this || !le.isAlive()) {
				continue;
			}
			if (le instanceof Player p) {
				if (p.getAbilities().instabuild || p.getAbilities().invulnerable || p.isSpectator()) {
					continue;
				}
			} else if (!(le instanceof net.minecraft.world.entity.animal.golem.IronGolem)) {
				continue;
			}
			double d = this.distanceToSqr(le);
			if (d < bestSq) {
				bestSq = d;
				best = le;
			}
		}
		return best;
	}

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide()) {
			return;
		}
		ServerLevel serverLevel = (ServerLevel) this.level();
		if (this.igniteCooldown > 0) {
			this.igniteCooldown--;
		}
		if (this.ignited) {
			this.igniteTicks--;
			if (this.igniteTicks <= 0) {
				this.ignited = false;
				this.igniteCooldown = IGNITE_COOLDOWN;
				// 自己点燃的爆炸也会炸到自己（可能把自己炸死，触发死亡分裂）
				serverLevel.explode(null, this.getX(), this.getY(), this.getZ(),
					EXPLOSION_RADIUS, ExplosionInteraction.NONE);
			}
		} else if (this.igniteCooldown <= 0) {
			LivingEntity target = this.findIgniteTarget();
			if (target != null) {
				this.ignited = true;
				this.igniteTicks = IGNITE_TICKS;
				this.playSound(SoundEvents.FIREWORK_ROCKET_LAUNCH, 1.0F, 1.0F);
				serverLevel.sendParticles(ParticleTypes.FLAME,
					this.getX(), this.getY() + 1.0, this.getZ(), 12, 0.3, 0.3, 0.3, 0.05);
			}
		}
	}

	@Override
	public void remove(Entity.RemovalReason reason) {
		// 死亡（被打死/被自己爆炸炸死）时分裂成 3 个小疯狂史莱姆；
		// 先把 size 压回 1，防止原版史莱姆再按 size 分裂出 2 只
		if (!this.level().isClientSide() && reason == Entity.RemovalReason.KILLED && this.getSize() > 1) {
			this.setSize(1, false);
			for (int i = 0; i < 3; i++) {
				CrazySlime small = new CrazySlime((EntityType<CrazySlime>) this.getType(), this.level());
				small.setSize(1, true);
				small.setPos(this.getX() + (this.random.nextDouble() - 0.5) * 1.2,
					this.getY(), this.getZ() + (this.random.nextDouble() - 0.5) * 1.2);
				small.setDeltaMovement((this.random.nextDouble() - 0.5) * 0.5,
					0.4 + this.random.nextDouble() * 0.3,
					(this.random.nextDouble() - 0.5) * 0.5);
				this.level().addFreshEntity(small);
			}
		}
		super.remove(reason);
	}
}
