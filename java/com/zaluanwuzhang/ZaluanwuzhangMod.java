package com.zaluanwuzhang;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.SpawnUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.component.CookingFuel;
import net.minecraft.world.level.storage.loot.providers.number.floats.ResolvableFloat;
import net.minecraft.world.level.storage.loot.providers.number.ints.ResolvableInt;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.TypedEntityData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;

import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import java.util.List;
import java.util.Set;

/**
 * 杂乱无章 (Zaluanwuzhang) 模组入口。
 *
 * 注册两把真正独立的物品：
 *  - zaluanwuzhang:knuckles        拳套    （2.0 攻击伤害、0.4 秒攻击速度、59 耐久、可附魔）
 *  - zaluanwuzhang:spiked_knuckles 刺拳    （4.5 攻击伤害、0.4 秒攻击速度、250 耐久、可附魔）
 *
 * 攻击速度：玩家基础 4.0 次/秒，0.4 秒冷却 = 2.5 次/秒 -> 修正值 -1.5（4.0 + (-1.5) = 2.5）。
 * 攻击伤害：面板显示 +N（add_value，与基础伤害相加）。
 * 耐久：durability() 自动设置 MAX_DAMAGE + MAX_STACK_SIZE=1（不可堆叠）。
 * 刺拳耐久耗尽自动变成拳套（SpikedKnucklesItem.inventoryTick）。
 * 创造物品栏：通过 Fabric CreativeModeTabEvents 加入"战斗"标签页（fabric-api 的 fabric-creative-tab-api-v1）。
 *
 * 26.3 注意：Item 构造时 Properties 必须 setId(ResourceKey<Item>)（描述/模型/组件初始化器都绑定该 id）。
 */
public class ZaluanwuzhangMod implements ModInitializer {
	public static final String MOD_ID = "zaluanwuzhang";

	/** 已注册物品实例（供客户端 Mixin 识别拳套/刺拳做长按连击与无击退）。 */
	public static Item KNUCKLES;
	public static Item SPIKED_KNUCKLES;

	/** 智慧铁傀儡实体类型与生物蛋。 */
	public static EntityType<WisdomIronGolem> WISDOM_IRON_GOLEM;
	public static Item WISDOM_GOLEM_SPAWN_EGG;

	/** 无名之僵实体类型与刷怪蛋（跑得快、攻击带毒、会躲闪、有躲闪动画、自然刷新）。 */
	public static EntityType<NamelessZombie> NAMELESS_ZOMBIE;
	public static Item NAMELESS_ZOMBIE_SPAWN_EGG;

	/** 疯狂史莱姆实体类型与刷怪蛋（靠近玩家点燃烟花 1 秒后爆炸，死亡分裂 3 只，自然刷新）。 */
	public static EntityType<CrazySlime> CRAZY_SLIME;
	public static Item CRAZY_SLIME_SPAWN_EGG;

	/** 拳击手骷髅小白实体类型与刷怪蛋（不拿弓、纯近战出拳、命中带击退）。 */
	public static EntityType<BoxerSkeleton> BOXER_SKELETON;
	public static Item BOXER_SKELETON_SPAWN_EGG;

	/** 狂暴铁傀儡实体类型与刷怪蛋（村庄村民全灭后由普通铁傀儡变异，300血、BOSS条、25无视甲、处决动画）。 */
	public static EntityType<BerserkIronGolem> BERSERK_IRON_GOLEM;
	public static Item BERSERK_IRON_GOLEM_SPAWN_EGG;
	public static Item COOK_CREEPER_SPAWN_EGG;

	/** 临时诊断用（-Dzlw.diag.boxer=true 时才有值）。 */
	private static BoxerSkeleton diagBoxer;
	private static Zombie diagDummy;
	private static double diagDummyX;
	/** 临时诊断用（-Dzlw.diag.berserk=true 时才有值）。 */
	private static BlockPos diagBerserkCenter;
	private static BerserkIronGolem diagBerserkGolem;
	private static Zombie diagBerserkZombie;

	/** 可装生物烟花（右键生物装在背上，打火石点燃带飞 5 秒后爆炸）。 */
	public static Item BIO_FIREWORK;

	/** 焰火钩索（右键射出钩索：勾生物拽过来 / 勾方块拉自己过去并变灰烬）。 */
	public static Item FLAME_HOOK;

	/** 轻锤（坠落速度加成伤害 + 命中把敌人送上天）。 */
	public static Item LIGHT_HAMMER;

	/** 装瓶烟花火箭（投掷型烟花瓶：扔出去落地爆炸，当手雷玩）。 */
	public static Item BOTTLED_FIREWORK;

	/** 禁止光源（方块）：放置后让周围照明失效，只能用指令获取。 */
	public static Block LIGHT_SUPPRESSOR_BLOCK;
	/** 地刺方块（陷阱装置） */
	public static Block SPIKE_BLOCK;
	public static Item SPIKE_ITEM;
	public static BlockEntityType<SpikeBlockEntity> SPIKE_BE_TYPE;
	/** 临时：验证盾牌模型用的测试物品 */
	public static Item SLIME_SHIELD;
	private static final java.util.Set<java.util.UUID> DEFLECTED_PROJECTILES = new java.util.HashSet<>();
	/** 举盾时临时加在玩家移速属性上的修饰符 id（抵消原版举盾减速）。 */
	private static final Identifier SLIME_WALK_MODIFIER = id("slime_shield_walk");

	/** 禁止光源的物品形式（不进创造栏、无配方）。 */
	public static Item LIGHT_SUPPRESSOR_ITEM;

	/** 暂停表钟（右键暂停整个世界，玩家除外；再右键恢复）。 */
	public static Item PAUSE_CLOCK;

	/** 仇恨棒（按 N 切换红/蓝阵营，右键给生物打阵营标记，红蓝互殴）。 */
	public static Item HATE_STICK;

	/** 清场物品（基岩房对抗：手持右键清除所有阵营生物与房间内方块）。 */
	public static Item CLEAR_STAFF;

	/** 粘性TNT（右键粘在生物身上，打火石点燃后原地爆炸，特性同可装生物烟花但不飞）。 */
	public static Item STICKY_TNT;

	/** 瓶装TNT（投掷手雷：扔出去落地即爆，威力更大且破坏方块，同装瓶烟花火箭）。 */
	public static Item BOTTLED_TNT;

	/** 装瓶水下TNT（投掷手雷：爆炸无视水，水里也能炸开，其余同瓶装TNT）。 */
	public static Item BOTTLED_UNDERWATER_TNT;

	/** 末地钠矿石（只在末地生成的矿脉，挖掉掉 1 个末地钠）。 */
	public static Block ENDER_SODIUM_ORE;
	public static Item ENDER_SODIUM_ORE_ITEM;
	/** 末地钠（矿石产物，用来合成水下TNT）。 */
	public static Item ENDER_SODIUM;
	/** 水下TNT 方块与它的物品形式。 */
	public static Block UNDERWATER_TNT;
	public static Item UNDERWATER_TNT_ITEM;

	/** 拳击手擂台结构类型（worldgen JSON 的 type 指向它）。 */
	public static net.minecraft.world.level.levelgen.structure.StructureType<?> BOXER_RING_TYPE;

	/** 废弃的餐厅：结构类型 / 结构片段类型（worldgen JSON 的 type 指向 RESTAURANT_TYPE）。 */
	public static net.minecraft.world.level.levelgen.structure.StructureType<?> RESTAURANT_TYPE;
	public static net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType RESTAURANT_PIECE;

	/** 厨师苦力怕（只在废弃的餐厅里刷出来，不给刷怪蛋）。 */
	public static EntityType<CookCreeper> COOK_CREEPER;

	/** 菜刀：12 点伤害、耐久同石剑。 */
	public static Item CLEAVER;

	/** 擂台结构片段类型（结构存档与重载要靠它还原 pieces）。 */
	public static net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType BOXER_RING_PIECE;

	/** 擂台正中央的箱子方块（手持骨头右键 → 箱子消失并召唤拳击手骷髅）。 */
	public static Block BOXER_RING_CHEST;

	/** 擂台箱的物品形式。 */
	public static Item BOXER_RING_CHEST_ITEM;

	/** 自测用：擂台中心的方块坐标。 */
	static BlockPos diagRingCenter;

	/** 自测用：擂台召唤出来的拳击手骷髅。 */
	private static BoxerSkeleton diagRingBoxer;

	/** 自测用：厨师苦力怕 / 废弃的餐厅的中心、测试生物与靶子。 */
	private static final boolean MODEL_ONLY = Boolean.getBoolean("zlw.diag.model");
	private static BlockPos diagCookCenter;
	private static BlockPos diagCookChest;
	private static CookCreeper diagCookMob;
	private static net.minecraft.world.entity.monster.zombie.Zombie diagCookDummy;
	/** 成就诊断只跑一次。 */
	private static boolean diagAdvRan;
	/** 末地钠矛诊断只跑一次。 */
	private static boolean diagSpearRan;
	/** 投掷诊断用：飞出去的标枪与靶子。 */
	private static JavelinProjectile diagThrowJavelin;
	private static net.minecraft.world.entity.monster.zombie.Zombie diagThrowTarget;

	/** 回旋镖实体与物品（右键扔出画弧飞向目标，自动飞回接住，接不住落地可捡）。 */
	public static EntityType<BoomerangProjectile> BOOMERANG;
	public static Item BOOMERANG_ITEM;

	/** 青金石烈焰矛（矛类武器：攻击距离 +1 格、命中点燃 6 秒并掉落经验球）。 */
	public static Item LAPIS_FLAME_SPEAR;

	/** 标枪：7 个材质等级（木/石/铜/铁/金/钻石/下界合金），左键近战冲锋、右键蓄力投掷。 */
	public static Item[] JAVELINS = new Item[7];
	/** 投出的标枪实体类型。 */
	public static EntityType<JavelinProjectile> JAVELIN;
	/** 标枪 id（顺序与下面三个表一致）。 */
	public static final String[] JAVELIN_IDS = {
		"wooden_javelin", "stone_javelin", "copper_javelin", "iron_javelin",
		"golden_javelin", "diamond_javelin", "netherite_javelin"
	};
	private static final ToolMaterial[] JAVELIN_MATERIALS = {
		ToolMaterial.WOOD, ToolMaterial.STONE, ToolMaterial.COPPER, ToolMaterial.IRON,
		ToolMaterial.GOLD, ToolMaterial.DIAMOND, ToolMaterial.NETHERITE
	};
	/** spear() 的 9 个参数，数值照抄同材质原版长矛（伤害/攻速/攻击距离/蓄力手感）。 */
	private static final float[][] JAVELIN_SPEAR_PARAMS = {
		{0.65F, 0.7F, 0.75F, 5.0F, 14.0F, 10.0F, 5.1F, 15.0F, 4.6F},
		{0.75F, 0.82F, 0.7F, 4.5F, 13.0F, 9.0F, 5.1F, 13.75F, 4.6F},
		{0.85F, 0.82F, 0.65F, 4.0F, 12.0F, 8.25F, 5.1F, 12.5F, 4.6F},
		{0.95F, 0.95F, 0.6F, 2.5F, 11.0F, 6.75F, 5.1F, 11.25F, 4.6F},
		{0.95F, 0.7F, 0.7F, 3.5F, 13.0F, 8.5F, 5.1F, 13.75F, 4.6F},
		{1.05F, 1.075F, 0.5F, 3.0F, 10.0F, 6.5F, 5.1F, 10.0F, 4.6F},
		{1.15F, 1.2F, 0.4F, 2.5F, 9.0F, 5.5F, 5.1F, 8.75F, 4.6F}
	};
	/** 各材质标枪的投掷基础伤害（速度越快，最终伤害越高）。 */
	private static final float[] JAVELIN_THROW_DAMAGE = {3.0F, 4.5F, 5.0F, 6.0F, 5.5F, 7.0F, 8.5F};

	/** 小刀（右键生物插进刀里，插着时右键地面放生、右键空气把生物甩飞）。 */
	public static Item KNIFE;

	/** 烧红的小刀（熔炉烧小刀得到；烫手、插着的生物一直烧，慢慢冷却后变回普通小刀）。 */
	public static Item HOT_KNIFE;

	/** 桃木剑：木剑手感 + 自带亡灵杀手 V（专打亡灵）。 */
	public static Item PEACH_SWORD;
	public static Item ENDER_SODIUM_SWORD;
	/** 末地钠矛：伤害是铁矛的 3/2，其余全部与铁矛一致。 */
	public static Item ENDER_SODIUM_SPEAR;
	/** 末地钠标枪：耐久是铁矛的 2 倍，其余全部与铁矛一致。 */
	public static Item ENDER_SODIUM_JAVELIN;
	public static Item ENDER_SODIUM_PICKAXE;
	public static Item ENDER_SODIUM_SHOVEL;
	public static Item ENDER_SODIUM_AXE;
	public static Item ENDER_SODIUM_HOE;

	/** 封闭袋（空袋）：右键岩浆/水/空气装进去。 */
	public static Item SEALED_BAG;

	/** 装有岩浆的封闭袋：能当燃料烧 700 个物品，扔出去落地生成一格岩浆。 */
	public static Item LAVA_SEALED_BAG;

	/** 装有水的封闭袋：扔出去落地生成一格水。 */
	public static Item WATER_SEALED_BAG;

	/** 装有空气的封闭袋：扔出去生成一个旋风弹。 */
	public static Item AIR_SEALED_BAG;

	/** 扔出去的封闭袋实体（岩浆袋 / 水袋）。 */
	public static EntityType<BagProjectile> SEALED_BAG_PROJECTILE;

	/** 锯子：右键锯原木/木板/木台阶/箱子/火把拿材料；攻击血量少于 50 的敌人直接砍半。 */
	public static Item SAW;

	/** 岩浆袋的燃烧时间（tick）：700 个物品 × 200 tick。 */
	private static final int BAG_FUEL_TICKS = 700 * 200;

	/** 烫手状态效果（拿着烧红的小刀时获得）。 */
	public static net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> SCALDED_HANDS;

	/** 喷壶（装原版药水，右键喷出一片效果）。 */
	public static Item SPRAYER;

	/** 成就触发器：小刀把生物插进去。 */
	public static ModTrigger KNIFE_CAPTURE;
	/** 成就触发器：喷壶喷到生物。 */
	public static ModTrigger SPRAY_HIT;
	/** 成就触发器：回旋镖打中生物并飞回手里。 */
	public static ModTrigger BOOMERANG_RETURN;
	/** 成就触发器：粘液盾牌一次弹飞三只以上生物。 */
	public static ModTrigger SHIELD_FLING;
	/** 成就触发器：用锯子击杀生物。 */
	public static ModTrigger SAW_KILL;
	/** 成就触发器：踩到地刺被扎。 */
	public static ModTrigger SPIKE_STEP;
	/** 成就触发器：50 格外用标枪命中并击杀。 */
	public static ModTrigger LONG_SHOT;
	/** 成就触发器：用拳套/刺拳击杀拳击手骷髅。 */
	public static ModTrigger BOXER_DUEL;
	/** 成就触发器：用菜刀砍死拳击手骷髅（彩蛋成就「功夫再大也怕菜刀」）。 */
	public static ModTrigger CLEAVER_BOXER;

	/** 创造栏/调试用：装好某种药水的喷壶。 */
	private static ItemStack sprayerStack(net.minecraft.core.Holder<net.minecraft.world.item.alchemy.Potion> potion) {
		ItemStack stack = new ItemStack(SPRAYER);
		stack.set(DataComponents.POTION_CONTENTS,
			new net.minecraft.world.item.alchemy.PotionContents(potion));
		return stack;
	}

	/** 创造栏里给一把满热的烧红小刀。 */
	private static ItemStack hotKnifeStack() {
		ItemStack stack = new ItemStack(HOT_KNIFE);
		KnifeData.setHeat(stack, KnifeData.HEAT_MAX);
		return stack;
	}

	/** 自测用：狂暴铁傀儡测试点周围 80×40×80 的判定盒。 */
	private static net.minecraft.world.phys.AABB diagBerserkAabb() {
		BlockPos c = diagBerserkCenter;
		if (c == null) {
			return new net.minecraft.world.phys.AABB(0, 0, 0, 0, 0, 0);
		}
		return new net.minecraft.world.phys.AABB(
			c.getX() - 40.0D, c.getY() - 20.0D, c.getZ() - 40.0D,
			c.getX() + 40.0D, c.getY() + 20.0D, c.getZ() + 40.0D);
	}

	/** 自测用：数一数测试点附近某类实体的数量。 */
	private static <T extends Entity> int countNear(ServerLevel level, Class<T> type) {
		if (diagBerserkCenter == null) {
			return 0;
		}
		return level.getEntitiesOfClass(type, diagBerserkAabb()).size();
	}

	/** 自测用：打印擂台附近（半径 48）的所有掉落物，核对自定义掉落。 */
	private static void dumpRingDrops(ServerLevel level, String tag) {
		BlockPos c = diagRingCenter != null ? diagRingCenter : diagBerserkCenter;
		if (c == null) {
			return;
		}
		StringBuilder sb = new StringBuilder(tag).append(" [");
		for (net.minecraft.world.entity.item.ItemEntity ie : level.getEntitiesOfClass(
				net.minecraft.world.entity.item.ItemEntity.class,
				net.minecraft.world.phys.AABB.ofSize(
					net.minecraft.world.phys.Vec3.atCenterOf(c), 48.0D, 48.0D, 48.0D))) {
			sb.append(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(ie.getItem().getItem()))
				.append("×").append(ie.getItem().getCount())
				.append("@").append(ie.blockPosition()).append(" ");
		}
		sb.append("]");
		System.out.println(sb);
	}

	/** 自测用：把擂台中心附近 17×17、10 层方块打成字符切片，方便核对结构位置和方块。 */
	private static void dumpRingSlice(ServerLevel level, String tag) {
		if (diagRingCenter == null) {
			return;
		}
		for (int dy = -2; dy <= 7; dy++) {
			StringBuilder sb = new StringBuilder();
			for (int dz = -8; dz <= 8; dz++) {
				for (int dx = -8; dx <= 8; dx++) {
					sb.append(sliceChar(level.getBlockState(diagRingCenter.offset(dx, dy, dz))));
				}
				sb.append('|');
			}
			System.out.println("[ZLW-DIAG-RING] " + tag + " y" + dy + " " + sb);
		}
	}

	private static char sliceChar(net.minecraft.world.level.block.state.BlockState st) {
		if (st.isAir()) {
			return '.';
		}
		net.minecraft.world.level.block.Block b = st.getBlock();
		if (b == net.minecraft.world.level.block.Blocks.SMOOTH_STONE) {
			return 'S';
		}
		if (b == net.minecraft.world.level.block.Blocks.STONE_BRICKS) {
			return 'B';
		}
		if (b == net.minecraft.world.level.block.Blocks.STONE) {
			return 'T';
		}
		if (b == net.minecraft.world.level.block.Blocks.NETHER_WART_BLOCK) {
			return 'W';
		}
		if (b == net.minecraft.world.level.block.Blocks.POLISHED_ANDESITE) {
			return 'P';
		}
		if (b == net.minecraft.world.level.block.Blocks.SEA_LANTERN) {
			return 'L';
		}
		if (b == net.minecraft.world.level.block.Blocks.IRON_BARS) {
			return 'I';
		}
		if (b == BOXER_RING_CHEST) {
			return 'C';
		}
		return '#';
	}

	/** 每秒一次：烧红小刀掉热度；拿在手里给"烫手"；冷却完变回普通小刀并熄灭刀里的生物。 */
	private static void tickHotKnives(ServerPlayer sp) {
		ItemStack main = sp.getMainHandItem();
		ItemStack off = sp.getOffhandItem();
		if (main.getItem() == HOT_KNIFE || off.getItem() == HOT_KNIFE) {
			sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(SCALDED_HANDS, 100, 0, false, false, false));
		}
		net.minecraft.world.entity.player.Inventory inv = sp.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack st = inv.getItem(i);
			if (st.isEmpty() || st.getItem() != HOT_KNIFE) {
				continue;
			}
			int heat = KnifeData.getHeat(st);
			if (heat <= 0) {
				continue;
			}
			heat--;
			if (heat > 0) {
				KnifeData.setHeat(st, heat);
				continue;
			}
			// 冷却完：刀里那只生物不再着火，刀变回普通小刀
			KnifeData.clearBurning(st);
			inv.setItem(i, st.transmuteCopy(KNIFE, 1));
		}
		inv.setChanged();
	}

	/** 临时诊断：小刀链路自测用的目标僵尸。 */
	private static Entity diagKnifeZombie = null;

	/** 临时诊断：标枪投掷 / 忠诚两个目标僵尸。 */
	private static Entity diagJavelinZombie = null;
	private static Entity diagJavelinZombie2 = null;

	/** 实体阵营标记 attachment：null=无阵营，1=红，2=蓝。 */
	public static AttachmentType<Integer> TEAM_ATTACHMENT;
	/** 玩家当前阵营模式 attachment：null=红（默认），1=红，2=蓝。 */
	public static AttachmentType<Integer> HATE_MODE;
	/** 竞技场维度是否已开战 attachment（ServerLevel）：false=静止未开战，true=开战。 */
	public static AttachmentType<Boolean> ARENA_BATTLE;
	/** 竞技场维度是否已初始化（建过基岩房）attachment（ServerLevel）。 */
	public static AttachmentType<Boolean> ARENA_INIT;
	/** 玩家是否已发放竞技场开局装备 attachment。 */
	public static AttachmentType<Boolean> ARENA_GEAR;

	/** 禁止光源的方块实体类型。 */
	public static BlockEntityType<LightSuppressorBlockEntity> LIGHT_SUPPRESSOR_BE_TYPE;

	/** 原版"战斗"创造标签页的 key（CreativeModeTabs.COMBAT 为 private，按相同逻辑构造）。 */
	private static final ResourceKey<CreativeModeTab> COMBAT_TAB =
		ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.withDefaultNamespace("combat"));
	/** 原版"刷怪蛋"创造标签页的 key（CreativeModeTabs.SPAWN_EGGS）。 */
	private static final ResourceKey<CreativeModeTab> SPAWN_EGGS_TAB =
		ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.withDefaultNamespace("spawn_eggs"));
	/** 原版"食物与饮品"创造标签页的 key（CreativeModeTabs.FOOD_AND_DRINKS）。 */
	private static final ResourceKey<CreativeModeTab> FOOD_TAB =
		ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.withDefaultNamespace("food_and_drinks"));
	/** 原版"工具与实用物品"创造标签页的 key（CreativeModeTabs.TOOLS_AND_UTILITIES）。 */
	private static final ResourceKey<CreativeModeTab> TOOLS_TAB =
		ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.withDefaultNamespace("tools_and_utilities"));
	/** 原版"功能方块"创造标签页的 key（CreativeModeTabs.FUNCTIONAL_BLOCKS）。 */
	private static final ResourceKey<CreativeModeTab> FUNCTIONAL_BLOCKS_TAB =
		ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.withDefaultNamespace("functional_blocks"));
	/** 原版"红石方块"创造标签页的 key（CreativeModeTabs.REDSTONE_BLOCKS）。 */
	private static final ResourceKey<CreativeModeTab> REDSTONE_TAB =
		ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.withDefaultNamespace("redstone_blocks"));
	/** 原版"自然方块"创造标签页的 key（CreativeModeTabs.NATURAL_BLOCKS）。 */
	private static final ResourceKey<CreativeModeTab> NATURAL_TAB =
		ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.withDefaultNamespace("natural_blocks"));
	/** 原版"原材料"创造标签页的 key（CreativeModeTabs.INGREDIENTS）。 */
	private static final ResourceKey<CreativeModeTab> INGREDIENTS_TAB =
		ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.withDefaultNamespace("ingredients"));

	@Override
	public void onInitialize() {
		// 阵营标记 attachment（实体 + 玩家通用；初始化必须先于物品与 mixin 使用）
		// syncWith：阵营要同步到客户端，否则客户端发光渲染读不到（此前"白光"的根因）
		TEAM_ATTACHMENT = AttachmentRegistry.create(id("team"), builder -> builder
			.initializer(() -> 0)
			.syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all()));
		HATE_MODE = AttachmentRegistry.create(id("hate_mode"));
		ARENA_BATTLE = AttachmentRegistry.create(id("arena_battle"), builder -> builder.initializer(() -> false));
		ARENA_INIT = AttachmentRegistry.create(id("arena_init"), builder -> builder.initializer(() -> false));
		ARENA_GEAR = AttachmentRegistry.create(id("arena_gear"), builder -> builder.initializer(() -> false));

		KNUCKLES = new KnucklesItem(makeProperties("knuckles", 2.0, -1.5, 59));
		SPIKED_KNUCKLES = new SpikedKnucklesItem(makeProperties("spiked_knuckles", 4.5, -1.5, 250));
		Registry.register(BuiltInRegistries.ITEM, id("knuckles"), KNUCKLES);
		Registry.register(BuiltInRegistries.ITEM, id("spiked_knuckles"), SPIKED_KNUCKLES);

		// 智慧铁傀儡：实体类型 + 生物蛋
		ResourceKey<EntityType<?>> golemKey = ResourceKey.create(Registries.ENTITY_TYPE, id("wisdom_iron_golem"));
		WISDOM_IRON_GOLEM = (EntityType<WisdomIronGolem>)Registry.register(
			BuiltInRegistries.ENTITY_TYPE,
			golemKey,
			EntityType.Builder.of(WisdomIronGolem::new, MobCategory.MISC)
				.sized(1.4F, 2.7F)
				.clientTrackingRange(10)
				.build(golemKey)
		);
		ResourceKey<Item> eggKey = ResourceKey.create(Registries.ITEM, id("wisdom_iron_golem_spawn_egg"));
		WISDOM_GOLEM_SPAWN_EGG = new SpawnEggItem(
			new Item.Properties()
				.setId(eggKey)
				.component(DataComponents.ENTITY_DATA, TypedEntityData.of(WISDOM_IRON_GOLEM, new CompoundTag()))
		);
		Registry.register(BuiltInRegistries.ITEM, eggKey, WISDOM_GOLEM_SPAWN_EGG);

		// 无名之僵：实体类型 + 刷怪蛋（僵尸体型）
		ResourceKey<EntityType<?>> zombieKey = ResourceKey.create(Registries.ENTITY_TYPE, id("nameless_zombie"));
		NAMELESS_ZOMBIE = (EntityType<NamelessZombie>)Registry.register(
			BuiltInRegistries.ENTITY_TYPE,
			zombieKey,
			EntityType.Builder.of(NamelessZombie::new, MobCategory.MONSTER)
				.sized(0.6F, 1.95F)
				.clientTrackingRange(8)
				.build(zombieKey)
		);
		ResourceKey<Item> nzEggKey = ResourceKey.create(Registries.ITEM, id("nameless_zombie_spawn_egg"));
		NAMELESS_ZOMBIE_SPAWN_EGG = new SpawnEggItem(
			new Item.Properties()
				.setId(nzEggKey)
				.component(DataComponents.ENTITY_DATA, TypedEntityData.of(NAMELESS_ZOMBIE, new CompoundTag()))
		);
		Registry.register(BuiltInRegistries.ITEM, nzEggKey, NAMELESS_ZOMBIE_SPAWN_EGG);

		// 疯狂史莱姆：实体类型 + 刷怪蛋（体型按 size 放大，注册用基础体型）
		ResourceKey<EntityType<?>> slimeKey = ResourceKey.create(Registries.ENTITY_TYPE, id("crazy_slime"));
		CRAZY_SLIME = (EntityType<CrazySlime>)Registry.register(
			BuiltInRegistries.ENTITY_TYPE,
			slimeKey,
			EntityType.Builder.of(CrazySlime::new, MobCategory.MONSTER)
				.sized(0.6F, 0.6F)
				.clientTrackingRange(10)
				.build(slimeKey)
		);
		ResourceKey<Item> csEggKey = ResourceKey.create(Registries.ITEM, id("crazy_slime_spawn_egg"));
		CRAZY_SLIME_SPAWN_EGG = new SpawnEggItem(
			new Item.Properties()
				.setId(csEggKey)
				.component(DataComponents.ENTITY_DATA, TypedEntityData.of(CRAZY_SLIME, new CompoundTag()))
		);
		Registry.register(BuiltInRegistries.ITEM, csEggKey, CRAZY_SLIME_SPAWN_EGG);

		// 拳击手骷髅小白：实体类型 + 刷怪蛋（骷髅体型 0.6 x 1.99，怪物分类）
		ResourceKey<EntityType<?>> boxerKey = ResourceKey.create(Registries.ENTITY_TYPE, id("boxer_skeleton"));
		BOXER_SKELETON = (EntityType<BoxerSkeleton>)Registry.register(
			BuiltInRegistries.ENTITY_TYPE,
			boxerKey,
			EntityType.Builder.of(BoxerSkeleton::new, MobCategory.MONSTER)
				.sized(0.6F, 1.99F)
				.clientTrackingRange(8)
				.build(boxerKey)
		);
		ResourceKey<Item> boxerEggKey = ResourceKey.create(Registries.ITEM, id("boxer_skeleton_spawn_egg"));
		BOXER_SKELETON_SPAWN_EGG = new SpawnEggItem(
			new Item.Properties()
				.setId(boxerEggKey)
				.component(DataComponents.ENTITY_DATA, TypedEntityData.of(BOXER_SKELETON, new CompoundTag()))
		);
		Registry.register(BuiltInRegistries.ITEM, boxerEggKey, BOXER_SKELETON_SPAWN_EGG);

		// 狂暴铁傀儡：实体类型 + 刷怪蛋（铁傀儡体型 1.4 x 2.7，怪物分类）
		ResourceKey<EntityType<?>> berserkKey = ResourceKey.create(Registries.ENTITY_TYPE, id("berserk_iron_golem"));
		BERSERK_IRON_GOLEM = (EntityType<BerserkIronGolem>)Registry.register(
			BuiltInRegistries.ENTITY_TYPE,
			berserkKey,
			EntityType.Builder.of(BerserkIronGolem::new, MobCategory.MONSTER)
				.sized(1.4F, 2.7F)
				.clientTrackingRange(10)
				.build(berserkKey)
		);
		ResourceKey<Item> berserkEggKey = ResourceKey.create(Registries.ITEM, id("berserk_iron_golem_spawn_egg"));
		BERSERK_IRON_GOLEM_SPAWN_EGG = new SpawnEggItem(
			new Item.Properties()
				.setId(berserkEggKey)
				.component(DataComponents.ENTITY_DATA, TypedEntityData.of(BERSERK_IRON_GOLEM, new CompoundTag()))
		);
		Registry.register(BuiltInRegistries.ITEM, berserkEggKey, BERSERK_IRON_GOLEM_SPAWN_EGG);

		// 厨师苦力怕：苦力怕体型 0.6 x 1.7，怪物分类（有刷怪蛋，也只在废弃的餐厅里自然生成）
		ResourceKey<EntityType<?>> cookKey = ResourceKey.create(Registries.ENTITY_TYPE, id("cook_creeper"));
		COOK_CREEPER = (EntityType<CookCreeper>)Registry.register(
			BuiltInRegistries.ENTITY_TYPE,
			cookKey,
			EntityType.Builder.of(CookCreeper::new, MobCategory.MONSTER)
				.sized(0.6F, 1.7F)
				.clientTrackingRange(8)
				.build(cookKey)
		);

		ResourceKey<Item> cookEggKey = ResourceKey.create(Registries.ITEM, id("cook_creeper_spawn_egg"));
		COOK_CREEPER_SPAWN_EGG = new SpawnEggItem(
			new Item.Properties()
				.setId(cookEggKey)
				.component(DataComponents.ENTITY_DATA, TypedEntityData.of(COOK_CREEPER, new CompoundTag()))
		);
		Registry.register(BuiltInRegistries.ITEM, cookEggKey, COOK_CREEPER_SPAWN_EGG);

		// 可装生物烟花（可堆叠 64，消耗品）
		ResourceKey<Item> bioKey = ResourceKey.create(Registries.ITEM, id("bio_firework"));
		BIO_FIREWORK = new BioFireworkItem(new Item.Properties().setId(bioKey).stacksTo(64));
		Registry.register(BuiltInRegistries.ITEM, bioKey, BIO_FIREWORK);

		// 焰火钩索（可堆叠 64，消耗品）
		ResourceKey<Item> hookKey = ResourceKey.create(Registries.ITEM, id("flame_hook"));
		FLAME_HOOK = new FlameHookItem(new Item.Properties().setId(hookKey).stacksTo(64));
		Registry.register(BuiltInRegistries.ITEM, hookKey, FLAME_HOOK);

		// 轻锤（6.5 攻击伤害、0.6 秒攻击速度、250 耐久、可附魔；坠落加成与击飞由 LightHammerMixin 提供）
		LIGHT_HAMMER = makeItem("light_hammer", 6.5, -2.4, 250);
		Registry.register(BuiltInRegistries.ITEM, id("light_hammer"), LIGHT_HAMMER);

		// 装瓶烟花火箭（可堆叠 64，投掷手雷）
		ResourceKey<Item> bombKey = ResourceKey.create(Registries.ITEM, id("bottled_firework"));
		BOTTLED_FIREWORK = new BottledFireworkItem(new Item.Properties().setId(bombKey).stacksTo(64));
		Registry.register(BuiltInRegistries.ITEM, bombKey, BOTTLED_FIREWORK);

		// 禁止光源（方块 + 方块实体 + 物品；只注册物品用于指令获取，不进创造栏、无配方）
		ResourceKey<Block> suppressorBlockKey = ResourceKey.create(Registries.BLOCK, id("light_suppressor"));
		LIGHT_SUPPRESSOR_BLOCK = new LightSuppressorBlock(
			BlockBehaviour.Properties.of().setId(suppressorBlockKey).strength(5.0F, 6.0F).sound(SoundType.METAL));
		Registry.register(BuiltInRegistries.BLOCK, suppressorBlockKey, LIGHT_SUPPRESSOR_BLOCK);
		LIGHT_SUPPRESSOR_BE_TYPE = new BlockEntityType<>(
			(pos, state) -> new LightSuppressorBlockEntity(pos, state),
			Set.of(LIGHT_SUPPRESSOR_BLOCK));
		Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id("light_suppressor"), LIGHT_SUPPRESSOR_BE_TYPE);
		ResourceKey<Item> suppressorItemKey = ResourceKey.create(Registries.ITEM, id("light_suppressor"));
		LIGHT_SUPPRESSOR_ITEM = new BlockItem(LIGHT_SUPPRESSOR_BLOCK, new Item.Properties().setId(suppressorItemKey));
		Registry.register(BuiltInRegistries.ITEM, suppressorItemKey, LIGHT_SUPPRESSOR_ITEM);

		// 地刺（陷阱方块 + 方块实体 + 物品）
		ResourceKey<Block> spikeBlockKey = ResourceKey.create(Registries.BLOCK, id("spike"));
		SPIKE_BLOCK = new SpikeBlock(BlockBehaviour.Properties.of().setId(spikeBlockKey)
			.strength(1.5F).sound(SoundType.STONE).noCollision().noOcclusion());
		Registry.register(BuiltInRegistries.BLOCK, spikeBlockKey, SPIKE_BLOCK);
		SPIKE_BE_TYPE = new BlockEntityType<>(
			(pos, state) -> new SpikeBlockEntity(pos, state),
			Set.of(SPIKE_BLOCK));
		Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id("spike"), SPIKE_BE_TYPE);
		ResourceKey<Item> spikeItemKey = ResourceKey.create(Registries.ITEM, id("spike"));
		SPIKE_ITEM = new BlockItem(SPIKE_BLOCK, new Item.Properties().setId(spikeItemKey));
		Registry.register(BuiltInRegistries.ITEM, spikeItemKey, SPIKE_ITEM);

		// 粘液盾牌
		ResourceKey<Item> slimeShieldKey = ResourceKey.create(Registries.ITEM, id("slime_shield"));
		net.minecraft.world.item.component.BlocksAttacks shieldBlock =
			new net.minecraft.world.item.component.BlocksAttacks(0.0F, 1.0F,
				java.util.List.of(new net.minecraft.world.item.component.BlocksAttacks.DamageReduction(
					90.0F, java.util.Optional.empty(), 0.0F, 0.0F)),
				net.minecraft.world.item.component.BlocksAttacks.ItemDamageFunction.DEFAULT,
				java.util.Optional.empty(), java.util.Optional.empty(), java.util.Optional.empty());
		SLIME_SHIELD = new SlimeShieldItem(new Item.Properties().setId(slimeShieldKey)
			.stacksTo(1).component(DataComponents.BLOCKS_ATTACKS, shieldBlock));
		Registry.register(BuiltInRegistries.ITEM, slimeShieldKey, SLIME_SHIELD);

		// 粘液盾牌结算：举盾时把靠近的生物弹开并扣血，把飞来的投射物原路打回
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer pl : server.getPlayerList().getPlayers()) {
				// 举盾自带的减速（原版约 20%）用临时移速修饰符抵消，让举盾时按正常速度走/跑
				net.minecraft.world.entity.ai.attributes.AttributeInstance walkAttr = pl.getAttribute(
					net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
				boolean slimeBlocking = pl.isBlocking()
					&& pl.getUseItem().getItem() instanceof SlimeShieldItem;
				if (!slimeBlocking) {
					if (walkAttr != null && walkAttr.hasModifier(SLIME_WALK_MODIFIER)) {
						walkAttr.removeModifier(SLIME_WALK_MODIFIER);
					}
				}
				if (!pl.isBlocking() || !(pl.getUseItem().getItem() instanceof SlimeShieldItem)) {
					continue;
				}
				if (walkAttr != null) {
					walkAttr.addOrUpdateTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(
						SLIME_WALK_MODIFIER, 4.0D,
						net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
				}
				ServerLevel lvl = (ServerLevel) pl.level();
				net.minecraft.world.phys.AABB area = pl.getBoundingBox().inflate(1.6D);
				net.minecraft.world.damagesource.DamageSource src = lvl.damageSources().playerAttack(pl);
				int flung = 0;
				for (LivingEntity le : lvl.getEntitiesOfClass(LivingEntity.class, area,
					e -> e != pl && !e.isSpectator() && !e.isInvulnerable() && e.isAlive())) {
					if (le.hurtTime > 0) {
						continue;
					}
					double dx = le.getX() - pl.getX();
					double dz = le.getZ() - pl.getZ();
					double len = Math.sqrt(dx * dx + dz * dz);
					if (len < 1.0E-4D) {
						dx = 0.0D;
						dz = 1.0D;
						len = 1.0D;
					}
					dx /= len;
					dz /= len;
					le.hurtServer(lvl, src, 6.0F);
					le.knockback(1.0D, -dx, -dz, src, 6.0F);
					flung++;
				}
				// 成就「弹射起步」：一次把三只及以上的生物弹开
				if (flung >= 3) {
					SHIELD_FLING.fire(pl);
				}
				for (net.minecraft.world.entity.projectile.Projectile pr : lvl.getEntitiesOfClass(
					net.minecraft.world.entity.projectile.Projectile.class, area,
					q -> q.isAlive() && q.getOwner() != pl)) {
					if (DEFLECTED_PROJECTILES.size() > 600) {
						DEFLECTED_PROJECTILES.clear();
					}
					if (!DEFLECTED_PROJECTILES.add(pr.getUUID())) {
						continue;
					}
					net.minecraft.world.phys.Vec3 mv = pr.getDeltaMovement();
					pr.setDeltaMovement(-mv.x, -mv.y, -mv.z);
					pr.setOwner(pl);
				}
			}
		});

		// 拳击手擂台：结构类型 + 结构片段类型 + 中央箱子
		net.minecraft.world.level.levelgen.structure.StructureType<BoxerRingStructure> ringType =
			() -> BoxerRingStructure.CODEC;
		BOXER_RING_TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, id("boxer_ring"), ringType);
		net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType ringPiece =
			(ctx, tag) -> new BoxerRingPiece(ctx, tag);
		BOXER_RING_PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, id("boxer_ring"), ringPiece);

		// 废弃的餐厅：结构类型 + 结构片段类型（厨师苦力怕的老家）
		net.minecraft.world.level.levelgen.structure.StructureType<RestaurantStructure> restaurantType =
			() -> RestaurantStructure.CODEC;
		RESTAURANT_TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, id("restaurant"), restaurantType);
		net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType restaurantPiece =
			(ctx, tag) -> new RestaurantPiece(ctx, tag);
		RESTAURANT_PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, id("restaurant"), restaurantPiece);

		ResourceKey<Block> ringChestBlockKey = ResourceKey.create(Registries.BLOCK, id("boxer_ring_chest"));
		BOXER_RING_CHEST = new BoxerRingChestBlock(BlockBehaviour.Properties.of().setId(ringChestBlockKey)
			.strength(1.0F).sound(SoundType.WOOD).noOcclusion());
		Registry.register(BuiltInRegistries.BLOCK, ringChestBlockKey, BOXER_RING_CHEST);
		ResourceKey<Item> ringChestItemKey = ResourceKey.create(Registries.ITEM, id("boxer_ring_chest"));
		BOXER_RING_CHEST_ITEM = new BlockItem(BOXER_RING_CHEST, new Item.Properties().setId(ringChestItemKey));
		Registry.register(BuiltInRegistries.ITEM, ringChestItemKey, BOXER_RING_CHEST_ITEM);

		// 暂停表钟（右键暂停整个世界、玩家除外；再右键恢复。不可堆叠）
		ResourceKey<Item> clockKey = ResourceKey.create(Registries.ITEM, id("pause_clock"));
		PAUSE_CLOCK = new PauseClockItem(new Item.Properties().setId(clockKey).stacksTo(1));
		Registry.register(BuiltInRegistries.ITEM, clockKey, PAUSE_CLOCK);

		// 仇恨棒（按 N 切换红/蓝阵营，右键给生物打标记。不可堆叠）
		ResourceKey<Item> hateKey = ResourceKey.create(Registries.ITEM, id("hate_stick"));
		HATE_STICK = new HateStickItem(new Item.Properties().setId(hateKey).stacksTo(1));
		Registry.register(BuiltInRegistries.ITEM, hateKey, HATE_STICK);

		// 清场物品（基岩房对抗：手持右键清除所有阵营生物与房间内方块。不可堆叠）
		ResourceKey<Item> clearKey = ResourceKey.create(Registries.ITEM, id("clear_staff"));
		CLEAR_STAFF = new ClearStaffItem(new Item.Properties().setId(clearKey).stacksTo(1));
		Registry.register(BuiltInRegistries.ITEM, clearKey, CLEAR_STAFF);

		// 粘性TNT（右键粘在生物身上，打火石点燃后原地爆炸。可堆叠 64）
		ResourceKey<Item> stickyKey = ResourceKey.create(Registries.ITEM, id("sticky_tnt"));
		STICKY_TNT = new StickyTntItem(new Item.Properties().setId(stickyKey).stacksTo(64));
		Registry.register(BuiltInRegistries.ITEM, stickyKey, STICKY_TNT);

		// 瓶装TNT（投掷手雷，威力更大破坏方块。可堆叠 64）
		ResourceKey<Item> bTntKey = ResourceKey.create(Registries.ITEM, id("bottled_tnt"));
		BOTTLED_TNT = new BottledTntItem(new Item.Properties().setId(bTntKey).stacksTo(64));
		Registry.register(BuiltInRegistries.ITEM, bTntKey, BOTTLED_TNT);

		// 装瓶水下TNT（投掷手雷，爆炸无视水。可堆叠 64）
		ResourceKey<Item> bUwTntKey = ResourceKey.create(Registries.ITEM, id("bottled_underwater_tnt"));
		BOTTLED_UNDERWATER_TNT = new BottledUnderwaterTntItem(
			new Item.Properties().setId(bUwTntKey).stacksTo(64));
		Registry.register(BuiltInRegistries.ITEM, bUwTntKey, BOTTLED_UNDERWATER_TNT);

		// 末地钠矿石 + 末地钠 + 水下TNT（一组配套内容：末地挖矿 → 合成水下TNT）
		ResourceKey<Block> sodiumOreKey = ResourceKey.create(Registries.BLOCK, id("ender_sodium_ore"));
		ENDER_SODIUM_ORE = new Block(BlockBehaviour.Properties.of().setId(sodiumOreKey)
			.mapColor(net.minecraft.world.level.material.MapColor.SAND)
			.strength(3.0F, 9.0F)
			.requiresCorrectToolForDrops()
			.sound(SoundType.STONE));
		Registry.register(BuiltInRegistries.BLOCK, sodiumOreKey, ENDER_SODIUM_ORE);
		ResourceKey<Item> sodiumOreItemKey = ResourceKey.create(Registries.ITEM, id("ender_sodium_ore"));
		ENDER_SODIUM_ORE_ITEM = new BlockItem(ENDER_SODIUM_ORE, new Item.Properties().setId(sodiumOreItemKey));
		Registry.register(BuiltInRegistries.ITEM, sodiumOreItemKey, ENDER_SODIUM_ORE_ITEM);

		ResourceKey<Item> sodiumKey = ResourceKey.create(Registries.ITEM, id("ender_sodium"));
		ENDER_SODIUM = new Item(new Item.Properties().setId(sodiumKey));
		Registry.register(BuiltInRegistries.ITEM, sodiumKey, ENDER_SODIUM);

		ResourceKey<Block> underwaterTntKey = ResourceKey.create(Registries.BLOCK, id("underwater_tnt"));
		UNDERWATER_TNT = new UnderwaterTntBlock(BlockBehaviour.Properties.of().setId(underwaterTntKey)
			.mapColor(net.minecraft.world.level.material.MapColor.WATER)
			.strength(0.0F)
			.sound(SoundType.GRASS));
		Registry.register(BuiltInRegistries.BLOCK, underwaterTntKey, UNDERWATER_TNT);
		ResourceKey<Item> underwaterTntItemKey = ResourceKey.create(Registries.ITEM, id("underwater_tnt"));
		UNDERWATER_TNT_ITEM = new BlockItem(UNDERWATER_TNT, new Item.Properties().setId(underwaterTntItemKey));
		Registry.register(BuiltInRegistries.ITEM, underwaterTntItemKey, UNDERWATER_TNT_ITEM);

		// 回旋镖：实体（画弧飞行/命中/折返接住）+ 物品（右键扔出，可堆叠 64）
		ResourceKey<EntityType<?>> boomKey = ResourceKey.create(Registries.ENTITY_TYPE, id("boomerang"));
		BOOMERANG = (EntityType<BoomerangProjectile>)Registry.register(
			BuiltInRegistries.ENTITY_TYPE,
			boomKey,
			EntityType.Builder.of((EntityType<BoomerangProjectile> type, Level world) -> new BoomerangProjectile(type, world), MobCategory.MISC)
				.sized(0.5F, 0.5F)
				.clientTrackingRange(10)
				.build(boomKey)
		);
		ResourceKey<Item> boomItemKey = ResourceKey.create(Registries.ITEM, id("boomerang"));
		BOOMERANG_ITEM = new BoomerangItem(new Item.Properties().setId(boomItemKey).stacksTo(64));
		Registry.register(BuiltInRegistries.ITEM, boomItemKey, BOOMERANG_ITEM);

		// 青金石烈焰矛：完全按原版长矛（Item.Properties.spear）构造——蓄力冲锋、突刺动画、穿透、2~4.5 格攻击范围、
		// 长矛伤害类型与专属音效均由原版 spear() 提供；参数照抄钻石矛；用青金石修理。
		// 命中点燃 6 秒 + 掉 4 点经验由 LapisFlameSpearItem.hurtEnemy 提供。
		ResourceKey<Item> spearKey = ResourceKey.create(Registries.ITEM, id("lapis_flame_spear"));
		LAPIS_FLAME_SPEAR = new LapisFlameSpearItem(new Item.Properties()
			.setId(spearKey)
			.spear(ToolMaterial.DIAMOND, 1.05F, 1.075F, 0.5F, 3.0F, 10.0F, 6.5F, 5.1F, 10.0F, 4.6F)
			.repairable(Items.LAPIS_LAZULI));
		Registry.register(BuiltInRegistries.ITEM, spearKey, LAPIS_FLAME_SPEAR);

		// 标枪：先注册投掷实体，再注册 7 个材质等级的物品。
		// 物品完全走原版 spear()（长矛动画/攻击距离/伤害类型/专属音效/耐久/可修理/可附魔），
		// 投掷与近战冲刺由 JavelinItem 提供，伤害结算在 JavelinProjectile。
		ResourceKey<EntityType<?>> javelinKey = ResourceKey.create(Registries.ENTITY_TYPE, id("javelin"));
		JAVELIN = (EntityType<JavelinProjectile>)Registry.register(
			BuiltInRegistries.ENTITY_TYPE,
			javelinKey,
			EntityType.Builder.of((EntityType<JavelinProjectile> type, Level world) -> new JavelinProjectile(type, world), MobCategory.MISC)
				.sized(0.5F, 0.5F)
				.clientTrackingRange(10)
				.build(javelinKey)
		);
		for (int i = 0; i < JAVELIN_IDS.length; i++) {
			ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id(JAVELIN_IDS[i]));
			float[] p = JAVELIN_SPEAR_PARAMS[i];
			Item.Properties props = new Item.Properties()
				.setId(key)
				.spear(JAVELIN_MATERIALS[i], p[0], p[1], p[2], p[3], p[4], p[5], p[6], p[7], p[8]);
			if (i == 6) {
				props = props.fireResistant(); // 下界合金标枪不掉进岩浆里
			}
			JAVELINS[i] = new JavelinItem(props, JAVELIN_THROW_DAMAGE[i]);
			Registry.register(BuiltInRegistries.ITEM, key, JAVELINS[i]);
		}


		// 菜刀：12 点攻击伤害（石质基础 1 + 额外 10 + 玩家空手 1），耐久和石剑一样 131
		ResourceKey<Item> cleaverKey = ResourceKey.create(Registries.ITEM, id("cleaver"));
		CLEAVER = new Item(new Item.Properties()
			.setId(cleaverKey)
			.stacksTo(1)
			.sword(ToolMaterial.STONE, 10.0F, -2.4F)
			.durability(131));
		Registry.register(BuiltInRegistries.ITEM, cleaverKey, CLEAVER);

		// 桃木剑：木剑手感（比原版木剑略强），出生就带亡灵杀手 V，专克僵尸/骷髅/幻翼/凋灵这类亡灵
		ResourceKey<Item> peachSwordKey = ResourceKey.create(Registries.ITEM, id("peach_sword"));
		PEACH_SWORD = new Item(new Item.Properties()
			.setId(peachSwordKey)
			.stacksTo(1)
			.sword(ToolMaterial.WOOD, 3.5F, -2.4F)
			.durability(131)
			.delayedComponent(DataComponents.ENCHANTMENTS, provider -> {
				// 注册表还没同步时给空附魔，避免建物品栈就崩（正常情况下都能取到）
				try {
					Holder<Enchantment> smite = provider.lookupOrThrow(Registries.ENCHANTMENT)
						.getOrThrow(ResourceKey.create(Registries.ENCHANTMENT,
							Identifier.withDefaultNamespace("smite")));
					ItemEnchantments.Mutable mutable = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
					mutable.set(smite, 5);
					return mutable.toImmutable();
				} catch (Throwable t) {
					System.out.println("[ZLW] peach sword smite component failed: " + t);
					return ItemEnchantments.EMPTY;
				}
			}));
		Registry.register(BuiltInRegistries.ITEM, peachSwordKey, PEACH_SWORD);
		// 末地钠剑：伤害和铁剑一样（6），但挥得更快，每秒 2.5 次
		ResourceKey<Item> enderSodiumSwordKey = ResourceKey.create(Registries.ITEM, id("ender_sodium_sword"));
		ENDER_SODIUM_SWORD = new Item(new Item.Properties()
			.setId(enderSodiumSwordKey)
			.stacksTo(1)
			.sword(ToolMaterial.IRON, 3.0F, -1.5F)
			.durability(250));
		Registry.register(BuiltInRegistries.ITEM, enderSodiumSwordKey, ENDER_SODIUM_SWORD);
		// 末地钠矛：伤害是铁矛的 3/2，其余全部照抄原版铁矛——耐久/攻速/攻击距离/蓄力手感/
		// 长矛动画/长矛伤害类型/专属音效/可附魔/铁锭修理。
		// 原版 spear() 的伤害直接取材质的 attackDamageBonus()，所以复制一份铁材质，只把加成改成
		// (1 + 铁加成) × 1.5 − 1，让最终伤害正好落在铁矛的 1.5 倍。
		// 9 个手感参数静默照抄原版铁矛（与铁标枪同一行数值）。
		ToolMaterial ENDER_SODIUM_SPEAR_MATERIAL = new ToolMaterial(
			ToolMaterial.IRON.incorrectBlocksForDrops(),
			ToolMaterial.IRON.durability(),
			ToolMaterial.IRON.speed(),
			(1.0F + ToolMaterial.IRON.attackDamageBonus()) * 1.5F - 1.0F,
			ToolMaterial.IRON.enchantmentValue(),
			ToolMaterial.IRON.repairItems());
		ResourceKey<Item> enderSodiumSpearKey = ResourceKey.create(Registries.ITEM, id("ender_sodium_spear"));
		ENDER_SODIUM_SPEAR = new Item(new Item.Properties()
			.setId(enderSodiumSpearKey)
			.spear(ENDER_SODIUM_SPEAR_MATERIAL, 0.95F, 0.95F, 0.6F, 2.5F, 11.0F, 6.75F, 5.1F, 11.25F, 4.6F));
		Registry.register(BuiltInRegistries.ITEM, enderSodiumSpearKey, ENDER_SODIUM_SPEAR);
		// 末地钠标枪：完全按铁标枪做（同一个 JavelinItem、同一套矛参数、同样的投掷基础伤害），
		// 只有耐久翻倍（250 → 500），其余属性、投掷手感、修理材料都与铁标枪一致。
		ToolMaterial ENDER_SODIUM_JAVELIN_MATERIAL = new ToolMaterial(
			ToolMaterial.IRON.incorrectBlocksForDrops(),
			ToolMaterial.IRON.durability() * 2,
			ToolMaterial.IRON.speed(),
			ToolMaterial.IRON.attackDamageBonus(),
			ToolMaterial.IRON.enchantmentValue(),
			ToolMaterial.IRON.repairItems());
		ResourceKey<Item> enderSodiumJavelinKey = ResourceKey.create(Registries.ITEM, id("ender_sodium_javelin"));
		Item.Properties enderSodiumJavelinProps = new Item.Properties()
			.setId(enderSodiumJavelinKey)
			.spear(ENDER_SODIUM_JAVELIN_MATERIAL, 0.95F, 0.95F, 0.6F, 2.5F, 11.0F, 6.75F, 5.1F, 11.25F, 4.6F);
		ENDER_SODIUM_JAVELIN = new JavelinItem(enderSodiumJavelinProps, JAVELIN_THROW_DAMAGE[3]);
		Registry.register(BuiltInRegistries.ITEM, enderSodiumJavelinKey, ENDER_SODIUM_JAVELIN);
		// 末地钠镐：挖掘速度是铁镐的 2 倍（6 → 12），耐久只有铁镐一半（250 → 125），
		// 工具等级按钻石镐算，远古残骸及以下的所有矿石都能挖
		ToolMaterial ENDER_SODIUM_PICKAXE_MATERIAL = new ToolMaterial(
			net.minecraft.tags.BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 125, 12.0F, 2.0F, 14,
			net.minecraft.tags.TagKey.create(Registries.ITEM, id("ender_sodium_tool_materials")));
		ResourceKey<Item> enderSodiumPickaxeKey = ResourceKey.create(Registries.ITEM, id("ender_sodium_pickaxe"));
		ENDER_SODIUM_PICKAXE = new Item(new Item.Properties()
			.setId(enderSodiumPickaxeKey)
			.stacksTo(1)
			.pickaxe(ENDER_SODIUM_PICKAXE_MATERIAL, 1.0F, -2.8F));
		Registry.register(BuiltInRegistries.ITEM, enderSodiumPickaxeKey, ENDER_SODIUM_PICKAXE);
		// 末地钠铲：挖掘速度是铁铲的 3 倍（6 → 18），耐久只有铁铲三分之一（250 → 83）
		ToolMaterial ENDER_SODIUM_SHOVEL_MATERIAL = new ToolMaterial(
			net.minecraft.tags.BlockTags.INCORRECT_FOR_IRON_TOOL, 83, 18.0F, 2.0F, 14,
			net.minecraft.tags.TagKey.create(Registries.ITEM, id("ender_sodium_tool_materials")));
		ResourceKey<Item> enderSodiumShovelKey = ResourceKey.create(Registries.ITEM, id("ender_sodium_shovel"));
		ENDER_SODIUM_SHOVEL = new Item(new Item.Properties()
			.setId(enderSodiumShovelKey)
			.stacksTo(1)
			.shovel(ENDER_SODIUM_SHOVEL_MATERIAL, 1.5F, -3.0F));
		Registry.register(BuiltInRegistries.ITEM, enderSodiumShovelKey, ENDER_SODIUM_SHOVEL);
		// 末地钠斧：挖掘速度是铁斧的 4 倍（6 → 24），耐久只有铁斧一半（250 → 125）
		ToolMaterial ENDER_SODIUM_AXE_MATERIAL = new ToolMaterial(
			net.minecraft.tags.BlockTags.INCORRECT_FOR_IRON_TOOL, 125, 24.0F, 2.0F, 14,
			net.minecraft.tags.TagKey.create(Registries.ITEM, id("ender_sodium_tool_materials")));
		ResourceKey<Item> enderSodiumAxeKey = ResourceKey.create(Registries.ITEM, id("ender_sodium_axe"));
		ENDER_SODIUM_AXE = new Item(new Item.Properties()
			.setId(enderSodiumAxeKey)
			.stacksTo(1)
			.axe(ENDER_SODIUM_AXE_MATERIAL, 6.0F, -3.1F));
		Registry.register(BuiltInRegistries.ITEM, enderSodiumAxeKey, ENDER_SODIUM_AXE);
		// 末地钠锄：耐久是铁锄的 1.2 倍（250 → 300），挖速/伤害/攻速/附魔等级与铁锄完全一致
		ToolMaterial ENDER_SODIUM_HOE_MATERIAL = new ToolMaterial(
			net.minecraft.tags.BlockTags.INCORRECT_FOR_IRON_TOOL, 300, 6.0F, 2.0F, 14,
			net.minecraft.tags.TagKey.create(Registries.ITEM, id("ender_sodium_tool_materials")));
		ResourceKey<Item> enderSodiumHoeKey = ResourceKey.create(Registries.ITEM, id("ender_sodium_hoe"));
		ENDER_SODIUM_HOE = new Item(new Item.Properties()
			.setId(enderSodiumHoeKey)
			.stacksTo(1)
			.hoe(ENDER_SODIUM_HOE_MATERIAL, -2.0F, -1.0F));
		Registry.register(BuiltInRegistries.ITEM, enderSodiumHoeKey, ENDER_SODIUM_HOE);





		// 锯子：工具手感（伤害 6、速度 -2.6、耐久 250），右键锯木头类方块，攻击把血少的敌人砍半
		SAW = new SawItem(makeProperties("saw", 6.0, -2.6, 250));
		Registry.register(BuiltInRegistries.ITEM, id("saw"), SAW);

		// 封闭袋：四种状态（空 / 岩浆 / 水 / 空气），都能 16 个一堆。
		// 空袋右键岩浆源/水源/空气装满；装满的右键扔出去（岩浆袋、水袋是实体，空气袋直接变旋风弹）。
		// 岩浆袋挂 COOKING_FUEL（700 个物品的燃烧量），能直接丢熔炉当燃料。
		ResourceKey<EntityType<?>> sealedBagKey =
			ResourceKey.create(Registries.ENTITY_TYPE, id("sealed_bag_projectile"));
		SEALED_BAG_PROJECTILE = (EntityType<BagProjectile>)Registry.register(
			BuiltInRegistries.ENTITY_TYPE,
			sealedBagKey,
			EntityType.Builder.of((EntityType<BagProjectile> type, Level world) -> new BagProjectile(type, world),
					MobCategory.MISC)
				.sized(0.4F, 0.4F)
				.clientTrackingRange(6)
				.build(sealedBagKey)
		);
		SEALED_BAG = registerSealedBag("sealed_bag", SealedBagItem.Kind.EMPTY, 0);
		LAVA_SEALED_BAG = registerSealedBag("lava_sealed_bag", SealedBagItem.Kind.LAVA, BAG_FUEL_TICKS);
		WATER_SEALED_BAG = registerSealedBag("water_sealed_bag", SealedBagItem.Kind.WATER, 0);
		AIR_SEALED_BAG = registerSealedBag("air_sealed_bag", SealedBagItem.Kind.AIR, 0);

		// 小刀：左键普通近战（sword 属性照抄铁剑但更快），右键生物插进刀里、
		// 插着时右键方块放生、右键空气把生物甩飞（刀留手里）。单件不可堆叠。
		ResourceKey<Item> knifeKey = ResourceKey.create(Registries.ITEM, id("knife"));
		KNIFE = new KnifeItem(new Item.Properties()
			.setId(knifeKey)
			.stacksTo(1)
			.sword(ToolMaterial.IRON, 4.0F, -2.0F)
			.durability(250));
		Registry.register(BuiltInRegistries.ITEM, knifeKey, KNIFE);

		// 烧红的小刀：熔炉烧小刀得到（配方在 data/minecraft/recipe/knife_to_hot_knife.json）
		ResourceKey<Item> hotKnifeKey = ResourceKey.create(Registries.ITEM, id("hot_knife"));
		HOT_KNIFE = new HotKnifeItem(new Item.Properties()
			.setId(hotKnifeKey)
			.stacksTo(1)
			.sword(ToolMaterial.IRON, 5.0F, -2.0F) // 烧红了更狠一点
			.durability(250));
		Registry.register(BuiltInRegistries.ITEM, hotKnifeKey, HOT_KNIFE);

		// 烫手效果
		SCALDED_HANDS = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, id("scalded_hands"),
			new ScaldedHandsEffect(net.minecraft.world.effect.MobEffectCategory.HARMFUL, 0xE85C1E));

		// 烧红小刀的冷却：每秒掉 1 点热度，掉到 0 变回普通小刀并熄灭刀里的生物
		// 自测：-Dzlw.diag.ring=true —— 放一座擂台，打印方块切片，再触发中央箱子
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!Boolean.getBoolean("zlw.diag.ring")) {
				return;
			}
			try {
				ServerLevel level = server.overworld();
				int t = server.getTickCount();
				if (t == 20) {
					ServerPlayer sp = server.getPlayerList().getPlayers().isEmpty()
						? null : server.getPlayerList().getPlayers().get(0);
					if (sp == null) {
						return;
					}
					// locate 结果显示 (-200, ~69, 808) 有一座自然生成的擂台，直接看它
					BlockPos center = new BlockPos(-200, 69, 808);
					diagRingCenter = center;
					server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),
						"forceload add " + (center.getX() - 24) + " " + (center.getZ() - 24) + " "
							+ (center.getX() + 24) + " " + (center.getZ() + 24));
					server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set noon");
					server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "weather clear");
					sp.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
					sp.teleportTo(center.getX() + 1.5D, center.getY() + 8.0D, center.getZ() + 16.5D);
					sp.setYRot(180.0F);
					sp.setXRot(26.0F);
					System.out.println("[ZLW-DIAG-RING] placed at " + center);
				}
				if (t == 60 && diagRingCenter != null) {
					dumpRingSlice(level, "before");
				}
				if (t == 100 && diagRingCenter != null) {
					BlockPos chest = diagRingCenter.offset(0, 1, 0);
					ServerPlayer spx = server.getPlayerList().getPlayers().isEmpty()
						? null : server.getPlayerList().getPlayers().get(0);
					if (spx != null) {
						// 走真实右键链路：玩家站到台面上、手持骨头右键擂台箱（旁观者不能交互，先切创造）
						spx.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
						spx.teleportTo(chest.getX() + 0.5D, chest.getY() + 1.0D, chest.getZ() + 2.5D);
						spx.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,
							new ItemStack(net.minecraft.world.item.Items.BONE));
						net.minecraft.world.phys.BlockHitResult hit = new net.minecraft.world.phys.BlockHitResult(
							net.minecraft.world.phys.Vec3.atCenterOf(chest),
							net.minecraft.core.Direction.UP, chest, false);
						net.minecraft.world.InteractionResult res = spx.gameMode.useItemOn(spx, level,
							spx.getMainHandItem(), net.minecraft.world.InteractionHand.MAIN_HAND, hit);
						System.out.println("[ZLW-DIAG-RING] useItemOn=" + res
							+ " boneLeft=" + spx.getMainHandItem().getCount()
							+ " chestNow=" + level.getBlockState(chest));
					}
				}
				if (t == 130 && diagRingCenter != null) {
					dumpRingSlice(level, "after");
					System.out.println("[ZLW-DIAG-RING] check boxersNear="
						+ level.getEntitiesOfClass(BoxerSkeleton.class,
							net.minecraft.world.phys.AABB.ofSize(
								net.minecraft.world.phys.Vec3.atCenterOf(diagRingCenter.offset(0, 1, 0)),
								24.0D, 24.0D, 24.0D)).size()
						+ " chestNow=" + level.getBlockState(diagRingCenter.offset(0, 1, 0)));
				}
				if (t == 195 && diagRingCenter != null) {
					// 把拳击手拽回台中央，好让掉落物落在台面上拍清楚
					for (BoxerSkeleton b : level.getEntitiesOfClass(BoxerSkeleton.class,
							net.minecraft.world.phys.AABB.ofSize(
								net.minecraft.world.phys.Vec3.atCenterOf(diagRingCenter), 40.0D, 40.0D, 40.0D))) {
						b.snapTo(diagRingCenter.getX() + 0.5D, diagRingCenter.getY() + 1.0D,
							diagRingCenter.getZ() + 0.5D);
					}
				}
				if (t == 200 && diagRingCenter != null) {
					// 模拟玩家打死台上的拳击手骷髅，验掉落
					ServerPlayer spk = server.getPlayerList().getPlayers().isEmpty()
						? null : server.getPlayerList().getPlayers().get(0);
					if (spk != null) {
						for (BoxerSkeleton b : level.getEntitiesOfClass(BoxerSkeleton.class,
								net.minecraft.world.phys.AABB.ofSize(
									net.minecraft.world.phys.Vec3.atCenterOf(diagRingCenter), 24.0D, 24.0D, 24.0D))) {
							System.out.println("[ZLW-DIAG-RING] target pos=" + b.blockPosition()
								+ " hurtBy=" + b.getLastHurtByPlayer() + " health=" + b.getHealth()
								+ " spCreative=" + spk.isCreative());
							b.hurtServer(level, level.damageSources().playerAttack(spk), 1000.0F);
							System.out.println("[ZLW-DIAG-RING] after hurt dying=" + b.isDeadOrDying()
								+ " health=" + b.getHealth() + " hurtBy=" + b.getLastHurtByPlayer());
							break;
						}
					}
				}
				if (t == 205 || t == 215 || t == 250 || (t > 250 && t <= 300 && t % 5 == 0)) {
					dumpRingDrops(level, "[ZLW-DIAG-RING] drops t=" + t);
				}
				if (t == 300 && diagRingCenter != null) {
					dumpRingDrops(level, "[ZLW-DIAG-RING] drops t=300");
				}
				if (t == 305 && diagRingCenter != null) {
					// 拉近镜头：站到台面里侧，俯视红毯上刚掉下来的钻石和拳套
					ServerPlayer spn = server.getPlayerList().getPlayers().isEmpty()
						? null : server.getPlayerList().getPlayers().get(0);
					if (spn != null) {
						spn.teleportTo(diagRingCenter.getX() + 0.5D, diagRingCenter.getY() + 2.0D,
							diagRingCenter.getZ() + 5.0D);
						spn.setYRot(180.0F);
						spn.setXRot(17.0F);
						spn.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
					}
				}
				if (t == 180) {
					ServerPlayer sp = server.getPlayerList().getPlayers().isEmpty()
						? null : server.getPlayerList().getPlayers().get(0);
					if (sp != null && diagRingCenter != null) {
						sp.teleportTo(diagRingCenter.getX() + 1.5D, diagRingCenter.getY() + 4.0D,
							diagRingCenter.getZ() + 12.5D);
						sp.setYRot(180.0F);
						sp.setXRot(20.0F);
					}
				}
				if (t == 400) {
					System.out.println("[ZLW-DIAG-RING] done");
				}
			} catch (Throwable err) {
				err.printStackTrace();
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 20 != 0) {
				return;
			}
			for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
				tickHotKnives(sp);
			}
		});


		// 自测：-Dzlw.diag.berserk=true —— 一条链路验证村庄变异、BOSS 血条、25 无视甲、处决无敌与掉落
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!Boolean.getBoolean("zlw.diag.berserk")) {
				return;
			}
			try {
				ServerLevel level = server.overworld();
				int t = server.getTickCount();
				ServerPlayer sp = server.getPlayerList().getPlayers().isEmpty()
					? null : server.getPlayerList().getPlayers().get(0);
				if (t == 20 && sp != null) {
					BlockPos center = new BlockPos(-200, 69, 808);
					diagBerserkCenter = center;
					net.minecraft.commands.CommandSourceStack cs =
						server.createCommandSourceStack().withSuppressedOutput();
					server.getCommands().performPrefixedCommand(cs,
						"forceload add " + (center.getX() - 32) + " " + (center.getZ() - 32) + " "
							+ (center.getX() + 32) + " " + (center.getZ() + 32));
					server.getCommands().performPrefixedCommand(cs, "time set noon");
					server.getCommands().performPrefixedCommand(cs, "weather clear");
					sp.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
					sp.teleportTo(center.getX() + 0.5D, center.getY() + 2.6D, center.getZ() + 8.5D);
					sp.setYRot(180.0F);
					sp.setXRot(6.0F);
					sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
					sp.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, ItemStack.EMPTY);
					System.out.println("[ZLW-DIAG-BERSERK] camera set, center=" + center);
														}
				if (t == 25 && diagBerserkCenter != null) {
					BlockPos c = diagBerserkCenter;
					net.minecraft.commands.CommandSourceStack csSpike =
						server.createCommandSourceStack().withSuppressedOutput();
					// 地刺验证：中心右侧铺 5x3 地刺，再放一只 200 血僵尸站上去（NoAI，不会走开）
					server.getCommands().performPrefixedCommand(csSpike,
						"fill " + (c.getX() + 3) + " " + (c.getY() + 1) + " " + (c.getZ() + 3)
							+ " " + (c.getX() + 7) + " " + (c.getY() + 1) + " " + (c.getZ() + 5)
							+ " zaluanwuzhang:spike");
					server.getCommands().performPrefixedCommand(csSpike,
						"summon minecraft:zombie " + (c.getX() + 5) + ".5 " + (c.getY() + 1) + " "
							+ (c.getZ() + 4) + ".5 {NoAI:1b,PersistenceRequired:1b,"
							+ "Attributes:[{id:\"minecraft:max_health\",base:200.0}],Health:200f}");
					System.out.println("[ZLW-SPIKE] filled spikes "
						+ (c.getX() + 3) + ".." + (c.getX() + 7) + " / z " + (c.getZ() + 3) + ".." + (c.getZ() + 5));

				}
				if (t == 35 && diagBerserkCenter != null) {
					java.util.List<net.minecraft.world.entity.LivingEntity> zs =
						level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, diagBerserkAabb());
					System.out.println("[ZLW-SPIKE] zombie count=" + zs.size());
					for (net.minecraft.world.entity.LivingEntity z : zs) {
						System.out.println("[ZLW-SPIKE] living " + z.getType() + " hp=" + z.getHealth() + "/" + z.getMaxHealth()
							+ " alive=" + z.isAlive() + " pos=" + z.blockPosition());
					}
				}
				if (t == 150 && diagBerserkCenter != null) {
					java.util.List<net.minecraft.world.entity.LivingEntity> zs2 =
						level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, diagBerserkAabb());
					System.out.println("[ZLW-SPIKE] @150 zombie count=" + zs2.size());
					for (net.minecraft.world.entity.LivingEntity z : zs2) {
						System.out.println("[ZLW-SPIKE] @150 " + z.getType() + " hp=" + z.getHealth() + "/" + z.getMaxHealth()
							+ " alive=" + z.isAlive());
					}
				}

				if (t == 40 && diagBerserkCenter != null) {
					BlockPos c = diagBerserkCenter;
					net.minecraft.commands.CommandSourceStack cs =
						server.createCommandSourceStack().withSuppressedOutput();
					// 清场：先把 40 格内所有村民清掉。老存档里散落的村民会让"全部村民死亡"永远不成立，
					// 这里统一清成空村，模拟"村庄村民全灭"的场景。
					server.getCommands().performPrefixedCommand(cs,
						"execute positioned " + (c.getX() + 0.5) + " " + (c.getY() + 1) + " " + (c.getZ() + 0.5)
							+ " run kill @e[type=minecraft:villager,distance=..40]");
					for (int i = 0; i < 3; i++) {
						server.getCommands().performPrefixedCommand(cs,
							"summon minecraft:villager " + (c.getX() - 6 + i * 6) + ".5 "
								+ (c.getY() + 1) + " " + (c.getZ() - 2) + ".5");
					}
					server.getCommands().performPrefixedCommand(cs,
						"summon minecraft:iron_golem " + (c.getX() + 0.5) + " " + (c.getY() + 1) + " "
							+ (c.getZ() + 2) + ".5");
					System.out.println("[ZLW-DIAG-BERSERK] spawned 3 villagers + 1 normal iron golem");
				}
				if (t == 60 && diagBerserkCenter != null) {
					System.out.println("[ZLW-DIAG-BERSERK] before: villagers=" + countNear(level, Villager.class)
						+ " ironGolems=" + countNear(level, IronGolem.class)
						+ " berserk=" + countNear(level, BerserkIronGolem.class));
				}
				if (t == 100 && diagBerserkCenter != null) {
					for (Villager v : level.getEntitiesOfClass(Villager.class, diagBerserkAabb())) {
						v.kill(level);
					}
					System.out.println("[ZLW-DIAG-BERSERK] killed all villagers, aliveLeft="
						+ countNear(level, Villager.class));
				}
				if (t == 105 && diagBerserkCenter != null) {
					java.util.List<BerserkIronGolem> list =
						level.getEntitiesOfClass(BerserkIronGolem.class, diagBerserkAabb());
					System.out.println("[ZLW-DIAG-BERSERK] after transform: berserk=" + list.size()
						+ " normalGolems=" + countNear(level, IronGolem.class));
					if (!list.isEmpty()) {
						// 取离测试点最近的那个（老存档里可能还有别的铁傀儡被一起变异）
						diagBerserkGolem = list.get(0);
						for (BerserkIronGolem b : list) {
							if (b.distanceToSqr(diagBerserkCenter.getX() + 0.5, diagBerserkCenter.getY(),
									diagBerserkCenter.getZ() + 0.5)
									< diagBerserkGolem.distanceToSqr(diagBerserkCenter.getX() + 0.5,
										diagBerserkCenter.getY(), diagBerserkCenter.getZ() + 0.5)) {
								diagBerserkGolem = b;
							}
						}
						System.out.println("[ZLW-DIAG-BERSERK] hp=" + diagBerserkGolem.getHealth()
							+ " maxHp=" + diagBerserkGolem.getMaxHealth()
							+ " bossViewers=" + diagBerserkGolem.getBossBarViewers());
					}
				}
				if (t == 110 && diagBerserkGolem != null && diagBerserkCenter != null) {
					// 把被测傀儡挪到石台上（不在红毯上，方便看清腿和掉落）
					BlockPos c = diagBerserkCenter;
					diagBerserkGolem.teleportTo(c.getX() + 0.5D, c.getY() + 1.0D, c.getZ() + 4.0D);
					diagBerserkGolem.setYRot(180.0F);
					diagBerserkGolem.setYBodyRot(180.0F);
					diagBerserkGolem.setYHeadRot(180.0F);
					System.out.println("[ZLW-DIAG-BERSERK] golem moved to stone platform z="
						+ (c.getZ() + 6.5D) + " pos=" + diagBerserkGolem.position());
				}
				if (t == 112 && diagBerserkCenter != null) {
					// 并排放一个原版铁傀儡做尺寸对照（关 AI，免得乱走）
					BlockPos c = diagBerserkCenter;
					net.minecraft.commands.CommandSourceStack cs =
						server.createCommandSourceStack().withSuppressedOutput();
					System.out.println("[ZLW-DIAG-BERSERK] reference golem skipped (was blocking the camera)");
				}
				if (t == 106 && diagBerserkGolem != null) {
					// 把没变异的原版铁傀儡清掉，它会站在狂暴傀儡前面挡住镜头
					net.minecraft.commands.CommandSourceStack cs2 = server.createCommandSourceStack()
						.withPosition(net.minecraft.world.phys.Vec3.atCenterOf(diagBerserkCenter)).withSuppressedOutput();
					server.getCommands().performPrefixedCommand(cs2,
						"kill @e[type=minecraft:iron_golem,distance=..30]");
					// 先关掉 AI，免得它在我们手动测试伤害之前自己冲上去把假人打了
					diagBerserkGolem.setNoAi(true);
					System.out.println("[ZLW-DIAG-BERSERK] AI paused for damage test");
				}
				if (t == 120 && diagBerserkGolem != null) {
					BerserkIronGolem g = diagBerserkGolem;
					Zombie z = new Zombie(EntityTypes.ZOMBIE, level);
					z.snapTo(g.getX() + 3.0D, g.getY(), g.getZ(), 0.0F, 0.0F);
					z.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0);
					z.setHealth(200.0F);
					z.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
					z.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
					z.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
					z.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
					z.setNoAi(true);
					level.addFreshEntity(z);
					diagBerserkZombie = z;
					System.out.println("[ZLW-DIAG-BERSERK] dummy zombie hp=" + z.getHealth()
						+ " armor=" + z.getArmorValue());
				}
				if (t == 125 && diagBerserkGolem != null && diagBerserkZombie != null) {
					float before = diagBerserkZombie.getHealth();
					boolean hit = diagBerserkGolem.doHurtTarget(level, diagBerserkZombie);
					float after = diagBerserkZombie.getHealth();
					System.out.println("[ZLW-DIAG-BERSERK] SMASH hit=" + hit
						+ " hp " + before + " -> " + after
						+ " delta=" + (before - after)
						+ " armor=" + diagBerserkZombie.getArmorValue()
						+ " exec=" + diagBerserkGolem.getExecTicks());
				}
				if (t == 140 && diagBerserkGolem != null && diagBerserkZombie != null) {
					diagBerserkZombie.setHealth(20.0F);
					float before = diagBerserkZombie.getHealth();
					boolean hit = diagBerserkGolem.doHurtTarget(level, diagBerserkZombie);
					System.out.println("[ZLW-DIAG-BERSERK] EXEC hit=" + hit
						+ " hp " + before + " -> " + diagBerserkZombie.getHealth()
						+ " alive=" + diagBerserkZombie.isAlive()
						+ " dying=" + diagBerserkZombie.isDeadOrDying()
						+ " execTicks=" + diagBerserkGolem.getExecTicks());
				}
				if (t == 143 && diagBerserkGolem != null) {
					float hpBefore = diagBerserkGolem.getHealth();
					boolean hurt = diagBerserkGolem.hurtServer(level, level.damageSources().generic(), 60.0F);
					System.out.println("[ZLW-DIAG-BERSERK] INVULN hurtAccepted=" + hurt
						+ " hp " + hpBefore + " -> " + diagBerserkGolem.getHealth()
						+ " exec=" + diagBerserkGolem.getExecTicks());
				}
				if (t == 148 && diagBerserkGolem != null) {
					diagBerserkGolem.setNoAi(false);
					System.out.println("[ZLW-DIAG-BERSERK] AI resumed (exec still locked)");
				}
				if (t == 200 && diagBerserkGolem != null) {
					System.out.println("[ZLW-DIAG-BERSERK] exec finished, execTicks="
						+ diagBerserkGolem.getExecTicks() + " hp=" + diagBerserkGolem.getHealth());
				}
				if (t == 220 && diagBerserkGolem != null) {
					boolean hurt = diagBerserkGolem.hurtServer(level, level.damageSources().generic(), 1000.0F);
					System.out.println("[ZLW-DIAG-BERSERK] golem killed hurt=" + hurt
						+ " alive=" + diagBerserkGolem.isAlive());
				}
				if (t == 222 && diagBerserkCenter != null && sp != null) {
					// 掉落已经生成，俯视台面拍掉落物（客户端在实体消失后第 4 tick 截图）
					BlockPos c = diagBerserkCenter;
					sp.teleportTo(c.getX() + 0.5D, c.getY() + 4.0D, c.getZ() + 9.0D);
					sp.setYRot(180.0F);
					sp.setXRot(40.0F);
				}
				if (t == 226 || t == 240 || t == 260) {
					dumpRingDrops(level, "[ZLW-DIAG-BERSERK] drops t=" + t);
				}
				if (t == 280) {
					// 截图全部完成后才恢复旁观
					if (sp != null) {
						sp.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
						sp.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, ItemStack.EMPTY);
					}
					System.out.println("[ZLW-DIAG-BERSERK] done");
				}
			} catch (Throwable err) {
				err.printStackTrace();
			}
		});

		// 喷壶：装原版药水，右键喷一片，18 次耐久
		ResourceKey<Item> sprayerKey = ResourceKey.create(Registries.ITEM, id("sprayer"));
		SPRAYER = new SprayerItem(new Item.Properties()
			.setId(sprayerKey)
			.stacksTo(1)
			.durability(18));
		Registry.register(BuiltInRegistries.ITEM, sprayerKey, SPRAYER);

		// 成就触发器（无参数，json 里只写 id）
		KNIFE_CAPTURE = new ModTrigger();
		Registry.register(BuiltInRegistries.TRIGGER_TYPES, id("knife_capture"), KNIFE_CAPTURE);
		SPRAY_HIT = new ModTrigger();
		Registry.register(BuiltInRegistries.TRIGGER_TYPES, id("spray_hit"), SPRAY_HIT);
		BOOMERANG_RETURN = new ModTrigger();
		Registry.register(BuiltInRegistries.TRIGGER_TYPES, id("boomerang_return"), BOOMERANG_RETURN);
		SHIELD_FLING = new ModTrigger();
		Registry.register(BuiltInRegistries.TRIGGER_TYPES, id("shield_fling"), SHIELD_FLING);
		SAW_KILL = new ModTrigger();
		Registry.register(BuiltInRegistries.TRIGGER_TYPES, id("saw_kill"), SAW_KILL);
		SPIKE_STEP = new ModTrigger();
		Registry.register(BuiltInRegistries.TRIGGER_TYPES, id("spike_step"), SPIKE_STEP);
		LONG_SHOT = new ModTrigger();
		Registry.register(BuiltInRegistries.TRIGGER_TYPES, id("long_shot"), LONG_SHOT);
		BOXER_DUEL = new ModTrigger();
		Registry.register(BuiltInRegistries.TRIGGER_TYPES, id("boxer_duel"), BOXER_DUEL);
		CLEAVER_BOXER = new ModTrigger();
		Registry.register(BuiltInRegistries.TRIGGER_TYPES, id("cleaver_boxer"), CLEAVER_BOXER);

		// 仇恨棒切换阵营按键包：注册 C2S 类型（服务端接收；客户端发送编码也走这里）
		PayloadTypeRegistry.serverboundPlay().register(SwitchTeamPayload.TYPE, SwitchTeamPayload.STREAM_CODEC);

		// 竞技场红/蓝总血量包：注册 S2C 类型（服务端广播，客户端 HudElement 显示）
		PayloadTypeRegistry.clientboundPlay().register(ArenaHudPayload.TYPE, ArenaHudPayload.STREAM_CODEC);
		ServerPlayNetworking.registerGlobalReceiver(SwitchTeamPayload.TYPE, (payload, context) -> {
			context.server().execute(() -> {
				System.out.println("[ZLW-SRV] switch_team payload received from " + context.player().getName().getString());
				ServerPlayer player = context.player();
				ItemStack main = player.getMainHandItem();
				ItemStack off = player.getOffhandItem();
				if (main.getItem() != HATE_STICK && off.getItem() != HATE_STICK) {
					// 没拿仇恨棒：明确提示，让玩家知道按键已生效
					player.sendOverlayMessage(Component.literal("请手持仇恨棒后按 N 切换阵营"));
					return;
				}
				Integer cur = ((AttachmentTarget) player).getAttached(HATE_MODE);
				int next = (cur == null || cur == 2) ? 1 : 2;
				((AttachmentTarget) player).setAttached(HATE_MODE, next);
				player.sendOverlayMessage(Component.literal("仇恨棒 · 阵营：" + (next == 1 ? "红" : "蓝")));
			});
		});

		// 竞技场红/蓝总血量 HUD 广播：开战后每 10 tick 把两方血量总和发给竞技场维度所有玩家
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			ServerLevel arenaLevel = null;
			for (ServerLevel level : server.getAllLevels()) {
				if (ArenaWorlds.isArena(level)) {
					arenaLevel = level;
					break;
				}
			}
			if (arenaLevel == null) {
				return;
			}
			Boolean battle = ((AttachmentTarget) arenaLevel).getAttached(ARENA_BATTLE);
			if (battle == null || !battle) {
				return;
			}
			if (server.getTickCount() % 10 != 0) {
				return;
			}
			double redHp = 0.0;
			double blueHp = 0.0;
			for (net.minecraft.world.entity.Entity entity : arenaLevel.getAllEntities()) {
				if (entity instanceof LivingEntity living && living.isAlive()) {
					Integer team = ((AttachmentTarget) entity).getAttached(TEAM_ATTACHMENT);
					if (team != null && team == 1) {
						redHp += living.getHealth();
					} else if (team != null && team == 2) {
						blueHp += living.getHealth();
					}
				}
			}
			ArenaHudPayload payload = new ArenaHudPayload(redHp, blueHp, true);
			for (ServerPlayer sp : arenaLevel.players()) {
				ServerPlayNetworking.send(sp, payload);
			}
		});

		// 临时诊断（-Dzlw.diag.knife=true 才生效）：小刀"捕获→放生→投掷"全链路自测，
		// 走真实的 interactLivingEntity / useOn / use 入口，而不是直接改数据。
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!Boolean.getBoolean("zlw.diag.knife")) {
				return;
			}
			int t = server.getTickCount();
			for (ServerLevel level : server.getAllLevels()) {
				for (ServerPlayer sp : level.players()) {
					sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(
						net.minecraft.world.effect.MobEffects.NIGHT_VISION, 3600, 0, false, false));
					if (t == 39) {
						// 创造模式的槽位会被客户端同步覆盖，换成生存模式测真实玩法
						sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
						System.out.println("[ZLW-DIAG] t39 switched to survival");
					}
					if (t == 40) {
						sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(KNIFE));
						net.minecraft.world.phys.Vec3 p = sp.position().add(sp.getLookAngle().normalize().scale(2.0));
						diagKnifeZombie = KnifeItem.spawnCaptured(level, net.minecraft.world.entity.EntityTypes.ZOMBIE, p);
						System.out.println("[ZLW-DIAG] t40 knife given, zombie=" + (diagKnifeZombie != null)
							+ " arena=" + ArenaWorlds.isArena(level));
					} else if (t == 80) {
						ItemStack knife = sp.getMainHandItem();
						net.minecraft.world.InteractionResult r = diagKnifeZombie instanceof LivingEntity le
							? KNIFE.interactLivingEntity(knife, sp, le, net.minecraft.world.InteractionHand.MAIN_HAND) : null;
						System.out.println("[ZLW-DIAG] t80 capture result=" + r
							+ " captured=" + KnifeData.isCaptured(knife)
							+ " name=" + knife.getHoverName().getString()
							+ " zombieAlive=" + (diagKnifeZombie != null && diagKnifeZombie.isAlive()));
						System.out.println("[ZLW-DIAG] t80 after-writeback captured="
							+ KnifeData.isCaptured(sp.getMainHandItem()));
					} else if (t == 100) {
						ItemStack k100 = sp.getMainHandItem();
						ItemStack k100b = sp.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND);
						System.out.println("[ZLW-DIAG] t100 check captured=" + KnifeData.isCaptured(k100)
							+ " bySlot=" + KnifeData.isCaptured(k100b)
							+ " name=" + k100.getHoverName().getString());
					} else if (t == 120) {
						ItemStack knife = sp.getMainHandItem();
						net.minecraft.core.BlockPos below = net.minecraft.core.BlockPos.containing(sp.position()).below();
						net.minecraft.world.item.context.UseOnContext ctx = new net.minecraft.world.item.context.UseOnContext(
							sp, net.minecraft.world.InteractionHand.MAIN_HAND,
							new net.minecraft.world.phys.BlockHitResult(
								net.minecraft.world.phys.Vec3.atCenterOf(below),
								net.minecraft.core.Direction.UP, below, false));
						net.minecraft.world.InteractionResult r = KNIFE.useOn(ctx);
						System.out.println("[ZLW-DIAG] t120 release result=" + r
							+ " captured=" + KnifeData.isCaptured(knife)
							+ " name=" + knife.getHoverName().getString());
					} else if (t == 160) {
						ItemStack knife = sp.getMainHandItem();
						net.minecraft.world.phys.Vec3 p2 = sp.position().add(sp.getLookAngle().normalize().scale(2.0));
						Entity z2 = KnifeItem.spawnCaptured(level, net.minecraft.world.entity.EntityTypes.ZOMBIE, p2);
						net.minecraft.world.InteractionResult cap = z2 instanceof LivingEntity le2
							? KNIFE.interactLivingEntity(knife, sp, le2, net.minecraft.world.InteractionHand.MAIN_HAND) : null;
						net.minecraft.world.InteractionResult thrown = KNIFE.use(level, sp, net.minecraft.world.InteractionHand.MAIN_HAND);
						System.out.println("[ZLW-DIAG] t160 throw cap=" + cap + " result=" + thrown
							+ " handEmpty=" + sp.getMainHandItem().isEmpty());
					}
				}
			}
		});


		// 临时诊断（-Dzlw.diag.javelin=true 才生效）：标枪"投掷→命中→掉落→忠诚回手"全链路自测，
		// 走真实的 Item.use / releaseUsing / hurtEnemy 入口，不直接改数据。
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!Boolean.getBoolean("zlw.diag.javelin")) {
				return;
			}
			int t = server.getTickCount();
			for (ServerLevel level : server.getAllLevels()) {
				for (ServerPlayer sp : level.players()) {
					sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(
						net.minecraft.world.effect.MobEffects.NIGHT_VISION, 3600, 0, false, false));
					if (t == 40) {
						// 桃木剑自检：注册表物品 / 自带亡灵杀手 / 配方是否真加载
						ItemStack peachStack = new ItemStack(PEACH_SWORD);
						System.out.println("[ZLW-DIAG-PEACH] key=" + BuiltInRegistries.ITEM.getKey(PEACH_SWORD)
							+ " ench=" + peachStack.get(DataComponents.ENCHANTMENTS)
							+ " recipe=" + server.getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, id("peach_sword"))).isPresent()
							+ " recipeBody=" + server.getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, id("peach_sword")))
								.map(h -> h.value().toString()).orElse("none")
							+ " javelinRecipe=" + server.getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, id("iron_javelin"))).isPresent());
						// 真去摆一次合成格：樱花木板应该能合，别的木板应该合不了
						server.getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, id("peach_sword")))
							.filter(h -> h.value() instanceof net.minecraft.world.item.crafting.ShapedRecipe)
							.ifPresent(h -> {
								net.minecraft.world.item.crafting.ShapedRecipe sr =
									(net.minecraft.world.item.crafting.ShapedRecipe) h.value();
								for (String plank : new String[] {"cherry_planks", "oak_planks"}) {
									Item planksItem = BuiltInRegistries.ITEM
										.getValue(Identifier.withDefaultNamespace(plank));
									java.util.List<ItemStack> grid = java.util.List.of(
										ItemStack.EMPTY, new ItemStack(planksItem), ItemStack.EMPTY,
										ItemStack.EMPTY, new ItemStack(planksItem), ItemStack.EMPTY,
										ItemStack.EMPTY, new ItemStack(Items.STICK), ItemStack.EMPTY);
									boolean craft = sr.matches(
										net.minecraft.world.item.crafting.CraftingInput.of(3, 3, grid), level);
									System.out.println("[ZLW-DIAG-PEACH-CRAFT] planks=" + plank
										+ " craftable=" + craft);
								}
							});
						// 铁标枪合成格：羽毛/木棍/铁锭竖排能合，原版长矛那种斜角摆法不能合
						server.getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, id("iron_javelin")))
							.filter(h -> h.value() instanceof net.minecraft.world.item.crafting.ShapedRecipe)
							.ifPresent(h -> {
								net.minecraft.world.item.crafting.ShapedRecipe sr =
									(net.minecraft.world.item.crafting.ShapedRecipe) h.value();
								java.util.List<ItemStack> vertical = java.util.List.of(
									ItemStack.EMPTY, new ItemStack(Items.FEATHER), ItemStack.EMPTY,
									ItemStack.EMPTY, new ItemStack(Items.STICK), ItemStack.EMPTY,
									ItemStack.EMPTY, new ItemStack(Items.IRON_INGOT), ItemStack.EMPTY);
								java.util.List<ItemStack> diagonal = java.util.List.of(
									ItemStack.EMPTY, ItemStack.EMPTY, new ItemStack(Items.IRON_INGOT),
									ItemStack.EMPTY, new ItemStack(Items.STICK), ItemStack.EMPTY,
									new ItemStack(Items.STICK), ItemStack.EMPTY, ItemStack.EMPTY);
								System.out.println("[ZLW-DIAG-JAVRECIPE] vertical(羽毛/棍/铁锭)="
									+ sr.matches(net.minecraft.world.item.crafting.CraftingInput.of(3, 3, vertical), level)
									+ " diagonal(长矛摆法)="
									+ sr.matches(net.minecraft.world.item.crafting.CraftingInput.of(3, 3, diagonal), level));
							});
						sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
						sp.setYRot(0.0F);   // 朝 +Z
						sp.setXRot(0.0F);
						// 清掉上次存档/上次自测残留的标枪实体，保证计数干净
						int cleaned = 0;
						for (JavelinProjectile old : level.getEntitiesOfClass(JavelinProjectile.class,
								sp.getBoundingBox().inflate(60.0), e -> true)) {
							old.discard();
							cleaned++;
						}
						sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(JAVELINS[3]));
						net.minecraft.world.phys.Vec3 p = sp.getEyePosition().add(sp.getLookAngle().scale(5.0));
						diagJavelinZombie = net.minecraft.world.entity.EntityTypes.ZOMBIE
							.spawn(level, BlockPos.containing(p), EntitySpawnReason.COMMAND);
						if (diagJavelinZombie instanceof net.minecraft.world.entity.Mob mob) {
							mob.setNoAi(true); // 冻结 AI，保证这条线上的命中可复现
						}
						System.out.println("[ZLW-DIAG-JAV] t40 setup ironJavelin held, zombie="
							+ (diagJavelinZombie != null ? "ok" : "null") + " cleaned=" + cleaned
							+ " player=" + String.format("%.2f/%.2f/%.2f", sp.getX(), sp.getY(), sp.getZ()));
					} else if (t == 46) {
						// 拿桃木剑拍照（客户端 -Dzlw.diag.peach=true 时截图），顺便打印攻击属性与附魔等级
						sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(PEACH_SWORD));
						ItemStack heldPeach = sp.getMainHandItem();
						System.out.println("[ZLW-DIAG-PEACH-HAND] stack=" + heldPeach
							+ " attrs=" + heldPeach.get(DataComponents.ATTRIBUTE_MODIFIERS));
					} else if (t == 65) {
						java.util.List<JavelinProjectile> flying = level.getEntitiesOfClass(
							JavelinProjectile.class, sp.getBoundingBox().inflate(60.0), e -> true);
						for (JavelinProjectile jp : flying) {
							System.out.println("[ZLW-DIAG-JAV] t65 pid=" + jp.getId()
								+ " pos=" + String.format("%.2f/%.2f/%.2f", jp.getX(), jp.getY(), jp.getZ())
								+ " yaw=" + String.format("%.1f", jp.getYRot())
								+ " pitch=" + String.format("%.1f", jp.getXRot())
								+ " vel=" + String.format("%.2f/%.2f/%.2f",
									jp.getDeltaMovement().x, jp.getDeltaMovement().y, jp.getDeltaMovement().z));
						}
					} else if (t == 60) {
						ItemStack stack = sp.getMainHandItem();
						boolean spearTag = stack.is(net.minecraft.tags.ItemTags.SPEARS);
						boolean tridentTag = stack.is(net.minecraft.tags.TagKey.create(Registries.ITEM,
							Identifier.withDefaultNamespace("enchantable/trident")));
						net.minecraft.world.InteractionResult r = JAVELINS[3].use(level, sp, net.minecraft.world.InteractionHand.MAIN_HAND);
						boolean released = JAVELINS[3].releaseUsing(stack, level, sp, 0);
						int projectiles = level.getEntitiesOfClass(JavelinProjectile.class,
							sp.getBoundingBox().inflate(40.0), e -> true).size();
						System.out.println("[ZLW-DIAG-JAV] t60 use=" + r + " released=" + released
							+ " projectiles=" + projectiles + " stackLeft=" + sp.getMainHandItem().getCount()
							+ " spearTag=" + spearTag + " tridentTag=" + tridentTag);
					} else if (t == 100) {
						float zombieHealth = diagJavelinZombie instanceof LivingEntity le ? le.getHealth() : -1.0F;
						java.util.List<JavelinProjectile> stuckList = level.getEntitiesOfClass(
							JavelinProjectile.class, sp.getBoundingBox().inflate(40.0), e -> true);
						String stuckInfo = stuckList.isEmpty() ? "none"
							: String.format("%.2f/%.2f/%.2f", stuckList.get(0).getX(),
								stuckList.get(0).getY(), stuckList.get(0).getZ())
								+ " yaw=" + String.format("%.1f", stuckList.get(0).getYRot())
								+ " pitch=" + String.format("%.1f", stuckList.get(0).getXRot())
								+ " vel=" + stuckList.get(0).getDeltaMovement().length();
						System.out.println("[ZLW-DIAG-JAV] t100 zombieHealth=" + zombieHealth
							+ " (20=没打到) stuckJavelins=" + stuckList.size() + " first=" + stuckInfo);
					} else if (t == 105) {
						// 走过去捡：直接把玩家传到插住的标枪位置，下一 tick 应该被拾取
						java.util.List<JavelinProjectile> list = level.getEntitiesOfClass(
							JavelinProjectile.class, sp.getBoundingBox().inflate(60.0), e -> true);
						if (!list.isEmpty()) {
							JavelinProjectile jp = list.get(0);
							// 退后 3 格看它
							net.minecraft.world.phys.Vec3 look = sp.getLookAngle();
							sp.teleportTo(jp.getX() - look.x * 3.0, jp.getY() - 0.2, jp.getZ() - look.z * 3.0);
							System.out.println("[ZLW-DIAG-JAV] t105 teleported to stuck javelin "
								+ String.format("%.2f/%.2f/%.2f", jp.getX(), jp.getY(), jp.getZ()));
						} else {
							System.out.println("[ZLW-DIAG-JAV] t105 no stuck javelin to pick");
						}
					}
				}
			}
		});

		// 临时诊断（-Dzlw.diag.boxer=true）：镜头对准拳击手骷髅截图，核对模型与贴图
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!Boolean.getBoolean("zlw.diag.boxer")) {
				return;
			}
			int t = server.getTickCount();
			if (t == 40) {
				ServerLevel level = server.overworld();
				server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "time set day");
				System.out.println("[ZLW-DIAG-BOXER] id=" + net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE
					.getKey(BOXER_SKELETON) + " short=" + BOXER_SKELETON.toShortString());
				System.out.println("[ZLW-DIAG-BOXER] eggDesc=" + BOXER_SKELETON_SPAWN_EGG.getDescriptionId()
					+ " eggStack=" + new ItemStack(BOXER_SKELETON_SPAWN_EGG).getItem());
				if (!level.players().isEmpty()) {
					ServerPlayer sp = level.players().get(0);
					// 让玩家落地、模型站在草地上，相机从斜后上方俯视模型（背景是地面，回看清楚）
					net.minecraft.world.phys.Vec3 look = sp.getLookAngle();
					if (look.y < -0.3 || look.y > 0.3) {
						look = new net.minecraft.world.phys.Vec3(look.x, 0, look.z).normalize();
					}
					double bx = sp.getX() + look.x * 3.0;
					double bz = sp.getZ() + look.z * 3.0;
					// 用模型自己那一格的地面高度，避免模型站到低处的坑里把腿悬空
					int gy = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,
						(int) Math.floor(bx), (int) Math.floor(bz));
					server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
						"execute positioned " + bx + " " + gy + " " + bz + " run kill @e[type=!player,distance=..200]");
					// 先把周围 13×13 内的草/花清掉，模型才能站在地面上不被 2 格高草吞掉
					for (int dx = -8; dx <= 8; dx++) {
						for (int dz = -8; dz <= 8; dz++) {
							for (int yy = gy - 1; yy <= gy + 4; yy++) {
								net.minecraft.core.BlockPos bp2 = new net.minecraft.core.BlockPos(
									(int) Math.floor(bx) + dx, yy, (int) Math.floor(bz) + dz);
								var st2 = level.getBlockState(bp2);
								if (!st2.isAir() && st2.getFluidState().isEmpty() && st2.getCollisionShape(level, bp2).isEmpty()) {
									level.setBlock(bp2, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
								}
							}
						}
					}
					BoxerSkeleton boxer = new BoxerSkeleton(BOXER_SKELETON, level);
					boxer.setPos(bx, gy + 0.05, bz);
					// 玩家固定站在模型正南 3.2 格，视线水平对准模型胸口
					sp.setNoGravity(false);
					int pgy = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,
						(int) Math.floor(bx), (int) Math.floor(bz + 2.2));
					sp.teleportTo(bx, pgy + 0.1, bz + 2.2);
					sp.setYRot(180.0F);
					sp.setXRot(3.0F);
					sp.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,
						new net.minecraft.world.phys.Vec3(bx, gy + 1.05, bz));
					// 模型正面朝玩家（正南），再偏 20° 给出 3/4 侧面以便看出厚度
					boxer.setYRot(200.0F);
					boolean lineMode = Boolean.getBoolean("zlw.diag.boxerline");
					if (lineMode) {
						sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,
							net.minecraft.world.item.ItemStack.EMPTY);
						sp.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND,
							net.minecraft.world.item.ItemStack.EMPTY);
						for (int dx = -7; dx <= 7; dx++) {
							for (int dz = -2; dz <= 7; dz++) {
								level.setBlockAndUpdate(new net.minecraft.core.BlockPos((int) Math.floor(bx) + dx, gy,
									(int) Math.floor(bz) + dz),
									net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
							}
						}
						sp.teleportTo(bx, gy + 1.1, bz + 4.5);
						sp.setYRot(180.0F);
						sp.setXRot(2.0F);
						sp.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,
							new net.minecraft.world.phys.Vec3(bx, gy + 1.9, bz - 1.0));
						boxer.setPos(bx, gy + 1.0, bz);
						boxer.setNoAi(false);
						boxer.setYRot(0.0F);
					}
					if (!lineMode) boxer.setNoAi(true);
					boxer.finalizeSpawn(level, level.getCurrentDifficultyAt(boxer.blockPosition()),
						EntitySpawnReason.COMMAND, null);
					level.addFreshEntity(boxer);
					if (lineMode) {
						// 白天骨头会被阳光烧死，诊断戴头盔防晒；必须放在 finalizeSpawn 之后才会生效
						boxer.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD,
							new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_HELMET));
						boxer.setTarget(sp);
					}
					diagBoxer = boxer;
					if (lineMode) {
						boxer.setDiagAnim(-1);
						boxer.forceWalk = true;
						System.out.println("[ZLW-DIAG-BOXER] walk-start");
					}
					System.out.println("[ZLW-DIAG-BOXER] spawned hp=" + boxer.getHealth()
						+ " maxHp=" + boxer.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).getValue()
						+ " dmg=" + boxer.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE).getValue()
						+ " speed=" + boxer.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).getValue()
						+ " handEmpty=" + boxer.getMainHandItem().isEmpty());
					Zombie dummy = new Zombie(level);
					// 放到视线侧面，别挡住模型
					dummy.setPos(bx + 30.0, sp.getY(), bz + 30.0);
					if (Boolean.getBoolean("zlw.diag.boxerline")) {
						dummy.setPos(bx + 8.0, gy + 1.0, bz + 2.0);
						boxer.setPos(bx, gy + 1.0, bz - 1.0);
						boxer.setTarget(dummy);
					}
					dummy.setNoAi(true);
					level.addFreshEntity(dummy);
					diagDummy = dummy;
					diagDummyX = dummy.getX();
					boolean hit = boxer.doHurtTarget(level, dummy);
					System.out.println("[ZLW-DIAG-BOXER] punch hit=" + hit
						+ " dummyHp=" + dummy.getHealth()
						+ " knockX=" + dummy.getDeltaMovement().x
						+ " knockY=" + dummy.getDeltaMovement().y);
				}
			}
			if (t == 46 && diagBoxer != null && diagDummy != null) {
				System.out.println("[ZLW-DIAG-BOXER] after: boxerAlive=" + diagBoxer.isAlive()
					+ " dummyAlive=" + diagDummy.isAlive()
					+ " dummyMoveX=" + (diagDummy.getX() - diagDummyX));
			}
			if (t == 50) {
				System.out.println("[ZLW-DIAG-BOXER] done");
			}
		});

		// 临时诊断（-Dzlw.diag.recipe=true 才生效）：锯子/封闭袋配方是否加载、按格摆出来真合的是不是我们要的东西
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!Boolean.getBoolean("zlw.diag.recipe")) {
				return;
			}
			int t = server.getTickCount();
			if (t == 41) {
				System.out.println("[ZLW-DIAG-RECIPE] done");
				return;
			}
			if (t != 40) {
				return;
			}
			ServerLevel level = server.overworld();
			StringBuilder loaded = new StringBuilder();
			for (String name : new String[] {"saw", "sealed_bag", "lava_sealed_bag", "water_sealed_bag",
					"air_sealed_bag"}) {
				loaded.append(name).append('=')
					.append(server.getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, id(name))).isPresent())
					.append(' ');
			}
			System.out.println("[ZLW-DIAG-RECIPE] loaded " + loaded);
			StringBuilder advs = new StringBuilder();
			for (String name : new String[] {"recipes/saw", "recipes/sealed_bag", "recipes/lava_sealed_bag",
					"recipes/water_sealed_bag", "recipes/air_sealed_bag"}) {
				advs.append(name.substring(8)).append('=')
					.append(server.getAdvancements().get(id(name)) != null).append(' ');
			}
			System.out.println("[ZLW-DIAG-RECIPE] advLoaded " + advs);
			System.out.println("[ZLW-DIAG-RECIPE] " + diagCraft(server, level, 3, 2, java.util.List.of(
				new ItemStack(Items.IRON_INGOT), new ItemStack(Items.IRON_INGOT), new ItemStack(Items.IRON_INGOT),
				ItemStack.EMPTY, new ItemStack(Items.STICK), ItemStack.EMPTY), "saw(铁铁铁/棍)"));
			System.out.println("[ZLW-DIAG-RECIPE] " + diagCraft(server, level, 2, 1, java.util.List.of(
				new ItemStack(Items.IRON_INGOT), new ItemStack(Items.IRON_INGOT), new ItemStack(Items.STICK)),
				"boomerangCtl(铁铁棍)").replace("boomerangCtl", "boomerang对照(铁铁棍)"));
			System.out.println("[ZLW-DIAG-RECIPE] " + diagCraft(server, level, 2, 2, java.util.List.of(
				new ItemStack(Items.LEATHER), new ItemStack(Items.LEATHER),
				new ItemStack(Items.STRING), new ItemStack(Items.STRING)), "emptyBag(皮皮/线线)"));
			System.out.println("[ZLW-DIAG-RECIPE] " + diagCraft(server, level, 2, 1, java.util.List.of(
				new ItemStack(SEALED_BAG), new ItemStack(Items.MAGMA_BLOCK)), "lavaBag(空袋+岩浆块)"));
			System.out.println("[ZLW-DIAG-RECIPE] " + diagCraft(server, level, 2, 1, java.util.List.of(
				new ItemStack(SEALED_BAG), new ItemStack(Items.ICE)), "waterBag(空袋+冰)"));
			System.out.println("[ZLW-DIAG-RECIPE] " + diagCraft(server, level, 2, 1, java.util.List.of(
				new ItemStack(SEALED_BAG), new ItemStack(Items.GLASS_BOTTLE)), "airBag(空袋+玻璃瓶)"));
		});

		// 临时诊断（-Dzlw.diag.adv=true 才生效）：验证「功夫再大也怕菜刀」成就的发放
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!Boolean.getBoolean("zlw.diag.adv")) {
				return;
			}
			if (diagAdvRan || server.getTickCount() < 45) {
				return;
			}
			var players = server.getPlayerList().getPlayers();
			if (players.isEmpty()) {
				return;
			}
			diagAdvRan = true;
			ServerPlayer sp = players.get(0);
			ServerLevel level = server.overworld();
			System.out.println("[ZLW-DIAG-ADV] loaded=" + (server.getAdvancements().get(id("cleaver_boxer")) != null)
				+ " before=" + advDone(server, sp, "cleaver_boxer"));
			System.out.println("[ZLW-DIAG-ADV] "
				+ diagAdvKill(server, level, sp, new ItemStack(Items.WOODEN_SWORD), "woodenSword(对照)"));
			System.out.println("[ZLW-DIAG-ADV] afterControl=" + advDone(server, sp, "cleaver_boxer"));
			System.out.println("[ZLW-DIAG-ADV] "
				+ diagAdvKill(server, level, sp, new ItemStack(CLEAVER), "cleaver(实验)"));
			System.out.println("[ZLW-DIAG-ADV] afterCleaver=" + advDone(server, sp, "cleaver_boxer"));
			System.out.println("[ZLW-DIAG-ADV] done");
		});

		// 临时诊断（-Dzlw.diag.spear=true）：对比末地钠矛与原版铁矛的耐久/堆叠/长矛标签/最终伤害
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!Boolean.getBoolean("zlw.diag.spear") || diagSpearRan || server.getTickCount() < 45) {
				return;
			}
			var players = server.getPlayerList().getPlayers();
			if (players.isEmpty()) {
				return;
			}
			diagSpearRan = true;
			ServerPlayer sp = players.get(0);
			double base = sp.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
			double ironBonus = mainHandAttackDamage(new ItemStack(Items.IRON_SPEAR));
			double sodiumBonus = mainHandAttackDamage(new ItemStack(ENDER_SODIUM_SPEAR));
			System.out.println("[ZLW-DIAG-SPEAR] iron " + spearReport(Items.IRON_SPEAR, new ItemStack(Items.IRON_SPEAR)));
			System.out.println("[ZLW-DIAG-SPEAR] sodium " + spearReport(ENDER_SODIUM_SPEAR, new ItemStack(ENDER_SODIUM_SPEAR)));
			System.out.println("[ZLW-DIAG-SPEAR] javelin " + spearReport(ENDER_SODIUM_JAVELIN, new ItemStack(ENDER_SODIUM_JAVELIN)));
			System.out.println("[ZLW-DIAG-SPEAR] ironJavelin " + spearReport(JAVELINS[3], new ItemStack(JAVELINS[3])));
			System.out.println("[ZLW-DIAG-SPEAR] throwDamage iron=" + ((JavelinItem)JAVELINS[3]).getThrowDamage()
				+ " sodium=" + ((JavelinItem)ENDER_SODIUM_JAVELIN).getThrowDamage());
			System.out.println("[ZLW-DIAG-SPEAR] base=" + base + " ironTotal=" + (base + ironBonus)
				+ " sodiumTotal=" + (base + sodiumBonus)
				+ " ratio=" + ((base + sodiumBonus) / (base + ironBonus))
				+ " javelinTotal=" + (base + mainHandAttackDamage(new ItemStack(ENDER_SODIUM_JAVELIN))));
			sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ENDER_SODIUM_JAVELIN));
			sp.setXRot(0.0F);
			sp.setYRot(0.0F);
			System.out.println("[ZLW-DIAG-SPEAR] done");
		});

		// 临时诊断（-Dzlw.diag.throw=true）：投一把末地钠标枪打僵尸，核对命中扣 1 点耐久；
		// 同时在玩家正前方钉一把标枪，供客户端截图看飞行模型贴图
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!Boolean.getBoolean("zlw.diag.throw")) {
				return;
			}
			int t = server.getTickCount();
			if (t == 45) {
				var players = server.getPlayerList().getPlayers();
				if (players.isEmpty()) {
					return;
				}
				ServerPlayer sp = players.get(0);
				ServerLevel level = server.overworld();
				net.minecraft.world.entity.monster.zombie.Zombie z = net.minecraft.world.entity.EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
				if (z == null) {
					return;
				}
				z.setPos(sp.getX(), sp.getY(), sp.getZ() + 6.0D);
				z.setNoAi(true);
				z.setPersistenceRequired();
				level.addFreshEntity(z);
				diagThrowTarget = z;
				JavelinProjectile jp = new JavelinProjectile(level, sp,
					new ItemStack(ENDER_SODIUM_JAVELIN), 6.0D, 6.0D, 0);
				jp.setPos(sp.getX(), sp.getY() + 1.2D, sp.getZ() + 1.5D);
				jp.setDeltaMovement(0.0D, 0.0D, 6.0D);
				level.addFreshEntity(jp);
				diagThrowJavelin = jp;
				JavelinProjectile show = new JavelinProjectile(level, sp,
					new ItemStack(ENDER_SODIUM_JAVELIN), 1.0D, 6.0D, 0);
				show.setPos(sp.getX() + 2.0D, sp.getY() + 0.9D, sp.getZ() + 2.5D);
				show.forceStuck(90.0F, 0.0F);
				level.addFreshEntity(show);
				System.out.println("[ZLW-DIAG-THROW] spawned耐久=" + jp.getItem().getDamageValue()
					+ "/" + jp.getItem().getMaxDamage());
			}
			if (t >= 50 && t <= 80 && t % 5 == 0) {
				System.out.println("[ZLW-DIAG-THROW] t=" + t
					+ " targetHealth=" + (diagThrowTarget == null ? -1.0F : diagThrowTarget.getHealth())
					+ " javelinAlive=" + (diagThrowJavelin != null && !diagThrowJavelin.isRemoved())
					+ " durability=" + (diagThrowJavelin == null ? -1 : diagThrowJavelin.getItem().getDamageValue()));
			}
		});

		// 临时诊断（-Dzlw.diag.bagclick=true 才生效）：只摆场子，右键由客户端真实 gameMode.useItemOn 发起
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!Boolean.getBoolean("zlw.diag.bagclick")) {
				return;
			}
			int t = server.getTickCount();
			for (ServerLevel level : server.getAllLevels()) {
				for (ServerPlayer sp : level.players()) {
					switch (t) {
						case 40 -> {
							sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
							sp.teleportTo(sp.getX(), sp.getY(), sp.getZ());
							sp.setYRot(0.0F);
							sp.setXRot(0.0F);
							BlockPos feet = sp.blockPosition();
							for (int dx = -2; dx <= 2; dx++) {
								for (int dz = -1; dz <= 1; dz++) {
									level.setBlockAndUpdate(feet.offset(dx, -1, dz), Blocks.STONE.defaultBlockState());
								}
							}
							level.setBlockAndUpdate(feet.offset(2, 0, 2), Blocks.LAVA.defaultBlockState());
							level.setBlockAndUpdate(feet.offset(-2, 0, 2), Blocks.WATER.defaultBlockState());
							sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(SEALED_BAG, 16));
							System.out.println("[ZLW-DIAG-BAG] click t40 setup, hand=" + sp.getMainHandItem());
						}
						case 47 -> System.out.println("[ZLW-DIAG-BAG] click t47 after lava click: hand="
							+ sp.getMainHandItem() + " lavaBags=" + bagCount(sp, LAVA_SEALED_BAG)
							+ " emptyBags=" + bagCount(sp, SEALED_BAG));
						case 51 -> System.out.println("[ZLW-DIAG-BAG] click t51 after water click: hand="
							+ sp.getMainHandItem() + " waterBags=" + bagCount(sp, WATER_SEALED_BAG)
							+ " emptyBags=" + bagCount(sp, SEALED_BAG));
						case 56 -> System.out.println("[ZLW-DIAG-BAG] click done");
						default -> {
						}
					}
				}
			}
		});

		// 临时诊断（-Dzlw.diag.bag=true 才生效）：封闭袋"装岩浆/装水/装空气 → 扔出去落地生成方块"全链路自测
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!Boolean.getBoolean("zlw.diag.bag") || Boolean.getBoolean("zlw.diag.bagclick")) {
				return;
			}
			int t = server.getTickCount();
			for (ServerLevel level : server.getAllLevels()) {
				for (ServerPlayer sp : level.players()) {
					switch (t) {
						case 40 -> {
							sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
							sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(
								net.minecraft.world.effect.MobEffects.NIGHT_VISION, 3600, 0, false, false));
							// 每次都在高空清出一块干净场地，免得上一次测试留下的岩浆/水搅局
							BlockPos base = new BlockPos((int) Math.floor(sp.getX()), 140, (int) Math.floor(sp.getZ()));
							for (int dx = -5; dx <= 5; dx++) {
								for (int dy = -2; dy <= 6; dy++) {
									for (int dz = -4; dz <= 9; dz++) {
										level.setBlockAndUpdate(base.offset(dx, dy, dz), Blocks.AIR.defaultBlockState());
									}
								}
							}
							sp.teleportTo(base.getX() + 0.5, 140.0, base.getZ() + 0.5);
							sp.setYRot(0.0F);  // 朝 +Z
							sp.setXRot(0.0F);
							BlockPos feet = base;
							// 脚下铺石头，正前方 5 格砌一堵 3×3 石墙当靶子
							for (int dx = -2; dx <= 2; dx++) {
								for (int dz = -1; dz <= 1; dz++) {
									level.setBlockAndUpdate(feet.offset(dx, -1, dz), Blocks.STONE.defaultBlockState());
								}
							}
							for (int dx = -1; dx <= 1; dx++) {
								for (int dy = 0; dy <= 2; dy++) {
									level.setBlockAndUpdate(feet.offset(dx, dy, 5), Blocks.STONE.defaultBlockState());
								}
							}
							// 一处岩浆源、一处水源（都带一格空气在上面，方便右键）
							level.setBlockAndUpdate(feet.offset(2, 0, 2), Blocks.LAVA.defaultBlockState());
							level.setBlockAndUpdate(feet.offset(-2, 0, 2), Blocks.WATER.defaultBlockState());
							sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,
								new ItemStack(SEALED_BAG, 5));
							System.out.println("[ZLW-DIAG-BAG] t40 setup done, hand=" + sp.getMainHandItem()
								+ " coalFuel=" + new ItemStack(Items.COAL).get(DataComponents.COOKING_FUEL)
								+ " lavaBagFuel=" + new ItemStack(LAVA_SEALED_BAG).get(DataComponents.COOKING_FUEL)
								+ " stackSize=" + new ItemStack(SEALED_BAG).getMaxStackSize());
						}
						case 45 -> {
							// 右键岩浆源：空袋 → 岩浆袋（手里还有 5 个，应该扣 1 个并把岩浆袋塞进背包）
							BlockPos lavaPos = sp.blockPosition().offset(2, 0, 2);
							bagUseOn(sp, level, lavaPos);
							System.out.println("[ZLW-DIAG-BAG] t45 lava fill: hand=" + sp.getMainHandItem()
								+ " invLavaBags=" + bagCount(sp, LAVA_SEALED_BAG)
								+ " block=" + level.getBlockState(lavaPos).getBlock()
								+ " fluid=" + level.getFluidState(lavaPos));
						}
						case 50 -> {
							BlockPos waterPos = sp.blockPosition().offset(-2, 0, 2);
							sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(SEALED_BAG));
							bagUseOn(sp, level, waterPos);
							System.out.println("[ZLW-DIAG-BAG] t50 water fill: hand=" + sp.getMainHandItem()
								+ " invWaterBags=" + bagCount(sp, WATER_SEALED_BAG));
						}
						case 55 -> {
							// 右键空气（抬头看天）：空袋 → 空气袋
							sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(SEALED_BAG));
							sp.setXRot(-90.0F);
							SEALED_BAG.use(level, sp, net.minecraft.world.InteractionHand.MAIN_HAND);
							sp.setXRot(0.0F);
							sp.setYRot(0.0F);
							System.out.println("[ZLW-DIAG-BAG] t55 air fill: hand=" + sp.getMainHandItem()
								+ " invAirBags=" + bagCount(sp, AIR_SEALED_BAG));
						}
						case 56 -> {
							// 生存模式整堆 16 个装空气：手上应该还剩 15 个空袋，背包多 1 个空气袋
							sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
							sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(SEALED_BAG, 16));
							int before = bagCount(sp, AIR_SEALED_BAG);
							sp.setXRot(-90.0F);
							SEALED_BAG.use(level, sp, net.minecraft.world.InteractionHand.MAIN_HAND);
							sp.setXRot(0.0F);
							System.out.println("[ZLW-DIAG-BAG] t56 survival stack air: hand=" + sp.getMainHandItem()
								+ " airBags " + before + " -> " + bagCount(sp, AIR_SEALED_BAG)
								+ " emptyBags=" + bagCount(sp, SEALED_BAG));
						}
						case 57 -> {
							// 创造模式整堆 16 个装空气：手上 16 个不能少，背包再给 1 个空气袋
							sp.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
							sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(SEALED_BAG, 16));
							int before = bagCount(sp, AIR_SEALED_BAG);
							sp.setXRot(-90.0F);
							SEALED_BAG.use(level, sp, net.minecraft.world.InteractionHand.MAIN_HAND);
							sp.setXRot(0.0F);
							System.out.println("[ZLW-DIAG-BAG] t57 creative stack air: hand=" + sp.getMainHandItem()
								+ " airBags " + before + " -> " + bagCount(sp, AIR_SEALED_BAG)
								+ " emptyBags=" + bagCount(sp, SEALED_BAG));
							sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
						}
						case 58 -> {
							// 流动岩浆（非源）也要能装
							BlockPos flowLava = sp.blockPosition().offset(2, 0, 1);
							level.setBlockAndUpdate(flowLava, Blocks.LAVA.defaultBlockState()
								.setValue(net.minecraft.world.level.block.LiquidBlock.LEVEL, 2));
							sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(SEALED_BAG));
							bagUseOn(sp, level, flowLava);
							System.out.println("[ZLW-DIAG-BAG] t58 flowing lava fill: hand=" + sp.getMainHandItem());
						}
						case 59 -> {
							// 流动水（非源）也要能装
							BlockPos flowWater = sp.blockPosition().offset(-2, 0, 1);
							level.setBlockAndUpdate(flowWater, Blocks.WATER.defaultBlockState()
								.setValue(net.minecraft.world.level.block.LiquidBlock.LEVEL, 2));
							sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(SEALED_BAG));
							bagUseOn(sp, level, flowWater);
							System.out.println("[ZLW-DIAG-BAG] t59 flowing water fill: hand=" + sp.getMainHandItem());
						}
						case 62 -> {
							// 视线对准岩浆（模拟玩家"看着岩浆湖"右键，游戏给的是 MISS / 石头块）
							BlockPos lavaPos = sp.blockPosition().offset(2, 0, 3);
							level.setBlockAndUpdate(lavaPos, Blocks.LAVA.defaultBlockState());
							aimAt(sp, lavaPos);
							sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(SEALED_BAG));
							SEALED_BAG.use(level, sp, net.minecraft.world.InteractionHand.MAIN_HAND);
							System.out.println("[ZLW-DIAG-BAG] t62 look-at-lava fill: hand=" + sp.getMainHandItem()
								+ " lavaPos=" + lavaPos + " fluid=" + level.getFluidState(lavaPos)
								+ " rot=" + sp.getXRot() + "/" + sp.getYRot());
						}
						case 63 -> {
							BlockPos waterPos = sp.blockPosition().offset(-2, 0, 3);
							level.setBlockAndUpdate(waterPos, Blocks.WATER.defaultBlockState());
							aimAt(sp, waterPos);
							sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(SEALED_BAG));
							SEALED_BAG.use(level, sp, net.minecraft.world.InteractionHand.MAIN_HAND);
							System.out.println("[ZLW-DIAG-BAG] t63 look-at-water fill: hand=" + sp.getMainHandItem());
							sp.setXRot(0.0F);
							sp.setYRot(0.0F);
						}
						case 64 -> {
							// 视线对着天空：仍然要装空气（不能因为射线逻辑被挡住）
							sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(SEALED_BAG));
							sp.setXRot(-90.0F);
							SEALED_BAG.use(level, sp, net.minecraft.world.InteractionHand.MAIN_HAND);
							sp.setXRot(0.0F);
							System.out.println("[ZLW-DIAG-BAG] t64 look-at-sky fill: hand=" + sp.getMainHandItem());
						}
						case 65 -> {
							// 手指着石头墙：必须是"没反应"，既不装空气也不能变成别的东西
							aimAt(sp, sp.blockPosition().offset(0, -1, 0));
							sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(SEALED_BAG, 3));
							SEALED_BAG.use(level, sp, net.minecraft.world.InteractionHand.MAIN_HAND);
							sp.setXRot(0.0F);
							sp.setYRot(0.0F);
							System.out.println("[ZLW-DIAG-BAG] t65 look-at-stone: hand=" + sp.getMainHandItem());
						}
						case 60 -> {
							// 扔岩浆袋：朝正前方石墙
							sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(LAVA_SEALED_BAG));
							sp.setYRot(0.0F);
							sp.setXRot(0.0F);
							LAVA_SEALED_BAG.use(level, sp, net.minecraft.world.InteractionHand.MAIN_HAND);
							System.out.println("[ZLW-DIAG-BAG] t60 lava bag thrown: hand=" + sp.getMainHandItem()
								+ " flyingBags=" + level.getEntitiesOfClass(BagProjectile.class,
									sp.getBoundingBox().inflate(30.0), e -> true).size()
								+ " lavaNearby=" + countFluid(level, sp.blockPosition(), Fluids.LAVA)
								+ " waterNearby=" + countFluid(level, sp.blockPosition(), Fluids.WATER));
						}
						case 90 -> {
							System.out.println("[ZLW-DIAG-BAG] t90 after lava throw: lavaNearby="
								+ countFluid(level, sp.blockPosition(), Fluids.LAVA)
								+ " flyingBags=" + level.getEntitiesOfClass(BagProjectile.class,
									sp.getBoundingBox().inflate(30.0), e -> true).size());
						}
						case 100 -> {
							// 扔水袋
							sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(WATER_SEALED_BAG));
							sp.setYRot(0.0F);
							sp.setXRot(0.0F);
							WATER_SEALED_BAG.use(level, sp, net.minecraft.world.InteractionHand.MAIN_HAND);
							System.out.println("[ZLW-DIAG-BAG] t100 water bag thrown: waterNearby="
								+ countFluid(level, sp.blockPosition(), Fluids.WATER));
						}
						case 130 -> {
							System.out.println("[ZLW-DIAG-BAG] t130 after water throw: waterNearby="
								+ countFluid(level, sp.blockPosition(), Fluids.WATER)
								+ " lavaNearby=" + countFluid(level, sp.blockPosition(), Fluids.LAVA));
						}
						case 140 -> {
							// 扔空气袋：应该直接多出一个旋风弹
							sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(AIR_SEALED_BAG));
							sp.setYRot(0.0F);
							sp.setXRot(0.0F);
							int before = level.getEntitiesOfClass(
								net.minecraft.world.entity.projectile.hurtingprojectile.windcharge.WindCharge.class,
								sp.getBoundingBox().inflate(40.0), e -> true).size();
							AIR_SEALED_BAG.use(level, sp, net.minecraft.world.InteractionHand.MAIN_HAND);
							int after = level.getEntitiesOfClass(
								net.minecraft.world.entity.projectile.hurtingprojectile.windcharge.WindCharge.class,
								sp.getBoundingBox().inflate(40.0), e -> true).size();
							System.out.println("[ZLW-DIAG-BAG] t140 air bag: windCharges " + before + " -> " + after
								+ " hand=" + sp.getMainHandItem());
						}
						case 150 -> {
							// 熔炉燃料：岩浆袋塞燃料槽、生牛肉塞输入槽，看它能不能点着并真的把肉烧熟
							BlockPos fpos = sp.blockPosition().offset(3, 0, 1);
							level.setBlockAndUpdate(fpos, Blocks.FURNACE.defaultBlockState());
							if (level.getBlockEntity(fpos) instanceof net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity furnace) {
								furnace.setItem(0, new ItemStack(Items.BEEF));
								furnace.setItem(1, new ItemStack(LAVA_SEALED_BAG));
								System.out.println("[ZLW-DIAG-BAG] t150 furnace loaded, fuelSlot=" + furnace.getItem(1));
							}
						}
						case 155 -> {
							BlockPos fpos = sp.blockPosition().offset(3, 0, 1);
							boolean lit = level.getBlockState(fpos).getBlock() instanceof net.minecraft.world.level.block.FurnaceBlock
								&& level.getBlockState(fpos).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT);
							if (level.getBlockEntity(fpos) instanceof net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity furnace) {
								System.out.println("[ZLW-DIAG-BAG] t155 furnace lit=" + lit
									+ " fuelSlot=" + furnace.getItem(1) + " input=" + furnace.getItem(0));
							}
						}
						case 360 -> {
							BlockPos fpos = sp.blockPosition().offset(3, 0, 1);
							boolean lit = level.getBlockState(fpos).getBlock() instanceof net.minecraft.world.level.block.FurnaceBlock
								&& level.getBlockState(fpos).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT);
							if (level.getBlockEntity(fpos) instanceof net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity furnace) {
								System.out.println("[ZLW-DIAG-BAG] t360 furnace cooked, lit=" + lit
									+ " output=" + furnace.getItem(2) + " fuelSlot=" + furnace.getItem(1));
							}
						}
						case 370 -> System.out.println("[ZLW-DIAG-BAG] done");
						default -> {
						}
					}
				}
			}
		});

		// 村庄智慧铁傀儡保底：26.3 原版只在村民"刚睡醒的一小段时间内"才尝试生成铁傀儡，		// 白天进村庄几乎等不到（普通铁傀儡也一样）。这里每 30 秒扫一次玩家附近的村庄：
		// 附近村民 >= 3 且 64 格内没有智慧铁傀儡时，按原版方式（SpawnUtil.trySpawnMob + LEGACY_IRON_GOLEM）补生成一只。
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 600 != 0) {
				return;
			}
			int attempts = 0;
			for (ServerLevel level : server.getAllLevels()) {
				if (ArenaWorlds.isArena(level)) {
					continue;
				}
				for (ServerPlayer sp : level.players()) {
					BlockPos center = sp.blockPosition();
					AABB area = new AABB(center.getX() - 48.0, center.getY() - 32.0, center.getZ() - 48.0,
						center.getX() + 48.0, center.getY() + 32.0, center.getZ() + 48.0);
					List<Villager> villagers = level.getEntitiesOfClass(Villager.class, area, Villager::isAlive);
					if (villagers.size() < 3) {
						continue;
					}
					AABB noGolemArea = new AABB(center.getX() - 64.0, center.getY() - 40.0, center.getZ() - 64.0,
						center.getX() + 64.0, center.getY() + 40.0, center.getZ() + 64.0);
					if (!level.getEntitiesOfClass(WisdomIronGolem.class, noGolemArea, WisdomIronGolem::isAlive).isEmpty()) {
						continue;
					}
					for (Villager villager : villagers) {
						if (attempts >= 3) {
							break;
						}
						attempts++;
						if (SpawnUtil.trySpawnMob(WISDOM_IRON_GOLEM, EntitySpawnReason.MOB_SUMMONED, level,
								villager.blockPosition(), 6, 4, 6, SpawnUtil.Strategy.LEGACY_IRON_GOLEM, false).isPresent()) {
							break;
						}
					}
				}
			}
		});

		// 自测：-Dzlw.diag.cook=true —— 定位真实生成的「废弃的餐厅」，核对结构方块、箱子、
		// 刷怪笼，再生成厨师苦力怕量伤害/爆炸免疫/挥刀动画
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!Boolean.getBoolean("zlw.diag.cook")) {
				return;
			}
			try {
				ServerLevel level = server.overworld();
				int t = server.getTickCount();
				ServerPlayer sp = server.getPlayerList().getPlayers().isEmpty()
					? null : server.getPlayerList().getPlayers().get(0);

				if (t == 20) {
					var reg = server.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
					var holder = reg.getOrThrow(net.minecraft.resources.ResourceKey.create(
						net.minecraft.core.registries.Registries.STRUCTURE, id("restaurant")));
					var set = net.minecraft.core.HolderSet.direct(java.util.List.of(holder));
					BlockPos found = level.findNearestMapStructure(set, new BlockPos(0, 64, 0), 200, false);
					System.out.println("[ZLW-DIAG-COOK] locate nearest restaurant=" + found);
					if (found != null) {
						diagCookCenter = found;
						net.minecraft.commands.CommandSourceStack cs =
							server.createCommandSourceStack().withSuppressedOutput();
						server.getCommands().performPrefixedCommand(cs,
							"forceload add " + (found.getX() - 32) + " " + (found.getZ() - 32) + " "
								+ (found.getX() + 32) + " " + (found.getZ() + 32));
						server.getCommands().performPrefixedCommand(cs, "time set noon");
						server.getCommands().performPrefixedCommand(cs, "weather clear");
						if (sp != null) {
							sp.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
							int surf = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,
								found.getX(), found.getZ() + 20);
							sp.teleportTo(found.getX() + 0.5D, surf + 8.0D, found.getZ() + 20.5D);
							sp.setYRot(180.0F);
							sp.setXRot(22.0F);
							System.out.println("[ZLW-DIAG-COOK] camera above structure surfY=" + surf);
						}
					}
				}

				if (t == 30 && diagCookCenter != null) {
					BlockPos c = diagCookCenter;
					int spawners = 0;
					int chests = 0;
					int planks = 0;
					int cobble = 0;
					java.util.List<BlockPos> foundPositions = new java.util.ArrayList<>();
					for (int dx = -18; dx <= 18; dx++) {
						for (int dz = -18; dz <= 18; dz++) {
							for (int dy = -40; dy <= 90; dy++) {
								var st = level.getBlockState(new BlockPos(c.getX() + dx, c.getY() + dy, c.getZ() + dz));
								if (st.is(net.minecraft.world.level.block.Blocks.SPAWNER)) {
									spawners++;
									foundPositions.add(new BlockPos(c.getX() + dx, c.getY() + dy, c.getZ() + dz));
								} else if (st.is(net.minecraft.world.level.block.Blocks.CHEST)) {
									chests++;
									diagCookChest = new BlockPos(c.getX() + dx, c.getY() + dy, c.getZ() + dz);
									foundPositions.add(new BlockPos(c.getX() + dx, c.getY() + dy, c.getZ() + dz));
								} else if (st.is(net.minecraft.world.level.block.Blocks.OAK_PLANKS)) {
									planks++;
								} else if (st.is(net.minecraft.world.level.block.Blocks.COBBLESTONE)) {
									cobble++;
								}
							}
						}
					}
					System.out.println("[ZLW-DIAG-COOK] scan around " + c + ": planks=" + planks
						+ " cobble=" + cobble + " chests=" + chests + " spawners=" + spawners);
					int hmin = Integer.MAX_VALUE;
					int hmax = Integer.MIN_VALUE;
					StringBuilder hb = new StringBuilder();
					for (int dz = -9; dz <= 9; dz++) {
						hb.append("\n[ZLW-DIAG-COOK] h z=").append(c.getZ() + dz).append(": ");
						for (int dx = -9; dx <= 9; dx++) {
							int h = level.getHeight(
								net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,
								c.getX() + dx, c.getZ() + dz);
							hmin = Math.min(hmin, h);
							hmax = Math.max(hmax, h);
							hb.append(h).append(' ');
						}
					}
					System.out.println(hb);
					for (int dx = -9; dx <= 9; dx += 3) {
						BlockPos q = new BlockPos(c.getX() + dx, 0, c.getZ() + 3);
						int qh = level.getHeight(
							net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,
							q.getX(), q.getZ());
						var sq = level.getBlockState(new BlockPos(q.getX(), qh - 1, q.getZ()));
						System.out.println("[ZLW-DIAG-COOK] top x=" + q.getX() + " z=" + q.getZ()
							+ " h=" + qh + " block=" + sq.getBlock());
					}
					System.out.println("[ZLW-DIAG-COOK] surface hmin=" + hmin + " hmax=" + hmax
						+ " ridge=" + level.getHeight(
							net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,
							c.getX(), c.getZ()));
					for (BlockPos p2 : foundPositions) {
						var be = level.getBlockEntity(p2);
						String info = be == null ? "null" : be.getClass().getSimpleName();
						if (be instanceof net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity rbe) {
							info += " loot=" + rbe.getLootTable();
						}
						if (be instanceof net.minecraft.world.level.block.entity.SpawnerBlockEntity sbe) {
							String tag = sbe.getUpdateTag(server.registryAccess()).toString();
							info += " tag=" + tag.substring(0, Math.min(150, tag.length()));
						}
						System.out.println("[ZLW-DIAG-COOK]   " + p2 + " " + info);
					}
				}

				// 模型体检：每 tick 把怪物朝向锁死，免得它扭头看镜头
				if (MODEL_ONLY && diagCookMob != null) {
					diagCookMob.setYRot(0.0F);
					diagCookMob.setYHeadRot(0.0F);
					diagCookMob.setYBodyRot(0.0F);
				}

				if (t == 40 && sp != null) {
					BlockPos base = new BlockPos(diagCookCenter == null ? 0 : diagCookCenter.getX(),
						64, diagCookCenter == null ? 0 : diagCookCenter.getZ() + 16);
					int surf = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,
						base.getX(), base.getZ());
					int by = surf;
					BlockPos at = new BlockPos(base.getX(), by, base.getZ());

					net.minecraft.world.entity.monster.zombie.Zombie dummy =
						new net.minecraft.world.entity.monster.zombie.Zombie(
							net.minecraft.world.entity.EntityTypes.ZOMBIE, level);
					dummy.setPos(at.getX() + 0.5D, by + 1.0D, at.getZ() + 0.5D);
					dummy.setNoAi(true);
					dummy.setPersistenceRequired();
					dummy.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD,
						new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.LEATHER_HELMET));
					dummy.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH)
						.setBaseValue(100.0D);
					dummy.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR).setBaseValue(0.0D);
					dummy.setHealth(100.0F);
					level.addFreshEntity(dummy);
					diagCookDummy = dummy;

					CookCreeper mob = new CookCreeper(COOK_CREEPER, level);
					mob.setPos(at.getX() + 0.5D, by + 1.0D, at.getZ() - 2.5D);
					mob.setPersistenceRequired();
					level.addFreshEntity(mob);
					diagCookMob = mob;
					System.out.println("[ZLW-DIAG-COOK] spawn at " + at + " health=" + mob.getHealth() + "/"
						+ mob.getMaxHealth() + " attackAttr=" + mob.getAttributeValue(
							net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)
						+ " speedAttr=" + mob.getAttributeValue(
							net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED));

					float hpBefore = dummy.getHealth();
					boolean hit = mob.doHurtTarget(level, dummy);
					System.out.println("[ZLW-DIAG-COOK] melee hit=" + hit + " hp " + hpBefore + " -> "
						+ dummy.getHealth() + " side=" + mob.getAttackSide() + " ticks=" + mob.getAttackTicks());
					dummy.setHealth(100.0F);

					float hp2 = mob.getHealth();
					boolean explosionAccepted = mob.hurtServer(level,
						level.damageSources().explosion(null, null), 20.0F);
					System.out.println("[ZLW-DIAG-COOK] explosion accepted=" + explosionAccepted
						+ " hp=" + mob.getHealth() + " (before " + hp2 + ")");
					mob.setHealth(mob.getMaxHealth());
					mob.hurtTime = 0;
					mob.setDeltaMovement(0.0D, 0.0D, 0.0D);
					mob.getNavigation().stop();

					if (MODEL_ONLY) {
						mob.setNoAi(true);
						net.minecraft.core.BlockPos stage = new net.minecraft.core.BlockPos(
							(int) Math.floor(mob.getX()), 120, (int) Math.floor(mob.getZ()));
						for (int dx = -5; dx <= 5; dx++) {
							for (int dz = -5; dz <= 5; dz++) {
								for (int dy = 0; dy <= 3; dy++) {
									level.setBlockAndUpdate(stage.offset(dx, dy, dz), Blocks.AIR.defaultBlockState());
								}
								level.setBlockAndUpdate(stage.offset(dx, -1, dz), Blocks.STONE.defaultBlockState());
							}
						}
						mob.teleportTo(stage.getX() + 0.5D, 120.0D, stage.getZ() + 0.5D);
						if (diagCookDummy != null) {
							diagCookDummy.teleportTo(stage.getX() + 40.0D, 64.0D, stage.getZ() + 0.5D);
							diagCookDummy.setYRot(0.0F);
						}
						System.out.println("[ZLW-DIAG-COOK] dummy moved beside stage");
						// 旁边放一只原版苦力怕当参照物，比大小/腿长/头身比例
						var ref = net.minecraft.world.entity.EntityTypes.CREEPER.create(
							level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
						if (ref != null) {
							ref.setPos(stage.getX() - 2.2D, 120.0D, stage.getZ() + 0.5D);
							ref.setYRot(0.0F);
							ref.setYHeadRot(0.0F);
							ref.setNoAi(true);
							ref.setPersistenceRequired();
							level.addFreshEntity(ref);
						}
						sp.teleportTo(stage.getX() + 0.5D, 123.0D, stage.getZ() + 8.0D);
						System.out.println("[ZLW-DIAG-COOK] model stage at " + stage);
					}
				}

				// 持续挥刀（不伤害本体，红闪不会干扰截图）
				if (t > 40 && t < 130 && diagCookMob != null && diagCookDummy != null && t % 6 == 0) {
					diagCookDummy.setHealth(100.0F);
					diagCookMob.doHurtTarget(level, diagCookDummy);
					diagCookMob.setHealth(diagCookMob.getMaxHealth());
					diagCookMob.hurtTime = 0;
					if (t % 30 == 0) {
						System.out.println("[ZLW-DIAG-COOK] swing t=" + t
							+ " side=" + diagCookMob.getAttackSide()
							+ " ticks=" + diagCookMob.getAttackTicks()
							+ " dummyHp=" + diagCookDummy.getHealth());
					}
				}

				// 相机退到 7 格外，从斜前方拍外观
				if (t >= 60 && t < 260 && sp != null && diagCookMob != null && t % 20 == 0) {
					int angIdx = (t - 60) / 20;
					double angRad = Math.toRadians(angIdx * 45.0D);
					sp.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
					sp.teleportTo(diagCookMob.getX() + Math.sin(angRad) * 5.2D, diagCookMob.getY() + 2.0D,
						diagCookMob.getZ() + Math.cos(angRad) * 5.2D);
					sp.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,
						diagCookMob.position().add(0.0D, 0.8D, 0.0D));
					System.out.println("[ZLW-DIAG-COOK] camera angle=" + (angIdx * 45));
				}

				// 站到门外，从地面高度正面看餐厅（+z 面有门）
				if (t == 90 && sp != null && diagCookCenter != null && !MODEL_ONLY) {
					BlockPos c = diagCookCenter;
					int hmax = Integer.MIN_VALUE;
					for (int dx = -9; dx <= 9; dx++) {
						for (int dz = -9; dz <= 9; dz++) {
							hmax = Math.max(hmax, level.getHeight(
								net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,
								c.getX() + dx, c.getZ() + dz));
						}
					}
					sp.teleportTo(c.getX() + 0.5D, hmax + 3.0D, c.getZ() + 15.5D);
					sp.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,
						new net.minecraft.world.phys.Vec3(c.getX() + 0.5D, hmax - 2.0D, c.getZ() + 5.0D));
					System.out.println("[ZLW-DIAG-COOK] camera outside restaurant hmax=" + hmax);
				}

				// 进到屋里，对着厨房台面和箱子拍一张内部实景
				if (t == 110 && sp != null && diagCookChest != null && !MODEL_ONLY) {
					BlockPos ch = diagCookChest;
					sp.teleportTo(ch.getX() - 4.5D, ch.getY() + 2.2D, ch.getZ() + 3.5D);
					sp.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,
						new net.minecraft.world.phys.Vec3(ch.getX() + 0.5D, ch.getY() + 0.5D, ch.getZ() + 0.5D));
					System.out.println("[ZLW-DIAG-COOK] camera interior at chest " + ch);
				}

				// 开箱战利品：连开 3 张 loot 表，直接看掉落物和数量
				if (t == 150 && sp != null && !MODEL_ONLY) {
					net.minecraft.commands.CommandSourceStack cs = server.createCommandSourceStack().withSuppressedOutput();
					String who = sp.getName().getString();
					server.getCommands().performPrefixedCommand(cs, "clear " + who);
					for (int i = 0; i < 3; i++) {
						server.getCommands().performPrefixedCommand(cs,
							"loot give " + who + " loot zaluanwuzhang:chests/restaurant");
					}
					var inv = sp.getInventory();
					StringBuilder sb = new StringBuilder("[ZLW-DIAG-COOK] loot rolls:");
					for (int i = 0; i < inv.getContainerSize(); i++) {
						net.minecraft.world.item.ItemStack st = inv.getItem(i);
						if (!st.isEmpty()) {
							sb.append(' ').append(st.getItem()).append("x").append(st.getCount());
						}
					}
					System.out.println(sb);
				}

				// 生存模式手持菜刀砍靶子：验证 12 点伤害 + 手持贴图
				if (t == 170 && sp != null && diagCookDummy != null && !MODEL_ONLY) {
					sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
					var inv2 = sp.getInventory();
					inv2.clearContent();
					net.minecraft.world.item.ItemStack stack = new net.minecraft.world.item.ItemStack(CLEAVER);
					inv2.setItem(0, stack);
					inv2.setSelectedSlot(0);
					System.out.println("[ZLW-DIAG-COOK] cleaver maxDamage=" + stack.getMaxDamage());
					sp.teleportTo(diagCookDummy.getX() + 1.2D, diagCookDummy.getY(), diagCookDummy.getZ() + 0.5D);
					sp.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, diagCookDummy.position());
					diagCookDummy.setHealth(100.0F);
					System.out.println("[ZLW-DIAG-COOK] cleaver ready, dummy hp=" + diagCookDummy.getHealth());
				}

				// 等挥刀冷却攒满再砍，量真实伤害
				if (t == 184 && sp != null && diagCookDummy != null && !MODEL_ONLY) {
					float before = diagCookDummy.getHealth();
					sp.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, diagCookDummy.position());
					sp.attack(diagCookDummy);
					System.out.println("[ZLW-DIAG-COOK] cleaver hit hp " + before + " -> " + diagCookDummy.getHealth());
					diagCookDummy.setHealth(100.0F);
				}

				// 刷怪蛋：手持图标 + 真右键刷一只出来
				if (t == 192 && sp != null && !MODEL_ONLY) {
					sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
					var inv = sp.getInventory();
					inv.clearContent();
					net.minecraft.world.item.ItemStack egg = new net.minecraft.world.item.ItemStack(COOK_CREEPER_SPAWN_EGG);
					inv.setItem(0, egg);
					inv.setSelectedSlot(0);
					var ed = egg.get(net.minecraft.core.component.DataComponents.ENTITY_DATA);
					System.out.println("[ZLW-DIAG-COOK] egg=" + COOK_CREEPER_SPAWN_EGG.getDescriptionId()
						+ " entityData=" + (ed == null ? "null" : ed.toString()));
					int before = level.getEntitiesOfClass(CookCreeper.class, sp.getBoundingBox().inflate(12.0D)).size();
					net.minecraft.core.BlockPos below = sp.blockPosition().below();
					net.minecraft.world.phys.BlockHitResult hit = new net.minecraft.world.phys.BlockHitResult(
						new net.minecraft.world.phys.Vec3(below.getX() + 0.5D, below.getY() + 1.0D, below.getZ() + 0.5D),
						net.minecraft.core.Direction.UP, below, false);
					net.minecraft.world.item.context.UseOnContext ctx = new net.minecraft.world.item.context.UseOnContext(
						sp, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
					var res = egg.useOn(ctx);
					int after = level.getEntitiesOfClass(CookCreeper.class, sp.getBoundingBox().inflate(12.0D)).size();
					System.out.println("[ZLW-DIAG-COOK] egg useOn consumes=" + res.consumesAction()
						+ " cook creepers " + before + " -> " + after);
				}

				if (t == 100 && diagCookCenter != null) {
					java.util.List<CookCreeper> list = level.getEntitiesOfClass(CookCreeper.class,
						new net.minecraft.world.phys.AABB(
							diagCookCenter.getX() - 20, diagCookCenter.getY() - 6, diagCookCenter.getZ() - 20,
							diagCookCenter.getX() + 20, diagCookCenter.getY() + 10, diagCookCenter.getZ() + 20));
					System.out.println("[ZLW-DIAG-COOK] cook creepers near restaurant=" + list.size());
					System.out.println("[ZLW-DIAG-COOK] done");
				}
			} catch (Throwable err) {
				System.out.println("[ZLW-DIAG-COOK] ERROR " + err);
				err.printStackTrace();
			}
		});

		// 属性注册（fabric-api；离线自测环境无 fabric-api 时跳过）
		try {
			FabricDefaultAttributeRegistry.register(WISDOM_IRON_GOLEM, IronGolem.createAttributes());
			// 无名之僵：僵尸基础属性；26.3 的 Builder.add 是"覆盖默认值"，所以直接写目标值
			// 血量 30，速度 0.35（原版僵尸 0.23，跑得更快）
			FabricDefaultAttributeRegistry.register(NAMELESS_ZOMBIE, Zombie.createAttributes()
				.add(Attributes.MOVEMENT_SPEED, 0.35)
				.add(Attributes.MAX_HEALTH, 30.0));
			// 疯狂史莱姆：必须显式包含 MAX_HEALTH —— cubemob.Slime 的 setSize 会读取它，
			// 缺失会 NPE 崩服（Slime.createMobAttributes() 继承链上没有该属性，曾经因此崩服）
			FabricDefaultAttributeRegistry.register(CRAZY_SLIME, Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 20.0)
				.add(Attributes.MOVEMENT_SPEED, 0.2));
			// 拳击手骷髅：骷髅基础属性上覆盖 —— 出拳伤害 7、血量 30、移动速度 0.30、追踪范围 24
			// （AbstractSkeleton.createAttributes 已含 MAX_HEALTH/移动速度/攻击伤害，这里是覆盖值）
			FabricDefaultAttributeRegistry.register(BOXER_SKELETON, Skeleton.createAttributes()
				.add(Attributes.ATTACK_DAMAGE, 7.0)
				.add(Attributes.MAX_HEALTH, 30.0)
				.add(Attributes.MOVEMENT_SPEED, 0.30)
				.add(Attributes.FOLLOW_RANGE, 24.0));
			// 狂暴铁傀儡：铁傀儡基础属性上覆盖 —— 血量 300、攻击 25、追踪 32 格
			FabricDefaultAttributeRegistry.register(BERSERK_IRON_GOLEM, IronGolem.createAttributes()
				.add(Attributes.MAX_HEALTH, BerserkIronGolem.MAX_HP)
				.add(Attributes.ATTACK_DAMAGE, BerserkIronGolem.SMASH_DAMAGE)
				.add(Attributes.FOLLOW_RANGE, 32.0));
			// 厨师苦力怕：血量 30、近战 12 点、移速 0.27
			FabricDefaultAttributeRegistry.register(COOK_CREEPER, CookCreeper.createCookCreeperAttributes());
		} catch (Throwable ignored) {
			// fabric-api 缺失时静默跳过（仅离线自测场景）
		}

		// 自然刷新：两个生物在主世界生物群系按 MONSTER 生成
		// （无名之僵 weight 5 组 1-2 只；疯狂史莱姆 weight 10 组 1-2 只，但只在沼泽/史莱姆区块生成）
		try {
			BiomeModifications.addSpawn(BiomeSelectors.foundInOverworld(), MobCategory.MONSTER, NAMELESS_ZOMBIE, 5, 1, 2);
			BiomeModifications.addSpawn(BiomeSelectors.foundInOverworld(), MobCategory.MONSTER, CRAZY_SLIME, 10, 1, 2);
			// 末地钠矿石：只在末地生物群系的地下层（zaluanwuzhang:ender_sodium_ore 放置特征）生成
			BiomeModifications.addFeature(
				BiomeSelectors.foundInTheEnd(),
				net.minecraft.world.level.levelgen.GenerationStep.Decoration.UNDERGROUND_ORES,
				ResourceKey.create(Registries.PLACED_FEATURE, id("ender_sodium_ore")));
			// 疯狂史莱姆的生成位置：沿用原版史莱姆规则 —— 沼泽群系（y 50-70）或任意群系里的"史莱姆区块"（地下）。
			// 26.3 的 SpawnPlacements.register 是 private static，通过 mixin invoker 调用。
			com.zaluanwuzhang.mixin.SpawnPlacementsInvoker.zaluanwzh_register(CRAZY_SLIME,
				net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND,
				net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
				(entityType, lvl, reason, pos, rnd) -> net.minecraft.world.entity.monster.cubemob.Slime
					.checkSlimeSpawnRules((EntityType<net.minecraft.world.entity.monster.cubemob.Slime>)
						(EntityType<?>) entityType, lvl, reason, pos, rnd));
			// 厨师苦力怕是「废弃的餐厅」专属怪：不进任何生物群系的自然生成表，
			// 只由餐厅结构里那两个刷怪笼产出，所以野外、村庄、别的结构里永远不会自己冒出来。
			// 下面这条 SpawnPlacements 谓词是第二道保险：万一有其它途径触发自然生成，
			// 位置不在餐厅结构片段内也会被拒绝。
			com.zaluanwuzhang.mixin.SpawnPlacementsInvoker.zaluanwzh_register(COOK_CREEPER,
				net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND,
				net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
				(entityType, lvl, reason, pos, rnd) -> isInsideRestaurant(lvl, pos));
		} catch (Throwable ignored) {
			// fabric-api 缺失时静默跳过（仅离线自测场景）
		}

		// 加入创造模式标签页：拳套/刺拳 -> "战斗"；刷怪蛋 -> "刷怪蛋"分类。
		// try-catch：离线自测环境（RunInit）没有 fabric-api，跳过不影响物品注册验证；
		// 游戏内 fabric-api 必定存在，正常注册。
		try {
			CreativeModeTabEvents.modifyOutputEvent(COMBAT_TAB).register(output -> {
				output.accept(new ItemStack(KNUCKLES));
				output.accept(new ItemStack(SPIKED_KNUCKLES));
				output.accept(new ItemStack(BIO_FIREWORK));
				output.accept(new ItemStack(FLAME_HOOK));
				output.accept(new ItemStack(LIGHT_HAMMER));
				output.accept(new ItemStack(BOTTLED_FIREWORK));
				output.accept(new ItemStack(PAUSE_CLOCK));
				output.accept(new ItemStack(HATE_STICK));
				output.accept(new ItemStack(STICKY_TNT));
				output.accept(new ItemStack(BOTTLED_TNT));
				output.accept(new ItemStack(BOTTLED_UNDERWATER_TNT));
				output.accept(new ItemStack(UNDERWATER_TNT_ITEM));
				output.accept(new ItemStack(BOOMERANG_ITEM));
				output.accept(new ItemStack(LAPIS_FLAME_SPEAR));
				for (Item javelin : JAVELINS) {
					output.accept(new ItemStack(javelin));
				}
				output.accept(new ItemStack(KNIFE));
				output.accept(new ItemStack(CLEAVER));
				output.accept(new ItemStack(PEACH_SWORD));
				output.accept(new ItemStack(ENDER_SODIUM_SWORD));
				output.accept(new ItemStack(ENDER_SODIUM_SPEAR));
				output.accept(new ItemStack(ENDER_SODIUM_JAVELIN));
				output.accept(new ItemStack(SLIME_SHIELD));
				output.accept(hotKnifeStack());
			});
			// 封闭袋（四种）归"工具与实用物品"
			CreativeModeTabEvents.modifyOutputEvent(TOOLS_TAB).register(output -> {
				output.accept(new ItemStack(SEALED_BAG));
				output.accept(new ItemStack(LAVA_SEALED_BAG));
				output.accept(new ItemStack(WATER_SEALED_BAG));
				output.accept(new ItemStack(AIR_SEALED_BAG));
				output.accept(new ItemStack(SAW));
				output.accept(new ItemStack(ENDER_SODIUM_PICKAXE));
				output.accept(new ItemStack(ENDER_SODIUM_SHOVEL));
				output.accept(new ItemStack(ENDER_SODIUM_AXE));
				output.accept(new ItemStack(ENDER_SODIUM_HOE));
			});
			// 地刺属于"功能方块"；水下TNT归"战斗用品"与"红石方块"
			CreativeModeTabEvents.modifyOutputEvent(FUNCTIONAL_BLOCKS_TAB).register(output -> {
				output.accept(new ItemStack(SPIKE_ITEM));
			});
			CreativeModeTabEvents.modifyOutputEvent(REDSTONE_TAB).register(output -> {
				output.accept(new ItemStack(UNDERWATER_TNT_ITEM));
			});
			// 末地钠矿石归"自然方块"，末地钠归"原材料"
			CreativeModeTabEvents.modifyOutputEvent(NATURAL_TAB).register(output -> {
				output.accept(new ItemStack(ENDER_SODIUM_ORE_ITEM));
			});
			CreativeModeTabEvents.modifyOutputEvent(INGREDIENTS_TAB).register(output -> {
				output.accept(new ItemStack(ENDER_SODIUM));
			});
			// 喷壶属于"食物与饮品"（药水那一栏）
			CreativeModeTabEvents.modifyOutputEvent(FOOD_TAB).register(output -> {
				output.accept(sprayerStack(net.minecraft.world.item.alchemy.Potions.WATER));
				output.accept(sprayerStack(net.minecraft.world.item.alchemy.Potions.HEALING));
				output.accept(sprayerStack(net.minecraft.world.item.alchemy.Potions.STRONG_HEALING));
				output.accept(sprayerStack(net.minecraft.world.item.alchemy.Potions.SWIFTNESS));
				output.accept(sprayerStack(net.minecraft.world.item.alchemy.Potions.STRENGTH));
				output.accept(sprayerStack(net.minecraft.world.item.alchemy.Potions.FIRE_RESISTANCE));
				output.accept(sprayerStack(net.minecraft.world.item.alchemy.Potions.POISON));
				output.accept(sprayerStack(net.minecraft.world.item.alchemy.Potions.REGENERATION));
			});
			CreativeModeTabEvents.modifyOutputEvent(SPAWN_EGGS_TAB).register(output -> {
				output.accept(new ItemStack(WISDOM_GOLEM_SPAWN_EGG));
				output.accept(new ItemStack(NAMELESS_ZOMBIE_SPAWN_EGG));
				output.accept(new ItemStack(CRAZY_SLIME_SPAWN_EGG));
				output.accept(new ItemStack(BOXER_SKELETON_SPAWN_EGG));
				output.accept(new ItemStack(BERSERK_IRON_GOLEM_SPAWN_EGG));
				output.accept(new ItemStack(COOK_CREEPER_SPAWN_EGG));
			});
		} catch (Throwable ignored) {
			// fabric-api 缺失时静默跳过（仅离线自测场景）
		}
	}

	/** 诊断用：物品的耐久/堆叠/长矛标签/全部组件的文本摘要。 */
	private static String spearReport(Item item, ItemStack st) {
		return item.getDescriptionId() + " dur=" + st.getMaxDamage() + " stack=" + st.getMaxStackSize()
			+ " spearsTag=" + st.is(net.minecraft.tags.ItemTags.SPEARS)
			+ " components=" + item.components();
	}

	/** 诊断用：物品主手 ATTACK_DAMAGE 的附加值（不含玩家基础攻击力）。 */
	private static double mainHandAttackDamage(ItemStack st) {
		double[] sum = {0.0D};
		var mods = st.get(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS);
		if (mods != null) {
			mods.forEach(net.minecraft.world.entity.EquipmentSlot.MAINHAND, (attr, mod) -> {
				if (attr.value() == net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE.value()
						&& mod.operation() == net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE) {
					sum[0] += mod.amount();
				}
			});
		}
		return sum[0];
	}

	/** 诊断用：某个成就是否已被该玩家完成。 */
	private static boolean advDone(net.minecraft.server.MinecraftServer server, ServerPlayer sp, String name) {
		var holder = server.getAdvancements().get(id(name));
		return holder != null && sp.getAdvancements().getOrStartProgress(holder).isDone();
	}

	/** 诊断用：生成一只拳击手骷髅，让玩家拿着指定武器砍死它。 */
	private static String diagAdvKill(net.minecraft.server.MinecraftServer server, ServerLevel level,
			ServerPlayer sp, ItemStack weapon, String tag) {
		BoxerSkeleton bs = BOXER_SKELETON.create(level, EntitySpawnReason.COMMAND);
		if (bs == null) {
			return tag + " spawn=null";
		}
		BlockPos p = sp.blockPosition().offset(3, 0, 0);
		bs.setPos(p.getX() + 0.5D, p.getY(), p.getZ() + 0.5D);
		bs.setNoAi(true);
		bs.setPersistenceRequired();
		level.addFreshEntity(bs);
		sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, weapon);
		bs.hurt(level.damageSources().playerAttack(sp), 1000.0F);
		return tag + " weapon=" + weapon.getItem() + " dead=" + bs.isDeadOrDying();
	}

	/** 判断某个生成位置是否落在「废弃的餐厅」的结构片段内（厨师苦力怕只在这种地方刷）。 */
	private static boolean isInsideRestaurant(net.minecraft.world.level.LevelAccessor level,
			net.minecraft.core.BlockPos pos) {
		if (!(level instanceof net.minecraft.server.level.ServerLevel server)) {
			return false;
		}
		ResourceKey<net.minecraft.world.level.levelgen.structure.Structure> key =
			ResourceKey.create(Registries.STRUCTURE, id("restaurant"));
		return server.structureManager().getStructureWithPieceAt(pos,
			holder -> holder.unwrapKey().map(k -> k.equals(key)).orElse(false)) != null;
	}

	/** 拳套/刺拳共用的物品：攻击伤害、攻击速度、可附魔（enchantable=10）、不可堆叠、有限耐久。 */
	private static Item makeItem(String path, double attackDamage, double attackSpeed, int durability) {
		return new Item(makeProperties(path, attackDamage, attackSpeed, durability));
	}

	private static Item.Properties makeProperties(String path, double attackDamage, double attackSpeed, int durability) {
		return makeProperties(path, attackDamage, attackSpeed, durability, 0.0);
	}

	/** 带攻击距离加成的版本（矛类武器：attackRangeBonus>0 时增加 ENTITY_INTERACTION_RANGE）。 */
	private static Item.Properties makeProperties(String path, double attackDamage, double attackSpeed, int durability, double attackRangeBonus) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id(path));
		return new Item.Properties()
			.setId(key)
			.attributes(weaponModifiers(path, attackDamage, attackSpeed, attackRangeBonus))
			.enchantable(10)
			.durability(durability);
	}

	private static ItemAttributeModifiers weaponModifiers(double attackDamage, double attackSpeed) {
		return weaponModifiers("knuckles", attackDamage, attackSpeed, 0.0);
	}

	private static ItemAttributeModifiers weaponModifiers(String path, double attackDamage, double attackSpeed, double attackRangeBonus) {
		ItemAttributeModifiers.Builder builder = ItemAttributeModifiers.builder()
			.add(
				Attributes.ATTACK_DAMAGE,
				new AttributeModifier(id(path + "_damage"), attackDamage, AttributeModifier.Operation.ADD_VALUE),
				EquipmentSlotGroup.MAINHAND
			)
			.add(
				Attributes.ATTACK_SPEED,
				new AttributeModifier(id(path + "_speed"), attackSpeed, AttributeModifier.Operation.ADD_VALUE),
				EquipmentSlotGroup.MAINHAND
			);
		if (attackRangeBonus > 0.0) {
			builder.add(
				Attributes.ENTITY_INTERACTION_RANGE,
				new AttributeModifier(id(path + "_range"), attackRangeBonus, AttributeModifier.Operation.ADD_VALUE),
				EquipmentSlotGroup.MAINHAND
			);
		}
		return builder.build();
	}

	/** 拳套：2.0 攻击伤害、0.4 秒攻击速度、59 耐久、可附魔。耐久条永远可见。 */
	public static class KnucklesItem extends Item {
		public KnucklesItem(Item.Properties properties) {
			super(properties);
		}

		@Override
		public boolean isBarVisible(ItemStack stack) {
			return true;
		}

		@Override
		public void hurtEnemy(ItemStack stack, LivingEntity mob, LivingEntity attacker) {
			// 攻击生物扣 1 点耐久；耐久耗尽按原版武器规则销毁
			stack.hurtAndBreak(1, attacker, EquipmentSlot.MAINHAND);
		}
	}

	/**
	 * 刺拳：耐久耗尽（damage >= maxDamage）时自动变成拳套。
	 * hurtEnemy 自己扣耐久，打满最后一点时在背包原位替换成新拳套
	 * （不用 hurtAndBreak，避免原版"耐久用尽销毁"先把物品清掉）；
	 * inventoryTick 作为安全网兜底。
	 */
	public static class SpikedKnucklesItem extends Item {
		public SpikedKnucklesItem(Item.Properties properties) {
			super(properties);
		}

		@Override
		public boolean isBarVisible(ItemStack stack) {
			return true;
		}

		@Override
		public void hurtEnemy(ItemStack stack, LivingEntity mob, LivingEntity attacker) {
			stack.setDamageValue(stack.getDamageValue() + 1);
			if (stack.getDamageValue() >= stack.getMaxDamage() && attacker instanceof ServerPlayer player) {
				replaceWithKnuckles(player, stack);
			}
		}

		@Override
		public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, EquipmentSlot slot) {
			if (stack.getDamageValue() >= stack.getMaxDamage() && owner instanceof ServerPlayer player) {
				replaceWithKnuckles(player, stack);
			}
		}

		private static void replaceWithKnuckles(ServerPlayer player, ItemStack stack) {
			Inventory inv = player.getInventory();
			for (int i = 0; i < inv.getContainerSize(); i++) {
				if (inv.getItem(i) == stack) {
					inv.setItem(i, new ItemStack(ZaluanwuzhangMod.KNUCKLES));
					return;
				}
			}
			// 兜底：找不到原位时直接消耗（背包满等异常场景）
			stack.shrink(1);
		}
	}

	private static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	/**
	 * 注册一种封闭袋。fuelTicks &gt; 0 时挂上 COOKING_FUEL（熔炉燃料属性），
	 * 燃烧时间按 tick 记：烧 1 个物品要 200 tick。
	 */
	private static Item registerSealedBag(String name, SealedBagItem.Kind kind, int fuelTicks) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id(name));
		Item.Properties props = new Item.Properties()
			.setId(key)
			.stacksTo(SealedBagItem.STACK_SIZE);
		if (fuelTicks > 0) {
			props = props.component(DataComponents.COOKING_FUEL, new CookingFuel(
				new ResolvableInt.Constant(fuelTicks),
				new ResolvableFloat.Constant(1.0F)));
		}
		Item item = new SealedBagItem(props, kind);
		Registry.register(BuiltInRegistries.ITEM, key, item);
		return item;
	}

	/** 诊断用：对着某个方块位置模拟一次右键（UseOnContext 需要 BlockHitResult）。 */
	private static void bagUseOn(ServerPlayer sp, ServerLevel level, BlockPos pos) {
		net.minecraft.world.phys.BlockHitResult hit = new net.minecraft.world.phys.BlockHitResult(
			new net.minecraft.world.phys.Vec3(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5),
			net.minecraft.core.Direction.UP, pos, false);
		sp.getMainHandItem().useOn(new net.minecraft.world.item.context.UseOnContext(
			sp, net.minecraft.world.InteractionHand.MAIN_HAND, hit));
	}

	/** 诊断用：按合成格摆一遍，返回配方管理器真正给出的产物（能顺带确认没被别的配方抢走）。 */
	private static String diagCraft(net.minecraft.server.MinecraftServer server, ServerLevel level,
			int w, int h, java.util.List<ItemStack> grid, String label) {
		net.minecraft.world.item.crafting.CraftingInput in =
			net.minecraft.world.item.crafting.CraftingInput.of(w, h, grid);
		java.util.Optional<net.minecraft.world.item.crafting.RecipeHolder<
			net.minecraft.world.item.crafting.CraftingRecipe>> holder = server.getRecipeManager()
			.getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, in, level);
		if (holder.isEmpty()) {
			return label + "=NONE";
		}
		ItemStack out = holder.get().value().assemble(in);
		return label + "=" + BuiltInRegistries.ITEM.getKey(out.getItem()) + "x" + out.getCount();
	}

	/** 诊断用：把玩家的视线转到某个方块上（模拟"看着岩浆湖"右键）。 */

	/** 诊断用：对着某个方块锯一次并打印结果。 */
	private static void sawOn(ServerPlayer sp, ServerLevel level, BlockPos pos, String label) {
		net.minecraft.world.phys.BlockHitResult hit = new net.minecraft.world.phys.BlockHitResult(
			new net.minecraft.world.phys.Vec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5),
			net.minecraft.core.Direction.UP, pos, false);
		net.minecraft.world.InteractionResult r = sp.getMainHandItem().useOn(
			new net.minecraft.world.item.context.UseOnContext(
				sp, net.minecraft.world.InteractionHand.MAIN_HAND, hit));
		System.out.println("[ZLW-DIAG-SAW] cut " + label + " result=" + r);
	}

	/** 诊断用：数玩家周围地上的掉落物（ItemEntity）里某个物品的总数量。 */
	private static int countDrops(ServerLevel level, ServerPlayer sp, Item item) {
		int total = 0;
		for (net.minecraft.world.entity.item.ItemEntity drop : level.getEntitiesOfClass(
				net.minecraft.world.entity.item.ItemEntity.class, sp.getBoundingBox().inflate(8.0), e -> true)) {
			if (drop.getItem().getItem() == item) {
				total += drop.getItem().getCount();
			}
		}
		return total;
	}

	/** 诊断用：数背包里某个物品的总数量。 */
	private static int countItem(ServerPlayer sp, Item item) {
		int total = 0;
		for (int i = 0; i < sp.getInventory().getContainerSize(); i++) {
			ItemStack stack = sp.getInventory().getItem(i);
			if (stack.getItem() == item) {
				total += stack.getCount();
			}
		}
		return total;
	}

	private static void aimAt(ServerPlayer sp, BlockPos target) {
		net.minecraft.world.phys.Vec3 eye = sp.getEyePosition();
		net.minecraft.world.phys.Vec3 to = net.minecraft.world.phys.Vec3.atCenterOf(target).subtract(eye).normalize();
		sp.setYRot((float) Math.toDegrees(Math.atan2(-to.x, to.z)));
		sp.setXRot((float) Math.toDegrees(-Math.asin(to.y)));
	}

	/** 诊断用：数背包（含主手）里某种袋子的总数量。 */
	private static int bagCount(ServerPlayer sp, Item item) {
		int total = 0;
		for (int i = 0; i < sp.getInventory().getContainerSize(); i++) {
			ItemStack stack = sp.getInventory().getItem(i);
			if (stack.getItem() == item) {
				total += stack.getCount();
			}
		}
		return total;
	}

	/** 诊断用：数玩家周围一小片区域里的某种流体源方块。 */
	private static int countFluid(ServerLevel level, BlockPos center,
			net.minecraft.world.level.material.FlowingFluid fluid) {
		int total = 0;
		for (int dx = -6; dx <= 6; dx++) {
			for (int dy = -3; dy <= 4; dy++) {
				for (int dz = -2; dz <= 9; dz++) {
					if (level.getFluidState(center.offset(dx, dy, dz)).isSourceOfType(fluid)) {
						total++;
					}
				}
			}
		}
		return total;
	}
}

