package com.zaluanwuzhang;

/**
 * 飞行中标枪的渲染状态：三叉戟同款——用插值后的 yaw/pitch 让 3D 模型朝向速度方向，
 * 另外带上这把标枪材质对应的实体贴图（不同材质不同颜色）。
 */
public class JavelinRenderState extends net.minecraft.client.renderer.entity.state.EntityRenderState {
	/** 插值后的水平朝向（度）。 */
	public float yaw;
	/** 插值后的俯仰（度，向上为正）。 */
	public float pitch;
	/** 该材质标枪的 3D 贴图。 */
	public net.minecraft.resources.Identifier texture;
}
