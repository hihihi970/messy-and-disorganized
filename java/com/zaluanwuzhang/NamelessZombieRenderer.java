package com.zaluanwuzhang;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.entity.ZombieRenderer;
import net.minecraft.client.renderer.entity.state.ZombieRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.monster.zombie.Zombie;

/**
 * 无名之僵渲染器：复用原版僵尸模型（ZombieModel），只换自定义贴图；
 * 支持躲闪动画（身体快速后仰 30°）。
 * 渲染状态用 NamelessZombieRenderState（继承 ZombieRenderState），
 * 通过 instanceof 读取躲闪计时。
 */
public class NamelessZombieRenderer extends ZombieRenderer {
	private static final Identifier TEXTURE =
		Identifier.fromNamespaceAndPath("zaluanwuzhang", "textures/entity/nameless_zombie.png");

	public NamelessZombieRenderer(Context context) {
		super(context);
	}

	@Override
	public ZombieRenderState createRenderState() {
		return new NamelessZombieRenderState();
	}

	@Override
	public void extractRenderState(Zombie entity, ZombieRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		if (state instanceof NamelessZombieRenderState nz && entity instanceof NamelessZombie nzEntity) {
			nz.dodgeAnimTicks = nzEntity.dodgeAnimTicks;
		}
	}

	@Override
	public Identifier getTextureLocation(ZombieRenderState state) {
		return TEXTURE;
	}

	@Override
	protected void setupRotations(ZombieRenderState state, PoseStack poseStack, float bodyRot, float entityScale) {
		super.setupRotations(state, poseStack, bodyRot, entityScale);
		if (state instanceof NamelessZombieRenderState nz && nz.dodgeAnimTicks > 0) {
			poseStack.rotateDegrees(Axis.XP, -30.0F);
		}
	}
}
