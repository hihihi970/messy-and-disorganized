package com.zaluanwuzhang;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * 厨师苦力怕：戴厨师帽、双手各一把菜刀的苦力怕厨师。
 * <p>
 * 设定：
 * <ul>
 *   <li>近战伤害 12 点（ATTACK_DAMAGE 属性直接给 12）。</li>
 *   <li>攻击时随机挑左手刀或右手刀挥砍（12 tick 的挥刀动画，客户端同步播放）。</li>
 *   <li>免疫一切爆炸伤害。</li>
 *   <li>只在「废弃的餐厅」结构里生成（刷怪规则在注册时限定在结构范围内）。</li>
 *   <li>死亡掉落 1 个生牛肉 + 3 个火药 + 2 把菜刀（见战利品表 loot_table/entities/cook_creeper.json）。</li>
 * </ul>
 */
public class CookCreeper extends Monster {
	/** 一次挥刀的动画长度（tick）。 */
	public static final int ATTACK_TICKS = 12;

	/** 挥刀倒计时，服务端改、客户端读。 */
	private static final EntityDataAccessor<Integer> DATA_ATTACK_TICKS =
		SynchedEntityData.defineId(CookCreeper.class, EntityDataSerializers.INT);
	/** 0 = 左手菜刀，1 = 右手菜刀。 */
	private static final EntityDataAccessor<Integer> DATA_ATTACK_SIDE =
		SynchedEntityData.defineId(CookCreeper.class, EntityDataSerializers.INT);

	public CookCreeper(EntityType<? extends CookCreeper> type, Level level) {
		super(type, level);
		this.xpReward = 8;
	}

	public static AttributeSupplier.Builder createCookCreeperAttributes() {
		return Monster.createMonsterAttributes()
			.add(Attributes.MAX_HEALTH, 30.0)
			.add(Attributes.MOVEMENT_SPEED, 0.27)
			.add(Attributes.ATTACK_DAMAGE, 12.0)
			.add(Attributes.FOLLOW_RANGE, 32.0)
			.add(Attributes.KNOCKBACK_RESISTANCE, 0.15);
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(0, new FloatGoal(this));
		this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, false));
		this.goalSelector.addGoal(6, new RandomStrollGoal(this, 0.9));
		this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10.0F));
		this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
		this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
		this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_ATTACK_TICKS, 0);
		builder.define(DATA_ATTACK_SIDE, 0);
	}

	@Override
	public void tick() {
		super.tick();
		if (!this.level().isClientSide()) {
			int t = this.entityData.get(DATA_ATTACK_TICKS);
			if (t > 0) {
				this.entityData.set(DATA_ATTACK_TICKS, t - 1);
			}
		}
	}

	/** 免疫爆炸（苦力怕怕不怕爆炸？这位不怕）。 */
	@Override
	public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
		return source.is(DamageTypeTags.IS_EXPLOSION) || super.isInvulnerableTo(level, source);
	}

	@Override
	public boolean doHurtTarget(ServerLevel level, Entity target) {
		// 随机挑一把刀挥：0 左手，1 右手
		this.entityData.set(DATA_ATTACK_SIDE, this.getRandom().nextInt(2));
		this.entityData.set(DATA_ATTACK_TICKS, ATTACK_TICKS);
		this.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 0.85F);
		return super.doHurtTarget(level, target);
	}

	public int getAttackTicks() {
		return this.entityData.get(DATA_ATTACK_TICKS);
	}

	public int getAttackSide() {
		return this.entityData.get(DATA_ATTACK_SIDE);
	}
}
