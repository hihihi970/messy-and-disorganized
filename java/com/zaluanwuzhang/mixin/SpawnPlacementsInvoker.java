package com.zaluanwuzhang.mixin;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnPlacementType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.levelgen.Heightmap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * SpawnPlacements.register 在 26.3 是 private static（外部无法直接调用），
 * 用 @Invoker 把它暴露出来，供疯狂史莱姆注册"只生成在沼泽 / 史莱姆区块"的规则。
 */
@Mixin(SpawnPlacements.class)
public interface SpawnPlacementsInvoker {
	@Invoker("register")
	static <T extends Mob> void zaluanwzh_register(EntityType<T> type, SpawnPlacementType placementType,
			Heightmap.Types heightmap, SpawnPlacements.SpawnPredicate<T> predicate) {
		throw new AssertionError();
	}
}
