package fishcake.millionxmas;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** What the Candy Crusher turns things into. To add a recipe, add one line in fill(). */
public final class MachineRecipes {
	private static final Map<Item, ItemStack> CRUSH = new HashMap<>();

	private MachineRecipes() {
	}

	private static void fill() {
		// Crushing gives DOUBLE what a furnace gives for the three ores.
		CRUSH.put(ModBlocks.PEPPERMINT_ORE.asItem(), new ItemStack(ModItems.PEPPERMINT, 2));
		CRUSH.put(ModBlocks.GUMDROP_ORE.asItem(), new ItemStack(ModItems.GUMDROP, 2));
		CRUSH.put(ModBlocks.STAR_ORE.asItem(), new ItemStack(ModItems.STAR_SHARD, 2));
		// Blocks into their small pieces.
		CRUSH.put(ModBlocks.CANDY_CANE_BLOCK.asItem(), new ItemStack(ModItems.CANDY_CANE, 4));
		CRUSH.put(ModBlocks.GUMDROP_BLOCK_RED.asItem(), new ItemStack(ModItems.GUMDROP, 1));
		CRUSH.put(ModBlocks.GUMDROP_BLOCK_GREEN.asItem(), new ItemStack(ModItems.GUMDROP, 1));
		CRUSH.put(ModBlocks.HOLLY_LEAVES.asItem(), new ItemStack(ModItems.HOLLY_BERRIES, 3));
		CRUSH.put(ModBlocks.COAL_STONE.asItem(), new ItemStack(Items.COAL, 1));
		CRUSH.put(ModBlocks.FROSTING_BLOCK.asItem(), new ItemStack(Items.SUGAR, 2));
		// A few handy vanilla ones.
		CRUSH.put(Items.ICE, new ItemStack(Items.SNOWBALL, 4));
		CRUSH.put(Items.SNOW_BLOCK, new ItemStack(Items.SNOWBALL, 4));
		CRUSH.put(Items.BONE, new ItemStack(Items.BONE_MEAL, 5));
		CRUSH.put(Items.COBBLESTONE, new ItemStack(Items.GRAVEL, 1));
		CRUSH.put(Items.GRAVEL, new ItemStack(Items.FLINT, 1));
		CRUSH.put(Items.SUGAR_CANE, new ItemStack(Items.SUGAR, 2));
	}

	/** The result of crushing one of this item, or an empty stack if the crusher cannot crush it. */
	public static ItemStack crush(ItemStack input) {
		if (CRUSH.isEmpty()) {
			fill();
		}
		if (input.isEmpty()) {
			return ItemStack.EMPTY;
		}
		ItemStack result = CRUSH.get(input.getItem());
		return result == null ? ItemStack.EMPTY : result.copy();
	}
}
