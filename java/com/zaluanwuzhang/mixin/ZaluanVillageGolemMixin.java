package com.zaluanwuzhang.mixin;

import com.zaluanwuzhang.ZaluanwuzhangMod;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.SpawnUtil;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.villager.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 村庄双铁傀儡：Redirect Villager.spawnGolemIfNeeded 里的 SpawnUtil.trySpawnMob 调用。
 * 先尝试生成智慧铁傀儡（先占坑，避免像以前那样普通铁傀儡先占掉唯一空位导致智慧铁傀儡刷不出来），
 * 成功后紧接着再生成一只普通铁傀儡，凑成"一普通一智慧"的村庄双守卫。
 * 若智慧铁傀儡因空间不足失败，则回落到原版行为只生成普通铁傀儡，保证原版体验不被破坏。
 */
@Mixin(Villager.class)
public class ZaluanVillageGolemMixin {
	@Redirect(
		method = "spawnGolemIfNeeded",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/util/SpawnUtil;trySpawnMob(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/entity/EntitySpawnReason;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;IIILnet/minecraft/util/SpawnUtil$Strategy;Z)Ljava/util/Optional;"
		)
	)
	private Optional<Mob> zaluan$spawnWisdomAndNormal(
		EntityType<Mob> type, EntitySpawnReason reason, ServerLevel level, BlockPos pos,
		int a, int b, int c, SpawnUtil.Strategy strategy, boolean d
	) {
		// 先刷智慧铁傀儡
		java.util.Optional<com.zaluanwuzhang.WisdomIronGolem> wisdom = SpawnUtil.trySpawnMob(
			ZaluanwuzhangMod.WISDOM_IRON_GOLEM, reason, level, pos, a, b, c, strategy, d);
		if (wisdom.isPresent()) {
			// 智慧铁傀儡成功 -> 同条件再生成一个普通铁傀儡
			Optional<Mob> normal = SpawnUtil.trySpawnMob(type, reason, level, pos, a, b, c, strategy, d);
			if (normal.isPresent()) {
				return normal;
			}
			// 普通铁傀儡没位置：直接把智慧铁傀儡移除，回落到原版（至少保证村庄里有一个铁傀儡）
			wisdom.get().discard();
		}
		return SpawnUtil.trySpawnMob(type, reason, level, pos, a, b, c, strategy, d);
	}
}
