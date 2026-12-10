package com.zaluanwuzhang;

import net.minecraft.client.renderer.entity.state.CreeperRenderState;

/**
 * 厨师苦力怕的渲染状态：在苦力怕渲染状态上，加"这一刀砍到第几 tick、砍的是哪只手"。
 */
public class CookCreeperRenderState extends CreeperRenderState {
	/** 攻击动画倒计时，12 → 0；0 表示没在挥刀。 */
	public float attackTicks;
	/** 0 = 左手菜刀，1 = 右手菜刀。 */
	public int attackSide;
}
