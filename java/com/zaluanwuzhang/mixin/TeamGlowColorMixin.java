package com.zaluanwuzhang.mixin;

import com.zaluanwuzhang.ZaluanwuzhangMod;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 红/蓝阵营发光颜色：
 * 被仇恨棒标记的生物（TEAM_ATTACHMENT 同步 attachment：1=红，2=蓝）开启发光轮廓时，
 * 轮廓颜色由 getTeamColor 决定——这里覆写成红/蓝，而不是默认白色。
 * attachment 用 syncWith 配置同步到客户端（fabric data-attachment-api），客户端可读。
 */
@Mixin(Entity.class)
public abstract class TeamGlowColorMixin {
	@Inject(method = "getTeamColor", at = @At("HEAD"), cancellable = true)
	private void zaluanwuzhang$teamGlowColor(CallbackInfoReturnable<Integer> cir) {
		Integer team = ((AttachmentTarget) this).getAttached(ZaluanwuzhangMod.TEAM_ATTACHMENT);
		if (team != null && team == 1) {
			System.out.println("[ZLW-GLOW] red team color injected for " + ((Entity)(Object)this).getType());
			cir.setReturnValue(0xFFFF5555); // 红
		} else if (team != null && team == 2) {
			System.out.println("[ZLW-GLOW] blue team color injected for " + ((Entity)(Object)this).getType());
			cir.setReturnValue(0xFF55AAFF); // 蓝
		}
	}
}
