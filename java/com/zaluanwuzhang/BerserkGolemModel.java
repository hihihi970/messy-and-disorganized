package com.zaluanwuzhang;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/**
 * 狂暴铁傀儡模型：几何参数和用户回传的 iron_golem_base.bbmodel（原版铁傀儡 1:1）完全一致，
 * 唯一改动是把两条手臂的旋转支点挪到"手臂顶端"，这样手臂大幅前后摆动时不会和身体分家。
 *
 * 三套动画来自用户 bbmodel（Blockbench 角度 -> Java 的换算规则：
 * rotation 三轴全部取反；position 的 y 取反，这里动画只用了 z，而且为避免手臂离位，z 位移压成 0）：
 * 1. 走动（20 tick 循环）：手臂抬到前平举，双腿 0 → ∓70° 交替摆动；
 * 2. 攻击（9 tick）：双臂小幅下压 + 左右摆 14°（原始关键帧幅度很小，忠实还原）；
 * 3. 处决（54 tick）：右臂 -17.5° 蓄力 → 猛地抬到 -115° 前推 → 收到 -87.5°，左臂同步。
 */
public class BerserkGolemModel extends EntityModel<BerserkGolemRenderState> {
	private static final float D2R = (float)(Math.PI / 180.0);

	/** 走动：关键帧时间（tick，周期 20）。 */
	private static final float[] WALK_TIMES = {0.0F, 6.667F, 13.333F, 20.0F};
	/** 右腿摆动（bbmodel 0 / 70 / -70 / 0 取反）。 */
	private static final float[] WALK_RIGHT_LEG = {0.0F, -70.0F, 70.0F, 0.0F};
	/** 左腿摆动（bbmodel 0 / -55 / 65 / 0 取反）。 */
	private static final float[] WALK_LEFT_LEG = {0.0F, 55.0F, -65.0F, 0.0F};

	/** 攻击：9 tick 一套。 */
	private static final float[] ATT_TIMES = {0.0F, 9.0F};
	private static final float[] ATT_RIGHT_X = {-72.5F, -71.9222F};
	private static final float[] ATT_RIGHT_Y = {0.0F, 14.2905F};
	private static final float[] ATT_RIGHT_Z = {0.0F, -4.6065F};
	private static final float[] ATT_LEFT_X = {-75.0F, -73.5297F};
	private static final float[] ATT_LEFT_Y = {0.0F, -24.0931F};
	private static final float[] ATT_LEFT_Z = {0.0F, 6.8817F};

	/** 处决：54 tick 一套。 */
	private static final float[] EXEC_TIMES = {0.0F, 8.333F, 10.833F, 15.0F, 54.0F};
	/** 右臂 rotation x（bbmodel 17.5 -> 115 -> 87.5 -> 87.1138，取反）。 */
	private static final float[] EXEC_RIGHT_X = {-17.5F, -115.0F, -87.5F, -87.1138F, -87.1138F};
	private static final float[] EXEC_RIGHT_Y = {0.0F, 0.0F, 0.0F, 29.9685F, 29.9685F};
	private static final float[] EXEC_RIGHT_Z = {0.0F, 0.0F, 0.0F, -1.4426F, -1.4426F};
	/** 右臂 position z：bbmodel 里是 0 -> 14 -> 0 -> -4（向前顶 14px）。
	 *  14px 平移会把手整条抬离身体、出现"手臂和身体分家"，所以这里压成 0，
	 *  只靠 rotation（-17.5° -> -115° -> -87.5°）表现"后拉蓄力 -> 猛地前推"。 */
	private static final float[] EXEC_RIGHT_PZ = {0.0F, 0.0F, 0.0F, 0.0F, 0.0F};
	/** 左臂 rotation x（bbmodel 27.5 -> 112.5 后保持，取反）。 */
	private static final float[] EXEC_LEFT_X = {-27.5F, -112.5F, -112.5F, -112.5F, -112.5F};

	public final ModelPart head;
	public final ModelPart body;
	public final ModelPart rightArm;
	public final ModelPart leftArm;
	public final ModelPart rightLeg;
	public final ModelPart leftLeg;

	public BerserkGolemModel() {
		super(createBodyLayer().bakeRoot());
		this.head = this.root.getChild("head");
		this.body = this.root.getChild("body");
		this.rightArm = this.root.getChild("right_arm");
		this.leftArm = this.root.getChild("left_arm");
		this.rightLeg = this.root.getChild("right_leg");
		this.leftLeg = this.root.getChild("left_leg");
	}

	/**
	 * 几何：与原版铁傀儡 / 用户 bbmodel 的方块坐标完全一致（128×128 贴图），
	 * 只是两条手臂的 pivot 从身体中心 (0,-7,0) 挪到手臂顶端 (±11,-9.5,0)，
	 * 让 -87.5°/-115° 这种大角度摆动绕着"肩膀"转，手臂始终贴着身体。
	 */
	public static LayerDefinition createBodyLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		// 头（含鼻子）
		PartDefinition head = root.addOrReplaceChild("head",
			CubeListBuilder.create()
				.texOffs(0, 0).addBox(-4.0F, -12.0F, -5.5F, 8.0F, 10.0F, 8.0F)
				.texOffs(24, 0).addBox(-1.0F, -5.0F, -7.5F, 2.0F, 4.0F, 2.0F),
			PartPose.offset(0.0F, -7.0F, -2.0F));
		// 身体（含裙边）
		root.addOrReplaceChild("body",
			CubeListBuilder.create()
				.texOffs(0, 40).addBox(-9.0F, -2.0F, -6.0F, 18.0F, 12.0F, 11.0F)
				.texOffs(0, 70).addBox(-4.5F, 10.0F, -3.0F, 9.0F, 5.0F, 6.0F, new CubeDeformation(0.5F)),
			PartPose.offset(0.0F, -7.0F, 0.0F));
		// 双臂：pivot 放到手臂顶端（x 为手臂中心 ±11，y 为手臂顶 -9.5），方块坐标相应改成 (-2,0,-3) 4×30×6
		root.addOrReplaceChild("right_arm",
			CubeListBuilder.create().texOffs(60, 21).addBox(-2.0F, 0.0F, -3.0F, 4.0F, 30.0F, 6.0F),
			PartPose.offset(-11.0F, -9.5F, 0.0F));
		root.addOrReplaceChild("left_arm",
			CubeListBuilder.create().texOffs(60, 58).addBox(-2.0F, 0.0F, -3.0F, 4.0F, 30.0F, 6.0F),
			PartPose.offset(11.0F, -9.5F, 0.0F));
		// 双腿（左腿 UV 镜像）
		root.addOrReplaceChild("right_leg",
			CubeListBuilder.create().texOffs(37, 0).addBox(-3.5F, -3.0F, -3.0F, 6.0F, 16.0F, 5.0F),
			PartPose.offset(-4.0F, 11.0F, 0.0F));
		root.addOrReplaceChild("left_leg",
			CubeListBuilder.create().texOffs(60, 0).addBox(-3.5F, -3.0F, -3.0F, 6.0F, 16.0F, 5.0F),
			PartPose.offset(5.0F, 11.0F, 0.0F));
		return LayerDefinition.create(mesh, 128, 128);
	}

	@Override
	public void setupAnim(BerserkGolemRenderState state) {
		resetAll();
		// 1) 处决优先级最高：整套动作覆盖其它一切，期间站定不动
		if (state.execTicks > 0) {
			applyExecution(state);
			return;
		}
		// 2) 走路（腿 + 手臂前平举）
		applyWalk(state);
		// 3) 出手：只改手臂
		if (state.attackTicksRemaining > 0.0F) {
			applyAttack(state);
		}
	}

	private void resetAll() {
		reset(this.head);
		reset(this.body);
		reset(this.rightArm);
		reset(this.leftArm);
		reset(this.rightLeg);
		reset(this.leftLeg);
	}

	private static void reset(ModelPart part) {
		// 只清旋转，绝对不要碰 x/y/z：这两个是 PartPose.offset 的支点坐标，
		// 清零会让两条腿叠到身体正中（看起来"只有一条腿"），整个模型还会矮 7px。
		part.xRot = 0.0F;
		part.yRot = 0.0F;
		part.zRot = 0.0F;
	}

	private void applyWalk(BerserkGolemRenderState state) {
		// 走动时手臂抬到前平举（bbmodel 走动动画里右臂 87.5°、左臂 85°，取反）
		float moving = Mth.clamp(state.walkAnimationSpeed, 0.0F, 1.0F);
		this.rightArm.xRot = -87.5F * D2R * moving;
		this.leftArm.xRot = -85.0F * D2R * moving;
		// 双腿按 20 tick 一套的关键帧摆动
		float t = (float) state.walkTicks;
		this.rightLeg.xRot = keyframe(t, WALK_TIMES, WALK_RIGHT_LEG) * D2R * moving;
		this.leftLeg.xRot = keyframe(t, WALK_TIMES, WALK_LEFT_LEG) * D2R * moving;
	}

	private void applyAttack(BerserkGolemRenderState state) {
		// 原版挥臂计时 10 tick，动画本体 9 tick，进度线性映射
		float p = Mth.clamp(1.0F - state.attackTicksRemaining / 10.0F, 0.0F, 1.0F);
		float t = p * 9.0F;
		float armX0 = this.rightArm.xRot / D2R;
		float armY0 = this.rightArm.yRot / D2R;
		float armZ0 = this.rightArm.zRot / D2R;
		// 从当前手臂角度过渡到攻击关键帧（避免硬切）
		blendArm(this.rightArm, armX0, armY0, armZ0, ATT_TIMES, ATT_RIGHT_X, ATT_RIGHT_Y, ATT_RIGHT_Z, t, p);
		this.leftArm.xRot = keyframe(t, ATT_TIMES, ATT_LEFT_X) * D2R;
		this.leftArm.yRot = keyframe(t, ATT_TIMES, ATT_LEFT_Y) * D2R;
		this.leftArm.zRot = keyframe(t, ATT_TIMES, ATT_LEFT_Z) * D2R;
	}

	private static void blendArm(ModelPart arm, float x0, float y0, float z0,
			float[] times, float[] xs, float[] ys, float[] zs, float t, float blend) {
		float tx = keyframe(t, times, xs);
		float ty = keyframe(t, times, ys);
		float tz = keyframe(t, times, zs);
		arm.xRot = Mth.lerp(blend, x0, tx) * D2R;
		arm.yRot = Mth.lerp(blend, y0, ty) * D2R;
		arm.zRot = Mth.lerp(blend, z0, tz) * D2R;
	}

	private void applyExecution(BerserkGolemRenderState state) {
		float t = (float) state.execElapsedTicks;
		this.rightArm.xRot = keyframe(t, EXEC_TIMES, EXEC_RIGHT_X) * D2R;
		this.rightArm.yRot = keyframe(t, EXEC_TIMES, EXEC_RIGHT_Y) * D2R;
		this.rightArm.zRot = keyframe(t, EXEC_TIMES, EXEC_RIGHT_Z) * D2R;
		this.rightArm.z = keyframe(t, EXEC_TIMES, EXEC_RIGHT_PZ);
		this.leftArm.xRot = keyframe(t, EXEC_TIMES, EXEC_LEFT_X) * D2R;
		this.leftArm.yRot = 0.0F;
		this.leftArm.zRot = 0.0F;
	}

	/** 线性关键帧插值：t 落在 [times[i-1], times[i]] 之间按比例插值，超出范围取端点。 */
	private static float keyframe(float t, float[] times, float[] values) {
		if (times.length == 0) {
			return 0.0F;
		}
		if (t <= times[0]) {
			return values[0];
		}
		for (int i = 1; i < times.length; i++) {
			if (t <= times[i]) {
				float span = times[i] - times[i - 1];
				float f = span <= 0.0F ? 1.0F : (t - times[i - 1]) / span;
				return values[i - 1] + (values[i] - values[i - 1]) * f;
			}
		}
		return values[values.length - 1];
	}
}
