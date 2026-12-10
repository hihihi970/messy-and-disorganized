package com.zaluanwuzhang;

import net.minecraft.client.renderer.entity.state.SkeletonRenderState;

/**
 * 拳击手骷髅的渲染状态：在原版骷髅渲染状态上，加一个"当前播哪套动画 + 播到第几秒"。
 */
public class BoxerSkeletonRenderState extends SkeletonRenderState {
	/** 0=挂机 1=走路 2=拳击 3=受击 4=死亡 */
	public int animation;
	public float animationTime;
	/** 死亡淡出用：1=完全可见，0=完全透明。 */
	public float fadeAlpha = 1.0F;
	public float walkPhaseSmooth = 0.0F;
}
