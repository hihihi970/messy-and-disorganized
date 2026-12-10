package com.zaluanwuzhang.mixin;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.advancements.AdvancementNode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 成就页版图固定顺序：
 * 原版把每个节点的子成就存进无序哈希集合，加上资源是并行加载的，
 * 于是同一层里谁在上面谁在下面每启动一次都可能变一遍（版图看起来"乱跳"）。
 * 这里让本模组的节点按成就 id 字母稳定排序，版图每次启动都一致。
 * 原版和其他模组的页签保持原样不动。
 */
@Mixin(AdvancementNode.class)
public abstract class AdvancementOrderMixin {
	@Inject(method = "children", at = @At("RETURN"), cancellable = true)
	private void zaluanwuzhang$stableChildren(CallbackInfoReturnable<Iterable<AdvancementNode>> cir) {
		Iterable<AdvancementNode> raw = cir.getReturnValue();
		if (raw == null) {
			return;
		}
		List<AdvancementNode> list = new ArrayList<>();
		boolean ours = true;
		for (AdvancementNode node : raw) {
			list.add(node);
			if (!"zaluanwuzhang".equals(node.holder().id().getNamespace())) {
				ours = false;
			}
		}
		if (!ours || list.size() < 2) {
			return;
		}
		list.sort((a, b) -> {
			int ra = com.zaluanwuzhang.AchievementOrder.rank(a.holder().id());
			int rb = com.zaluanwuzhang.AchievementOrder.rank(b.holder().id());
			if (ra != rb) {
				return Integer.compare(ra, rb);
			}
			return a.holder().id().getPath().compareTo(b.holder().id().getPath());
		});
		cir.setReturnValue(list);
	}
}
