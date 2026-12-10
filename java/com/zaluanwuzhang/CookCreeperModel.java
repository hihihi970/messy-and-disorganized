package com.zaluanwuzhang;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * 厨师苦力怕模型：用原版 CubeListBuilder 构建，贴图 256x64 图集。
 * <p>(0,0) 苦力怕皮、(64,0) 白帽、(96,0) 起是菜刀各块的纯色槽。</p>
 */
public class CookCreeperModel extends EntityModel<CookCreeperRenderState> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(
		Identifier.fromNamespaceAndPath(ZaluanwuzhangMod.MOD_ID, "cook_creeper"), "main");
	public static final int TEX_W = 256;
	public static final int TEX_H = 64;

	private final ModelPart head;
	private final ModelPart body;
	private final ModelPart rightHindLeg;
	private final ModelPart leftHindLeg;
	private final ModelPart rightFrontLeg;
	private final ModelPart leftFrontLeg;
	private final ModelPart knifeLeft;
	private final ModelPart knifeRight;

	public CookCreeperModel(ModelPart root) {
		super(root);
		this.head = root.getChild("head");
		this.body = root.getChild("body");
		this.rightHindLeg = root.getChild("right_hind_leg");
		this.leftHindLeg = root.getChild("left_hind_leg");
		this.rightFrontLeg = root.getChild("right_front_leg");
		this.leftFrontLeg = root.getChild("left_front_leg");
		this.knifeLeft = root.getChild("knife_a");
		this.knifeRight = root.getChild("knife_b");
	}

	private static CubeListBuilder knifeCubes() {
		CubeListBuilder b = CubeListBuilder.create();
		b.texOffs(96, 0).addBox(7F, -16F, 0F, 6F, 6F, 1F);
		b.texOffs(104, 0).addBox(13F, -16F, 0F, 3F, 3F, 1F);
		b.texOffs(109, 0).addBox(6F, -15F, 0F, 1F, 11F, 1F);
		b.texOffs(112, 0).addBox(5F, -14F, 0F, 1F, 10F, 1F);
		b.texOffs(115, 0).addBox(4F, -13F, 0F, 1F, 10F, 1F);
		b.texOffs(118, 0).addBox(13F, -13F, 0F, 2F, 1F, 1F);
		b.texOffs(122, 0).addBox(3F, -12F, 0F, 1F, 5F, 1F);
		b.texOffs(125, 0).addBox(13F, -12F, 0F, 1F, 1F, 1F);
		b.texOffs(128, 0).addBox(2F, -11F, 0F, 1F, 3F, 1F);
		b.texOffs(131, 0).addBox(1F, -10F, 0F, 1F, 1F, 1F);
		b.texOffs(134, 0).addBox(7F, -10F, 0F, 3F, 3F, 1F);
		b.texOffs(139, 0).addBox(10F, -10F, 0F, 2F, 1F, 1F);
		b.texOffs(143, 0).addBox(10F, -9F, 0F, 1F, 1F, 1F);
		b.texOffs(146, 0).addBox(7F, -7F, 0F, 2F, 1F, 1F);
		b.texOffs(150, 0).addBox(7F, -6F, 0F, 1F, 1F, 1F);
		b.texOffs(153, 0).addBox(3F, -5F, 0F, 1F, 3F, 1F);
		b.texOffs(156, 0).addBox(2F, -4F, 0F, 1F, 3F, 1F);
		b.texOffs(159, 0).addBox(1F, -3F, 0F, 1F, 3F, 1F);
		b.texOffs(162, 0).addBox(0F, -2F, 0F, 1F, 2F, 1F);
		return b;
	}

	public static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		root.addOrReplaceChild("head", CubeListBuilder.create()
			.texOffs(0, 0).addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F)
			.texOffs(64, 0).addBox(-4.25F, -10.0F, -5.0F, 8.5F, 4.0F, 10.0F),
			PartPose.offset(0.0F, 6.0F, 0.0F));

		root.addOrReplaceChild("body", CubeListBuilder.create()
			.texOffs(16, 16).addBox(-4.0F, -12.0F, -2.0F, 8.0F, 12.0F, 4.0F),
			PartPose.offset(0.0F, 18.0F, 0.0F));

		root.addOrReplaceChild("right_hind_leg", CubeListBuilder.create()
			.texOffs(0, 16).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 6.0F, 4.0F),
			PartPose.offset(-2.0F, 18.0F, 4.0F));
		root.addOrReplaceChild("left_hind_leg", CubeListBuilder.create()
			.texOffs(0, 16).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 6.0F, 4.0F),
			PartPose.offset(2.0F, 18.0F, 4.0F));
		root.addOrReplaceChild("right_front_leg", CubeListBuilder.create()
			.texOffs(0, 16).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 6.0F, 4.0F),
			PartPose.offset(-2.0F, 18.0F, -4.0F));
		root.addOrReplaceChild("left_front_leg", CubeListBuilder.create()
			.texOffs(0, 16).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 6.0F, 4.0F),
			PartPose.offset(2.0F, 18.0F, -4.0F));

		root.addOrReplaceChild("knife_a", knifeCubes(),
			PartPose.offsetAndRotation(0.0F, 10.0F, -3.0F, 0.0F, 0.0F,
				(float) Math.toRadians(-115.0)));
		root.addOrReplaceChild("knife_b", knifeCubes(),
			PartPose.offsetAndRotation(-1.0F, 10.0F, -2.0F, (float) Math.toRadians(180.0), 0.0F,
				(float) Math.toRadians(-65.0)));

		return LayerDefinition.create(mesh, TEX_W, TEX_H);
	}

	@Override
	public void setupAnim(CookCreeperRenderState state) {
		float limb = state.walkAnimationPos;
		float speed = state.walkAnimationSpeed;
		this.rightHindLeg.xRot = Mth.cos(limb) * 1.2F * speed;
		this.leftHindLeg.xRot = Mth.cos(limb + (float) Math.PI) * 1.2F * speed;
		this.rightFrontLeg.xRot = Mth.cos(limb + (float) Math.PI) * 1.2F * speed;
		this.leftFrontLeg.xRot = Mth.cos(limb) * 1.2F * speed;
		this.body.xRot = 0.0F;
		this.head.yRot = state.yRot * 0.017453292F;
		this.head.xRot = state.xRot * 0.017453292F;

		float attack = state.attackTicks;
		boolean left = state.attackSide == 1;
		float swing = 0.0F;
		if (attack > 0.0F) {
			swing = Mth.sin(Mth.clamp(attack / 10.0F, 0.0F, 1.0F) * (float) Math.PI);
		}
		this.knifeLeft.visible = true;
		this.knifeRight.visible = true;
		this.knifeLeft.zRot = (float) Math.toRadians(-115.0) + swing * 0.9F;
		this.knifeRight.zRot = (float) Math.toRadians(-65.0) - swing * 0.9F;
	}
}
