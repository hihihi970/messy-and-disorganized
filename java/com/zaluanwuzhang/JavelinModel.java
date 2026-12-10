package com.zaluanwuzhang;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * 飞行中标枪的 3D 模型（沿 +Z 轴，枪尖朝前，总长 26 texel，约 1.6 格）。
 * 贴图：assets/zaluanwuzhang/textures/entity/<材质>_projectile.png（32×32，程序化配色）
 */
public class JavelinModel extends EntityModel<JavelinRenderState> {
	public static final int TEX_W = 32;
	public static final int TEX_H = 32;
	/** 客户端初始化时构造一次即完成 bake，渲染器复用。 */
	public static final JavelinModel INSTANCE = new JavelinModel();

	public JavelinModel() {
		super(createLayer().bakeRoot());
	}

	public static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		// 杆：沿 +Z 从 -10 到 4
		root.addOrReplaceChild("shaft",
			CubeListBuilder.create().texOffs(0, 0).addBox(-0.7F, -0.7F, -10.0F, 1.4F, 1.4F, 14.0F),
			PartPose.ZERO);
		// 枪头
		root.addOrReplaceChild("tip",
			CubeListBuilder.create().texOffs(16, 16).addBox(-1.0F, -1.0F, 4.0F, 2.0F, 2.0F, 6.0F),
			PartPose.ZERO);
		// 尖
		root.addOrReplaceChild("point",
			CubeListBuilder.create().texOffs(24, 24).addBox(-0.5F, -0.5F, 10.0F, 1.0F, 1.0F, 3.0F),
			PartPose.ZERO);
		// 尾羽（横向一片，飞行时能看出滚动）
		root.addOrReplaceChild("tail",
			CubeListBuilder.create().texOffs(0, 24).addBox(-0.35F, -1.6F, -13.0F, 0.7F, 3.2F, 3.0F),
			PartPose.ZERO);

		return LayerDefinition.create(mesh, TEX_W, TEX_H);
	}
}
