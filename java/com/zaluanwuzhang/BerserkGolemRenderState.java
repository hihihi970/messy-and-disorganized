package com.zaluanwuzhang;

import net.minecraft.client.renderer.entity.state.IronGolemRenderState;

/**
 * 狂暴铁傀儡的渲染状态：在原版铁傀儡状态（裂纹、挥臂计时、走路相位）之外，
 * 额外带上处决动画的进度，供 BerserkGolemModel 播放"处决"那一套关键帧。
 */
public class BerserkGolemRenderState extends IronGolemRenderState {
	/** 剩余处决 tick（>0 表示正在处决）。 */
	public int execTicks;
	/** 已流逝的处决 tick（0..54），模型按这个时间轴取关键帧。 */
	public int execElapsedTicks;
	/** 走路相位 0..19（20 tick 走完一套步态）。 */
	public int walkTicks;
}
