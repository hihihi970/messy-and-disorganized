package com.zaluanwuzhang;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

/**
 * 回旋镖渲染器（平面贴图版）。
 *
 * 造型是一块 16x16 texel、厚度 1 texel 的薄板（BoomerangModel），north/south 两面贴
 * 16x16 的回旋镖图案，侧面 UV 完全透明（entityCutout 会丢像素），所以看上去就是一张平面贴图。
 *
 * 姿态是「平放 + 绕竖直轴自旋」：薄板先放平成水平面（绕 X 轴 90°），再整体绕世界 Y 轴自旋，
 * 从旁边看是一条随转速收放窄边，从上方/正面看是完整 V 形 —— 真实回旋镖飞行时的样子。
 */
public class BoomerangEntityRenderer extends EntityRenderer<BoomerangProjectile, BoomerangRenderState> {
	private static final Identifier TEXTURE =
		Identifier.fromNamespaceAndPath(ZaluanwuzhangMod.MOD_ID, "textures/entity/boomerang_flat.png");
	/** 平面薄板的整体缩放（1.0 = 1 格宽）。 */
	private static final float SCALE = 1.35F;
	/** 自旋速度：每 tick 转 60°，约 6 tick 一圈。 */
	private static final float SPIN_PER_TICK = 60.0F;
	private final BoomerangModel model = BoomerangModel.INSTANCE;

	public BoomerangEntityRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public BoomerangRenderState createRenderState() {
		return new BoomerangRenderState();
	}

	@Override
	public void extractRenderState(BoomerangProjectile entity, BoomerangRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.age = entity.tickCount + partialTicks;
	}

	@Override
	public void submit(BoomerangRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		poseStack.pushPose();
		// 注意 PoseStack 是左乘链：先写的在最外层。顺序 = 上移 -> 绕世界 Y 自旋 -> 放平 -> 缩放
		poseStack.translate(0.0D, 0.2D, 0.0D);
		poseStack.rotateDegrees(Axis.YP, state.age * SPIN_PER_TICK);   // 绕竖直轴自旋
		poseStack.rotateDegrees(Axis.XP, 90.0F);                      // 把竖直薄板放平成水平面
		poseStack.scale(SCALE, SCALE, SCALE);
		// 最后一个参数是 outlineColor：传 state.outlineColor（原版写法），不能传 -1，
		// 否则会走 entity_outline 管线，在 Iris 光影下缺 program 报错、整只模型不绘制。
		collector.submitModel(this.model, state, poseStack, TEXTURE,
			state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
		poseStack.popPose();
		// 基类 submit：处理受击红闪/名字牌等通用表现
		super.submit(state, poseStack, collector, camera);
	}
}
