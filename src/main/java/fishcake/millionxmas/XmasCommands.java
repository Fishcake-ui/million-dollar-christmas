package fishcake.millionxmas;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.commands.CommandPermissionLevels;

/** The /xmas commands. */
public final class XmasCommands {
	private XmasCommands() {
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("xmas")
			// /xmas guide : a fresh copy of the guide book. Anyone can use it.
			.then(Commands.literal("guide").executes(ctx -> {
				ServerPlayer player = ctx.getSource().getPlayerOrException();
				Money.giveStack(player, Guide.book());
				return 1;
			}))
			// /xmas next : Santa repeats what to make next and how. Anyone can use it.
			.then(Commands.literal("next").executes(ctx -> {
				Directions.tellNext(ctx.getSource().getPlayerOrException());
				return 1;
			}))
			// /xmas credits : shows the credits title again. Anyone can use it.
			.then(Commands.literal("credits").executes(ctx -> {
				ChristmasMode.showCredits(ctx.getSource().getPlayerOrException());
				return 1;
			}))
			// /xmas bench : opens Santa's Workbench without the block. Cheats only.
			.then(Commands.literal("bench").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS)).executes(ctx -> {
				WorkbenchMenu.open(ctx.getSource().getPlayerOrException(), null);
				return 1;
			}))
			// /xmas home : back to the hub (or the world spawn). The "I am stuck" button. Anyone can use it.
			.then(Commands.literal("home").executes(ctx -> {
				Travel.home(ctx.getSource().getPlayerOrException());
				return 1;
			}))
			// /xmas hub : builds the Snow Globe hub at 0, 64, 0 of the overworld. Cheats only, because it overwrites blocks.
			.then(Commands.literal("hub").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS)).executes(ctx -> {
				HubBuilder.build(ctx.getSource().getServer().overworld());
				ctx.getSource().sendSuccess(() -> Component.literal("Snow Globe hub built at 0, 64, 0 in the overworld.").withStyle(ChatFormatting.GREEN), true);
				return 1;
			}))
			// /xmas money <amount> : free money. Cheats only.
			.then(Commands.literal("money").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
				.then(Commands.argument("amount", IntegerArgument.integer(1, 64_000_000)).executes(ctx -> {
					ServerPlayer player = ctx.getSource().getPlayerOrException();
					long amount = IntegerArgument.getInteger(ctx, "amount");
					Money.give(player, amount);
					ctx.getSource().sendSuccess(() -> Component.literal("Gave " + Money.fmt(Money.payable(amount)) + ". Cheater.").withStyle(ChatFormatting.GOLD), false);
					return 1;
				}))));
	}
}
