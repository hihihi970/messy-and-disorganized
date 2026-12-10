package com.zaluanwuzhang;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/**
 * 拳击手骷髅渲染器：用自己写的 10 骨模型（BoxerSkeletonModel），
 * 按状态挑 挂机/走路/拳击/受击/死亡 五套动画。
 * 死亡时不让原版把实体染红，而是播完死亡动画后整体透明度渐隐到 0 再消失。
 */
public class BoxerSkeletonRenderer extends MobRenderer<BoxerSkeleton, BoxerSkeletonRenderState, BoxerSkeletonModel> {
	private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(
		ZaluanwuzhangMod.MOD_ID, "textures/entity/boxer_skeleton_rig.png");

	public BoxerSkeletonRenderer(EntityRendererProvider.Context context) {
		super(context, new BoxerSkeletonModel(), 0.55F);
	}

	@Override
	public BoxerSkeletonRenderState createRenderState() {
		return new BoxerSkeletonRenderState();
	}

	@Override
	public Identifier getTextureLocation(BoxerSkeletonRenderState state) {
		return TEXTURE;
	}

	@Override
	protected void scale(BoxerSkeletonRenderState state, com.mojang.blaze3d.vertex.PoseStack pose) {
		// 临时诊断：为了在截图里看清结构，把模型整体放大（-Dzlw.diag.boxerzoom=true 才生效）
		if (Boolean.getBoolean("zlw.diag.boxerzoom")) {
			pose.scale(2.5F, 2.5F, 2.5F);
		}
	}

	/** 死亡淡出时整体透明度 = fadeAlpha。 */
	@Override
	protected int getModelTint(BoxerSkeletonRenderState state) {
		int a = (int) (state.fadeAlpha * 255.0F);
		if (a >= 255) {
			return -1;
		}
		return (a << 24) | 0xFFFFFF;
	}

	/** 半透明阶段必须换透明渲染类型，否则 alpha 不生效。 */
	@Override
	protected RenderType getRenderType(BoxerSkeletonRenderState state, boolean bodyVisible, boolean translucent, boolean glowing) {
		if (state.fadeAlpha < 0.999F) {
			return RenderTypes.entityTranslucent(this.getTextureLocation(state));
		}
		return super.getRenderType(state, bodyVisible, translucent, glowing);
	}

	@Override
	public void extractRenderState(BoxerSkeleton entity, BoxerSkeletonRenderState state, float partialTick) {
		super.extractRenderState(entity, state, partialTick);
		// 关掉原版死亡红闪：自己用透明度淡出代替
		state.hasRedOverlay = false;
		state.deathTime = 0.0F;
		state.fadeAlpha = entity.fadeAlpha(partialTick);

		float dying = (float) entity.deathTime + partialTick;
		int punch = entity.getPunchTicks();
		if (entity.deathTime > 0) {
			state.animation = 4;
			state.animationTime = dying / 24.0F;
		} else if (entity.getDiagAnim() == 1) {
			state.animation = 1;
			state.animationTime = loopt(entity, 0.625F);
			if (entity.getDiagTime() >= 0F) state.animationTime = entity.getDiagTime();
		} else if (entity.getDiagAnim() == 2) {
			state.animation = 2;
			state.animationTime = loopt(entity, 0.4167F);
			if (entity.getDiagTime() >= 0F) state.animationTime = entity.getDiagTime();
		} else if (entity.getDiagAnim() == 3) {
			state.animation = 3;
			state.animationTime = loopt(entity, 0.375F);
			if (entity.getDiagTime() >= 0F) state.animationTime = entity.getDiagTime();
		} else if (entity.getDiagAnim() >= 0) {
			state.animation = entity.getDiagAnim();
			state.animationTime = 0.22F;
		} else if (punch > 0) {
			state.animation = 2;
			state.animationTime = (10 - punch) / 24.0F;
		} else if (entity.hurtTime > 0) {
			state.animation = 3;
			state.animationTime = (10 - entity.hurtTime) / 24.0F;
		} else if (entity.getWalkSpeed() > 0.03F || state.walkAnimationSpeed > 0.03F) {
			state.animation = 1;
			// 26.3 的 walkAnimationPos 是累计总相位（不是 0~1），必须先取小数部分再当循环相位用，
			// 否则 t 会一路暴涨，动画停在最后一帧（这就是“走路只播一次”的根因）
			float target;
			if (state.walkAnimationPos > 0.001F) {
				target = state.walkAnimationPos - (float) Math.floor(state.walkAnimationPos);
			} else {
				target = entity.getWalkPhase();
			}
			state.walkPhaseSmooth = target;
			state.animationTime = target * 0.625F;
		} else {
			state.animation = 0;
			state.animationTime = state.ageInTicks / 24.0F;
		}
	}

	/** 诊断用：把动画时间按 tick 循环推进，截图才能抓到自己动的中间帧。 */
	private static float loopt(BoxerSkeleton entity, float lengthSeconds) {
		int frames = Math.max(1, (int) (lengthSeconds * 20.0F));
		return (float) (entity.tickCount % frames) / 20.0F;
	}
}
