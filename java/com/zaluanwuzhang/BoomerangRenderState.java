package com.zaluanwuzhang;

import net.minecraft.client.renderer.entity.state.ThrownItemRenderState;

/**
 * 回旋镖渲染状态：复用 ThrownItemRenderState 的物品渲染字段（item/lightCoords/outlineColor），
 * 额外记录飞行年龄用于旋转动画。
 */
public class BoomerangRenderState extends ThrownItemRenderState {
	public float age;
}
