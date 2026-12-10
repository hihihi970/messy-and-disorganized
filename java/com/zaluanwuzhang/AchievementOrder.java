package com.zaluanwuzhang;

import java.util.List;

import net.minecraft.resources.Identifier;

/**
 * 成就页里同一层节点的显示顺序（从上到下）。
 * 想调顺序只改这个列表就行；没列到的成就排在最后，按 id 字母排。
 */
public final class AchievementOrder {
	private static final List<String> ORDER = List.of(
		"boomerang_return",
		"mutual_destruction",
		"throwable_explosive",
		"genius",
		"boxer_duel",
		"cleaver_boxer",
		"knife_capture",
		"saw_kill",
		"slime_fling",
		"spike_step",
		"long_shot",
		"spray_hit");

	private AchievementOrder() {
	}

	public static int rank(Identifier id) {
		if (!"zaluanwuzhang".equals(id.getNamespace())) {
			return Integer.MAX_VALUE;
		}
		int index = ORDER.indexOf(id.getPath());
		return index < 0 ? 1000 : index;
	}
}
