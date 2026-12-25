package fishcake.millionxmas;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

/**
 * The screen of Santa's Workbench.
 *
 * It uses the game's own big chest screen (9 slots wide, 6 rows), so nothing extra is needed on the
 * player's side. This file decides what every one of those 54 slots is:
 *
 *   columns 1 to 6   the crafting grid, up to 6 x 6. Slots you have not unlocked yet are red glass.
 *   column 7         an arrow
 *   column 8         the result (click it to craft)
 *   column 9         two buttons: the recipe book (top) and "what next?" (bottom)
 *
 * The grid starts at 3 x 3 and grows with your progress (see BenchRecipes.gridAfterMaking).
 * Clicking the recipe book turns the screen into a recipe viewer: it shows each recipe laid out in the grid.
 */
public class WorkbenchMenu extends AbstractContainerMenu {
	// ---------------- slot numbers (row * 9 + column, both counted from 0) ----------------
	private static final int COLUMNS = 9;
	private static final int ROWS = 6;
	private static final int CHEST_SLOTS = COLUMNS * ROWS;
	private static final int GRID_MAX = 6;
	private static final int SLOT_ARROW = 2 * COLUMNS + 6;
	public static final int SLOT_RESULT = 2 * COLUMNS + 7;
	private static final int SLOT_INFO = 7;
	public static final int SLOT_BOOK = 8;
	private static final int SLOT_NEXT_HINT = 5 * COLUMNS + 8;
	// only used while the recipe viewer is open
	private static final int SLOT_PREVIOUS = 4 * COLUMNS + 6;
	private static final int SLOT_FORWARD = 4 * COLUMNS + 8;
	private static final int SLOT_BACK = 5 * COLUMNS + 7;

	private final SimpleContainer box = new SimpleContainer(CHEST_SLOTS);
	private final ServerPlayer player;
	private final BlockPos pos;      // where the workbench block is (null when opened by a command)
	private final int size;          // the unlocked grid size, 3 to 6
	private final int offset;        // the grid is centred in the 6 x 6 area: it starts this many slots in
	private boolean viewer = false;  // true while the recipe viewer is showing
	private int viewerPage = 0;

	/** A slot the player can neither take from nor put into (glass, buttons, the result). */
	private static final class FixedSlot extends Slot {
		FixedSlot(SimpleContainer container, int index) {
			super(container, index, 0, 0, Slot.Section.CONTAINER);
		}

		@Override
		public boolean mayPlace(ItemStack stack) {
			return false;
		}

		@Override
		public boolean mayPickup(Player player) {
			return false;
		}
	}

	public WorkbenchMenu(int containerId, Inventory inventory, ServerPlayer player, BlockPos pos) {
		super(MenuType.GENERIC_9x6, containerId);
		this.player = player;
		this.pos = pos;
		this.size = Directions.gridSize(player);
		this.offset = (GRID_MAX - size) / 2;
		for (int index = 0; index < CHEST_SLOTS; index++) {
			// The x and y numbers only matter on the player's screen, and their game uses its own chest layout.
			addSlot(isGrid(index) ? new Slot(box, index, 0, 0, Slot.Section.CONTAINER) : new FixedSlot(box, index));
		}
		addStandardInventorySlots(inventory, 8, 140);
		drawFrame();
	}

	/** Opens the workbench screen for a player. */
	public static void open(ServerPlayer player, BlockPos pos) {
		int size = Directions.gridSize(player);
		player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new WorkbenchMenu(id, inventory, player, pos),
			Component.literal("Santa's Workbench  " + size + " x " + size)));
	}

	public int gridSize() {
		return size;
	}

	/** The chest slot number of a grid cell. row and col count from 0 inside the unlocked grid. */
	public int gridSlot(int row, int col) {
		return (row + offset) * COLUMNS + col + offset;
	}

	/** Is this chest slot one of the unlocked crafting cells? */
	private boolean isGrid(int index) {
		int row = index / COLUMNS;
		int col = index % COLUMNS;
		return index < CHEST_SLOTS && col >= offset && col < offset + size && row >= offset && row < offset + size;
	}

	// ---------------- drawing the fixed parts ----------------

	private static ItemStack icon(Item item, String name, ChatFormatting colour, String... lore) {
		ItemStack stack = new ItemStack(item);
		stack.set(DataComponents.CUSTOM_NAME, Component.literal(name).withStyle(style -> style.withItalic(false).withColor(colour)));
		if (lore.length > 0) {
			List<Component> lines = new ArrayList<>();
			for (String line : lore) {
				lines.add(Component.literal(line).withStyle(style -> style.withItalic(false).withColor(ChatFormatting.GRAY)));
			}
			stack.set(DataComponents.LORE, new ItemLore(lines));
		}
		return stack;
	}

	/** Fills in the glass, the arrow and the buttons of the crafting screen. Grid cells are left alone. */
	private void drawFrame() {
		String growHint = size >= GRID_MAX ? "This is the biggest it gets."
			: "Grows to " + (size + 1) + " x " + (size + 1) + " when you make the " + nextGrowthPrice() + " AVEM.";
		for (int index = 0; index < CHEST_SLOTS; index++) {
			if (isGrid(index)) {
				continue;
			}
			int col = index % COLUMNS;
			if (col < GRID_MAX) {
				box.setItem(index, icon(Items.STAINED_GLASS_PANE.pick(DyeColor.RED), "Locked", ChatFormatting.RED, growHint));
			} else {
				box.setItem(index, icon(Items.STAINED_GLASS_PANE.pick(DyeColor.BLACK), " ", ChatFormatting.BLACK));
			}
		}
		box.setItem(SLOT_ARROW, icon(Items.STAINED_GLASS_PANE.pick(DyeColor.LIME), "Result >", ChatFormatting.GREEN, "Lay out a recipe on the left.", "Then click the item on the right."));
		box.setItem(SLOT_INFO, icon(Items.CRAFTING_TABLE, "Santa's Workbench  " + size + " x " + size, ChatFormatting.GOLD,
			"AVEMs are made here.", growHint));
		box.setItem(SLOT_BOOK, icon(Items.BOOK, "Recipes (click)", ChatFormatting.AQUA, "Shows every AVEM recipe", "laid out in the grid."));
		box.setItem(SLOT_NEXT_HINT, icon(Items.COMPASS, "What do I make next? (click)", ChatFormatting.YELLOW, "Santa tells you in the chat."));
		box.setItem(SLOT_RESULT, ItemStack.EMPTY);
	}

	private String nextGrowthPrice() {
		return size == 3 ? "$10" : size == 4 ? "$1,000" : "$100,000";
	}

	// ---------------- crafting ----------------

	/** What lies in the unlocked grid right now, as rows and columns. */
	private ItemStack[][] cells() {
		ItemStack[][] grid = new ItemStack[size][size];
		for (int r = 0; r < size; r++) {
			for (int c = 0; c < size; c++) {
				grid[r][c] = box.getItem(gridSlot(r, c));
			}
		}
		return grid;
	}

	/** Shows the finished item in the result slot when the grid holds a full recipe. */
	private void updateResult() {
		if (viewer) {
			return;
		}
		BenchRecipes.Recipe recipe = BenchRecipes.match(cells());
		box.setItem(SLOT_RESULT, recipe == null ? ItemStack.EMPTY : new ItemStack(recipe.result()));
	}

	/** The player clicked the result: use up one of everything in the grid and hand over the item. */
	private void craft(boolean straightToBag) {
		BenchRecipes.Recipe recipe = BenchRecipes.match(cells());
		if (recipe == null) {
			return;
		}
		if (!straightToBag && !getCarried().isEmpty()) {
			return; // the mouse is already holding something
		}
		for (int r = 0; r < size; r++) {
			for (int c = 0; c < size; c++) {
				box.removeItem(gridSlot(r, c), 1);
			}
		}
		ItemStack made = new ItemStack(recipe.result());
		int sizeBefore = size;
		Directions.onCrafted(player, recipe);
		boolean grew = Directions.gridSize(player) > sizeBefore;
		if (straightToBag || grew) {
			Money.giveStack(player, made);
		} else {
			setCarried(made);
		}
		updateResult();
		if (grew) {
			// The bench got bigger: close this screen and open the bigger one a moment later.
			BlockPos where = pos;
			player.closeContainer();
			MillionXmas.later(4, () -> {
				if (player.isAlive() && !player.hasDisconnected()) {
					open(player, where);
				}
			});
		}
	}

	// ---------------- the recipe viewer ----------------

	private void openViewer() {
		giveBackGrid();
		viewer = true;
		// start on the drone the player has to make next
		int next = Math.min(7, Directions.highestMade(player) + 1);
		viewerPage = Math.max(0, BenchRecipes.ALL.indexOf(BenchRecipes.find(next)));
		drawViewer();
	}

	private void closeViewer() {
		viewer = false;
		for (int index = 0; index < CHEST_SLOTS; index++) {
			box.setItem(index, ItemStack.EMPTY);
		}
		drawFrame();
	}

	private void drawViewer() {
		BenchRecipes.Recipe recipe = BenchRecipes.ALL.get(viewerPage);
		for (int index = 0; index < CHEST_SLOTS; index++) {
			box.setItem(index, index % COLUMNS < GRID_MAX ? ItemStack.EMPTY : icon(Items.STAINED_GLASS_PANE.pick(DyeColor.BLACK), " ", ChatFormatting.BLACK));
		}
		// the picture, centred in the 6 x 6 area
		int top = (GRID_MAX - recipe.height()) / 2;
		int left = (GRID_MAX - recipe.width()) / 2;
		for (int r = 0; r < recipe.height(); r++) {
			for (int c = 0; c < recipe.width(); c++) {
				Item item = recipe.at(r, c);
				if (item != null) {
					box.setItem((top + r) * COLUMNS + left + c, new ItemStack(item));
				}
			}
		}
		int need = recipe.gridNeeded();
		box.setItem(SLOT_ARROW, icon(Items.STAINED_GLASS_PANE.pick(DyeColor.LIME), "Makes >", ChatFormatting.GREEN));
		box.setItem(SLOT_RESULT, new ItemStack(recipe.result()));
		box.setItem(SLOT_INFO, icon(Items.PAPER, "Recipe " + (viewerPage + 1) + " of " + BenchRecipes.ALL.size() + ": " + recipe.resultName(), ChatFormatting.GOLD,
			"Needs a " + need + " x " + need + " grid.",
			need <= size ? "Your bench is big enough." : "Your bench is " + size + " x " + size + ". Keep crafting to grow it.",
			"The picture can sit anywhere in the grid."));
		box.setItem(SLOT_PREVIOUS, icon(Items.ARROW, "< Previous recipe", ChatFormatting.AQUA));
		box.setItem(SLOT_FORWARD, icon(Items.ARROW, "Next recipe >", ChatFormatting.AQUA));
		box.setItem(SLOT_BACK, icon(Items.BARRIER, "Back to crafting", ChatFormatting.RED));
	}

	// ---------------- clicks ----------------

	@Override
	public void clicked(int slotIndex, int button, ContainerInput input, Player who) {
		if (viewer) {
			// In the viewer nothing can be taken. Only the three buttons do something.
			if (slotIndex == SLOT_PREVIOUS || slotIndex == SLOT_FORWARD) {
				int count = BenchRecipes.ALL.size();
				viewerPage = (viewerPage + (slotIndex == SLOT_FORWARD ? 1 : count - 1)) % count;
				drawViewer();
				click();
			} else if (slotIndex == SLOT_BACK) {
				closeViewer();
				click();
			}
			sendAllDataToRemote();
			return;
		}
		if (slotIndex >= 0 && slotIndex < CHEST_SLOTS && !isGrid(slotIndex)) {
			if (slotIndex == SLOT_RESULT) {
				craft(input == ContainerInput.QUICK_MOVE);
			} else if (slotIndex == SLOT_BOOK) {
				openViewer();
				click();
			} else if (slotIndex == SLOT_NEXT_HINT) {
				Directions.tellNext(player);
				click();
			}
			if (player.containerMenu == this) {
				sendAllDataToRemote(); // puts the screen right again if the player's game guessed wrong
			}
			return;
		}
		super.clicked(slotIndex, button, input, who);
		updateResult();
	}

	private void click() {
		player.level().playSound(null, player.blockPosition(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.4F, 1.0F);
	}

	/** Shift-click: grid items go back to the bag. Shift-clicking in the bag does nothing here. */
	@Override
	public ItemStack quickMoveStack(Player who, int slotIndex) {
		if (viewer || !isGrid(slotIndex)) {
			return ItemStack.EMPTY;
		}
		Slot slot = slots.get(slotIndex);
		if (!slot.hasItem()) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getItem();
		ItemStack before = stack.copy();
		if (!moveItemStackTo(stack, CHEST_SLOTS, slots.size(), true)) {
			return ItemStack.EMPTY;
		}
		if (stack.isEmpty()) {
			slot.setByPlayer(ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}
		return before;
	}

	/** Double-click gathering must never pull the glass or the buttons out of the screen. */
	@Override
	public boolean canTakeItemForPickAll(ItemStack carried, Slot slot) {
		return !viewer && slot.container != box ? super.canTakeItemForPickAll(carried, slot) : !viewer && isGrid(slot.getContainerSlot());
	}

	/** Puts everything lying in the grid back into the player's bag. */
	private void giveBackGrid() {
		if (viewer) {
			return; // the viewer only holds pictures, not the player's items
		}
		for (int r = 0; r < size; r++) {
			for (int c = 0; c < size; c++) {
				ItemStack stack = box.removeItemNoUpdate(gridSlot(r, c));
				if (!stack.isEmpty()) {
					Money.giveStack(player, stack);
				}
			}
		}
		box.setItem(SLOT_RESULT, ItemStack.EMPTY);
	}

	/** The screen was closed: nothing may be lost, so the grid is emptied into the bag. */
	@Override
	public void removed(Player who) {
		super.removed(who);
		giveBackGrid();
	}

	@Override
	public boolean stillValid(Player who) {
		if (pos == null) {
			return true;
		}
		return who.level().getBlockState(pos).getBlock() instanceof WorkbenchBlock && who.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0;
	}

	// ---------------- used by the self test ----------------

	public void testPut(int row, int col, ItemStack stack) {
		box.setItem(gridSlot(row, col), stack);
		updateResult();
	}

	public ItemStack testResult() {
		return box.getItem(SLOT_RESULT);
	}

	public ItemStack testSlot(int index) {
		return box.getItem(index);
	}
}
