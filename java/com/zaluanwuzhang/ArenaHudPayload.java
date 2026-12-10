package com.zaluanwuzhang;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * 竞技场红/蓝总血量 HUD 数据包（服务端 -> 客户端，每 10 tick 广播一次）。
 * 服务端把当前所有标记生物的血量总和（红方 / 蓝方）发给竞技场维度内的玩家，
 * 客户端 HudElement 据此在屏幕左上/右上渲染"红方血量 / 蓝方血量"。
 */
public record ArenaHudPayload(double redHp, double blueHp, boolean battle) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ArenaHudPayload> TYPE =
		new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(ZaluanwuzhangMod.MOD_ID, "arena_hud"));

	public static final StreamCodec<FriendlyByteBuf, ArenaHudPayload> STREAM_CODEC = StreamCodec.of(
		(buf, payload) -> {
			buf.writeDouble(payload.redHp());
			buf.writeDouble(payload.blueHp());
			buf.writeBoolean(payload.battle());
		},
		buf -> new ArenaHudPayload(buf.readDouble(), buf.readDouble(), buf.readBoolean())
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
