package com.zaluanwuzhang;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.animal.golem.IronGolemModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.IronGolemCrackinessLayer;
import net.minecraft.client.renderer.entity.layers.IronGolemFlowerLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.IronGolemRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Blocks;

/**
 * 智慧铁傀儡渲染器：完全复用铁傀儡的模型（IronGolemModel）、纹理
 * （textures/entity/iron_golem/iron_golem.png）、裂缝层与鲜花层。
 * 额外支持两个自定义动画：
 * - 躲闪：快速向后仰 30°；
 * - 摔倒：向前扑倒 90° 并下沉贴地（倒地 5 秒），起身时渐变回正。
 */
public class WisdomIronGolemRenderer extends MobRenderer<WisdomIronGolem, WisdomIronGolemRenderState, IronGolemModel> {
	public static final BlockDisplayContext BLOCK_DISPLAY_CONTEXT = BlockDisplayContext.create();
	/** 暂用原版铁傀儡纹理，避免 UV 错位；用户按原版底图改好新贴图后再换回。 */
	private static final Identifier GOLEM_LOCATION = Identifier.withDefaultNamespace("textures/entity/iron_golem/iron_golem.png");
	private final BlockModelResolver blockModelResolver;

	@SuppressWarnings("unchecked")
	public WisdomIronGolemRenderer(Context context) {
		super(context, new IronGolemModel(context.bakeLayer(ModelLayers.IRON_GOLEM)), 0.7F);
		this.blockModelResolver = context.getBlockModelResolver();
		// 原版图层类绑定 IronGolemRenderState，这里用父类型视图传入（渲染状态是子类，读取正常）
		RenderLayerParent<IronGolemRenderState, IronGolemModel> parent =
			(RenderLayerParent<IronGolemRenderState, IronGolemModel>) (Object) this;
		this.addLayer((RenderLayer<WisdomIronGolemRenderState, IronGolemModel>) (Object) new IronGolemCrackinessLayer(parent));
		this.addLayer((RenderLayer<WisdomIronGolemRenderState, IronGolemModel>) (Object) new IronGolemFlowerLayer(parent));
	}

	@Override
	public Identifier getTextureLocation(WisdomIronGolemRenderState state) {
		return GOLEM_LOCATION;
	}

	@Override
	public WisdomIronGolemRenderState createRenderState() {
		return new WisdomIronGolemRenderState();
	}

	@Override
	public void extractRenderState(WisdomIronGolem entity, WisdomIronGolemRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.attackTicksRemaining = (float)entity.getAttackAnimationTick() > 0.0F ? (float)entity.getAttackAnimationTick() - partialTicks : 0.0F;
		state.offerFlowerTick = entity.getOfferFlowerTick();
		if (state.offerFlowerTick > 0) {
			this.blockModelResolver.update(state.flowerBlock, Blocks.POPPY.defaultBlockState(), BLOCK_DISPLAY_CONTEXT);
		} else {
			state.flowerBlock.clear();
		}
		state.crackiness = entity.getCrackiness();
		state.dodgeAnimTicks = entity.dodgeAnimTicks;
		state.fallAnimTicks = entity.fallAnimTicks;
	}

	@Override
	protected void setupRotations(WisdomIronGolemRenderState state, PoseStack poseStack, float bodyRot, float entityScale) {
		super.setupRotations(state, poseStack, bodyRot, entityScale);
		if (!((double)state.walkAnimationSpeed < 0.01)) {
			float p = 13.0F;
			float wp = state.walkAnimationPos + 6.0F;
			float triangleWave = (Math.abs(wp % 13.0F - 6.5F) - 3.25F) / 3.25F;
			poseStack.rotateDegrees(Axis.ZP, 6.5F * triangleWave);
		}
		// 躲闪动画：快速向后仰 30°
		if (state.dodgeAnimTicks > 0) {
			poseStack.rotateDegrees(Axis.XP, -30.0F);
		}
		// 摔倒动画：向前扑倒 90° 并下沉贴地，起身时角度逐渐回正
		if (state.fallAnimTicks > 0) {
			poseStack.translate(0.0F, -1.35F, 0.0F);
			poseStack.rotateDegrees(Axis.XP, 90.0F * (state.fallAnimTicks / 100.0F));
		}
	}
}
