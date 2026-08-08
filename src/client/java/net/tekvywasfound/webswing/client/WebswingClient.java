package net.tekvywasfound.webswing.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.tekvywasfound.webswing.WebPowers;
import net.tekvywasfound.webswing.WebswingMod;
import net.tekvywasfound.webswing.WebswingSounds;
import net.tekvywasfound.webswing.net.CobwebBombPayload;
import net.tekvywasfound.webswing.net.WebShotPayload;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

public class WebswingClient implements ClientModInitializer {
	/** Max distance we will look for a swing anchor. */
	public static final double MAX_ANCHOR_RANGE = 48.0;
	/** Max distance a web shot can reach a mob. Server enforces its own, larger, bound. */
	public static final double MAX_WEB_SHOT_RANGE = 40.0;

	/** Rope bounds. The rope never stretches past MAX_ROPE or reels in past MIN_ROPE. */
	private static final double MIN_ROPE = 3.0;
	private static final double MAX_ROPE = 48.0;

	/** Blocks per tick the rope shortens/lengthens while jump/sneak is held. */
	private static final double REEL_SPEED = 0.6;
	private static final double SLACK_SPEED = 0.5;
	/**
	 * Passive shortening while you fall through the arc. This is what actually makes
	 * the swing gain height instead of decaying -- it is the whole Spider-Man trick.
	 */
	private static final double AUTO_REEL = 0.055;

	/** How hard the rope reels back overshoot. */
	private static final double STIFFNESS = 0.55;
	/**
	 * Cap on how much overshoot is corrected in one tick. Without this, attaching at
	 * long range yanks you hard enough to look like a teleport.
	 */
	private static final double MAX_CORRECTION = 0.8;
	/** Tangential thrust toward where you are looking -- lets you pump the swing. */
	private static final double SWING_BOOST = 0.035;
	/** Slight bleed so a swing eventually settles instead of oscillating forever. */
	private static final double AIR_DRAG = 0.997;
	/** Letting go at the bottom of an arc should launch you, not just drop the rope. */
	private static final double RELEASE_BOOST = 1.15;
	/** Hard ceiling on swing speed, blocks/tick. Roughly 60 blocks/second. */
	private static final double MAX_SPEED = 3.0;

	/** Ticks the web takes to fly out before it grabs. Pure feel: 4 ticks is 200ms. */
	private static final int SHOT_TRAVEL_TICKS = 4;

	/** Swing assist: how wide a cone we search for a better anchor than dead centre. */
	private static final float ASSIST_CONE_DEG = 26.0F;
	private static final int ASSIST_RINGS = 2;
	private static final int ASSIST_SPOKES = 8;

	/** Camera roll, degrees, and how fast it eases toward the target. */
	private static final float MAX_ROLL = 22.0F;
	private static final float ROLL_PER_SPEED = 14.0F;
	private static final float ROLL_SMOOTH = 0.18F;

	/** Wind rushes past above this speed, at most once every this many ticks. */
	private static final double WIND_SPEED = 1.1;
	private static final int WIND_INTERVAL = 11;

	private static KeyMapping swingKey;
	private static KeyMapping webShotKey;
	private static KeyMapping cobwebBombKey;

	/** Anchor of the active swing, or null when not swinging. */
	private static Vec3 anchor = null;
	/** Length of the active rope. Only meaningful while anchor != null. */
	private static double ropeLength = 0.0;

	/** Counts up while the web is still flying toward the anchor. */
	private static int shotTicks = 0;
	private static int prevShotTicks = 0;

	/** Camera roll, kept as prev/current so the renderer can interpolate sub-tick. */
	private static float roll = 0.0F;
	private static float prevRoll = 0.0F;

	private static int windCooldown = 0;

	@Override
	public void onInitializeClient() {
		swingKey = registerKey("swing", GLFW.GLFW_KEY_R);
		webShotKey = registerKey("web_shot", GLFW.GLFW_KEY_G);
		// NOT C -- vanilla binds that to saveToolbarActivator, and Minecraft only
		// delivers a key press to one mapping, so a shared key silently dies.
		cobwebBombKey = registerKey("cobweb_bomb", GLFW.GLFW_KEY_V);

		ClientTickEvents.END_CLIENT_TICK.register(this::onClientTick);
		WebRenderer.register();
	}

	private static KeyMapping registerKey(String name, int code) {
		return KeyBindingHelper.registerKeyBinding(new KeyMapping(
			"key." + WebswingMod.MOD_ID + "." + name,
			InputConstants.Type.KEYSYM,
			code,
			"key.categories." + WebswingMod.MOD_ID
		));
	}

	private void onClientTick(Minecraft client) {
		LocalPlayer player = client.player;
		if (player == null || client.level == null) {
			anchor = null;
			return;
		}

		// consumeClick() drains the press queue, so this fires once per keypress.
		while (swingKey.consumeClick()) {
			if (!requirePowers(player)) {
				continue;
			}
			if (anchor == null) {
				attach(client, player, client.level);
			} else {
				release(client, player);
			}
		}

		while (webShotKey.consumeClick()) {
			if (requirePowers(player)) {
				fireWebShot(client, player);
			}
		}

		while (cobwebBombKey.consumeClick()) {
			if (requirePowers(player)) {
				fireCobwebBomb(client, player);
			}
		}

		// Powers can be lost mid-swing by dropping the webslinger.
		if (anchor != null && !WebPowers.hasWebslinger(player)) {
			anchor = null;
		}

		prevShotTicks = shotTicks;
		if (anchor != null) {
			if (shotTicks < SHOT_TRAVEL_TICKS) {
				// Web is still in flight -- it hasn't grabbed anything yet, so no physics.
				shotTicks++;
				if (shotTicks == SHOT_TRAVEL_TICKS) {
					onWebLanded(client, player);
				}
			} else {
				applySwing(client, player);
				playWind(client, player);
			}
		}

		updateRoll(player);
	}

	private static boolean requirePowers(LocalPlayer player) {
		if (WebPowers.hasWebslinger(player)) {
			return true;
		}
		// Two very different situations -- telling someone holding the case to run
		// /spidey again just sends them in a circle.
		if (WebPowers.hasSuitcase(player)) {
			player.displayClientMessage(Component.literal(
				"Hold the suitcase and right-click to open it.")
				.withStyle(ChatFormatting.YELLOW), true);
		} else {
			player.displayClientMessage(Component.literal(
				"You need the webslinger. Run /spidey")
				.withStyle(ChatFormatting.YELLOW), true);
		}
		return false;
	}

	private static void attach(Minecraft client, LocalPlayer player, Level level) {
		Vec3 found = findAnchor(player, level);
		if (found == null) {
			// Dry fire: same thwip, quieter, so a miss still feels like you shot something.
			playLocal(client, player, WebswingSounds.WEB_THWIP, 0.45F, 1.15F);
			player.swing(InteractionHand.MAIN_HAND);
			player.displayClientMessage(Component.literal("no anchor in range"), true);
			return;
		}

		anchor = found;
		shotTicks = 0;
		prevShotTicks = 0;
		// The rope starts at whatever slack you fired with, so a long shot gives a wide
		// arc and a short one snaps you around tightly.
		ropeLength = Mth.clamp(anchor.distanceTo(player.position()), MIN_ROPE, MAX_ROPE);

		player.swing(InteractionHand.MAIN_HAND);
		playLocal(client, player, WebswingSounds.WEB_THWIP, 0.9F, 1.0F);
	}

	/** The moment the web actually grabs, a few ticks after you pressed the key. */
	private static void onWebLanded(Minecraft client, LocalPlayer player) {
		playLocal(client, player, SoundEvents.WOOL_HIT, 0.8F, 1.5F);
	}

	private static void release(Minecraft client, LocalPlayer player) {
		boolean wasAttached = shotTicks >= SHOT_TRAVEL_TICKS;
		anchor = null;

		if (!wasAttached) {
			return;
		}

		// Carry the arc's momentum out of the swing instead of dropping it.
		Vec3 vel = player.getDeltaMovement();
		if (vel.horizontalDistance() > 0.35) {
			player.setDeltaMovement(new Vec3(
				vel.x * RELEASE_BOOST,
				vel.y > 0 ? vel.y * RELEASE_BOOST : vel.y,
				vel.z * RELEASE_BOOST));
		}

		playLocal(client, player, SoundEvents.WOOL_BREAK, 0.6F, 1.7F);
	}

	/**
	 * One tick of rope constraint. Vanilla gravity still runs as normal -- all we do
	 * is refuse to let the player travel further from the anchor than the rope allows,
	 * which turns that gravity into a pendulum.
	 */
	private static void applySwing(Minecraft client, LocalPlayer player) {
		Vec3 toAnchor = anchor.subtract(player.position());
		double dist = toAnchor.length();

		// Snapped rope: too far to be plausible, or we are sitting on top of the anchor.
		if (dist > MAX_ANCHOR_RANGE * 1.5 || dist < 1.0E-4) {
			anchor = null;
			playLocal(client, player, SoundEvents.WOOL_BREAK, 0.7F, 0.8F);
			player.displayClientMessage(Component.literal("web snapped"), true);
			return;
		}

		Vec3 dir = toAnchor.scale(1.0 / dist);
		Vec3 vel = player.getDeltaMovement();

		if (client.options.keyJump.isDown()) {
			ropeLength = Math.max(MIN_ROPE, ropeLength - REEL_SPEED);
		} else if (client.options.keyShift.isDown()) {
			ropeLength = Math.min(MAX_ROPE, ropeLength + SLACK_SPEED);
		} else if (vel.y < 0) {
			// Reel in only on the way down. Doing it on the way up would drag you into
			// the anchor; doing it on the way down is what converts a fall into height.
			ropeLength = Math.max(MIN_ROPE, ropeLength - AUTO_REEL);
		}

		if (dist > ropeLength) {
			// A rope pulls, never pushes, so only the outward component is cancelled.
			// Sideways momentum passes through untouched -- that is the swing.
			double outward = -vel.dot(dir);
			if (outward > 0) {
				vel = vel.add(dir.scale(outward));
			}
			// Then reel back the slack we overshot, capped so a long attach eases in
			// rather than snapping.
			double correction = Math.min(dist - ropeLength, MAX_CORRECTION) * STIFFNESS;
			vel = vel.add(dir.scale(correction));
		}

		// Thrust along the tangent (look direction with the rope component removed) so
		// you can build speed across the arc instead of just hanging there.
		Vec3 look = player.getViewVector(1.0F);
		Vec3 tangent = look.subtract(dir.scale(look.dot(dir)));
		if (tangent.lengthSqr() > 1.0E-6) {
			vel = vel.add(tangent.normalize().scale(SWING_BOOST));
		}

		vel = vel.scale(AIR_DRAG);
		if (vel.length() > MAX_SPEED) {
			vel = vel.normalize().scale(MAX_SPEED);
		}

		player.setDeltaMovement(vel);
		// Swinging past the ground shouldn't count as a fall.
		player.resetFallDistance();
	}

	/** Web shot: pin whatever mob the crosshair is on. */
	private static void fireWebShot(Minecraft client, LocalPlayer player) {
		player.swing(InteractionHand.MAIN_HAND);
		playLocal(client, player, WebswingSounds.WEB_THWIP, 0.9F, 1.15F);

		Entity target = findEntityTarget(client, player);
		if (target == null) {
			player.displayClientMessage(Component.literal("nothing to web"), true);
			return;
		}
		// The server owns mob state, so it applies the effects; we only report the hit.
		ClientPlayNetworking.send(new WebShotPayload(target.getId()));
		player.displayClientMessage(
			Component.literal("webbed ").append(target.getDisplayName()), true);
	}

	/** Cobweb bomb: the server does the aiming, so we only announce the press. */
	private static void fireCobwebBomb(Minecraft client, LocalPlayer player) {
		player.swing(InteractionHand.OFF_HAND);
		// Pitched down -- a heavier payload than a swing line.
		playLocal(client, player, WebswingSounds.WEB_THWIP, 1.0F, 0.75F);
		ClientPlayNetworking.send(CobwebBombPayload.INSTANCE);
	}

	private static Entity findEntityTarget(Minecraft client, LocalPlayer player) {
		Vec3 eye = player.getEyePosition(1.0F);
		Vec3 view = player.getViewVector(1.0F);
		Vec3 end = eye.add(view.scale(MAX_WEB_SHOT_RANGE));
		AABB search = player.getBoundingBox()
			.expandTowards(view.scale(MAX_WEB_SHOT_RANGE)).inflate(1.0);

		EntityHitResult hit = ProjectileUtil.getEntityHitResult(
			client.level, player, eye, end, search,
			e -> e instanceof LivingEntity && e.isPickable() && !e.isSpectator() && e != player);

		return hit == null ? null : hit.getEntity();
	}

	/**
	 * Swing assist. A single centre ray is brutal to aim with at speed, so we fan a
	 * cone of rays and keep the best hit -- scored by how far above you it is, since
	 * a high anchor is the one that actually gives a good arc.
	 */
	private static Vec3 findAnchor(LocalPlayer player, Level level) {
		Vec3 eye = player.getEyePosition(1.0F);
		Vec3 look = player.getViewVector(1.0F);

		// Orthonormal basis around the look vector, so the cone is screen-aligned.
		Vec3 right = look.cross(new Vec3(0.0, 1.0, 0.0));
		if (right.lengthSqr() < 1.0E-6) {
			right = new Vec3(1.0, 0.0, 0.0);
		}
		right = right.normalize();
		Vec3 up = right.cross(look).normalize();

		Vec3 best = null;
		double bestScore = Double.NEGATIVE_INFINITY;

		for (int ring = 0; ring <= ASSIST_RINGS; ring++) {
			int spokes = ring == 0 ? 1 : ASSIST_SPOKES;
			double spread = Math.tan(Math.toRadians(ASSIST_CONE_DEG)) * ring / ASSIST_RINGS;

			for (int spoke = 0; spoke < spokes; spoke++) {
				double theta = 2.0 * Math.PI * spoke / spokes;
				Vec3 dir = look
					.add(right.scale(Math.cos(theta) * spread))
					.add(up.scale(Math.sin(theta) * spread))
					.normalize();

				Vec3 hit = castAnchor(player, level, eye, dir);
				if (hit == null) {
					continue;
				}

				// Prefer anchors well above the player; penalise distance mildly so a
				// close good anchor beats a far marginal one.
				double height = hit.y - player.getY();
				if (height < 1.0) {
					continue;
				}
				double score = height - hit.distanceTo(eye) * 0.15 - ring * 0.4;
				if (score > bestScore) {
					bestScore = score;
					best = hit;
				}
			}
		}

		// Nothing overhead: fall back to whatever is dead centre so aiming still works.
		return best != null ? best : castAnchor(player, level, eye, look);
	}

	private static Vec3 castAnchor(LocalPlayer player, Level level, Vec3 eye, Vec3 dir) {
		BlockHitResult hit = level.clip(new ClipContext(
			eye, eye.add(dir.scale(MAX_ANCHOR_RANGE)),
			ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));

		return hit.getType() == HitResult.Type.BLOCK ? hit.getLocation() : null;
	}

	/** Lean into the arc. Roll tracks how much of your speed is sideways. */
	private static void updateRoll(LocalPlayer player) {
		float target = 0.0F;

		if (anchor != null && shotTicks >= SHOT_TRAVEL_TICKS) {
			Vec3 vel = player.getDeltaMovement();
			Vec3 look = player.getViewVector(1.0F);
			Vec3 right = new Vec3(-look.z, 0.0, look.x);
			if (right.lengthSqr() > 1.0E-6) {
				double lateral = vel.dot(right.normalize());
				target = (float) Mth.clamp(lateral * ROLL_PER_SPEED, -MAX_ROLL, MAX_ROLL);
			}
		}

		prevRoll = roll;
		roll += (target - roll) * ROLL_SMOOTH;
	}

	/** Rush of air, rate-limited so it reads as wind and not a machine gun. */
	private static void playWind(Minecraft client, LocalPlayer player) {
		if (windCooldown > 0) {
			windCooldown--;
			return;
		}
		double speed = player.getDeltaMovement().length();
		if (speed < WIND_SPEED) {
			return;
		}
		float volume = (float) Mth.clamp((speed - WIND_SPEED) / (MAX_SPEED - WIND_SPEED), 0.15, 1.0) * 0.5F;
		playLocal(client, player, SoundEvents.ELYTRA_FLYING, volume, 1.1F);
		windCooldown = WIND_INTERVAL;
	}

	private static void playLocal(Minecraft client, LocalPlayer player, SoundEvent sound, float volume, float pitch) {
		if (client.level == null) {
			return;
		}
		client.level.playLocalSound(player.getX(), player.getY(), player.getZ(),
			sound, SoundSource.PLAYERS, volume, pitch, false);
	}

	public static Vec3 getAnchor() {
		return anchor;
	}

	public static double getRopeLength() {
		return ropeLength;
	}

	/** 0 while the web is still flying, 1 once it has grabbed. Eased for the renderer. */
	public static float getShotProgress(float partialTick) {
		float ticks = Mth.lerp(partialTick, prevShotTicks, shotTicks);
		float t = Mth.clamp(ticks / SHOT_TRAVEL_TICKS, 0.0F, 1.0F);
		// Ease out: the web leaves the wrist fast and decelerates into the anchor.
		return 1.0F - (1.0F - t) * (1.0F - t);
	}

	public static float getCameraRoll(float partialTick) {
		return Mth.lerp(partialTick, prevRoll, roll);
	}
}
