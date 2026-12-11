package com.zaluanwuzhang;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LinearInterpolationHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * 投出的标枪实体。
 *
 *  - 直线飞行 + 轻微下坠；命中方块就钉住（掉在地上变成可捡的物品），命中生物造成伤害；
 *  - 伤害由 JavelinItem.shoot 预先算好（材质基础伤害 + 速度加成 + 锋利/穿刺加成），
 *    所以"扔得越快、伤害越高"；
 *  - 带忠诚（loyalty）附魔时，命中后不掉落，直接朝发射者飞回来，靠近时自动收进背包；
 *  - 只命中一次、只结算一次，超时（60 秒）或发射者离线则掉在地上。
 * 物品栈通过 SynchedEntityData 同步到客户端，客户端用原版投掷物渲染器画这把标枪的图标。
 */
public class JavelinProjectile extends Projectile implements ItemSupplier {
	private static final EntityDataAccessor<ItemStack> DATA_ITEM =
		SynchedEntityData.defineId(JavelinProjectile.class, EntityDataSerializers.ITEM_STACK);
	/** 每个 tick 的下坠速度。 */
	private static final double GRAVITY = 0.02;
	/** 飞回时判定接住的距离（格）。 */
	private static final double CATCH_DIST = 2.0;
	/** 寿命上限（tick，60 秒）。 */
	private static final int LIFETIME = 1200;
	/** 插住后保留多久（tick，30 秒），超时变成掉落物。 */
	private static final int STUCK_LIFETIME = 600;
	/** 插住后多久才允许拾取（tick，0.5 秒），防止刚脱手就被自己吸回去。 */
	private static final int STUCK_PICKUP_DELAY = 10;

	/** 发射速度（格/tick），飞回时也按这个速度。 */
	private double speed = 1.5;
	/** 结算伤害（已含速度与附魔加成）。 */
	private double damage = 4.0;
	/** 忠诚附魔等级，>0 时命中后飞回。 */
	private int loyalty = 0;

	private boolean returning = false;
	/** 是否已经插住（落地/命中后保留实体，等玩家来捡）。 */
	private boolean stuck = false;
	/** 插住后的剩余存活 tick。 */
	private int stuckLife = 0;
	/** 插住后剩余的不许拾取 tick。 */
	private int pickupDelay = 0;
	private int life = 0;

	public JavelinProjectile(EntityType<JavelinProjectile> entityType, Level level) {
		super(entityType, level);
	}

	public JavelinProjectile(Level level, Player owner, ItemStack stack, double speed, double damage, int loyalty) {
		this(ZaluanwuzhangMod.JAVELIN, level);
		this.speed = speed;
		this.damage = damage;
		this.loyalty = loyalty;
		this.setOwner(owner);
		this.getEntityData().set(DATA_ITEM, stack.copyWithCount(1));
		Vec3 eye = owner.getEyePosition();
		this.setPos(eye.x, eye.y - 0.1, eye.z);
		this.xOld = this.getX();
		this.yOld = this.getY();
		this.zOld = this.getZ();
		this.setDeltaMovement(owner.getLookAngle().scale(speed));
		// 出生瞬间就把朝向定好（否则前几帧模型是默认朝向，客户端插值过来看着像“转一下才对齐”）
		updateRotation(this.getDeltaMovement());
		this.yRotO = this.getYRot();
		this.xRotO = this.getXRot();
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(DATA_ITEM, ItemStack.EMPTY);
	}

	/**
	 * 客户端位置线性插值处理器（原版经验球同款）：
	 * 不覆盖时基类默认 NO_OP，客户端帧间不插值，标枪会一帧一帧地跳。
	 */
	@Override
	protected InterpolationHandler createInterpolationHandler() {
		return LinearInterpolationHandler.create(this);
	}

	@Override
	public ItemStack getItem() {
		return this.getEntityData().get(DATA_ITEM);
	}

	@Override
	public void tick() {
		this.xOld = this.getX();
		this.yOld = this.getY();
		this.zOld = this.getZ();
		super.tick();
		if (!(level() instanceof ServerLevel serverLevel)) {
			return; // 客户端只渲染（朝向由服务端同步的 yaw/pitch 插值）
		}

		// 已经插在地上 / 插在生物身上：保持不动，等玩家过来捡（三叉戟同款"落地保留"）
		if (stuck) {
			if (--stuckLife <= 0) {
				settle(serverLevel, false);
				return;
			}
			// 插住后的前 10 tick 不能被捡，避免刚扔到脚边就被自动吸回来
			if (pickupDelay > 0) {
				pickupDelay--;
				return;
			}
			for (Player other : serverLevel.players()) {
				if (other.isAlive() && !other.isSpectator()
					&& other.getBoundingBox().intersects(getBoundingBox())) {
					pickup(other, serverLevel);
					return;
				}
			}
			return;
		}

		life++;
		if (life > LIFETIME) {
			settle(serverLevel, false);
			return;
		}
		Entity owner = getOwner();
		if (!(owner instanceof Player player) || !owner.isAlive()) {
			settle(serverLevel, false);
			return;
		}

		// 忠诚回飞：不再判定碰撞，直接朝发射者飞，靠近就收进背包
		if (returning) {
			Vec3 toPlayer = player.getEyePosition().subtract(position());
			if (Boolean.getBoolean("zlw.diag.javelin")) {
				System.out.println("[ZLW-DIAG-RET] dist=" + String.format("%.2f", toPlayer.length())
					+ " pos=" + String.format("%.2f/%.2f/%.2f", getX(), getY(), getZ()));
			}
			if (toPlayer.length() < CATCH_DIST) {
				catchBack(player, serverLevel);
				return;
			}
			Vec3 v = toPlayer.normalize().scale(Math.max(1.2, speed));
			setPos(position().add(v));
			setDeltaMovement(v);
			updateRotation(v);
			return;
		}

		Vec3 v = getDeltaMovement();
		v = new Vec3(v.x, v.y - GRAVITY, v.z);
		updateRotation(v);

		// 命中生物：扫一条扫掠盒，命中即结算伤害，然后钉在目标身上
		AABB box = getBoundingBox().expandTowards(v).inflate(0.35);
		for (Entity target : serverLevel.getEntities(this, box, e ->
				e instanceof LivingEntity living && living.isAlive() && e != owner && e != this)) {
			float finalDamage = (float) (damage
				+ (target.isInWater() ? JavelinItem.aquaticBonus(serverLevel, getItem()) : 0.0));
			if (Boolean.getBoolean("zlw.diag.javelin")) {
				System.out.println("[ZLW-DIAG-HIT] base=" + damage + " final=" + finalDamage
					+ " speed=" + speed + " loyalty=" + loyalty
					+ " healthBefore=" + ((LivingEntity) target).getHealth());
			}
			target.hurt(serverLevel.damageSources().mobProjectile(this, player), finalDamage);
			if (Boolean.getBoolean("zlw.diag.javelin")) {
				System.out.println("[ZLW-DIAG-HIT] healthAfter=" + ((LivingEntity) target).getHealth());
			}
			// 投掷命中生物：这把飞出去的标枪掉 1 点耐久（耐久见底就直接打烂，不再落地可捡）
			ItemStack carried = getItem();
			if (!carried.isEmpty() && carried.getMaxDamage() > 0) {
				int nextDamage = carried.getDamageValue() + 1;
				if (Boolean.getBoolean("zlw.diag.javelin")) {
					System.out.println("[ZLW-DIAG-HIT] durability " + carried.getDamageValue()
						+ " -> " + Math.min(nextDamage, carried.getMaxDamage()) + "/" + carried.getMaxDamage());
				}
				if (nextDamage >= carried.getMaxDamage()) {
					serverLevel.playSound(null, target.blockPosition(), SoundEvents.TRIDENT_HIT,
						net.minecraft.sounds.SoundSource.PLAYERS, 1.0F, 0.6F);
					discard();
					return;
				}
				ItemStack worn = carried.copy();
				worn.setDamageValue(nextDamage);
				this.getEntityData().set(DATA_ITEM, worn);
			}
			serverLevel.playSound(null, target.blockPosition(), SoundEvents.TRIDENT_HIT,
				net.minecraft.sounds.SoundSource.PLAYERS, 1.0F, 1.2F);
			afterHit(target.position(), serverLevel, player);
			return;
		}

		// 命中方块：插住 / 回飞（三叉戟插地音效）
		BlockHitResult hit = serverLevel.clip(new ClipContext(position(), position().add(v),
			ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		if (hit.getType() == HitResult.Type.BLOCK) {
			serverLevel.playSound(null, hit.getLocation().x, hit.getLocation().y, hit.getLocation().z,
				SoundEvents.TRIDENT_HIT_GROUND, net.minecraft.sounds.SoundSource.PLAYERS, 1.0F, 1.2F);
			afterHit(hit.getLocation(), serverLevel, player);
			return;
		}
		setPos(position().add(v));
		setDeltaMovement(v);
	}

	/** 按速度方向设置朝向（服务端算、客户端插值渲染），三叉戟/箭矢同款：模型枪尖朝前。 */
	private void updateRotation(Vec3 v) {
		double horiz = Math.sqrt(v.x * v.x + v.z * v.z);
		if (horiz < 1.0E-4 && Math.abs(v.y) < 1.0E-4) {
			return; // 停住了就保持上一帧朝向
		}
		float yaw = (float) (Math.toDegrees(Math.atan2(v.x, v.z)));
		float pitch = (float) (Math.toDegrees(Math.atan2(v.y, horiz)));
		this.setYRot(yaw);
		this.setXRot(pitch);
	}

	/** 命中之后：有忠诚就回飞；没有就停在原地等待拾取（三叉戟插在地上的效果）。 */
	private void afterHit(Vec3 at, ServerLevel serverLevel, Player player) {
		setPos(at);
		setDeltaMovement(Vec3.ZERO);
		if (loyalty > 0) {
			returning = true;
			serverLevel.playSound(null, player.blockPosition(), SoundEvents.TRIDENT_RETURN,
				net.minecraft.sounds.SoundSource.PLAYERS, 1.0F, 1.0F);
			return;
		}
		// 落地保留：实体不消失，插在原地（30 秒内可捡，超时才变掉落物）
		stuck = true;
		stuckLife = STUCK_LIFETIME;
		pickupDelay = STUCK_PICKUP_DELAY;
	}

	/** 诊断/展示用：直接把标枪钉在当前位置并锁定朝向（不可拾取）。 */
	public void forceStuck(float yaw, float pitch) {
		this.stuck = true;
		this.stuckLife = STUCK_LIFETIME;
		this.pickupDelay = Integer.MAX_VALUE;
		this.setDeltaMovement(Vec3.ZERO);
		this.setYRot(yaw);
		this.setXRot(pitch);
		this.yRotO = yaw;
		this.xRotO = pitch;
	}

	/** 玩家走过来捡起：非创造模式收进背包，创造模式直接消失。 */
	private void pickup(Player player, ServerLevel serverLevel) {
		ItemStack stack = getItem();
		if (player.getAbilities().instabuild) {
			discard();
			return;
		}
		if (player.getInventory().add(stack.copy())) {
			player.playSound(SoundEvents.ITEM_PICKUP, 1.0F, 1.0F);
			discard();
		}
	}

	/** 结束飞行：drop=true 时不掉落（创造模式），否则在原地生成可拾取的标枪。 */
	private void settle(ServerLevel serverLevel, boolean discardOnly) {
		ItemStack stack = getItem();
		if (!discardOnly && !stack.isEmpty()) {
			ItemEntity itemEntity = new ItemEntity(serverLevel, getX(), getY(), getZ(), stack);
			itemEntity.setPickUpDelay(10);
			serverLevel.addFreshEntity(itemEntity);
		}
		discard();
	}

	private void catchBack(Player player, ServerLevel serverLevel) {
		ItemStack stack = getItem();
		if (player.getAbilities().instabuild) {
			discard();
			return;
		}
		if (player.getInventory().add(stack)) {
			player.playSound(SoundEvents.ITEM_PICKUP, 1.0F, 1.0F);
			discard();
		} else {
			settle(serverLevel, false);
		}
	}
}

