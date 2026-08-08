package net.tekvywasfound.webswing;

import net.tekvywasfound.webswing.item.WebSuitcaseItem;
import net.tekvywasfound.webswing.item.WebslingerItem;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

public final class WebswingItems {
	/** The suitcase you get from /spidey. Right-click to open it. */
	public static final Item WEB_SUITCASE = register("web_suitcase",
		new WebSuitcaseItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));

	/** Carrying this anywhere in your inventory is what grants the powers. */
	public static final Item WEBSLINGER = register("webslinger",
		new WebslingerItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));

	private WebswingItems() {
	}

	private static Item register(String name, Item item) {
		return Registry.register(BuiltInRegistries.ITEM,
			ResourceLocation.fromNamespaceAndPath(WebswingMod.MOD_ID, name), item);
	}

	/** Touching the class runs the static initialisers above. */
	public static void init() {
	}
}
