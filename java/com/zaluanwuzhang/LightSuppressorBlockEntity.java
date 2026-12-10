package com.zaluanwuzhang;

import net.minecraft.core.BlockPos;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * 禁止光源的方块实体：每秒一次，给周围 12 格内所有生物附加 Darkness（黑暗）效果，
 * 让该区域的照明"失效"。
 */
public class LightSuppressorBlockEntity extends BlockEntity {

	private static final double RADIUS = 12.0;
	private static final int TICK_INTERVAL = 20;

	public LightSuppressorBlockEntity(BlockPos pos, BlockState state) {
		super(ZaluanwuzhangMod.LIGHT_SUPPRESSOR_BE_TYPE, pos, state);
	}

	public void tickServer() {
		if (this.level == null || this.level.isClientSide()) {
			return;
		}
		if (this.level.getGameTime() % TICK_INTERVAL != 0) {
			return;
		}
		Vec3 center = Vec3.atCenterOf(this.worldPosition);
		AABB box = AABB.ofSize(center, RADIUS * 2.0, RADIUS * 2.0, RADIUS * 2.0);
		List<LivingEntity> entities = this.level.getEntitiesOfClass(LivingEntity.class, box);
		for (LivingEntity e : entities) {
			if (!e.hasEffect(MobEffects.DARKNESS)) {
				e.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0));
			}
		}
	}
}
