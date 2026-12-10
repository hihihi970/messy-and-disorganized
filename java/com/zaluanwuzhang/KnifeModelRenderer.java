package com.zaluanwuzhang;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.function.Consumer;

/**
 * 物品栏 / 手持处"插着生物的小刀"：把小刀里记着的生物当成一个模型画出来。
 * 走原版实体渲染器（EntityRenderer.createRenderState + submit），所以任何生物都能画。
 * 没插生物时 extractArgument 返回 null，这里直接不画（2D 小刀贴图由 composite 的另一层负责）。
 *
 * 尺寸/位置按显示位置分开：物品格里要占满格子并靠右上角，手持处要小得多，
 * 由 json 里 display_context 分流到两组不同参数的渲染器。
 */
public class KnifeModelRenderer implements SpecialModelRenderer<EntityType<?>> {
	/** 预览实体用的假 id（同一次渲染里共用，避免每帧递增）。 */
	private static final int PREVIEW_ENTITY_ID = 1000;

	private final float scale;
	private final float offsetX;
	private final float offsetY;
	private final float offsetZ;

	public KnifeModelRenderer(float scale, float offsetX, float offsetY, float offsetZ) {
		this.scale = scale;
		this.offsetX = offsetX;
		this.offsetY = offsetY;
		this.offsetZ = offsetZ;
	}

	@Override
	public EntityType<?> extractArgument(ItemStack stack) {
		return KnifeData.getCaptured(stack);
	}

	@Override
	public void getExtents(Consumer<Vector3fc> consumer) {
		consumer.accept(new Vector3f(-0.9F, -1.0F, -0.9F));
		consumer.accept(new Vector3f(0.9F, 1.0F, 0.9F));
	}

	@SuppressWarnings({"rawtypes", "unchecked"})
	@Override
	public void submit(EntityType<?> type, PoseStack poseStack, SubmitNodeCollector collector,
					   int lightCoords, int overlayCoords, boolean hasFoil, int outlineColor) {
		if (type == null) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		Level level = mc.level;
		if (level == null) {
			return;
		}
		Entity entity = type.create(level, EntitySpawnReason.MOB_SUMMONED);
		if (entity == null) {
			return;
		}
		entity.setPos(0.0D, 0.0D, 0.0D);
		entity.xo = 0.0D;
		entity.yo = 0.0D;
		entity.zo = 0.0D;
		entity.tickCount = 0;
		// 这个实体没进 level，id 未分配；原版渲染器 extractRenderState 会读 id
		((com.zaluanwuzhang.mixin.EntityIdAccessor) (Object) entity).zaluanwuzhang$setEntityId(PREVIEW_ENTITY_ID);

		CameraRenderState camera = new CameraRenderState();
		camera.pos = Vec3.ZERO;
		camera.orientation = new Quaternionf();
		camera.projectionMatrix = new Matrix4f();
		camera.initialized = true;
		camera.smartCull = false;
		camera.fogData = new net.minecraft.client.renderer.fog.FogData();
		camera.fogData.color = new org.joml.Vector4f(1.0F, 1.0F, 1.0F, 1.0F);

		EntityRenderDispatcher dispatcher = mc.getEntityRenderDispatcher();
		EntityRenderer rawRenderer = (EntityRenderer) dispatcher.getRenderer(entity);
		EntityRenderState state = rawRenderer.createRenderState(entity, 1.0F);
		state.lightCoords = lightCoords;

		poseStack.pushPose();
		poseStack.translate(offsetX, offsetY, offsetZ);
		poseStack.scale(scale, -scale, scale); // 实体模型 Y 向下为正，物品模型坐标 Y 向上
		rawRenderer.submit(state, poseStack, collector, camera);
		poseStack.popPose();
	}

	/** 物品栏 / 快捷栏：占满格子，摆到格子右上角。 */
	public static class GuiUnbaked implements SpecialModelRenderer.Unbaked<EntityType<?>> {
		public static final MapCodec<GuiUnbaked> CODEC = MapCodec.unit(new GuiUnbaked());

		@Override
		public SpecialModelRenderer<EntityType<?>> bake(SpecialModelRenderer.BakingContext ctx) {
			return new KnifeModelRenderer(0.45F, 0.46F, 0.44F, 0.0F);
		}

		@Override
		public MapCodec<? extends SpecialModelRenderer.Unbaked<EntityType<?>>> type() {
			return CODEC;
		}
	}

	/** 手持（第一/第三人称）：小一号，挂在刀身右上方，别糊住视野。 */
	public static class HandUnbaked implements SpecialModelRenderer.Unbaked<EntityType<?>> {
		public static final MapCodec<HandUnbaked> CODEC = MapCodec.unit(new HandUnbaked());

		@Override
		public SpecialModelRenderer<EntityType<?>> bake(SpecialModelRenderer.BakingContext ctx) {
			return new KnifeModelRenderer(0.16F, 0.30F, 0.18F, 0.0F);
		}

		@Override
		public MapCodec<? extends SpecialModelRenderer.Unbaked<EntityType<?>>> type() {
			return CODEC;
		}
	}
}
