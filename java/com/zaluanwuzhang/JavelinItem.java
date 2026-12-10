package com.zaluanwuzhang;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * 标枪：原版长矛（spear）骨架 + 自定义玩法。
 *
 *  - 近战：完全走原版矛的攻击动画/攻击距离/长矛伤害类型（见 Item.Properties.spear）；
 *    左键命中生物时给攻击者一个向前的冲刺脉冲（"捅一下往前顶"），并扣 1 点耐久。
 *  - 投掷：长按右键蓄力（{@link #MAX_CHARGE_TICKS} tick = 1 秒），松开或蓄满自动掷出；
 *    蓄力越久初速越快，命中伤害 = 材质基础伤害 + 速度加成（速度越快伤害越高）。
 *  - 投出的标枪落地/命中后会掉在地上变成可拾取的物品（创造模式不消耗，方便测试）。
 *  - 忠诚附魔（loyalty）会让投出的标枪命中后飞回发射者手里。
 *  - 附魔范围：标枪同时进 #minecraft:spears 与 #minecraft:enchantable/trident 两个标签，
 *    所以长矛与三叉戟能上的附魔（锋利/亡灵杀手/节节杀手/火焰附加/耐久/经验修补/消失诅咒/
 *    穿刺/忠诚/激流/引雷/lunge）全部可附。
 */
public class JavelinItem extends Item {
	/** 蓄力上限 tick（20 tick = 1 秒）。 */
	public static final int MAX_CHARGE_TICKS = 20;
	/** 满蓄力初速（格/tick）：1.2 起步，蓄满 3.0。 */
	private static final double MIN_SPEED = 1.2;
	private static final double MAX_SPEED = 3.0;
	/** 近战命中时给攻击者的前冲速度（格/tick）。 */
	private static final double LUNGE_IMPULSE = 0.45;

	/** 该材质标枪的基础投掷伤害（速度加成在此之上叠加）。 */
	private final float throwDamage;

	public JavelinItem(Properties properties, float throwDamage) {
		super(properties);
		this.throwDamage = throwDamage;
	}

	public float getThrowDamage() {
		return this.throwDamage;
	}

	@Override
	public ItemUseAnimation getUseAnimation(ItemStack stack) {
		return ItemUseAnimation.TRIDENT;
	}

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity user) {
		// 与三叉戟一致：按住不放一直蓄力（蓄满 20 tick 后保持满力），松手才投出
		return APPROXIMATELY_INFINITE_USE_DURATION;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		player.startUsingItem(hand);
		return InteractionResult.CONSUME;
	}

	@Override
	public boolean releaseUsing(ItemStack stack, Level level, LivingEntity user, int timeLeft) {
		if (!(level instanceof ServerLevel serverLevel) || !(user instanceof Player player)) {
			return false;
		}
		int charged = getUseDuration(stack, user) - timeLeft;
		double charge = Math.max(0.0, Math.min(1.0, (double) charged / MAX_CHARGE_TICKS));
		// 与三叉戟一致：蓄力太短（几乎刚按就松手）不投出去，避免手滑空扔
		if (charge <= 0.1) {
			return false;
		}
		shoot(serverLevel, player, stack, charge);
		return true;
	}

	private void shoot(ServerLevel level, Player player, ItemStack stack, double charge) {
		double speed = MIN_SPEED + (MAX_SPEED - MIN_SPEED) * charge;
		double damage = this.throwDamage + speed * 1.4
			+ enchantDamageBonus(level, stack, false);
		if (Boolean.getBoolean("zlw.diag.javelin")) {
			StackTraceElement[] st = new Throwable().getStackTrace();
			StringBuilder sb = new StringBuilder();
			for (int i = 1; i < Math.min(st.length, 9); i++) {
				sb.append(st[i].getClassName().replace("net.minecraft.", "")).append('#')
					.append(st[i].getMethodName()).append(' ');
			}
			System.out.println("[ZLW-DIAG-SPAWN] charge=" + String.format("%.2f", charge)
				+ " speed=" + String.format("%.2f", speed) + " who=" + player.getScoreboardName()
				+ " stacktrace=" + sb);
		}
		JavelinProjectile javelin = new JavelinProjectile(level, player, stack, speed, damage,
			loyaltyLevel(level, stack));
		level.addFreshEntity(javelin);
		level.playSound(null, player, SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 1.0F, 1.2F);
		if (!player.getAbilities().instabuild) {
			stack.shrink(1);
		}
	}

	@Override
	public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		// 左键冲刺：命中瞬间把自己往视线方向顶出去（服务端改速度 + hurtMarked 让客户端收到速度包）
		Vec3 look = attacker.getLookAngle();
		attacker.push(look.x * LUNGE_IMPULSE, 0.05, look.z * LUNGE_IMPULSE);
		attacker.syncVelocity = true;
		stack.hurtAndBreak(1, attacker, net.minecraft.world.entity.EquipmentSlot.MAINHAND);
	}

	/** 取某个附魔在物品上的等级（客户端无注册表访问，只在服务端调用）。 */
	private static int enchantLevel(ServerLevel level, ItemStack stack, String enchantmentPath) {
		ItemEnchantments enchantments = stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
		Holder<Enchantment> holder = level.registryAccess()
			.lookupOrThrow(Registries.ENCHANTMENT)
			.get(ResourceKey.create(Registries.ENCHANTMENT,
				net.minecraft.resources.Identifier.withDefaultNamespace(enchantmentPath)))
			.orElse(null);
		return holder == null ? 0 : EnchantmentHelper.getItemEnchantmentLevel(holder, stack);
	}

	private static int loyaltyLevel(ServerLevel level, ItemStack stack) {
		return enchantLevel(level, stack, "loyalty");
	}

	/** 投掷伤害的附魔加成：锋利 1+0.5/级、穿刺 2.5/级（打水中生物时）。 */
	private static double enchantDamageBonus(ServerLevel level, ItemStack stack, boolean targetInWater) {
		double bonus = 0.0;
		int sharpness = enchantLevel(level, stack, "sharpness");
		if (sharpness > 0) {
			bonus += 1.0 + 0.5 * (sharpness - 1);
		}
		if (targetInWater) {
			int impaling = enchantLevel(level, stack, "impaling");
			bonus += 2.5 * impaling;
		}
		return bonus;
	}

	/** 投掷命中时由实体回调，补算目标在水里时的穿刺加成。 */
	public static double aquaticBonus(ServerLevel level, ItemStack stack) {
		return enchantDamageBonus(level, stack, true) - enchantDamageBonus(level, stack, false);
	}
}



