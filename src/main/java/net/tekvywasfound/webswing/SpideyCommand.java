package net.tekvywasfound.webswing;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

/** /spidey -- hands out the suitcase, and reprints the briefing any time after. */
public final class SpideyCommand {
	private SpideyCommand() {
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("spidey").executes(ctx -> {
			ServerPlayer player = ctx.getSource().getPlayerOrException();
			run(player);
			return 1;
		}));
	}

	private static void run(ServerPlayer player) {
		boolean powered = WebPowers.hasWebslinger(player);
		boolean hasCase = WebPowers.hasSuitcase(player);

		// Only hand out a case if they have neither -- otherwise repeated /spidey just
		// buries them in suitcases.
		if (!powered && !hasCase) {
			player.getInventory().placeItemBackInInventory(new ItemStack(WebswingItems.WEB_SUITCASE));
			player.level().playSound(null, player.blockPosition(),
				SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.8F, 0.8F);
			hasCase = true;
		}

		WebPowers.instructions().forEach(player::sendSystemMessage);

		// The next action goes last, where it is the line still on screen.
		if (powered) {
			player.sendSystemMessage(Component.literal("You already have the webslinger. Go swing.")
				.withStyle(ChatFormatting.GRAY));
		} else if (hasCase) {
			player.sendSystemMessage(Component.literal(
				">> Put the Suitcase in your hand and RIGHT-CLICK it to get your powers.")
				.withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
		}
	}
}
