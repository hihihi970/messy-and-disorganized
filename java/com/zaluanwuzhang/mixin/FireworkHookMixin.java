package com.zaluanwuzhang.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 焰火钩索逻辑（寄生于烟花火箭实体）：
 * - 命中生物：爆炸特效 + 把生物拽向发射者，随即消失；
 * - 命中方块：方块变黑石"灰烬"（不可破坏方块除外），钩索钉在方块上，
 *   之后每 tick 把玩家拉向钩索（钩索实体位置即锚点），拉到位或超时后消失。
 * 只有携带 zaluanwzh_hook 标记的烟花才生效，普通烟花完全不受影响。
 */
@Mixin(FireworkRocketEntity.class)
public abstract class FireworkHookMixin {
	private static boolean isHook(FireworkRocketEntity self) {
		return self.getItem()
			.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
			.copyTag()
			.contains("zaluanwzh_hook");
	}

	@Inject(method = "onHitEntity", at = @At("HEAD"), cancellable = true)
	private void zaluanwzh_hook_hit_entity(EntityHitResult result, CallbackInfo ci) {
		FireworkRocketEntity self = (FireworkRocketEntity) (Object) this;
		if (!isHook(self)) {
			return;
		}
		if (!(self.level() instanceof ServerLevel level)) {
			return;
		}
		ci.cancel();
		Entity target = result.getEntity();
		Entity owner = self.getOwner();
		// 爆炸特效（不破坏方块）
		level.explode(null, self.getX(), self.getY(), self.getZ(), 2.0F, Level.ExplosionInteraction.NONE);
		// 把生物拽向发射者
		if (target instanceof LivingEntity le && owner != null) {
			Vec3 to = owner.position().subtract(le.position()).normalize();
			le.setDeltaMovement(to.x * 2.0, 0.4, to.z * 2.0);
		}
		self.discard();
	}

	@Inject(method = "onHitBlock", at = @At("HEAD"), cancellable = true)
	private void zaluanwzh_hook_hit_block(BlockHitResult result, CallbackInfo ci) {
		FireworkRocketEntity self = (FireworkRocketEntity) (Object) this;
		if (!isHook(self)) {
			return;
		}
		if (!(self.level() instanceof ServerLevel level)) {
			return;
		}
		ci.cancel();
		BlockPos pos = result.getBlockPos();
		BlockState state = level.getBlockState(pos);
		// 不可破坏方块不变灰烬
		Block b = state.getBlock();
		if (b != Blocks.BEDROCK && b != Blocks.BARRIER && b != Blocks.COMMAND_BLOCK
			&& b != Blocks.REPEATING_COMMAND_BLOCK && b != Blocks.CHAIN_COMMAND_BLOCK
			&& b != Blocks.STRUCTURE_BLOCK && b != Blocks.JIGSAW
			&& b != Blocks.END_PORTAL && b != Blocks.END_GATEWAY) {
			level.setBlock(pos, Blocks.BLACKSTONE.defaultBlockState(), 3);
		}
		// 钉在方块上（保持位置，交给 tick 牵引玩家）
		self.setDeltaMovement(Vec3.ZERO);
	}

	@Inject(method = "tick", at = @At("HEAD"))
	private void zaluanwzh_hook_tick(CallbackInfo ci) {
		FireworkRocketEntity self = (FireworkRocketEntity) (Object) this;
		if (!isHook(self)) {
			return;
		}
		if (!(self.level() instanceof ServerLevel level)) {
			return;
		}
		// 飞行中（有速度）不处理
		if (self.getDeltaMovement().lengthSqr() >= 0.0001) {
			return;
		}
		// 已钉住：持续把玩家拉向钩索（实体位置即锚点）
		Entity owner = self.getOwner();
		if (owner instanceof Player player) {
			Vec3 to = self.position().subtract(player.position());
			double dist = to.length();
			if (dist < 1.5 || self.tickCount > 200) {
				self.discard();
				return;
			}
			// 强制位移拉拽（move 不受地面摩擦影响，拉人最可靠）
			Vec3 pull = to.normalize().scale(Math.min(0.45, dist));
			player.move(MoverType.SELF, pull);
			player.setDeltaMovement(pull);
		} else {
			self.discard();
		}
	}
}
