package net.tekvywasfound.webswing.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** Inert on its own -- the mod checks for it in your inventory before allowing powers. */
public class WebslingerItem extends Item {
	public WebslingerItem(Properties properties) {
		super(properties);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.literal("R  swing   G  web shot   V  cobweb bomb")
			.withStyle(ChatFormatting.GRAY));
		tooltip.add(Component.literal("Run /spidey for the full briefing.")
			.withStyle(ChatFormatting.DARK_GRAY));
	}
}
