package com.zaluanwuzhang;

import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;

/**
 * 狂暴铁傀儡渲染器：几何用原版铁傀儡的烘焙层（ModelLayers.IRON_GOLEM），
 * 贴图沿用原版铁傀儡皮肤；动画由 BerserkGolemModel 自己播（走动 / 攻击 / 处决）。
 */
public class BerserkGolemRenderer extends MobRenderer<BerserkIronGolem, BerserkGolemRenderState, BerserkGolemModel> {
	/** 用户自己画的狂暴铁傀儡皮肤（128×128，UV 布局和原版铁傀儡一致）。 */
	private static final Identifier GOLEM_LOCATION =
		Identifier.fromNamespaceAndPath("zaluanwuzhang", "textures/entity/berserk_iron_golem.png");

	public BerserkGolemRenderer(Context context) {
		// 模型自带几何（和原版铁傀儡 1:1，只有手臂支点挪到了手臂顶端），不走原版 IRON_GOLEM 烘焙层
		super(context, new BerserkGolemModel(), 0.7F);
	}

	@Override
	public BerserkGolemRenderState createRenderState() {
		return new BerserkGolemRenderState();
	}

	@Override
	public Identifier getTextureLocation(BerserkGolemRenderState state) {
		return GOLEM_LOCATION;
	}

	@Override
	public void extractRenderState(BerserkIronGolem entity, BerserkGolemRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		int exec = entity.getExecTicks();
		state.execTicks = exec;
		state.execElapsedTicks = Math.max(0, BerserkIronGolem.EXEC_TICKS - exec);
		state.walkTicks = entity.getWalkTicks();
		state.attackTicksRemaining = (float) entity.getAttackAnimationTick() > 0.0F
			? (float) entity.getAttackAnimationTick() - partialTicks
			: 0.0F;
		state.crackiness = entity.getCrackiness();
	}
}
