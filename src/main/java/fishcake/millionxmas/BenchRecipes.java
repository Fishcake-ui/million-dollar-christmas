package fishcake.millionxmas;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The recipes of Santa's Workbench: the seven drones.
 * They are written here as little pictures. Each letter is one slot, '.' is an empty slot.
 * The pictures get bigger with every step, which is why the workbench grid has to grow:
 *   $1 and $10 drones            fit in 3 x 3
 *   $100 and $1,000 drones       need 4 x 4
 *   $10,000 and $100,000 drones  need 5 x 5
 *   the $1,000,000 drone         needs 6 x 6
 * To change a recipe, change its picture or its letters below.
 */
public final class BenchRecipes {
	/** One recipe. rows = the picture, key = what each letter stands for. */
	public record Recipe(int tier, String[] rows, Map<Character, Item> key, Item result) {
		public int width() {
			return rows[0].length();
		}

		public int height() {
			return rows.length;
		}

		/** The item in one slot of the picture, or null for an empty slot. */
		public Item at(int row, int col) {
			char c = rows[row].charAt(col);
			return c == '.' ? null : key.get(c);
		}

		public String resultName() {
			return new ItemStack(result).getHoverName().getString();
		}

		/** The grid size this recipe needs (3 to 6). */
		public int gridNeeded() {
			return gridForTier(tier);
		}
	}

	public static final List<Recipe> ALL = new ArrayList<>();

	static {
		Item[] bill = Money.ITEMS;
		Item[] d = ModItems.DRONES;

		// Every picture is a little drone: materials are the wings, the price bill is the engine,
		// and your old drone sits underneath to be rebuilt into the new one.
		add(1, d[0], new String[] {
			"P",
			"$",
			"S"}, 'P', Items.PAPER, '$', bill[0], 'S', Items.STICK);
		add(2, d[1], new String[] {
			"K.K",
			".$.",
			".D."}, 'K', ModItems.CANDY_CANE, '$', bill[1], 'D', d[0]);
		add(3, d[2], new String[] {
			".P.",
			"P.P",
			"H$H",
			".D."}, 'P', ModItems.PEPPERMINT, 'H', ModItems.HOLLY_BERRIES, '$', bill[2], 'D', d[1]);
		add(4, d[3], new String[] {
			".G.",
			"G.G",
			"U$U",
			".D."}, 'G', ModItems.GINGERBREAD_MAN, 'U', ModItems.GUMDROP, '$', bill[3], 'D', d[2]);
		add(5, d[4], new String[] {
			"..B..",
			".B.B.",
			"B.N.B",
			"..$..",
			"..D.."}, 'B', ModItems.JINGLE_BELL, 'N', ModItems.NUTCRACKER_TOY, '$', bill[4], 'D', d[3]);
		add(6, d[5], new String[] {
			"..A..",
			".A.A.",
			"A.R.A",
			"..$..",
			"..D.."}, 'A', ModItems.STAR_SHARD, 'R', ModItems.REINDEER_ANTLER, '$', bill[5], 'D', d[4]);
		add(7, d[6], new String[] {
			"..X..",
			".X.X.",
			"X.H.X",
			".X$X.",
			"..D..",
			"..A.."}, 'X', ModItems.CHRISTMAS_SPIRIT, 'H', ModItems.KRAMPUS_HORN, 'A', ModItems.STAR_SHARD, '$', bill[6], 'D', d[5]);
	}

	private BenchRecipes() {
	}

	/** The grid size the drone of this number needs. */
	public static int gridForTier(int tier) {
		return tier <= 2 ? 3 : tier <= 4 ? 4 : tier <= 6 ? 5 : 6;
	}

	/** The grid size a player has after making drones up to this number (0 = nothing made yet). */
	public static int gridAfterMaking(int highestTierMade) {
		return highestTierMade >= 6 ? 6 : highestTierMade >= 4 ? 5 : highestTierMade >= 2 ? 4 : 3;
	}

	/** letters = pairs of (letter, item). */
	private static void add(int tier, Item result, String[] rows, Object... letters) {
		Map<Character, Item> key = new LinkedHashMap<>();
		for (int i = 0; i < letters.length; i += 2) {
			key.put((Character) letters[i], (Item) letters[i + 1]);
		}
		ALL.add(new Recipe(tier, rows, key, result));
	}

	/** The recipe for the drone of this number (1 to 7), or null. */
	public static Recipe find(int tier) {
		for (Recipe recipe : ALL) {
			if (recipe.tier() == tier) {
				return recipe;
			}
		}
		return null;
	}

	/**
	 * Looks at what lies in the grid and returns the recipe it makes, or null.
	 * grid[row][col], top row first. The picture may sit anywhere in the grid, and may be mirrored left to right.
	 */
	public static Recipe match(ItemStack[][] grid) {
		int size = grid.length;
		int top = size, left = size, bottom = -1, right = -1;
		for (int r = 0; r < size; r++) {
			for (int c = 0; c < size; c++) {
				if (!grid[r][c].isEmpty()) {
					top = Math.min(top, r);
					bottom = Math.max(bottom, r);
					left = Math.min(left, c);
					right = Math.max(right, c);
				}
			}
		}
		if (bottom < 0) {
			return null; // the grid is empty
		}
		int h = bottom - top + 1;
		int w = right - left + 1;
		for (Recipe recipe : ALL) {
			if (recipe.height() != h || recipe.width() != w) {
				continue;
			}
			if (fits(recipe, grid, top, left, false) || fits(recipe, grid, top, left, true)) {
				return recipe;
			}
		}
		return null;
	}

	private static boolean fits(Recipe recipe, ItemStack[][] grid, int top, int left, boolean mirrored) {
		for (int r = 0; r < recipe.height(); r++) {
			for (int c = 0; c < recipe.width(); c++) {
				Item want = recipe.at(r, mirrored ? recipe.width() - 1 - c : c);
				ItemStack have = grid[top + r][left + c];
				if (want == null ? !have.isEmpty() : !have.is(want)) {
					return false;
				}
			}
		}
		return true;
	}
}
