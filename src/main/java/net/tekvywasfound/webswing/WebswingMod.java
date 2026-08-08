package net.tekvywasfound.webswing;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.tekvywasfound.webswing.net.CobwebBombPayload;
import net.tekvywasfound.webswing.net.WebShotPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class WebswingMod implements ModInitializer {
	public static final String MOD_ID = "webswing";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	/** Furthest a client may claim to have webbed something. Sanity check, squared. */
	private static final double MAX_WEB_RANGE_SQR = 64.0 * 64.0;

	@Override
	public void onInitialize() {
		WebswingItems.init();
		WebswingSounds.init();

		// Registered on both sides -- the client needs the codecs to encode, the server to decode.
		PayloadTypeRegistry.playC2S().register(WebShotPayload.TYPE, WebShotPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(CobwebBombPayload.TYPE, CobwebBombPayload.CODEC);

		ServerPlayNetworking.registerGlobalReceiver(WebShotPayload.TYPE, (payload, context) -> {
			ServerPlayer sender = context.player();
			// Network threads must not touch world state; hop to the server thread.
			context.server().execute(() -> webEntity(sender, payload.entityId()));
		});

		ServerPlayNetworking.registerGlobalReceiver(CobwebBombPayload.TYPE, (payload, context) -> {
			ServerPlayer sender = context.player();
			context.server().execute(() -> {
				if (WebPowers.hasWebslinger(sender)) {
					WebPowers.fireCobwebBomb(sender);
				}
			});
		});

		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
			SpideyCommand.register(dispatcher));

		// Spider-Man does not take fall damage.
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
			!(entity instanceof Player player
				&& source.is(DamageTypeTags.IS_FALL)
				&& WebPowers.hasWebslinger(player)));

		ServerTickEvents.END_SERVER_TICK.register(WebPowers::tickCleanup);

		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(entries -> {
			entries.accept(new ItemStack(WebswingItems.WEB_SUITCASE));
			entries.accept(new ItemStack(WebswingItems.WEBSLINGER));
		});

		LOGGER.info("Webswing loaded");
	}

	private static void webEntity(ServerPlayer sender, int entityId) {
		if (!WebPowers.hasWebslinger(sender)) {
			return;
		}

		ServerLevel level = sender.serverLevel();
		Entity target = level.getEntity(entityId);

		if (!(target instanceof LivingEntity living) || living.isRemoved() || living == sender) {
			return;
		}
		// Never trust a client-supplied entity id without re-checking reach.
		if (living.distanceToSqr(sender) > MAX_WEB_RANGE_SQR) {
			return;
		}

		WebPowers.pin(living);

		level.sendParticles(
			new net.minecraft.core.particles.BlockParticleOption(
				net.minecraft.core.particles.ParticleTypes.BLOCK,
				net.minecraft.world.level.block.Blocks.COBWEB.defaultBlockState()),
			living.getX(), living.getY() + living.getBbHeight() * 0.5, living.getZ(),
			40, 0.3, 0.4, 0.3, 0.0);

		level.playSound(null, living.blockPosition(), SoundEvents.WOOL_HIT, SoundSource.PLAYERS, 0.8F, 1.6F);
	}
}
