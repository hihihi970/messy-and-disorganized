package com.zaluanwuzhang;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * 回旋镖模型（平面贴图版）：一块 16×16 texel、厚度 1 texel 的薄板，平铺在 XY 平面、以原点居中。
 *
 * 贴图 assets/zaluanwuzhang/textures/entity/boomerang_flat.png（64×32）按 cube 展开布局排布：
 *   texOffs(1, 1) + w=16,h=16,d=1 =>
 *     north (2,2) 16×16  ← 正面图案
 *     south (19,2) 16×16 ← 背面图案（水平镜像）
 *     down/up/west/east 全透明
 * entityCutout 会丢弃全透明像素，所以侧面看不见，视觉上就是一张纯平面贴图。
 *
 * 平放与自旋的位姿由 BoomerangEntityRenderer 在 PoseStack 里完成。
 */
public class BoomerangModel extends EntityModel<BoomerangRenderState> {
	public static final int TEX_W = 64;
	public static final int TEX_H = 32;
	/** 唯一实例：客户端初始化时就会构造（触发 bake），渲染器复用它。 */
	public static final BoomerangModel INSTANCE = new BoomerangModel();

	public BoomerangModel() {
		super(createLayer().bakeRoot());
	}

	public static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		// 薄板：宽高各 16 texel（=1 格），厚度 1 texel，中心在原点
		root.addOrReplaceChild("blade",
			CubeListBuilder.create().texOffs(1, 1).addBox(-8.0F, -8.0F, -0.5F, 16.0F, 16.0F, 1.0F),
			PartPose.ZERO);

		return LayerDefinition.create(mesh, TEX_W, TEX_H);
	}
}
