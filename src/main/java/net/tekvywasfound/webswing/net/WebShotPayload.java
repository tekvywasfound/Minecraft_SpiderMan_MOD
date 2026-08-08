package net.tekvywasfound.webswing.net;

import net.tekvywasfound.webswing.WebswingMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Client -> server: "I webbed the entity with this id."
 * The client does the aiming because it owns the crosshair; the server re-checks
 * range before trusting it.
 */
public record WebShotPayload(int entityId) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<WebShotPayload> TYPE =
		new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(WebswingMod.MOD_ID, "web_shot"));

	public static final StreamCodec<RegistryFriendlyByteBuf, WebShotPayload> CODEC =
		StreamCodec.composite(ByteBufCodecs.VAR_INT, WebShotPayload::entityId, WebShotPayload::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
