package net.tekvywasfound.webswing.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;

/** Draws the web line and a marker on the anchor point. */
public final class WebRenderer {
	/** Segments in the rope. More = smoother sag curve. */
	private static final int SEGMENTS = 32;
	/** How far a fully slack rope droops, in blocks. */
	private static final double MAX_SAG = 2.5;
	/** Arm length of the cross drawn at the anchor. */
	private static final float MARKER_SIZE = 0.28F;
	/**
	 * RenderType.lines() draws one-pixel lines, which look like thread at distance.
	 * Three parallel offset lines read as an actual rope without a custom render type.
	 */
	private static final double STRAND_OFFSET = 0.022;

	private WebRenderer() {
	}

	public static void register() {
		// After translucents so the line composites over water and glass correctly.
		WorldRenderEvents.AFTER_TRANSLUCENT.register(WebRenderer::render);
	}

	private static void render(WorldRenderContext ctx) {
		Vec3 anchor = WebswingClient.getAnchor();
		if (anchor == null) {
			return;
		}

		Minecraft client = Minecraft.getInstance();
		LocalPlayer player = client.player;
		MultiBufferSource consumers = ctx.consumers();
		PoseStack pose = ctx.matrixStack();
		if (player == null || consumers == null || pose == null) {
			return;
		}

		float partial = ctx.tickCounter().getGameTimeDeltaPartialTick(false);
		Vec3 cam = ctx.camera().getPosition();
		Vec3 hand = handPosition(player, partial);

		// While the web is in flight the line only reaches part way -- that travel is
		// the shot animation.
		float progress = WebswingClient.getShotProgress(partial);
		Vec3 tip = hand.lerp(anchor, progress);
		boolean landed = progress >= 1.0F;

		// Slack rope sags; a taut one pulls straight. Same cue a real line gives you.
		// A web still in flight is dead straight.
		double sag = 0.0;
		if (landed) {
			double slack = Math.max(0.0, WebswingClient.getRopeLength() - hand.distanceTo(anchor));
			sag = Math.min(slack * 0.5, MAX_SAG);
		}

		pose.pushPose();
		// World space is camera-relative at render time.
		pose.translate(-cam.x, -cam.y, -cam.z);

		VertexConsumer vc = consumers.getBuffer(RenderType.lines());
		PoseStack.Pose last = pose.last();

		// Perpendicular pair used to fan the extra strands out sideways.
		Vec3 along = tip.subtract(hand);
		Vec3 side = along.cross(new Vec3(0.0, 1.0, 0.0));
		side = side.lengthSqr() < 1.0E-6 ? new Vec3(1.0, 0.0, 0.0) : side.normalize();
		Vec3 other = along.lengthSqr() < 1.0E-6 ? new Vec3(0.0, 0.0, 1.0) : along.normalize().cross(side);

		strand(vc, last, hand, tip, sag, Vec3.ZERO, 0.9F);
		strand(vc, last, hand, tip, sag, side.scale(STRAND_OFFSET), 0.55F);
		strand(vc, last, hand, tip, sag, other.scale(STRAND_OFFSET), 0.55F);

		if (landed) {
			drawMarker(vc, last, anchor);
		}

		pose.popPose();

		// Lines are not auto-flushed in this phase; force the draw.
		if (consumers instanceof MultiBufferSource.BufferSource source) {
			source.endBatch(RenderType.lines());
		}
	}

	/** One sagging strand from hand to tip, nudged sideways by {@code offset}. */
	private static void strand(VertexConsumer vc, PoseStack.Pose pose, Vec3 hand, Vec3 tip,
			double sag, Vec3 offset, float alpha) {
		Vec3 prev = hand;
		for (int i = 1; i <= SEGMENTS; i++) {
			double t = (double) i / SEGMENTS;
			Vec3 point = hand.lerp(tip, t);
			// sin() puts the droop in the middle and pins both ends; the same curve
			// fades the sideways offset out at the tips so the strands meet cleanly.
			double bulge = Math.sin(Math.PI * t);
			point = point.subtract(0.0, sag * bulge, 0.0).add(offset.scale(bulge));
			line(vc, pose, prev, point, 1.0F, 1.0F, 1.0F, alpha);
			prev = point;
		}
	}

	/** Roughly the right hand, so the line leaves the body instead of your eyeballs. */
	private static Vec3 handPosition(LocalPlayer player, float partial) {
		Vec3 eye = player.getPosition(partial).add(0.0, player.getEyeHeight(), 0.0);
		Vec3 look = player.getViewVector(partial);
		Vec3 right = new Vec3(-look.z, 0.0, look.x);

		if (right.lengthSqr() > 1.0E-6) {
			right = right.normalize();
		} else {
			right = Vec3.ZERO;
		}

		return eye.add(look.scale(0.35)).add(right.scale(0.32)).subtract(0.0, 0.25, 0.0);
	}

	/** Three crossed axes on the anchor point. */
	private static void drawMarker(VertexConsumer vc, PoseStack.Pose pose, Vec3 at) {
		line(vc, pose, at.subtract(MARKER_SIZE, 0, 0), at.add(MARKER_SIZE, 0, 0), 1.0F, 0.35F, 0.35F, 1.0F);
		line(vc, pose, at.subtract(0, MARKER_SIZE, 0), at.add(0, MARKER_SIZE, 0), 1.0F, 0.35F, 0.35F, 1.0F);
		line(vc, pose, at.subtract(0, 0, MARKER_SIZE), at.add(0, 0, MARKER_SIZE), 1.0F, 0.35F, 0.35F, 1.0F);
	}

	private static void line(VertexConsumer vc, PoseStack.Pose pose, Vec3 from, Vec3 to,
			float red, float green, float blue, float alpha) {
		Vec3 dir = to.subtract(from);
		double len = dir.length();
		if (len < 1.0E-6) {
			return;
		}
		dir = dir.scale(1.0 / len);

		float nx = (float) dir.x;
		float ny = (float) dir.y;
		float nz = (float) dir.z;

		vc.addVertex(pose, (float) from.x, (float) from.y, (float) from.z)
			.setColor(red, green, blue, alpha)
			.setNormal(pose, nx, ny, nz);
		vc.addVertex(pose, (float) to.x, (float) to.y, (float) to.z)
			.setColor(red, green, blue, alpha)
			.setNormal(pose, nx, ny, nz);
	}
}
