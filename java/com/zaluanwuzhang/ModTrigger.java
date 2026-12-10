package com.zaluanwuzhang;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.advancements.triggers.SimpleCriterionTrigger;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

import java.util.Optional;

/**
 * 模组自定义成就触发器（无参数）：json 里只写 trigger id 即可，条件恒成立。
 * 三个实例分别对应：小刀捕获生物、喷壶喷到生物、回旋镖打中后飞回手里。
 */
public class ModTrigger extends SimpleCriterionTrigger<ModTrigger.Instance> {
	/** 恒成立的触发条件。 */
	public record Instance() implements SimpleCriterionTrigger.SimpleInstance {
		public static final Instance INSTANCE = new Instance();
		public static final Codec<Instance> CODEC = MapCodec.unit(INSTANCE).codec();

		@Override
		public Optional<Holder<LootItemCondition>> player() {
			return Optional.empty();
		}
	}

	@Override
	public Codec<Instance> codec() {
		return Instance.CODEC;
	}

	/** 服务端调用：给玩家记一次。 */
	public void fire(ServerPlayer player) {
		super.trigger(player, instance -> true);
	}
}
