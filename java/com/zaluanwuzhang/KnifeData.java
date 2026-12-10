package com.zaluanwuzhang;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.storage.TagValueOutput;

/**
 * 小刀里"插着的生物"的存取。
 * 存的是这只生物自己的完整数据（血量、装备、名字、驯服状态……都带着），
 * 所以放出来 / 甩出去的是原来那只，不是同类的新个体。
 */
public final class KnifeData {
	/** 完整实体数据。 */
	private static final String KEY_NBT = "CapturedEntity";
	/** 旧格式：只有种类 id，读的时候兼容一下。 */
	private static final String KEY_ID = "CapturedId";

	private KnifeData() {
	}

	/** 刀里插着的生物种类；用于物品栏里画模型。空刀返回 null。 */
	public static EntityType<?> getCaptured(ItemStack stack) {
		CompoundTag tag = getCapturedNbt(stack);
		if (tag == null) {
			return null;
		}
		String id = tag.getString("id").orElse("");
		if (id.isEmpty()) {
			return null;
		}
		try {
			return BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.parse(id)).orElse(null);
		} catch (Exception e) {
			return null;
		}
	}

	/** 刀里插着的生物完整数据；空刀返回 null。 */
	public static CompoundTag getCapturedNbt(ItemStack stack) {
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		if (data == null) {
			return null;
		}
		CompoundTag root = data.copyTag();
		CompoundTag nbt = root.getCompound(KEY_NBT).orElse(null);
		if (nbt != null) {
			return nbt;
		}
		String legacy = root.getString(KEY_ID).orElse("");
		if (!legacy.isEmpty()) {
			CompoundTag migrated = new CompoundTag();
			migrated.putString("id", legacy);
			return migrated;
		}
		return null;
	}

	public static boolean isCaptured(ItemStack stack) {
		return getCapturedNbt(stack) != null;
	}

	/** 把一只生物整个存进刀里。 */
	public static void setCaptured(ItemStack stack, Entity entity) {
		CompoundTag entityTag = snapshot(entity);
		CompoundTag root = new CompoundTag();
		root.put(KEY_NBT, entityTag);
		CustomData.set(DataComponents.CUSTOM_DATA, stack, root);
	}

	/** 只按种类存（兼容旧调用与诊断）。 */
	public static void setCaptured(ItemStack stack, EntityType<?> type) {
		CompoundTag root = new CompoundTag();
		CompoundTag entityTag = new CompoundTag();
		entityTag.putString("id", BuiltInRegistries.ENTITY_TYPE.getKey(type).toString());
		root.put(KEY_NBT, entityTag);
		CustomData.set(DataComponents.CUSTOM_DATA, stack, root);
	}

	/** 抓一份实体快照：saveWithoutId（26.3 走 ValueOutput）+ 手动补 id。 */
	private static CompoundTag snapshot(Entity entity) {
		TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, entity.registryAccess());
		entity.saveWithoutId(out);
		CompoundTag tag = out.buildResult();
		tag.putString("id", BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString());
		return tag;
	}

	public static void clear(ItemStack stack) {
		// 只清掉"插着的生物"，热度保留（刀还在冷却）
		editRoot(stack, root -> {
			root.remove(KEY_NBT);
			root.remove(KEY_ID);
		});
	}

	// ===== 烧红的小刀：热度与"刀里的生物在燃烧" =====

	/** 热度满格值（每秒减 1，即满格 60 秒冷却完）。 */
	public static final int HEAT_MAX = 60;

	private static final String KEY_HEAT = "Heat";
	/** 原版实体 NBT 里记录剩余燃烧 tick 的键。 */
	private static final String KEY_FIRE = "Fire";

	public static int getHeat(ItemStack stack) {
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		if (data == null) {
			return 0;
		}
		return data.copyTag().getInt(KEY_HEAT).orElse(0);
	}

	public static void setHeat(ItemStack stack, int heat) {
		editRoot(stack, root -> root.putInt(KEY_HEAT, Math.max(0, heat)));
	}

	/** 让刀里那只生物持续燃烧（写进它的 NBT，放出来时自带火）。 */
	public static void markBurning(ItemStack stack, int ticks) {
		editRoot(stack, root -> {
			CompoundTag nbt = root.getCompound(KEY_NBT).orElse(null);
			if (nbt != null) {
				nbt.putShort(KEY_FIRE, (short) ticks);
				root.put(KEY_NBT, nbt);
			}
		});
	}

	/** 刀冷却后，刀里那只生物不再着火。 */
	public static void clearBurning(ItemStack stack) {
		editRoot(stack, root -> {
			CompoundTag nbt = root.getCompound(KEY_NBT).orElse(null);
			if (nbt != null) {
				nbt.remove(KEY_FIRE);
				root.put(KEY_NBT, nbt);
			}
		});
	}

	/** 读-改-写整份自定义数据，保留其它键（比如热度）。 */
	private static void editRoot(ItemStack stack, java.util.function.Consumer<CompoundTag> editor) {
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		CompoundTag root = data == null ? new CompoundTag() : data.copyTag();
		editor.accept(root);
		CustomData.set(DataComponents.CUSTOM_DATA, stack, root);
	}
}
