package fishcake.millionxmas;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CarvedPumpkinBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.phys.AABB;

/**
 * Builds the Snow Globe hub: a giant glass snow globe floating in the void, with a giant drone made of
 * leaves and Christmas lights in the middle (where a Christmas tree would stand), Santa's Workshop
 * (the four machines), Santa's Workbench, the three travel globes and a starter chest.
 * It is built from code, block by block, so the map never depends on a saved structure file.
 */
public final class HubBuilder {
	// ---------------- NUMBERS YOU CAN TUNE ----------------
	/** The top of the snow floor. Players stand one block above this. */
	private static final int FLOOR_Y = 63;
	/** Radius of the glass globe in blocks. */
	private static final int GLOBE_RADIUS = 36;
	/** How many blocks the giant drone hovers above the snow. A spruce "trunk" holds it up. */
	private static final int STATUE_LIFT = 5;
	/** The giant drone's Christmas lights, repeated along its outlines: red, gold, white. */
	private static final Block[] FAIRY_LIGHTS = {Blocks.REDSTONE_BLOCK, Blocks.GLOWSTONE, Blocks.SEA_LANTERN};

	private static final Block[] WOOL = {
		Blocks.WOOL.pick(DyeColor.RED), Blocks.WOOL.pick(DyeColor.GREEN), Blocks.WOOL.pick(DyeColor.BLUE), Blocks.WOOL.pick(DyeColor.YELLOW), Blocks.WOOL.pick(DyeColor.PURPLE), Blocks.WOOL.pick(DyeColor.LIGHT_BLUE), Blocks.WOOL.pick(DyeColor.PINK), Blocks.WOOL.pick(DyeColor.ORANGE)
	};
	private static final Block[] CARPET = {
		Blocks.CARPET.pick(DyeColor.WHITE), Blocks.CARPET.pick(DyeColor.YELLOW), Blocks.CARPET.pick(DyeColor.WHITE), Blocks.CARPET.pick(DyeColor.RED), Blocks.CARPET.pick(DyeColor.YELLOW), Blocks.CARPET.pick(DyeColor.WHITE), Blocks.CARPET.pick(DyeColor.WHITE), Blocks.CARPET.pick(DyeColor.GREEN)
	};

	private HubBuilder() {
	}

	/** A bedrock block under the middle marks "the hub is already built here". */
	public static boolean isBuilt(ServerLevel level) {
		return level.getBlockState(new BlockPos(0, FLOOR_Y - 6, 0)).is(Blocks.BEDROCK);
	}

	private static void set(ServerLevel level, int x, int y, int z, BlockState state) {
		level.setBlock(new BlockPos(x, y, z), state, 2);
	}

	private static void set(ServerLevel level, int x, int y, int z, Block block) {
		set(level, x, y, z, block.defaultBlockState());
	}

	public static void build(ServerLevel level) {
		Random random = new Random(2026); // same seed every time, so the hub always looks the same
		int r = GLOBE_RADIUS;

		// ---- 1. the wooden base, the snow floor and the glass dome ----
		for (int x = -r - 2; x <= r + 2; x++) {
			for (int z = -r - 2; z <= r + 2; z++) {
				double flat = Math.sqrt(x * x + z * z);
				if (flat <= r + 1) {
					for (int y = FLOOR_Y - 4; y <= FLOOR_Y - 2; y++) {
						set(level, x, y, z, flat > r - 3 ? Blocks.DARK_OAK_PLANKS : Blocks.SPRUCE_PLANKS);
					}
				}
				if (flat <= r) {
					set(level, x, FLOOR_Y - 1, z, Blocks.PACKED_ICE);
				}
				if (flat <= r - 0.5) {
					set(level, x, FLOOR_Y, z, Blocks.SNOW_BLOCK);
				}
				for (int y = FLOOR_Y; y <= FLOOR_Y + r + 1; y++) {
					double dist = Math.sqrt(x * x + (y - FLOOR_Y) * (y - FLOOR_Y) + z * z);
					if (dist > r - 1 && dist <= r) {
						set(level, x, y, z, Blocks.GLASS);
					} else if (dist <= r - 1 && y > FLOOR_Y) {
						set(level, x, y, z, Blocks.AIR); // clears anything left from an older build
					}
				}
			}
		}
		set(level, 0, FLOOR_Y - 6, 0, Blocks.BEDROCK);
		set(level, 0, FLOOR_Y - 5, 0, Blocks.DARK_OAK_PLANKS);

		// ---- 2. candy cane paths: a cross through the middle, a ring around the tree, a lane by the globes ----
		BlockState path = ModBlocks.CANDY_CANE_BLOCK.defaultBlockState();
		for (int a = -25; a <= 25; a++) {
			for (int w = -1; w <= 1; w++) {
				if (Math.abs(a) > 3) {
					set(level, w, FLOOR_Y, a, path);
					set(level, a, FLOOR_Y, w, path);
				}
			}
		}
		for (int x = -12; x <= 12; x++) {
			for (int z = -12; z <= 12; z++) {
				double flat = Math.sqrt(x * x + z * z);
				if (flat >= 10.5 && flat <= 12.2) {
					set(level, x, FLOOR_Y, z, path);
				}
			}
		}
		for (int z = -11; z <= 11; z++) {
			set(level, -22, FLOOR_Y, z, path);
		}

		// ---- 3. the giant drone, standing where a Christmas tree would ----
		int base = FLOOR_Y + 1;
		buildStatue(level, base);

		// ---- 4. presents under the drone (wool with a carpet "ribbon") ----
		for (int i = 0; i < 8; i++) {
			double angle = Math.toRadians(i * 45 + 22);
			int x = (int) Math.round(Math.cos(angle) * 6);
			int z = (int) Math.round(Math.sin(angle) * 6);
			set(level, x, base, z, WOOL[i]);
			set(level, x, base + 1, z, CARPET[i]);
		}

		// ---- 5. starter chest, guide lectern and welcome sign ----
		chest(level, 0, base, 7, Direction.SOUTH,
			Guide.book(), new ItemStack(Money.ITEMS[0]), new ItemStack(Items.PAPER), new ItemStack(Items.STICK),
			new ItemStack(Items.STONE_PICKAXE), new ItemStack(Items.STONE_AXE), new ItemStack(Items.BREAD, 16),
			new ItemStack(Items.TORCH, 32), new ItemStack(ModItems.MYSTERY_PRESENT, 3), new ItemStack(ModBlocks.SANTAS_WORKBENCH));
		sign(level, 1, base, 7, standing(0), "STARTER KIT", "Take it all.", "Then use the", "workbench ->");
		// Santa's Workbench, right beside the starter chest (to the player's right as they walk up).
		set(level, -1, base, 7, ModBlocks.SANTAS_WORKBENCH);
		sign(level, -2, base, 7, standing(0), "SANTA'S", "WORKBENCH", "Make the $1", "AVEM here.");
		BlockState lectern = Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, Direction.SOUTH);
		set(level, -3, base, 12, lectern);
		LecternBlock.tryPlaceBook(null, level, new BlockPos(-3, base, 12), lectern, Guide.book());
		sign(level, 3, base, 12, standing(0), "WELCOME!", "Guide: lectern", "Recipes: on the", "walls behind you");
		sign(level, 0, base, 11, standing(0), "Made by", "Fishcake", "#84134", "");
		sign(level, 1, base, 11, standing(0), "Special thanks", "Alan Walker", "and all the", "Walkers");

		// ---- 6. Santa's Workshop (east side): the four machines under a red roof ----
		for (int x = 18; x <= 27; x++) {
			for (int z = -6; z <= 6; z++) {
				set(level, x, FLOOR_Y, z, Blocks.SPRUCE_PLANKS);
			}
		}
		for (int y = base; y <= base + 4; y++) {
			for (int z = -6; z <= 6; z++) {
				set(level, 27, y, z, Blocks.BRICKS);
			}
			for (int x = 22; x <= 27; x++) {
				set(level, x, y, -6, Blocks.BRICKS);
				set(level, x, y, 6, Blocks.BRICKS);
			}
			set(level, 19, y, -6, Blocks.SPRUCE_LOG);
			set(level, 19, y, 6, Blocks.SPRUCE_LOG);
		}
		for (int x = 18; x <= 28; x++) {
			for (int z = -7; z <= 7; z++) {
				set(level, x, base + 5, z, Blocks.WOOL.pick(DyeColor.RED));
			}
		}
		for (int x = 20; x <= 27; x++) {
			for (int z = -5; z <= 5; z++) {
				set(level, x, base + 6, z, Blocks.SNOW_BLOCK);
			}
		}
		set(level, 22, base + 4, -3, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		set(level, 22, base + 4, 3, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		set(level, 25, base + 4, 0, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));

		set(level, 26, base, -3, ModBlocks.CANDY_CRUSHER);
		set(level, 26, base, -1, ModBlocks.GIFT_WRAPPER);
		set(level, 26, base, 1, ModBlocks.SANTAS_MAILBOX);
		set(level, 26, base, 3, ModBlocks.ELF_BANK);
		BlockState wallSign = Blocks.SPRUCE_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, Direction.WEST);
		sign(level, 26, base + 2, -3, wallSign, "CANDY CRUSHER", "Ores and candy", "cane blocks in.", "Double out.");
		sign(level, 26, base + 2, -1, wallSign, "GIFT WRAPPER", "Paper + a toy", "or treat makes", "a Present.");
		sign(level, 26, base + 2, 1, wallSign, "SANTA'S MAILBOX", "Presents in.", "Money out.", "");
		sign(level, 26, base + 2, 3, wallSign, "ELF BANK", "Money in. Sneak", "+ empty hand =", "biggest bills.");
		chest(level, 26, base, -5, Direction.WEST, new ItemStack(ModItems.WRAPPING_PAPER, 16), new ItemStack(ModItems.CANDY_CANE, 4));
		sign(level, 26, base + 2, -5, wallSign, "FREE SAMPLES", "Wrap a candy", "cane and post", "it. Try it!");
		set(level, 26, base, 5, Blocks.CRAFTING_TABLE);
		set(level, 22, base, 5, ModBlocks.SANTAS_WORKBENCH);
		sign(level, 22, base + 2, 5, Blocks.SPRUCE_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, Direction.NORTH), "SANTA'S", "WORKBENCH", "AVEMs are", "made here.");
		set(level, 24, base, 5, Blocks.FURNACE);
		sign(level, 20, base, 4, standing(12), "SANTA'S", "WORKSHOP", "Right-click the", "machines.");

		// ---- 7. the three travel globes (west side), each under its own arch ----
		portal(level, -10, ModBlocks.NORTH_POLE_GLOBE, Blocks.BLUE_ICE, Blocks.PACKED_ICE, "1 NORTH POLE", "Open to all");
		portal(level, 0, ModBlocks.CANDY_GLOBE, ModBlocks.CANDY_CANE_BLOCK, ModBlocks.GUMDROP_BLOCK_RED, "2 CANDY KINGDOM", "Need $100 AVEM");
		portal(level, 10, ModBlocks.COAL_GLOBE, Blocks.POLISHED_BLACKSTONE, Blocks.COAL_BLOCK, "3 COAL REALM", "Need $10K AVEM");

		// ---- 8. the "free diamonds" stand (north). A small troll. ----
		ItemStack fakeDiamond = new ItemStack(Items.COAL);
		fakeDiamond.set(DataComponents.CUSTOM_NAME, Component.literal("Diamond (before squeezing)"));
		ItemStack iou = new ItemStack(Items.PAPER);
		iou.set(DataComponents.CUSTOM_NAME, Component.literal("IOU: one diamond. Love, Santa"));
		ItemStack realDiamond = new ItemStack(Items.DIAMOND);
		realDiamond.set(DataComponents.CUSTOM_NAME, Component.literal("Fine. One real one."));
		chest(level, 0, base, -24, Direction.SOUTH, fakeDiamond, iou, realDiamond);
		sign(level, 1, base, -24, standing(0), "FREE DIAMONDS", "Totally real.", "No catch.", "- Santa");

		// ---- 9. lantern posts, small trees and two snowmen ----
		int[] spots = {14, 20};
		for (int s : spots) {
			for (int side = -1; side <= 1; side += 2) {
				lanternPost(level, 3 * side, base, s);
				lanternPost(level, 3 * side, base, -s);
				lanternPost(level, s, base, 3 * side);
				lanternPost(level, -s, base, 3 * side);
			}
		}
		int[] angles = {35, 145, 215, 235, 305, 325};
		for (int angle : angles) {
			double rad = Math.toRadians(angle);
			smallTree(level, (int) Math.round(Math.cos(rad) * 28), base, (int) Math.round(Math.sin(rad) * 28));
		}
		snowman(level, 6, base, 17);
		snowman(level, -6, base, 17);

		// ---- 10. recipe walls (south side): every drone recipe shown in item frames, like a picture ----
		for (ItemFrame old : level.getEntitiesOfClass(ItemFrame.class, new AABB(-28, base - 1, 20, 28, base + 9, 25))) {
			old.discard(); // removes frames from an older build, so they are never doubled
		}
		recipeWall(level, 3, 22);
		recipeWall(level, -22, -3);
		int[] panelLeft = {20, 15, 10, 5, -8, -15, -22};   // smallest x of each of the seven panels
		String[] panelTitle = {"$1 AVEM", "$10 AVEM", "$100 AVEM", "$1,000 AVEM", "$10,000", "$100,000", "$1,000,000"};
		for (int i = 0; i < 7; i++) {
			recipePanel(level, panelLeft[i], panelTitle[i], BenchRecipes.find(i + 1));
		}
		sign(level, 2, base, 21, standing(8), "RECIPES", "All of them:", "the book button", "in the workbench");

		// ---- 11. the world spawn: in front of the giant drone, facing it ----
		level.setRespawnData(new LevelData.RespawnData(GlobalPos.of(Level.OVERWORLD, ChristmasMode.HUB_SPAWN), 180.0F, 0.0F));
	}

	/**
	 * The giant drone. Its shape comes from the file millionxmas_statue.txt inside the mod (made by
	 * tools/make_drone.py from the same 3D model as the drone items): one letter per block.
	 * Hull = spruce leaves, dark panels = dark oak leaves, inner frame = flowering azalea leaves,
	 * neon outlines = Christmas lights (red, gold, white in turn), headlight = beacon, thrusters = shroomlight.
	 */
	private static void buildStatue(ServerLevel level, int base) {
		List<String> lines = new ArrayList<>();
		try (InputStream in = HubBuilder.class.getResourceAsStream("/millionxmas_statue.txt")) {
			if (in == null) {
				MillionXmas.LOG.warn("millionxmas_statue.txt is missing, the giant drone was not built");
				return;
			}
			BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
			for (String line = reader.readLine(); line != null; line = reader.readLine()) {
				lines.add(line);
			}
		} catch (IOException e) {
			MillionXmas.LOG.warn("Could not read the giant AVEM shape", e);
			return;
		}
		String[] sizes = lines.get(0).trim().split(" ");
		int nx = Integer.parseInt(sizes[0]), ny = Integer.parseInt(sizes[1]), nz = Integer.parseInt(sizes[2]);
		// the trunk that holds it up
		for (int y = base; y <= base + STATUE_LIFT + 1; y++) {
			set(level, 0, y, 0, Blocks.SPRUCE_LOG);
		}
		BlockState hull = Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
		BlockState panel = Blocks.DARK_OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
		BlockState inner = Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
		int topY = 0;
		for (int gx = 0; gx < nx; gx++) {
			for (int gy = 0; gy < ny; gy++) {
				String row = lines.get(1 + gx * ny + gy);
				for (int gz = 0; gz < nz; gz++) {
					char c = row.charAt(gz);
					if (c == '.') {
						continue;
					}
					// The shape file has the drone's nose at z = 0. Here it is turned to face south, towards the spawn.
					int x = nx / 2 - gx;
					int y = base + STATUE_LIFT + gy;
					int z = nz / 2 - gz;
					BlockState state = switch (c) {
						case '0' -> hull;
						case '1' -> panel;
						case '2' -> FAIRY_LIGHTS[Math.floorMod(x + y + z, FAIRY_LIGHTS.length)].defaultBlockState();
						case '3' -> inner;
						case '4' -> Blocks.GOLD_BLOCK.defaultBlockState();
						case '5' -> Blocks.BEACON.defaultBlockState();
						case '6' -> Blocks.SHROOMLIGHT.defaultBlockState();
						default -> Blocks.WOOL.pick(DyeColor.RED).defaultBlockState();
					};
					set(level, x, y, z, state);
					if (x == 0) {
						topY = Math.max(topY, y);
					}
				}
			}
		}
		// the gold star on top, like on a tree
		int top = topY + 1;
		set(level, 0, top, 0, Blocks.GOLD_BLOCK);
		set(level, 0, top + 1, 0, Blocks.GLOWSTONE);
		set(level, 0, top + 2, 0, Blocks.GOLD_BLOCK);
		set(level, 1, top + 1, 0, Blocks.GOLD_BLOCK);
		set(level, -1, top + 1, 0, Blocks.GOLD_BLOCK);
	}

	/** A plank wall along z = 23 that the recipe frames hang on. */
	private static void recipeWall(ServerLevel level, int fromX, int toX) {
		int base = FLOOR_Y + 1;
		for (int x = fromX; x <= toX; x++) {
			for (int y = base; y <= base + 6; y++) {
				set(level, x, y, 23, y == base + 6 ? Blocks.DARK_OAK_PLANKS : Blocks.SPRUCE_PLANKS);
			}
		}
	}

	/**
	 * One recipe picture, taken straight from the workbench recipe so the wall can never be out of date.
	 * "left" is the smallest x of the panel: the finished drone hangs there in a glowing frame.
	 * The player looks at the wall facing south, so the left column of the recipe sits at the biggest x.
	 */
	private static void recipePanel(ServerLevel level, int left, String title, BenchRecipes.Recipe recipe) {
		int base = FLOOR_Y + 1;
		int h = recipe.height();
		int w = recipe.width();
		int bottom = base + (h <= 4 ? 1 : 0);     // small recipes hang a little higher, at eye level
		for (int row = 0; row < h; row++) {
			for (int col = 0; col < w; col++) {
				Item item = recipe.at(row, col);
				if (item != null) {
					frame(level, left + w - col, bottom + h - 1 - row, new ItemStack(item), false);
				}
			}
		}
		int resultY = bottom + h / 2;
		frame(level, left, resultY, new ItemStack(recipe.result()), true);
		BlockState wallSign = Blocks.SPRUCE_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, Direction.NORTH);
		sign(level, left, resultY + 1, 22, wallSign, title, "", "makes this", "v");
	}

	private static void frame(ServerLevel level, int x, int y, ItemStack stack, boolean glowing) {
		ItemFrame frame = new ItemFrame(glowing ? EntityTypes.GLOW_ITEM_FRAME : EntityTypes.ITEM_FRAME, level, new BlockPos(x, y, 22), Direction.NORTH);
		if (!stack.isEmpty()) {
			frame.setItem(stack, false);
		}
		frame.addTag("mx");
		level.addFreshEntity(frame);
	}

	private static BlockState standing(int rotation) {
		// rotation: 0 faces south, 4 west, 8 north, 12 east
		return Blocks.SPRUCE_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, rotation);
	}

	private static void sign(ServerLevel level, int x, int y, int z, BlockState state, String... lines) {
		BlockPos pos = new BlockPos(x, y, z);
		level.setBlock(pos, state, 2);
		if (level.getBlockEntity(pos) instanceof SignBlockEntity sign) {
			SignText.Mutable text = sign.getText(SignTextSlot.FRONT).asMutable();
			for (int i = 0; i < lines.length && i < 4; i++) {
				text.setLine(i, Component.literal(lines[i]));
			}
			sign.setText(text.asImmutable(), SignTextSlot.FRONT);
			sign.setWaxed(true);
		}
	}

	private static void chest(ServerLevel level, int x, int y, int z, Direction facing, ItemStack... contents) {
		BlockPos pos = new BlockPos(x, y, z);
		level.setBlock(pos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing), 2);
		if (level.getBlockEntity(pos) instanceof ChestBlockEntity chest) {
			chest.clearContent();
			for (int i = 0; i < contents.length; i++) {
				chest.setItem(i, contents[i]);
			}
		}
	}

	private static void portal(ServerLevel level, int z, Block globe, Block pillar, Block lintel, String title, String rule) {
		int base = FLOOR_Y + 1;
		set(level, -24, base, z, Blocks.QUARTZ_BLOCK);
		set(level, -24, base + 1, z, globe);
		for (int y = base; y <= base + 4; y++) {
			set(level, -26, y, z - 2, pillar);
			set(level, -26, y, z + 2, pillar);
		}
		for (int dz = -2; dz <= 2; dz++) {
			set(level, -26, base + 5, z + dz, lintel);
		}
		for (int x = -26; x <= -23; x++) {
			for (int dz = -2; dz <= 2; dz++) {
				set(level, x, FLOOR_Y, z + dz, ModBlocks.CANDY_CANE_BLOCK);
			}
		}
		sign(level, -23, base, z + 2, standing(12), title, "Right-click", "the globe.", rule);
	}

	private static void lanternPost(ServerLevel level, int x, int y, int z) {
		set(level, x, y, z, Blocks.SPRUCE_FENCE);
		set(level, x, y + 1, z, Blocks.SPRUCE_FENCE);
		set(level, x, y + 2, z, Blocks.LANTERN);
	}

	private static void smallTree(ServerLevel level, int x, int y, int z) {
		BlockState leaves = Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
		for (int h = 2; h <= 5; h++) {
			int radius = h <= 3 ? 2 : (h == 4 ? 1 : 0);
			for (int dx = -radius; dx <= radius; dx++) {
				for (int dz = -radius; dz <= radius; dz++) {
					if (Math.abs(dx) + Math.abs(dz) <= radius + 1) {
						set(level, x + dx, y + h, z + dz, leaves);
					}
				}
			}
		}
		for (int h = 0; h <= 4; h++) {
			set(level, x, y + h, z, Blocks.SPRUCE_LOG);
		}
		set(level, x, y + 6, z, Blocks.GLOWSTONE);
	}

	private static void snowman(ServerLevel level, int x, int y, int z) {
		// The pumpkin goes in first on purpose: placing it last would bring the snowman to life.
		set(level, x, y + 2, z, Blocks.CARVED_PUMPKIN.defaultBlockState().setValue(CarvedPumpkinBlock.FACING, Direction.SOUTH));
		set(level, x, y + 1, z, Blocks.SNOW_BLOCK);
		set(level, x, y, z, Blocks.SNOW_BLOCK);
	}
}
