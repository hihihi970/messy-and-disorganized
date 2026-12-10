package com.zaluanwuzhang;

import net.minecraft.client.renderer.entity.state.IronGolemRenderState;

/** 智慧铁傀儡渲染状态：在铁傀儡渲染状态上追加自定义动画计时器。 */
public class WisdomIronGolemRenderState extends IronGolemRenderState {
	public int dodgeAnimTicks = 0;
	public int fallAnimTicks = 0;
}
