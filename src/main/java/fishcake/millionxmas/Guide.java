package fishcake.millionxmas;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;

/** The in-game instruction book. Every player gets one when they first join. */
public final class Guide {
	/** One entry = one page of the book. Keep pages short or the text runs off the page. */
	private static final String[] PAGES = {
		"MILLION DOLLAR\nCHRISTMAS\n\nSeven AVEMs.\n$1 up to $1,000,000.\n\nEarn money, build the next AVEM, travel further.\n\nSanta is watching.\nMostly.\n\nMade by\nFishcake #84134",
		"THE LOOP\n\n1. Find treats and toys.\n2. Wrap them in the Gift Wrapper.\n3. Post the Presents in Santa's Mailbox for money.\n4. Build the next AVEM with its price bill.\n\nMobs drop money too.",
		"YOUR AVEM\nHold it in your hand.\n\nLeft click:\nred laser.\n\nHold right click, let go: charged shot, up to 3 times as strong.\n\nSneak + right click: it flies beside you and shoots on its own.",
		"BATTERY\nThe bar on the AVEM is its battery.\n\nNormal shot: 2.\nCharged shot: 3\n(1.5 times).\n\nEmpty? It refills by itself. Money on an anvil refills it at once.\nAn AVEM never breaks.",
		"SANTA'S WORKBENCH\nAVEMs are made here, not in a crafting table.\n\nThe grid starts at 3 x 3 and grows as you build: 4 x 4, 5 x 5, 6 x 6.\n\nBook button: every recipe.\nCompass button: what to do next.",
		"AVEM RECIPES\nMaterials are the wings, the price bill is the engine, your old AVEM goes underneath.\n\n$1: paper, coin, stick.\n$10: Candy Canes.\n$100: Peppermint, Holly Berries.\n$1,000: Gingerbread Men, Gumdrops.",
		"AVEM RECIPES 2\n\n$10,000: Jingle Bells, Nutcracker Toy.\n$100,000: Star Shards, Reindeer Antler.\n$1,000,000: Christmas Spirit, the RX 8 Horn and a Star Shard.\n\nLost? /xmas next",
		"AVEM POWERS\n$10: item magnet.\n$100: charged shots freeze. Slows monsters.\n$1,000: speed, feeds you.\n$10,000: full charge bursts. Shield, jump.\n$100,000: heals you.\n$1,000,000: full charge calls down stars. Triple laser.",
		"MACHINES\n\nNo screens.\nRight-click with an item to put it in.\nEmpty hand: look inside.\nSneak + empty hand: take it back out.\n\nHoppers work: top feeds, bottom collects.",
		"CANDY CRUSHER\nOres give 2, a furnace gives 1.\nCandy Cane Block gives 4 Candy Canes.\n\nGIFT WRAPPER\nWrapping Paper + a treat or toy = a Present.\nGolden paper pays 3 times more.",
		"SANTA'S MAILBOX\nPresents in, money out.\n\nELF BANK\nPut money in. Sneak + right-click with an empty hand to take it out in the BIGGEST bills.\nTen small bills become one big bill.",
		"THE GLOBES\nRight-click a globe to travel.\n\n1 North Pole: open to all.\n2 Candy Kingdom: carry a $100 AVEM.\n3 Coal Realm: carry a $10,000 AVEM.\n\nThe Home Globe on each arrival pad takes you back.",
		"NORTH POLE\nCandy cane poles, holly bushes, peppermint ore, wood and normal ores.\n\nCANDY KINGDOM\nGingerbread ground, gumdrop trees and gumdrop ore.\nMobs drop Jingle Bells.",
		"COAL REALM\nStar Ore glows in the dark.\nMinions drop Reindeer Antlers.\n\nRX 8\nCraft the RX 8 Bell and ring it here.\nA six block tall war machine answers.\nHe drops the RX 8 Horn.\nBring the $100,000 AVEM.",
		"CANDY\nCandy canes, peppermint, gumdrops, gingerbread men and the candy blocks can all be eaten.\n\nSanta would rather you did not.",
		"CREDITS\n\nMade by\nFishcake #84134\n\nSpecial thanks\nAlan Walker\nand all the Walkers",
		"RULES\nThe Snow Globe is protected. You cannot break it.\nYou keep your items when you die.\n\nStuck? /xmas home\nLost this book? /xmas guide\nWhat next? /xmas next\n\nP.S. Not every present is nice.",
	};

	private Guide() {
	}

	public static ItemStack book() {
		List<Filterable<Component>> pages = new ArrayList<>();
		for (String page : PAGES) {
			pages.add(Filterable.passThrough(Component.literal(page)));
		}
		ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
		book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Christmas Guide"), "Santa", 0, pages, true));
		return book;
	}
}
