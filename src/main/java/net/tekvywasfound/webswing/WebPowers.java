package net.tekvywasfound.webswing;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Server-side powers and the shared "are you Spider-Man yet" check. */
public final class WebPowers {
	/** How long a webbed mob stays stuck, in ticks. */
	public static final int WEB_DURATION = 120;
	/**
	 * Slowness 7+ zeroes movement speed outright, and jump boost at a very high
	 * amplifier wraps to negative, which stops them hopping out of it.
	 */
	private static final int PIN_SLOWNESS = 9;
	private static final int PIN_NO_JUMP = 200;

	/** Cobweb bomb tuning. */
	private static final double BOMB_RANGE = 32.0;
	private static final double BOMB_RADIUS = 2.4;
	private static final int BOMB_LIFETIME = 400;

	/** Cobwebs we placed, scheduled to be cleaned up so the world isn't littered. */
	private static final List<PlacedWeb> PLACED = new ArrayList<>();

	private record PlacedWeb(ServerLevel level, BlockPos pos, long expireAt) {
	}

	private WebPowers() {
	}

	/** Powers are gated on carrying the webslinger anywhere in your inventory. */
	public static boolean hasWebslinger(Player player) {
		return carries(player, WebswingItems.WEBSLINGER);
	}

	/** Has the unopened case -- one right-click away from the powers. */
	public static boolean hasSuitcase(Player player) {
		return carries(player, WebswingItems.WEB_SUITCASE);
	}

	private static boolean carries(Player player, Item item) {
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			if (player.getInventory().getItem(i).is(item)) {
				return true;
			}
		}
		return false;
	}

	/** Pin a single mob in place. */
	public static void pin(LivingEntity living) {
		living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, WEB_DURATION, PIN_SLOWNESS, false, true, true));
		living.addEffect(new MobEffectInstance(MobEffects.JUMP, WEB_DURATION, PIN_NO_JUMP, false, false, false));

		// Kill their momentum and force a position sync so the stop is instant on every client.
		living.setDeltaMovement(Vec3.ZERO);
		living.hurtMarked = true;
	}

	/**
	 * Cobweb bomb: hitscan out to BOMB_RANGE, then pack a ball of cobweb around the
	 * impact point. Anything caught inside is pinned as well.
	 */
	public static void fireCobwebBomb(ServerPlayer player) {
		ServerLevel level = player.serverLevel();

		Vec3 eye = player.getEyePosition(1.0F);
		Vec3 end = eye.add(player.getViewVector(1.0F).scale(BOMB_RANGE));
		BlockHitResult hit = level.clip(new ClipContext(
			eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));

		Vec3 center = hit.getType() == HitResult.Type.BLOCK ? hit.getLocation() : end;
		BlockPos origin = BlockPos.containing(center);
		long expireAt = level.getGameTime() + BOMB_LIFETIME;

		int radius = Mth.ceil(BOMB_RADIUS);
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dy = -radius; dy <= radius; dy++) {
				for (int dz = -radius; dz <= radius; dz++) {
					if (dx * dx + dy * dy + dz * dz > BOMB_RADIUS * BOMB_RADIUS) {
						continue;
					}
					BlockPos pos = origin.offset(dx, dy, dz);
					BlockState state = level.getBlockState(pos);
					// Only fill space that was already empty -- never eat someone's build.
					if (!state.canBeReplaced()) {
						continue;
					}
					level.setBlockAndUpdate(pos, Blocks.COBWEB.defaultBlockState());
					PLACED.add(new PlacedWeb(level, pos, expireAt));
				}
			}
		}

		// Anything standing in the blast is stuck too, not just slowed by the blocks.
		AABB blast = new AABB(origin).inflate(BOMB_RADIUS);
		for (Entity entity : level.getEntities(player, blast)) {
			if (entity instanceof LivingEntity living) {
				pin(living);
			}
		}

		level.sendParticles(
			new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COBWEB.defaultBlockState()),
			center.x, center.y, center.z, 80, BOMB_RADIUS * 0.5, BOMB_RADIUS * 0.5, BOMB_RADIUS * 0.5, 0.05);

		level.playSound(null, origin, SoundEvents.WOOL_PLACE, SoundSource.PLAYERS, 1.2F, 0.7F);
		// Server-side so other players hear the shot too, not just the thrower.
		level.playSound(null, player.blockPosition(), WebswingSounds.WEB_THWIP, SoundSource.PLAYERS, 0.9F, 0.75F);
	}

	/** Sweep expired cobwebs back to air. Cheap: the list is usually empty. */
	public static void tickCleanup(MinecraftServer server) {
		if (PLACED.isEmpty()) {
			return;
		}

		PLACED.removeIf(web -> {
			if (web.level().getGameTime() < web.expireAt()) {
				return false;
			}
			// Only clear it if it is still our cobweb -- a player may have mined or replaced it.
			if (web.level().getBlockState(web.pos()).is(Blocks.COBWEB)) {
				web.level().setBlockAndUpdate(web.pos(), Blocks.AIR.defaultBlockState());
			}
			return true;
		});
	}

	public static List<Component> instructions() {
		List<Component> lines = new ArrayList<>();
		lines.add(Component.literal("-- Spider Powers --").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
		lines.add(line("R", "Fire web / release", "Aim near a wall or ceiling. Swing assist finds the anchor."));
		lines.add(line("Space", "Reel in", "Shortens the rope mid-swing -- gains height."));
		lines.add(line("Shift", "Pay out slack", "Longer rope, wider arc."));
		lines.add(line("G", "Web shot", "Pins the mob you are looking at for 6 seconds."));
		lines.add(line("V", "Cobweb bomb", "Packs a ball of cobweb around the impact. Clears itself after 20s."));
		lines.add(Component.literal("Passive: no fall damage while carrying the webslinger.")
			.withStyle(ChatFormatting.GRAY));
		return lines;
	}

	private static Component line(String key, String name, String detail) {
		return Component.literal("")
			.append(Component.literal("[" + key + "] ").withStyle(ChatFormatting.RED))
			.append(Component.literal(name + " ").withStyle(ChatFormatting.WHITE))
			.append(Component.literal(detail).withStyle(ChatFormatting.GRAY));
	}
}
