package com.zaluanwuzhang;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;

/**
 * 厨师苦力怕渲染器：单张贴图 256×64 图集（原版苦力怕皮 + 厨师白帽 + 菜刀）。
 */
public class CookCreeperRenderer extends MobRenderer<CookCreeper, CookCreeperRenderState, CookCreeperModel> {
	private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(
		ZaluanwuzhangMod.MOD_ID, "textures/entity/cook_creeper.png");

	public CookCreeperRenderer(EntityRendererProvider.Context context) {
		super(context, new CookCreeperModel(CookCreeperModel.createLayer().bakeRoot()), 0.5F);
		this.shadowRadius = 0.5F;
	}

	@Override
	public CookCreeperRenderState createRenderState() {
		return new CookCreeperRenderState();
	}

	@Override
	public Identifier getTextureLocation(CookCreeperRenderState state) {
		return TEXTURE;
	}

	@Override
	public void extractRenderState(CookCreeper entity, CookCreeperRenderState state, float partialTick) {
		super.extractRenderState(entity, state, partialTick);
		state.attackTicks = (float) entity.getAttackTicks() - partialTick;
		if (state.attackTicks < 0.0F) {
			state.attackTicks = 0.0F;
		}
		state.attackSide = entity.getAttackSide();
	}
}
