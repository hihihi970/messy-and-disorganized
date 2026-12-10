package com.zaluanwuzhang;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.core.Direction;

/**
 * 拳击手骷髅小白的 10 组骨骼模型（由 skeleton_boxer.bbmodel 转成 Java）。
 * 骨骼：head / body / 上臂 / 前臂 / 拳套 / 护腕 / 大腿 / 小腿，左右各一套。
 * 父子关系：上臂->前臂->(拳套,护腕)，大腿->小腿，保证弯肘弯膝时不会断手断腿。
 */
public class BoxerSkeletonModel extends EntityModel<BoxerSkeletonRenderState> {
	public static final int TEX_W = 64;
	public static final int TEX_H = 64;
	private static final Set<Direction> ALL_FACES = Set.of(Direction.values());

	public final ModelPart head;
	public final ModelPart body;
	public final ModelPart right_arm;
	public final ModelPart right_forearm;
	public final ModelPart right_glove;
	public final ModelPart right_wrist;
	public final ModelPart left_arm;
	public final ModelPart left_forearm;
	public final ModelPart left_glove;
	public final ModelPart left_wrist;
	public final ModelPart right_thigh;
	public final ModelPart right_shin;
	public final ModelPart left_thigh;
	public final ModelPart left_shin;

	public BoxerSkeletonModel() {
		super(build());
		ModelPart root = this.root;
		this.head = root.getChild("head");
		this.body = root.getChild("body");
		this.right_arm = root.getChild("right_arm");
		this.left_arm = root.getChild("left_arm");
		this.right_thigh = root.getChild("right_thigh");
		this.left_thigh = root.getChild("left_thigh");
		this.right_forearm = this.right_arm.getChild("right_forearm");
		this.right_glove = this.right_forearm.getChild("right_glove");
		this.right_wrist = this.right_forearm.getChild("right_wrist");
		this.left_forearm = this.left_arm.getChild("left_forearm");
		this.left_glove = this.left_forearm.getChild("left_glove");
		this.left_wrist = this.left_forearm.getChild("left_wrist");
		this.right_shin = this.right_thigh.getChild("right_shin");
		this.left_shin = this.left_thigh.getChild("left_shin");
	}

	private static ModelPart build() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0)
			.addBox(-4f, -8f, -4f, 8f, 8f, 8f), PartPose.offset(0f, 0f, 0f));
		root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(16, 16)
			.addBox(-4f, 0f, -2f, 8f, 12f, 4f), PartPose.offset(0f, 0f, 0f));

		PartDefinition rightArm = root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(40, 16)
			.addBox(-1f, -2f, -1f, 2f, 6f, 2f), PartPose.offset(-5f, 2f, 0f));
		PartDefinition rightForearm = rightArm.addOrReplaceChild("right_forearm", CubeListBuilder.create().texOffs(40, 16)
			.addBox(-1f, 0f, -1f, 2f, 6f, 2f), PartPose.offset(0f, 4f, 0f));
		rightForearm.addOrReplaceChild("right_glove", CubeListBuilder.create().texOffs(0, 32)
			.addBox(-1.5f, -1.6f, -2f, 3f, 3.2f, 4f), PartPose.offset(0f, 4.8f, 0f));
		rightForearm.addOrReplaceChild("right_wrist", CubeListBuilder.create().texOffs(0, 32)
			.addBox(-1.3f, -0.8f, -1.5f, 2.6f, 1.6f, 3f), PartPose.offset(0f, 6.4f, 0f));

		PartDefinition leftArm = root.addOrReplaceChild("left_arm", CubeListBuilder.create().mirror().texOffs(40, 16)
			.addBox(-1f, -2f, -1f, 2f, 6f, 2f), PartPose.offset(5f, 2f, 0f));
		PartDefinition leftForearm = leftArm.addOrReplaceChild("left_forearm", CubeListBuilder.create().mirror().texOffs(40, 16)
			.addBox(-1f, 0f, -1f, 2f, 6f, 2f), PartPose.offset(0f, 4f, 0f));
		leftForearm.addOrReplaceChild("left_glove", CubeListBuilder.create().mirror().texOffs(0, 32)
			.addBox(-1.5f, -1.6f, -2f, 3f, 3.2f, 4f), PartPose.offset(0f, 4.8f, 0f));
		leftForearm.addOrReplaceChild("left_wrist", CubeListBuilder.create().mirror().texOffs(0, 32)
			.addBox(-1.3f, -0.8f, -1.5f, 2.6f, 1.6f, 3f), PartPose.offset(0f, 6.4f, 0f));

		PartDefinition rightThigh = root.addOrReplaceChild("right_thigh", CubeListBuilder.create().texOffs(0, 16)
			.addBox(-1f, 0f, -1f, 2f, 6f, 2f), PartPose.offset(-2f, 12f, 0f));
		rightThigh.addOrReplaceChild("right_shin", CubeListBuilder.create().texOffs(0, 16)
			.addBox(-1f, 0f, -1f, 2f, 6f, 2f), PartPose.offset(0f, 6f, 0f));

		PartDefinition leftThigh = root.addOrReplaceChild("left_thigh", CubeListBuilder.create().mirror().texOffs(0, 16)
			.addBox(-1f, 0f, -1f, 2f, 6f, 2f), PartPose.offset(2f, 12f, 0f));
		leftThigh.addOrReplaceChild("left_shin", CubeListBuilder.create().mirror().texOffs(0, 16)
			.addBox(-1f, 0f, -1f, 2f, 6f, 2f), PartPose.offset(0f, 6f, 0f));

		return LayerDefinition.create(mesh, TEX_W, TEX_H).bakeRoot();
	}

	// ===== 动画关键帧：每 4 个数一组 [时间(秒), x, y, z]（角度已转弧度前的度数，Y 方向已取反）=====
	private static final float[] T_IDLE_RIGHT_ARM_R = {0.00000f, -45f, 0f, 0f};
	private static final float[] T_IDLE_RIGHT_FOREARM_R = {0.00000f, -157.5f, 0f, 0f, 0.20833f, -142.5f, 0f, 0f, 0.41667f, -157.5f, 0f, 0f};
	private static final float[] T_IDLE_RIGHT_FOREARM_P = {0.00000f, 0f, -1f, -2f};
	private static final float[] T_IDLE_LEFT_ARM_R = {0.00000f, -55f, 0f, 0f};
	private static final float[] T_IDLE_LEFT_FOREARM_R = {0.00000f, -155f, 0f, 0f, 0.20833f, -140f, 0f, 0f, 0.41667f, -155f, 0f, 0f};
	private static final float[] T_IDLE_LEFT_FOREARM_P = {0.00000f, 0f, -2f, -3f};
	private static final float[] T_WALK_RIGHT_ARM_R = {0.00000f, -45f, 0f, 0f};
	private static final float[] T_WALK_RIGHT_FOREARM_R = {0.00000f, -157.5f, 0f, 0f};
	private static final float[] T_WALK_RIGHT_FOREARM_P = {0.00000f, 0f, -1f, -2f};
	private static final float[] T_WALK_LEFT_ARM_R = {0.00000f, -55f, 0f, 0f};
	private static final float[] T_WALK_LEFT_FOREARM_R = {0.00000f, -155f, 0f, 0f};
	private static final float[] T_WALK_LEFT_FOREARM_P = {0.00000f, 0f, -2f, -3f};
	private static final float[] T_WALK_RIGHT_THIGH_R = {0.00000f, 2.5f, 0f, 0f, 0.20833f, -37.5f, 0f, 0f, 0.50000f, 34f, 0f, 0f, 0.62500f, -0.5f, 0f, 0f};
	private static final float[] T_WALK_RIGHT_SHIN_R = {0.00000f, 0f, 0f, 0f, 0.20833f, -35f, 0f, 0f, 0.50000f, 32f, 0f, 0f, 0.62500f, 0f, 0f, 0f};
	private static final float[] T_WALK_RIGHT_SHIN_P = {0.00000f, 0f, 0f, 0f, 0.20833f, 0f, -2f, -3f, 0.50000f, 0f, -1f, 3f, 0.62500f, 0f, 0f, 0f};
	private static final float[] T_WALK_LEFT_THIGH_R = {0.00000f, 0f, 0f, 0f, 0.20833f, 37.5f, 0f, 0f, 0.50000f, -55f, 0f, 0f, 0.62500f, 0f, 0f, 0f};
	private static final float[] T_WALK_LEFT_THIGH_P = {0.00000f, 0f, 0f, 0f};
	private static final float[] T_WALK_LEFT_SHIN_R = {0.00000f, 0f, 0f, 0f, 0.20833f, 49.58f, 0f, 0f, 0.50000f, -55f, 0f, 0f, 0.62500f, 0f, 0f, 0f};
	private static final float[] T_WALK_LEFT_SHIN_P = {0.00000f, 0f, 0f, 0f, 0.20833f, 0f, -2f, 3f, 0.50000f, 0f, -3f, -4f, 0.62500f, 0f, 0f, 0f};
	private static final float[] T_PUNCH_RIGHT_ARM_R = {0.00000f, -45f, 0f, 0f, 0.08333f, -82.5f, 0f, 0f, 0.16667f, -50f, 0f, 0f};
	private static final float[] T_PUNCH_RIGHT_FOREARM_R = {0.00000f, -157.5f, 0f, 0f, 0.08333f, -87.5f, 0f, 0f, 0.16667f, -162.5f, 0f, 0f};
	private static final float[] T_PUNCH_RIGHT_FOREARM_P = {0.00000f, 0f, -1f, -2f, 0.08333f, 0f, -3f, -4f, 0.16667f, 0f, -2f, -3f};
	private static final float[] T_PUNCH_LEFT_ARM_R = {0.00000f, -87.5f, 0f, 0f, 0.08333f, -40.5037f, 1.4619f, 0.3838f, 0.16667f, -86.638f, 0.5711f, 88.7909f};
	private static final float[] T_PUNCH_LEFT_FOREARM_R = {0.00000f, -95f, 0f, 0f, 0.08333f, -160f, 0f, 0f, 0.16667f, -87.5f, 0f, 0f};
	private static final float[] T_PUNCH_LEFT_FOREARM_P = {0.00000f, 0f, -4f, -4f, 0.08333f, 0f, -1f, -4f, 0.16667f, 0f, -4f, -4f};
	private static final float[] T_HURT_HEAD_R = {0.00000f, 0f, 0f, 0f, 0.20833f, -15f, 0f, 0f, 0.37500f, 0f, 0f, 0f};
	private static final float[] T_DEATH_HEAD_R = {0.00000f, 0f, 0f, 0f, 0.41667f, -70f, 0f, 0f, 2.04167f, -447.5f, 0f, 0f};
	private static final float[] T_DEATH_HEAD_P = {0.00000f, 0f, 0f, 0f, 0.41667f, 0f, 26f, 23f, 2.04167f, 0f, 21f, 52f};
	private static final float[] T_DEATH_BODY_R = {0.00000f, 0f, 0f, 0f, 0.62500f, 2f, 0f, 0f, 1.04167f, -92.5f, 0f, 0f};
	private static final float[] T_DEATH_BODY_P = {0.00000f, 0f, 0f, 0f, 0.62500f, 0f, 0f, 0f, 1.04167f, 0f, 23f, 15f};
	private static final float[] T_DEATH_RIGHT_FOREARM_R = {0.00000f, 0f, 0f, 0f, 0.37500f, -122.5f, 0f, 0f, 0.87500f, -1287.5f, 0f, 0f};
	private static final float[] T_DEATH_RIGHT_FOREARM_P = {0.00000f, 0f, 0f, 0f, 0.37500f, 0f, 0f, 32f, 0.87500f, 0f, 14f, 61f};
	private static final float[] T_DEATH_LEFT_FOREARM_R = {0.00000f, 0f, 0f, 0f, 0.91667f, -75f, 0f, 0f};
	private static final float[] T_DEATH_LEFT_FOREARM_P = {0.00000f, 0f, 0f, 0f, 0.91667f, 0f, 15f, 0f};

	/** 线性采样一条轨道；数据为空时返回 0。（每次返回新数组，避免父子两次采样互相覆盖） */
	private static float[] sample(float[] d, float t) {
		float[] out = new float[3];
		if (d == null || d.length == 0) {
			return out;
		}
		int n = d.length / 4;
		if (t <= d[0]) {
			out[0] = d[1]; out[1] = d[2]; out[2] = d[3];
			return out;
		}
		for (int i = 1; i < n; i++) {
			int a = (i - 1) * 4;
			int b = i * 4;
			if (t <= d[b]) {
				float t0 = d[a];
				float t1 = d[b];
				float f = (t1 == t0) ? 0f : (t - t0) / (t1 - t0);
				out[0] = d[a + 1] + (d[b + 1] - d[a + 1]) * f;
				out[1] = d[a + 2] + (d[b + 2] - d[a + 2]) * f;
				out[2] = d[a + 3] + (d[b + 3] - d[a + 3]) * f;
				return out;
			}
		}
		out[0] = d[(n - 1) * 4 + 1];
		out[1] = d[(n - 1) * 4 + 2];
		out[2] = d[(n - 1) * 4 + 3];
		return out;
	}

	@Override
	public void setupAnim(BoxerSkeletonRenderState state) {
		resetPose();
		if (Boolean.getBoolean("zlw.diag.boxertpose")) {
			return;   // 诊断：纯 T 姿势，验证骨骼结构和方块尺寸
		}
		float t;
		switch (state.animation) {
			case 4 -> t = state.animationTime;
			case 2 -> t = state.animationTime;
			case 3 -> t = state.animationTime;
			case 1 -> t = state.animationTime % 0.625f;
			default -> t = state.ageInTicks / 24.0f;
		}
		String anim = switch (state.animation) {
			case 4 -> "DEATH";
			case 2 -> "PUNCH";
			case 3 -> "HURT";
			case 1 -> "WALK";
			default -> "IDLE";
		};
		applyBone("head", anim, t);
		applyBone("body", anim, t);
		applyBone("right_arm", anim, t);
		applyForearm("right_arm", "right_forearm", anim, t);
		applyStaticArm("right_forearm", "right_glove");
		applyStaticArm("right_forearm", "right_wrist");
		applyBone("left_arm", anim, t);
		applyForearm("left_arm", "left_forearm", anim, t);
		applyStaticArm("left_forearm", "left_glove");
		applyStaticArm("left_forearm", "left_wrist");
		applyBone("right_thigh", anim, t);
		applyShin("right_thigh", "right_shin", anim, t);
		applyBone("left_thigh", anim, t);
		applyShin("left_thigh", "left_shin", anim, t);
	}

	private void applyBone(String bone, String anim, float t) {
		ModelPart part = part(bone);
		float[] r = sample(rotTrack(anim, bone), t);
		part.setRotation((float) Math.toRadians(r[0]), (float) Math.toRadians(r[1]), (float) Math.toRadians(r[2]));
		float[] p = sample(posTrack(anim, bone), t);
		part.setPos(initX(bone) + p[0], initY(bone) + p[1], initZ(bone) + p[2]);
	}

	/** 前臂关键帧给的是世界绝对角度，要减掉上臂旋转才是相对上臂的局部角度，否则整条手臂会翻到头顶。 */
	private void applyForearm(String arm, String fore, String anim, float t) {
		ModelPart part = part(fore);
		float[] a = sample(rotTrack(anim, arm), t);
		float[] r = sample(rotTrack(anim, fore), t);
		part.setRotation((float) Math.toRadians(r[0] - a[0]), (float) Math.toRadians(r[1] - a[1]), (float) Math.toRadians(r[2] - a[2]));
		float[] p = sample(posTrack(anim, fore), t);
		part.setPos(initX(fore) + p[0], initY(fore) + p[1], initZ(fore) + p[2]);
	}

	private void applyShin(String thigh, String shin, String anim, float t) {
		ModelPart part = part(shin);
		float[] a = sample(rotTrack(anim, thigh), t);
		float[] r = sample(rotTrack(anim, shin), t);
		part.setRotation((float) Math.toRadians(r[0] - a[0]), (float) Math.toRadians(r[1] - a[1]), (float) Math.toRadians(r[2] - a[2]));
		float[] p = sample(posTrack(anim, shin), t);
		part.setPos(initX(shin) + p[0], initY(shin) + p[1], initZ(shin) + p[2]);
	}

	private void applyStaticArm(String fore, String piece) {
		part(piece).setRotation(0f, 0f, 0f);
	}

	private ModelPart part(String bone) {
		return switch (bone) {
			case "head" -> this.head;
			case "body" -> this.body;
			case "right_arm" -> this.right_arm;
			case "right_forearm" -> this.right_forearm;
			case "right_glove" -> this.right_glove;
			case "right_wrist" -> this.right_wrist;
			case "left_arm" -> this.left_arm;
			case "left_forearm" -> this.left_forearm;
			case "left_glove" -> this.left_glove;
			case "left_wrist" -> this.left_wrist;
			case "right_thigh" -> this.right_thigh;
			case "right_shin" -> this.right_shin;
			case "left_thigh" -> this.left_thigh;
			case "left_shin" -> this.left_shin;
			default -> this.head;
			};
	}

	private static float[] rotTrack(String anim, String bone) {
		return switch (anim + ":" + bone) {
			case "IDLE:right_arm" -> T_IDLE_RIGHT_ARM_R;
			case "IDLE:right_forearm" -> T_IDLE_RIGHT_FOREARM_R;
			case "IDLE:left_arm" -> T_IDLE_LEFT_ARM_R;
			case "IDLE:left_forearm" -> T_IDLE_LEFT_FOREARM_R;
			case "WALK:right_arm" -> T_WALK_RIGHT_ARM_R;
			case "WALK:right_forearm" -> T_WALK_RIGHT_FOREARM_R;
			case "WALK:left_arm" -> T_WALK_LEFT_ARM_R;
			case "WALK:left_forearm" -> T_WALK_LEFT_FOREARM_R;
			case "WALK:right_thigh" -> T_WALK_RIGHT_THIGH_R;
			case "WALK:right_shin" -> T_WALK_RIGHT_SHIN_R;
			case "WALK:left_thigh" -> T_WALK_LEFT_THIGH_R;
			case "WALK:left_shin" -> T_WALK_LEFT_SHIN_R;
			case "PUNCH:right_arm" -> T_PUNCH_RIGHT_ARM_R;
			case "PUNCH:right_forearm" -> T_PUNCH_RIGHT_FOREARM_R;
			case "PUNCH:left_arm" -> T_PUNCH_LEFT_ARM_R;
			case "PUNCH:left_forearm" -> T_PUNCH_LEFT_FOREARM_R;
			case "HURT:head" -> T_HURT_HEAD_R;
			case "DEATH:head" -> T_DEATH_HEAD_R;
			case "DEATH:body" -> T_DEATH_BODY_R;
			case "DEATH:right_forearm" -> T_DEATH_RIGHT_FOREARM_R;
			case "DEATH:left_forearm" -> T_DEATH_LEFT_FOREARM_R;
			default -> null;
			};
	}

	private static float[] posTrack(String anim, String bone) {
		return switch (anim + ":" + bone) {
			case "IDLE:right_forearm" -> T_IDLE_RIGHT_FOREARM_P;
			case "IDLE:left_forearm" -> T_IDLE_LEFT_FOREARM_P;
			case "WALK:right_forearm" -> T_WALK_RIGHT_FOREARM_P;
			case "WALK:left_forearm" -> T_WALK_LEFT_FOREARM_P;
			case "WALK:right_shin" -> T_WALK_RIGHT_SHIN_P;
			case "WALK:left_thigh" -> T_WALK_LEFT_THIGH_P;
			case "WALK:left_shin" -> T_WALK_LEFT_SHIN_P;
			case "PUNCH:right_forearm" -> T_PUNCH_RIGHT_FOREARM_P;
			case "PUNCH:left_forearm" -> T_PUNCH_LEFT_FOREARM_P;
			case "DEATH:head" -> T_DEATH_HEAD_P;
			case "DEATH:body" -> T_DEATH_BODY_P;
			case "DEATH:right_forearm" -> T_DEATH_RIGHT_FOREARM_P;
			case "DEATH:left_forearm" -> T_DEATH_LEFT_FOREARM_P;
			default -> null;
			};
	}

	private static float initX(String bone) {
		return switch (bone) {
			case "head" -> 0f;
			case "body" -> 0f;
			case "right_arm" -> -5f;
			case "right_forearm" -> 0f;
			case "right_glove" -> 0f;
			case "right_wrist" -> 0f;
			case "left_arm" -> 5f;
			case "left_forearm" -> 0f;
			case "left_glove" -> 0f;
			case "left_wrist" -> 0f;
			case "right_thigh" -> -2f;
			case "right_shin" -> 0f;
			case "left_thigh" -> 2f;
			case "left_shin" -> 0f;
			default -> 0f;
			};
	}

	private static float initY(String bone) {
		return switch (bone) {
			case "head" -> 0f;
			case "body" -> 0f;
			case "right_arm" -> 2f;
			case "right_forearm" -> 4f;
			case "right_glove" -> 4.8f;
			case "right_wrist" -> 6.4f;
			case "left_arm" -> 2f;
			case "left_forearm" -> 4f;
			case "left_glove" -> 4.8f;
			case "left_wrist" -> 6.4f;
			case "right_thigh" -> 12f;
			case "right_shin" -> 6f;
			case "left_thigh" -> 12f;
			case "left_shin" -> 6f;
			default -> 0f;
			};
	}

	private static float initZ(String bone) {
		return switch (bone) {
			case "head" -> 0f;
			case "body" -> 0f;
			case "right_arm" -> 0f;
			case "right_forearm" -> 0f;
			case "right_glove" -> 0f;
			case "right_wrist" -> 0f;
			case "left_arm" -> 0f;
			case "left_forearm" -> 0f;
			case "left_glove" -> 0f;
			case "left_wrist" -> 0f;
			case "right_thigh" -> 0f;
			case "right_shin" -> 0f;
			case "left_thigh" -> 0f;
			case "left_shin" -> 0f;
			default -> 0f;
			};
	}
}
