package com.zaluanwuzhang;

import net.minecraft.client.renderer.entity.state.ZombieRenderState;

/**
 * 无名之僵渲染状态：在僵尸渲染状态基础上加躲闪动画计时。
 */
public class NamelessZombieRenderState extends ZombieRenderState {
	/** 躲闪动画剩余 tick（>0 时渲染器让身体快速后仰）。 */
	public int dodgeAnimTicks = 0;
}
