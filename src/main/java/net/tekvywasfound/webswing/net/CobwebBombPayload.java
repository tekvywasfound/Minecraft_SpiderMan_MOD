package net.tekvywasfound.webswing.net;

import net.tekvywasfound.webswing.WebswingMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Client -> server: "I pressed the cobweb bomb key."
 * Carries no aim data on purpose -- the server already knows where the player is
 * looking, so it does its own raycast and nothing here is worth spoofing.
 */
public record CobwebBombPayload() implements CustomPacketPayload {
	public static final CobwebBombPayload INSTANCE = new CobwebBombPayload();

	public static final CustomPacketPayload.Type<CobwebBombPayload> TYPE =
		new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(WebswingMod.MOD_ID, "cobweb_bomb"));

	public static final StreamCodec<RegistryFriendlyByteBuf, CobwebBombPayload> CODEC =
		StreamCodec.unit(INSTANCE);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
