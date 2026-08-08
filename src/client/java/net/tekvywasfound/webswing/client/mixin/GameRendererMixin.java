package net.tekvywasfound.webswing.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.tekvywasfound.webswing.client.WebswingClient;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Rolls the camera into the swing. bobHurt runs against the modelview pose every
 * frame regardless of the view-bobbing setting, so it is the one reliable place to
 * add a roll vanilla has no concept of.
 */
@Mixin(GameRenderer.class)
public class GameRendererMixin {
	@Inject(method = "bobHurt", at = @At("TAIL"))
	private void webswing$rollIntoSwing(PoseStack poseStack, float partialTick, CallbackInfo ci) {
		float roll = WebswingClient.getCameraRoll(partialTick);
		if (roll != 0.0F) {
			poseStack.mulPose(Axis.ZP.rotationDegrees(roll));
		}
	}
}
