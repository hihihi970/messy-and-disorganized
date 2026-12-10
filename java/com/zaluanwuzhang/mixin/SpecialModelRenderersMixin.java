package com.zaluanwuzhang.mixin;

import com.mojang.serialization.MapCodec;
import com.zaluanwuzhang.KnifeModelRenderer;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.client.renderer.special.SpecialModelRenderers;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ExtraCodecs;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 把自定义 special 模型注册进原版表：SpecialModelRenderers.ID_MAPPER 是 private static final，
 * 只能靠 shadow 拿引用，在 bootstrap() 末尾 put 一个 id → codec。
 */
@Mixin(SpecialModelRenderers.class)
public abstract class SpecialModelRenderersMixin {
	@Shadow
	private static ExtraCodecs.LateBoundIdMapper<Identifier, MapCodec<? extends SpecialModelRenderer.Unbaked<?>>> ID_MAPPER;

	@Inject(method = "bootstrap", at = @At("TAIL"))
	private static void zaluanwuzhang$registerKnifeEntity(CallbackInfo ci) {
		ID_MAPPER.put(Identifier.fromNamespaceAndPath("zaluanwuzhang", "knife_entity"),
			KnifeModelRenderer.GuiUnbaked.CODEC);
		ID_MAPPER.put(Identifier.fromNamespaceAndPath("zaluanwuzhang", "knife_entity_hand"),
			KnifeModelRenderer.HandUnbaked.CODEC);
	}
}
