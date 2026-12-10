package com.zaluanwuzhang.mixin;

import com.zaluanwuzhang.BoxerSkeleton;
import com.zaluanwuzhang.JavelinProjectile;
import com.zaluanwuzhang.ZaluanwuzhangMod;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 击杀归属成就：生物死亡时判断「是谁、用什么杀的」，分别记三条成就。
 *
 *  - 锯子击杀            → 锯子不只能锯木头
 *  - 拳套/刺拳打拳击手骷髅 → 谁才是拳击手
 *  - 标枪 50 格外击杀      → 百步穿肠
 *
 * 挂在 LivingEntity#die 的 HEAD，服务端才结算；伤害来源的 getEntity 是玩家本身，
 * getDirectEntity 对投掷物是那枚标枪实体，所以能区分「近战砍死」和「远程扔死」。
 */
@Mixin(LivingEntity.class)
public class KillCreditMixin {

	@Inject(method = "die", at = @At("HEAD"))
	private void zaluan$awardKillAdvancements(DamageSource source, CallbackInfo ci) {
		LivingEntity self = (LivingEntity) (Object) this;
		if (self.level().isClientSide()) {
			return;
		}
		Entity attacker = source.getEntity();
		if (!(attacker instanceof ServerPlayer sp)) {
			return;
		}

		ItemStack main = sp.getMainHandItem();
		// 锯子击杀
		if (main.getItem() == ZaluanwuzhangMod.SAW) {
			ZaluanwuzhangMod.SAW_KILL.fire(sp);
		}
		// 拳套 / 刺拳 打死拳击手骷髅
		if ((main.getItem() == ZaluanwuzhangMod.KNUCKLES
			|| main.getItem() == ZaluanwuzhangMod.SPIKED_KNUCKLES)
			&& self instanceof BoxerSkeleton) {
			ZaluanwuzhangMod.BOXER_DUEL.fire(sp);
		}
		// 菜刀砍死拳击手骷髅（彩蛋成就「功夫再大也怕菜刀」）
		if (main.getItem() == ZaluanwuzhangMod.CLEAVER
			&& self instanceof BoxerSkeleton) {
			ZaluanwuzhangMod.CLEAVER_BOXER.fire(sp);
		}
		// 标枪从 50 格外命中并击杀
		if (source.getDirectEntity() instanceof JavelinProjectile) {
			if (Math.sqrt(sp.distanceToSqr(self)) >= 50.0D) {
				ZaluanwuzhangMod.LONG_SHOT.fire(sp);
			}
		}
	}
}
