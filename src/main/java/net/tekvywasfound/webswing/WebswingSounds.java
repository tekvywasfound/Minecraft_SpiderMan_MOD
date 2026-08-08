package net.tekvywasfound.webswing;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

public final class WebswingSounds {
	/** The thwip. Played on every web fired. */
	public static final SoundEvent WEB_THWIP = register("web_thwip");

	private WebswingSounds() {
	}

	private static SoundEvent register(String name) {
		ResourceLocation id = ResourceLocation.fromNamespaceAndPath(WebswingMod.MOD_ID, name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	/** Touching the class runs the static initialisers above. */
	public static void init() {
	}
}
