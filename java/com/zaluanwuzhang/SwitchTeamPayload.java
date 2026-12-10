package com.zaluanwuzhang;

import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * 仇恨棒"切换阵营"按键包（客户端按 L 时发给服务端）。
 * 空负载：服务端收到后直接切换玩家当前阵营模式。
 */
public record SwitchTeamPayload() implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<SwitchTeamPayload> TYPE =
		new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(ZaluanwuzhangMod.MOD_ID, "switch_team"));
	public static final StreamCodec<net.minecraft.network.FriendlyByteBuf, SwitchTeamPayload> STREAM_CODEC =
		StreamCodec.unit(new SwitchTeamPayload());

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
