package fishcake.millionxmas;

import java.util.Map;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Santa's directions. After every drone you make, Santa says what you made, what comes next,
 * shows the next recipe as a little picture in the chat, and says where the materials and the money come from.
 * /xmas next repeats it at any time. So does the compass button in Santa's Workbench.
 *
 * This file also remembers how far a player has got. It does that with small labels ("tags") on the
 * player: mx_made_d3 = made drone number 3.
 */
public final class Directions {
	// ---------------- TEXT YOU CAN CHANGE (index 0 = the $1 Drone ... index 6 = the $1,000,000 Drone) ----------------
	/** Where the materials of each drone come from. */
	private static final String[] WHERE = {
		"Paper, a stick and your $1 coin are all in the STARTER KIT chest.",
		"Candy Canes: North Pole (globe 1, west side of the hub). Break the red and white poles, then put a Candy Cane Block in a crafting table (2 canes) or the Candy Crusher (4 canes).",
		"Peppermint: Peppermint Ore in the North Pole, needs a stone pickaxe, then smelt or crush it. Holly Berries: break Holly Bushes in the North Pole.",
		"Gingerbread Men: 7 Gingerbread Blocks in a crafting table make 3. Gumdrops: Gumdrop Ore, needs an iron pickaxe. Both are in the Candy Kingdom (globe 2, carry your $100 AVEM).",
		"Jingle Bells: mobs in the Candy Kingdom drop them. Nutcracker Toy: craft it from 1 Gumdrop, 2 Jingle Bells and 2 Gingerbread Men.",
		"Star Shards: Star Ore glows in the Coal Realm (globe 3, carry your $10,000 AVEM), needs a diamond pickaxe. Reindeer Antlers: the minions there drop them.",
		"Christmas Spirit: craft Candy Cane + Peppermint + Gingerbread Man + Gumdrop + Star Shard. RX 8 Horn: craft the RX 8 Bell, ring it in the Coal Realm and beat RX 8.",
	};
	/** How to get the price bill of each step. */
	private static final String[] MONEY_HOW = {
		"You start with a $1 coin.",
		"$10: mobs drop coins. Faster: wrap a treat or toy in the Gift Wrapper and post the Present in Santa's Mailbox.",
		"$100: keep posting Presents. The Elf Bank turns ten small bills into one big bill.",
		"$1,000: Candy Kingdom mobs pay more. Golden Wrapping Paper pays 3 times as much.",
		"$10,000: wrap Nutcracker Toys and Snow Globe Toys. Bank everything.",
		"$100,000: Coal Realm mobs pay the most. RX 8 drops $50,000.",
		"$1,000,000: ten $100,000 bills in the Elf Bank. Take your time. Santa is not going anywhere.",
	};

	private Directions() {
	}

	// ---------------- progress ----------------

	private static String tag(int tier) {
		return "mx_made_d" + tier;
	}

	/** The highest drone number this player has made. 0 = none yet. */
	public static int highestMade(ServerPlayer player) {
		for (int tier = 7; tier >= 1; tier--) {
			if (player.entityTags().contains(tag(tier))) {
				return tier;
			}
		}
		return 0;
	}

	/** How big this player's workbench grid is: 3, 4, 5 or 6. Creative players always get 6. */
	public static int gridSize(ServerPlayer player) {
		if (player.isCreative()) {
			return 6;
		}
		return BenchRecipes.gridAfterMaking(highestMade(player));
	}

	/** Copies the progress labels from the old body to the new one after dying. */
	public static void copyProgress(ServerPlayer oldPlayer, ServerPlayer newPlayer) {
		for (String t : oldPlayer.entityTags()) {
			if (t.startsWith("mx_")) {
				newPlayer.addTag(t);
			}
		}
	}

	// ---------------- talking ----------------

	private static void santa(ServerPlayer player, String text) {
		player.sendSystemMessage(Component.literal("[Santa] ").withStyle(ChatFormatting.RED).append(Component.literal(text).withStyle(ChatFormatting.WHITE)));
	}

	private static void note(ServerPlayer player, String text, ChatFormatting colour) {
		player.sendSystemMessage(Component.literal("  " + text).withStyle(colour));
	}

	/** Called by the workbench right after a drone was made there. */
	public static void onCrafted(ServerPlayer player, BenchRecipes.Recipe recipe) {
		int sizeBefore = gridSize(player);
		player.addTag(tag(recipe.tier()));
		int sizeAfter = gridSize(player);

		player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.7F, 1.3F);
		santa(player, "Ho ho ho! You made the " + recipe.resultName() + "!");
		if (recipe.tier() == 1) {
			note(player, "Hold it. Left click: red laser. Hold right click and let go: charged shot.", ChatFormatting.AQUA);
			note(player, "Sneak + right click: it flies beside you and shoots on its own.", ChatFormatting.AQUA);
		}
		if (sizeAfter > sizeBefore) {
			santa(player, "Your workbench just grew to " + sizeAfter + " x " + sizeAfter + ". Bigger recipes fit now.");
			player.level().playSound(null, player.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE.value(), SoundSource.PLAYERS, 0.6F, 1.0F);
			Achievements.grant(player, Achievements.BIGGER_BENCH);
			if (sizeAfter >= 6) {
				Achievements.grant(player, Achievements.BIGGEST_BENCH);
			}
		}
		if (recipe.tier() >= 7) {
			santa(player, "That is the last AVEM. One million dollars. Nothing flies higher. Merry Christmas.");
			return;
		}
		tellNext(player);
	}

	/** /xmas next, the compass button, and after every craft: what to make next and how. */
	public static void tellNext(ServerPlayer player) {
		int made = highestMade(player);
		if (made >= 7) {
			santa(player, "You made every AVEM. Go and enjoy your million.");
			return;
		}
		int next = made + 1;
		BenchRecipes.Recipe recipe = BenchRecipes.find(next);
		if (recipe == null) {
			return;
		}
		if (made == 0) {
			santa(player, "Start here: open the STARTER KIT chest in the hub, then right-click Santa's Workbench next to it.");
		}
		santa(player, "Next: the " + recipe.resultName() + ". Lay this out on Santa's Workbench:");
		for (String row : recipe.rows()) {
			// One letter per slot, '-' for an empty slot, with spaces so the columns line up in the chat.
			StringBuilder line = new StringBuilder("    ");
			for (char c : row.toCharArray()) {
				line.append(c == '.' ? '-' : c).append("  ");
			}
			player.sendSystemMessage(Component.literal(line.toString()).withStyle(ChatFormatting.YELLOW));
		}
		MutableComponent legend = Component.literal("  ");
		boolean first = true;
		for (Map.Entry<Character, Item> entry : recipe.key().entrySet()) {
			legend.append(Component.literal((first ? "" : ",  ") + entry.getKey() + " = ").withStyle(ChatFormatting.YELLOW))
				.append(Component.literal(new ItemStack(entry.getValue()).getHoverName().getString()).withStyle(ChatFormatting.WHITE));
			first = false;
		}
		player.sendSystemMessage(legend);
		note(player, "Where: " + WHERE[next - 1], ChatFormatting.GRAY);
		note(player, "Money: " + MONEY_HOW[next - 1], ChatFormatting.GRAY);
		note(player, "Forgot? Type /xmas next, or click the book in the workbench to see every recipe.", ChatFormatting.DARK_GRAY);
	}

	/** The first things a new player is told, a few seconds after the welcome. */
	public static void firstSteps(ServerPlayer player) {
		santa(player, "Here is what to do:");
		note(player, "1. Open the STARTER KIT chest in front of you and take everything.", ChatFormatting.YELLOW);
		note(player, "2. Right-click SANTA'S WORKBENCH beside it.", ChatFormatting.YELLOW);
		note(player, "3. Put paper, the $1 coin and a stick in a column. Click the AVEM on the right.", ChatFormatting.YELLOW);
		note(player, "4. Walk west to the globes and right-click globe 1: the North Pole.", ChatFormatting.YELLOW);
		note(player, "After every AVEM I will tell you the next step. Lost? Type /xmas next", ChatFormatting.GRAY);
	}
}
