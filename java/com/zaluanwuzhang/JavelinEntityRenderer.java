package com.zaluanwuzhang;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

/**
 * 飞行中标枪渲染器（三叉戟同款思路）：
 *  1) 用插值后的 yaw / pitch（实体每 tick 按速度方向设置，客户端收到后再插值）旋转 PoseStack；
 *  2) 画 3D 模型（杆 + 枪头 + 尖 + 尾羽），枪尖始终朝飞行方向；
 *  3) 贴图按标枪材质切换（wooden/stone/... 各一张 32×32 程序化配色图）。
 */
public class JavelinEntityRenderer extends EntityRenderer<JavelinProjectile, JavelinRenderState> {
	private final JavelinModel model = JavelinModel.INSTANCE;

	public JavelinEntityRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public JavelinRenderState createRenderState() {
		return new JavelinRenderState();
	}

	@Override
	public void extractRenderState(JavelinProjectile entity, JavelinRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.yaw = entity.getYRot(partialTicks);
		state.pitch = entity.getXRot(partialTicks);
		// 刚生成的前两 tick 不走插值：否则会从默认朝向（0,0）转过去，看着像"扔出去先朝别处再转正"
		if (entity.tickCount <= 2) {
			state.yaw = entity.getYRot();
			state.pitch = entity.getXRot();
		}
		state.texture = textureFor(entity.getItem());
	}

	/** 插在地上的标枪模型比实体本身长，剔除盒放大 1.5 格（三叉戟同款）。 */
	@Override
	protected AABB getBoundingBoxForCulling(JavelinProjectile entity, float partialTicks) {
		return super.getBoundingBoxForCulling(entity, partialTicks).inflate(1.5);
	}

	@Override
	public void submit(JavelinRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		poseStack.pushPose();
		// 模型沿 +Z：先绕 Y 转到水平朝向，再按俯仰抬起来
		poseStack.rotateDegrees(Axis.YP, state.yaw);
		poseStack.rotateDegrees(Axis.XP, -state.pitch);
		// 最后一个参数是 outlineColor：必须传 state.outlineColor，传 -1 会在 Iris 光影下缺 program
		collector.submitModel(this.model, state, poseStack, state.texture,
			state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
		poseStack.popPose();
		super.submit(state, poseStack, collector, camera);
	}

	/** 按物品 id 找该材质标枪的飞行贴图（wooden_javelin -> wooden_javelin_projectile.png）。 */
	private static Identifier textureFor(ItemStack stack) {
		Identifier itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
		return Identifier.fromNamespaceAndPath(ZaluanwuzhangMod.MOD_ID,
			"textures/entity/" + itemId.getPath() + "_projectile.png");
	}
}
