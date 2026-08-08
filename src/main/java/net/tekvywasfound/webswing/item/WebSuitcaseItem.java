package net.tekvywasfound.webswing.item;

import net.tekvywasfound.webswing.WebPowers;
import net.tekvywasfound.webswing.WebswingItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.level.Level;

/** Right-click to trade the case for the webslinger. */
public class WebSuitcaseItem extends Item {
	public WebSuitcaseItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);

		if (!level.isClientSide()) {
			player.displayClientMessage(Component.literal("The webslinger is yours.")
				.withStyle(ChatFormatting.RED, ChatFormatting.BOLD), false);
			WebPowers.instructions().forEach(line -> player.displayClientMessage(line, false));
		}

		// Passing the player means the server skips them and their own client plays it,
		// so the sound fires exactly once rather than twice or not at all.
		level.playSound(player, player.blockPosition(), SoundEvents.CHEST_OPEN, SoundSource.PLAYERS, 0.7F, 1.3F);

		// The returned stack is what the game writes back into the hand slot, so the
		// swap has to happen through it -- anything placed into the inventory manually
		// gets clobbered by that write. This is the same helper buckets use.
		return InteractionResultHolder.sidedSuccess(
			ItemUtils.createFilledResult(stack, player, new ItemStack(WebswingItems.WEBSLINGER)),
			level.isClientSide());
	}
}
