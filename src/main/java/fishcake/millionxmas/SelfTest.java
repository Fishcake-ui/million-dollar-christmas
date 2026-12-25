package fishcake.millionxmas;

import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

/**
 * A built-in check of the whole mod. It only runs when the computer has the setting
 * MILLIONXMAS_SELFTEST=1 (players never have that). It exercises recipes, dimensions, machines,
 * the drones, the workbench and the boss on a real server and prints PASS or FAIL lines to the log.
 */
public final class SelfTest {
	private static int passed = 0;
	private static int failed = 0;

	private SelfTest() {
	}

	private static void check(String what, boolean ok, Object detail) {
		if (ok) {
			passed++;
		} else {
			failed++;
		}
		MillionXmas.LOG.info("SELFTEST {} {} [{}]", ok ? "PASS" : "FAIL", what, detail);
	}

	public static void maybeRun(MinecraftServer server) {
		if (System.getenv("MILLIONXMAS_MAKEMAP") != null) {
			// Used once by the mod author to prepare the downloadable map: build the three arrival pads
			// and create the land around them ahead of time, then save and stop.
			for (ResourceKey<Level> key : List.of(Travel.NORTH_POLE, Travel.CANDY_KINGDOM, Travel.COAL_REALM)) {
				ServerLevel level = server.getLevel(key);
				BlockPos pad = Travel.ensurePad(level);
				for (int cx = -5; cx <= 5; cx++) {
					for (int cz = -5; cz <= 5; cz++) {
						level.getChunk((pad.getX() >> 4) + cx, (pad.getZ() >> 4) + cz);
					}
				}
				MillionXmas.LOG.info("MAKEMAP pad for {} at {}", key.identifier(), pad);
			}
			MillionXmas.LOG.info("MAKEMAP done, hub world = {}", ChristmasMode.isHubWorld());
			server.halt(false);
			return;
		}
		if (System.getenv("MILLIONXMAS_SELFTEST") == null) {
			return;
		}
		try {
			run(server);
		} catch (Throwable t) {
			failed++;
			MillionXmas.LOG.error("SELFTEST FAIL crashed", t);
		}
		MillionXmas.LOG.info("SELFTEST DONE passed={} failed={}", passed, failed);
		if (System.getenv("MILLIONXMAS_EXIT") != null) {
			server.halt(false);
		}
	}

	private static void run(MinecraftServer server) throws Exception {
		ServerLevel overworld = server.overworld();

		// ---- 1. registry ----
		check("items registered", ModItems.ALL.size() >= 50, ModItems.ALL.size());
		check("blocks registered", ModBlocks.ALL.size() == 20, ModBlocks.ALL.size());

		int songs = 0;
		for (net.minecraft.resources.Identifier soundId : BuiltInRegistries.SOUND_EVENT.keySet()) {
			if (soundId.getNamespace().equals(MillionXmas.MOD_ID)) {
				songs++;
			}
		}
		check("songs registered", songs == 7, songs);
		for (String song : List.of("opening_theme", "main_theme", "hub_quiet", "north_pole", "candy_kingdom", "coal_realm", "krampus")) {
			check("song file " + song, SelfTest.class.getResource("/assets/millionxmas/sounds/music/" + song + ".ogg") != null, "");
		}
		check("title screen song file", SelfTest.class.getResource("/assets/minecraft/sounds.json") != null, "");
		// The hub's own song order: the Opening Theme (song 0) always first, then a shuffle that never plays one song 3 times running.
		java.util.Random shuffle = new java.util.Random(7);
		boolean firstIsOpening = HubMusic.pick(true, -1, 0, shuffle) == 0;
		int last = 0, repeats = 1, longestRun = 1;
		java.util.Set<Integer> heard = new java.util.HashSet<>();
		for (int i = 0; i < 400; i++) {
			int next = HubMusic.pick(false, last, repeats, shuffle);
			repeats = next == last ? repeats + 1 : 1;
			longestRun = Math.max(longestRun, repeats);
			last = next;
			heard.add(next);
		}
		check("hub music: opening theme first, then both songs shuffled", firstIsOpening && heard.size() == 2 && longestRun <= 2, "longest run " + longestRun + ", songs heard " + heard);
		net.minecraft.world.attribute.BackgroundMusic hubMusic = overworld.getBiome(new BlockPos(0, 64, 0)).value().getAttributes()
			.applyModifier(net.minecraft.world.attribute.EnvironmentAttributes.BACKGROUND_MUSIC, net.minecraft.world.attribute.BackgroundMusic.EMPTY);
		check("hub biome is quiet so the mod can choose the songs", hubMusic.select(false, false).isPresent()
			&& hubMusic.select(false, false).get().sound().value().location().equals(MillionXmas.id("music.hub_quiet"))
			&& hubMusic.select(true, false).isPresent(), hubMusic);

		// ---- 2. recipes ----
		Map<String, RecipeHolder<?>> ours = new TreeMap<>();
		for (RecipeHolder<?> holder : server.getRecipeManager().getRecipes()) {
			if (holder.id().identifier().getNamespace().equals(MillionXmas.MOD_ID)) {
				ours.put(holder.id().identifier().getPath(), holder);
			}
		}
		check("recipes loaded", ours.size() == 33, ours.size() + " " + ours.keySet());
		check("workbench recipe", ours.containsKey("santas_workbench"), "");
		// The drones are made on Santa's Workbench, so the normal crafting table must NOT know them.
		for (String drone : ModItems.DRONE_IDS) {
			check("no crafting table recipe for " + drone, !ours.containsKey(drone), "");
		}
		check("seven workbench recipes", BenchRecipes.ALL.size() == 7, BenchRecipes.ALL.size());
		for (BenchRecipes.Recipe recipe : BenchRecipes.ALL) {
			int need = recipe.gridNeeded();
			boolean fits = recipe.width() <= need && recipe.height() <= need;
			// lay the picture out in an empty grid of the size it needs, and see if the workbench recognises it
			ItemStack[][] grid = new ItemStack[need][need];
			for (ItemStack[] row : grid) {
				java.util.Arrays.fill(row, ItemStack.EMPTY);
			}
			boolean complete = true;
			for (int r = 0; r < recipe.height() && fits; r++) {
				for (int c = 0; c < recipe.width(); c++) {
					if (recipe.rows()[r].charAt(c) != '.') {
						Item item = recipe.at(r, c);
						complete &= item != null;
						grid[need - recipe.height() + r][need - recipe.width() + c] = item == null ? ItemStack.EMPTY : new ItemStack(item);
					}
				}
			}
			check("workbench recipe " + recipe.tier() + " fits " + need + "x" + need + " and is recognised", fits && complete && BenchRecipes.match(grid) == recipe, recipe.width() + "x" + recipe.height());
			check("workbench recipe " + recipe.tier() + " does not fit a smaller grid", need == 3 || recipe.width() > need - 1 || recipe.height() > need - 1, "");
		}
		check("grid grows 3, 4, 5, 6", BenchRecipes.gridAfterMaking(0) == 3 && BenchRecipes.gridAfterMaking(1) == 3 && BenchRecipes.gridAfterMaking(2) == 4
			&& BenchRecipes.gridAfterMaking(4) == 5 && BenchRecipes.gridAfterMaking(6) == 6, "");

		// ---- 2b. achievements ----
		check("achievement tab", server.getAdvancements().get(MillionXmas.id("root")) != null, "");
		for (String drone : ModItems.DRONE_IDS) {
			check("achievement " + drone, server.getAdvancements().get(MillionXmas.id(drone)) != null, "");
		}
		for (String name : Achievements.BY_CODE) {
			check("achievement " + name, server.getAdvancements().get(MillionXmas.id(name)) != null, "");
		}

		// ---- 3. hub ----
		check("snow globe world", ChristmasMode.isHubWorld(), "");
		check("hub built", HubBuilder.isBuilt(overworld), "");
		check("drone statue trunk", overworld.getBlockState(new BlockPos(0, 65, 0)).is(Blocks.SPRUCE_LOG), overworld.getBlockState(new BlockPos(0, 65, 0)));
		int leaves = 0, lights = 0;
		for (BlockPos pos : BlockPos.betweenClosed(-15, 68, -12, 15, 96, 12)) {
			BlockState state = overworld.getBlockState(pos);
			if (state.is(Blocks.SPRUCE_LEAVES) || state.is(Blocks.DARK_OAK_LEAVES) || state.is(Blocks.FLOWERING_AZALEA_LEAVES)) {
				leaves++;
			} else if (state.is(Blocks.REDSTONE_BLOCK) || state.is(Blocks.GLOWSTONE) || state.is(Blocks.SEA_LANTERN)) {
				lights++;
			}
		}
		check("drone statue is made of leaves", leaves > 800, leaves);
		check("drone statue has Christmas lights", lights > 60, lights);
		check("workbench by the starter chest", overworld.getBlockState(new BlockPos(-1, 64, 7)).is(ModBlocks.SANTAS_WORKBENCH), "");
		int frames = overworld.getEntitiesOfClass(net.minecraft.world.entity.decoration.ItemFrame.class, new AABB(-28, 63, 20, 28, 73, 25)).size();
		if (frames == 0 && !ChristmasMode.hubBuiltNow()) {
			// On a map that was built earlier, the game loads the frames a moment AFTER this test runs, so they cannot be counted here.
			MillionXmas.LOG.info("SELFTEST SKIP recipe wall frames [not loaded yet on a saved map]");
		} else {
			check("recipe wall frames", frames > 50, frames);
		}
		check("machine placed", overworld.getBlockEntity(new BlockPos(26, 64, -3)) instanceof MachineBlockEntity, "");
		check("globe placed", overworld.getBlockState(new BlockPos(-24, 65, 0)).is(ModBlocks.CANDY_GLOBE), "");
		check("spawn set", overworld.getRespawnData().globalPos().pos().equals(ChristmasMode.HUB_SPAWN), overworld.getRespawnData());
		dumpHub(overworld);

		// ---- 4. dimensions and terrain ----
		Map<ResourceKey<Level>, String[]> wanted = new HashMap<>();
		wanted.put(Travel.NORTH_POLE, new String[] {"millionxmas:candy_cane_block", "millionxmas:holly_leaves", "millionxmas:peppermint_ore", "minecraft:spruce_log", "minecraft:iron_ore"});
		wanted.put(Travel.CANDY_KINGDOM, new String[] {"millionxmas:gingerbread_block", "millionxmas:frosting_block", "millionxmas:gumdrop_ore", "millionxmas:gumdrop_block_red",
			"millionxmas:gumdrop_block_green", "millionxmas:candy_cane_block", "minecraft:iron_ore", "minecraft:diamond_ore"});
		wanted.put(Travel.COAL_REALM, new String[] {"millionxmas:coal_stone", "millionxmas:star_ore", "minecraft:glowstone", "minecraft:coal_block"});
		for (Map.Entry<ResourceKey<Level>, String[]> entry : wanted.entrySet()) {
			ServerLevel level = server.getLevel(entry.getKey());
			String name = entry.getKey().identifier().getPath();
			check("dimension exists " + name, level != null, "");
			if (level == null) {
				continue;
			}
			BlockPos pad = Travel.ensurePad(level);
			check("pad built " + name, level.getBlockState(pad).is(ModBlocks.HOME_GLOBE), pad);
			check("pad air " + name, level.getBlockState(pad.south(2)).isAir() && level.getBlockState(pad.south(2).above()).isAir(), "");
			check("pad protected " + name, Travel.inPadZone(level, pad.below()) && !Travel.inPadZone(level, pad.offset(20, 0, 0)), "");
			Map<String, Integer> counts = new TreeMap<>();
			int size = 96;
			try (PrintWriter out = new PrintWriter(Files.newBufferedWriter(Path.of("selftest_" + name + ".csv")))) {
				for (int x = -size / 2; x < size / 2; x++) {
					for (int z = -size / 2; z < size / 2; z++) {
						level.getChunk(x >> 4, z >> 4);
						int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
						for (int y = level.getMinY(); y < top; y++) {
							BlockState state = level.getBlockState(new BlockPos(x, y, z));
							if (!state.isAir()) {
								counts.merge(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString(), 1, Integer::sum);
							}
						}
						// For the picture: in the Coal Realm look at the floor of the pad level instead of the roof.
						int lookY = top - 1;
						if (entry.getKey() == Travel.COAL_REALM) {
							lookY = 90;
							while (lookY > 5 && level.getBlockState(new BlockPos(x, lookY, z)).isAir()) {
								lookY--;
							}
						}
						out.println(x + "," + z + "," + lookY + "," + BuiltInRegistries.BLOCK.getKey(level.getBlockState(new BlockPos(x, lookY, z)).getBlock()));
					}
				}
			}
			MillionXmas.LOG.info("SELFTEST blocks in {}: {}", name, counts);
			for (String block : entry.getValue()) {
				check("terrain has " + block + " in " + name, counts.getOrDefault(block, 0) > 0, counts.getOrDefault(block, 0));
			}
		}

		// ---- 5. machines ----
		BlockPos at = new BlockPos(0, 200, 0);
		overworld.setBlock(at, ModBlocks.CANDY_CRUSHER.defaultBlockState(), 3);
		MachineBlockEntity crusher = (MachineBlockEntity) overworld.getBlockEntity(at);
		crusher.setItem(MachineBlockEntity.IN, new ItemStack(ModBlocks.PEPPERMINT_ORE, 2));
		runMachine(overworld, at, crusher, 100);
		check("crusher doubles ore", countItems(overworld, at, ModItems.PEPPERMINT) == 4, countItems(overworld, at, ModItems.PEPPERMINT));
		clearItems(overworld, at);

		overworld.setBlock(at, ModBlocks.GIFT_WRAPPER.defaultBlockState(), 3);
		MachineBlockEntity wrapper = (MachineBlockEntity) overworld.getBlockEntity(at);
		wrapper.setItem(MachineBlockEntity.IN, new ItemStack(ModItems.SNOW_GLOBE_TOY, 1));
		wrapper.setItem(MachineBlockEntity.AUX, new ItemStack(ModItems.GOLDEN_WRAPPING_PAPER, 1));
		runMachine(overworld, at, wrapper, 80);
		long presentValue = 0;
		ItemStack madePresent = ItemStack.EMPTY;
		for (ItemEntity e : overworld.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(4))) {
			if (e.getItem().is(ModItems.PRESENT)) {
				presentValue = Presents.valueOf(e.getItem());
				madePresent = e.getItem().copy();
			}
		}
		check("wrapper makes golden present", presentValue == 30_000, presentValue);
		clearItems(overworld, at);

		overworld.setBlock(at, ModBlocks.SANTAS_MAILBOX.defaultBlockState(), 3);
		MachineBlockEntity mailbox = (MachineBlockEntity) overworld.getBlockEntity(at);
		mailbox.setItem(MachineBlockEntity.IN, madePresent.isEmpty() ? Presents.make(30_000) : madePresent);
		runMachine(overworld, at, mailbox, 40);
		long paid = 0;
		for (ItemEntity e : overworld.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(4))) {
			paid += Money.valueOfOne(e.getItem()) * e.getItem().getCount();
		}
		check("mailbox pays", paid == 30_000, paid);
		clearItems(overworld, at);

		overworld.setBlock(at, ModBlocks.ELF_BANK.defaultBlockState(), 3);
		MachineBlockEntity bank = (MachineBlockEntity) overworld.getBlockEntity(at);
		bank.setItem(MachineBlockEntity.IN, new ItemStack(Money.ITEMS[5], 10));
		runMachine(overworld, at, bank, 5);
		List<ItemStack> bills = Money.toBills(bank.balance());
		check("bank turns ten $100K into one $1M", bank.balance() == 1_000_000 && bills.size() == 1 && bills.get(0).is(Money.ITEMS[6]), bank.balance() + " " + bills);
		check("bills of 1234567", Money.toBills(1_234_567).size() == 7 && Money.payable(1_234_567) == 1_234_567, Money.toBills(1_234_567));
		overworld.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
		clearItems(overworld, at);

		// ---- 6. the drone gun, the workbench and candy, with a pretend player and real mobs ----
		ServerLevel northPole = server.getLevel(Travel.NORTH_POLE);
		FakePlayer player = FakePlayer.get(northPole);
		BlockPos npPad = Travel.ensurePad(northPole);
		int padY = npPad.getY();
		final int PX = npPad.getX();
		final int PZ = npPad.getZ();
		player.setPos(PX + 0.5, padY, PZ + 2.5);
		Mob elf = EntityTypes.ZOMBIE.create(northPole, EntitySpawnReason.TRIGGERED);
		elf.setPos(PX + 0.5, padY, PZ - 1.5);
		northPole.addFreshEntity(elf);
		check("zombie became Naughty Elf", elf.getCustomName() != null && elf.getCustomName().getString().equals("Naughty Elf") && elf.entityTags().contains("mx_t0"),
			elf.getCustomName() == null ? "no name" : elf.getCustomName().getString());
		// The laser gun: a pretend player looks north at an iron golem (given 1000 health, no armour) and shoots it.
		player.setYRot(180.0F);
		player.setXRot(0.0F);
		for (int tier = 1; tier <= 7; tier++) {
			ItemStack stack = new ItemStack(ModItems.DRONES[tier - 1]);
			player.setItemInHand(InteractionHand.MAIN_HAND, stack);
			Mob target = EntityTypes.IRON_GOLEM.create(northPole, EntitySpawnReason.TRIGGERED);
			target.setPos(PX + 0.5, padY, PZ - 1.5);
			target.setNoAi(true);
			target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000.0);   // enough to survive a full charge
			target.setHealth(1000.0F);
			northPole.addFreshEntity(target);
			float before = target.getHealth();
			boolean fired = false;
			for (int tries = 0; tries < 40 && !fired; tries++) {   // the $1 Drone sputters now and then, so try again
				DroneGun.testResetCooldown(player);
				fired = DroneGun.fireNormal(player, stack, tier);
			}
			float lost = before - target.getHealth();
			check("drone " + tier + " laser hits", fired && lost > 0.5F, "golem health " + before + " -> " + target.getHealth());
			check("drone " + tier + " normal shot costs 2 battery", stack.getDamageValue() == DroneGun.SHOT_COST, stack.getDamageValue());
			target.setHealth(target.getMaxHealth());
			DroneGun.testResetCooldown(player);
			boolean charged = DroneGun.fireCharged(player, stack, tier, 40);
			float lostCharged = target.getMaxHealth() - (target.isAlive() ? target.getHealth() : 0.0F);
			check("drone " + tier + " charged shot is stronger", charged && lostCharged > lost * 1.5F, "normal " + lost + ", charged " + lostCharged);
			check("drone " + tier + " charged shot costs 3 battery (1.5 times)", stack.getDamageValue() == DroneGun.SHOT_COST + DroneGun.CHARGED_COST, stack.getDamageValue());
			// an empty battery stops the gun but never destroys the drone
			stack.setDamageValue(stack.getMaxDamage() - 1);
			DroneGun.testResetCooldown(player);
			check("drone " + tier + " empty battery: no shot, drone kept", !DroneGun.fireNormal(player, stack, tier) && stack.getCount() == 1 && !stack.isEmpty(), DroneGun.battery(stack));
			target.discard();
		}
		check("battery sizes match the items", new ItemStack(ModItems.DRONES[0]).getMaxDamage() == DroneGun.BATTERY[0] && new ItemStack(ModItems.DRONES[6]).getMaxDamage() == DroneGun.BATTERY[6], "");
		ItemStack fake = new ItemStack(ModItems.KNOCKOFF_DRONE);
		player.setItemInHand(InteractionHand.MAIN_HAND, fake);
		DroneGun.testResetCooldown(player);
		check("knockoff drone only shoots glitter", !DroneGun.fireNormal(player, fake, 7) && ModItems.droneTier(fake) == 0, "");
		player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);

		// Santa's Workbench: a new player has 3 x 3, makes the $1 Drone, then the $10 Drone, and the grid grows to 4 x 4.
		player.entityTags().removeIf(t -> t.startsWith("mx_made_"));
		player.getInventory().clearContent();
		WorkbenchMenu bench = new WorkbenchMenu(1, player.getInventory(), player, null);
		check("workbench starts at 3 x 3", bench.gridSize() == 3 && Directions.gridSize(player) == 3, bench.gridSize());
		check("workbench locked slots are glass", bench.testSlot(0).is(net.minecraft.world.item.Items.STAINED_GLASS_PANE.pick(net.minecraft.world.item.DyeColor.RED)), bench.testSlot(0));
		bench.testPut(0, 1, new ItemStack(net.minecraft.world.item.Items.PAPER));
		bench.testPut(1, 1, new ItemStack(Money.ITEMS[0]));
		bench.testPut(2, 1, new ItemStack(net.minecraft.world.item.Items.STICK));
		check("workbench shows the $1 Drone", bench.testResult().is(ModItems.DRONES[0]), bench.testResult());
		bench.clicked(0, 0, net.minecraft.world.inventory.ContainerInput.PICKUP, player);   // clicking glass must do nothing
		bench.clicked(WorkbenchMenu.SLOT_RESULT, 0, net.minecraft.world.inventory.ContainerInput.PICKUP, player);
		check("workbench crafts the $1 Drone", bench.getCarried().is(ModItems.DRONES[0]) && bench.testResult().isEmpty() && Directions.highestMade(player) == 1,
			bench.getCarried() + " made " + Directions.highestMade(player));
		bench.setCarried(ItemStack.EMPTY);
		bench.testPut(0, 0, new ItemStack(ModItems.CANDY_CANE));
		bench.testPut(0, 2, new ItemStack(ModItems.CANDY_CANE));
		bench.testPut(1, 1, new ItemStack(Money.ITEMS[1]));
		bench.testPut(2, 1, new ItemStack(ModItems.DRONES[0]));
		check("workbench shows the $10 Drone", bench.testResult().is(ModItems.DRONES[1]), bench.testResult());
		bench.clicked(WorkbenchMenu.SLOT_RESULT, 0, net.minecraft.world.inventory.ContainerInput.PICKUP, player);
		check("workbench grew to 4 x 4", Directions.gridSize(player) == 4 && player.getInventory().countItem(ModItems.DRONES[1]) == 1, Directions.gridSize(player));
		WorkbenchMenu bigger = new WorkbenchMenu(2, player.getInventory(), player, null);
		bigger.clicked(WorkbenchMenu.SLOT_BOOK, 0, net.minecraft.world.inventory.ContainerInput.PICKUP, player);
		check("recipe viewer shows a drone", bigger.gridSize() == 4 && bigger.testResult().getItem() instanceof DroneItem, bigger.testResult());
		bigger.removed(player);
		Directions.tellNext(player);
		check("globe rule uses drones", Travel.bestDrone(player) == 2, Travel.bestDrone(player));
		player.entityTags().removeIf(t -> t.startsWith("mx_made_"));
		player.getInventory().clearContent();

		// Candy can be eaten, blocks included.
		check("candy is food", new ItemStack(ModItems.PEPPERMINT).has(net.minecraft.core.component.DataComponents.FOOD)
			&& new ItemStack(ModItems.CANDY_CANE).has(net.minecraft.core.component.DataComponents.FOOD)
			&& new ItemStack(ModBlocks.CANDY_CANE_BLOCK).has(net.minecraft.core.component.DataComponents.FOOD)
			&& new ItemStack(ModBlocks.CHOCOLATE_BLOCK).has(net.minecraft.core.component.DataComponents.CONSUMABLE)
			&& !new ItemStack(ModBlocks.PEPPERMINT_ORE).has(net.minecraft.core.component.DataComponents.FOOD), "");
		for (int i = 0; i < 6; i++) {
			Candy.onEaten(player);
		}
		check("eating candy works", true, "");
		for (int i = 0; i < 300; i++) {
			MysteryPresentItem.open(northPole, player);
		}
		check("300 mystery presents opened", true, "");
		check("guide book", Guide.book().has(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT), "");

		// ---- 6b. drones ----
		check("drone shape file", SelfTest.class.getResource("/assets/millionxmas/models/item/drone_base.json") != null, "");
		for (int tier = 1; tier <= 7; tier++) {
			String id = ModItems.DRONE_IDS[tier - 1];
			check("drone model and texture " + tier, SelfTest.class.getResource("/assets/millionxmas/models/item/" + id + ".json") != null
				&& SelfTest.class.getResource("/assets/millionxmas/textures/item/drone_palette_" + tier + ".png") != null, "");
			player.getInventory().setItem(0, new ItemStack(ModItems.DRONES[tier - 1]));
			Drones.toggle(player, tier);
			net.minecraft.world.entity.Entity flying = Drones.entityOf(player);
			check("drone " + tier + " is out", flying instanceof net.minecraft.world.entity.Display.ItemDisplay && flying.isAlive() && Drones.isTracked(flying.getUUID()), flying);
			Drones.tickFor(player);
			BlockPos lit = Drones.lightOf(player);
			check("drone " + tier + " headlight on", lit != null && northPole.getBlockState(lit).is(Blocks.LIGHT), lit);
			Drones.toggle(player, tier);
			check("drone " + tier + " called back", !Drones.hasDrone(player) && (flying == null || !flying.isAlive()) && (lit == null || !northPole.getBlockState(lit).is(Blocks.LIGHT)), "");
		}
		int leftovers = northPole.getEntitiesOfClass(net.minecraft.world.entity.Display.class, new AABB(npPad).inflate(32), e -> e.entityTags().contains("mx_drone") && e.isAlive()).size();
		check("no drones left behind", leftovers == 0, leftovers);

		// ---- 7. Krampus ----
		ServerLevel coal = server.getLevel(Travel.COAL_REALM);
		FakePlayer hero = FakePlayer.get(coal);
		BlockPos coalPad = Travel.ensurePad(coal);
		hero.setPos(coalPad.getX() + 0.5, coalPad.getY(), coalPad.getZ() + 2.5);
		Krampus.summon(coal, hero);
		check("krampus summoned", Krampus.isAliveNear(coal, hero.position(), 64), "");
		for (int i = 0; i < 400; i++) {
			Krampus.tick(server);
		}
		check("krampus ticked", true, "");
		Mob mech = null;
		for (Mob m : coal.getEntitiesOfClass(Mob.class, new AABB(coalPad).inflate(48), e -> e.entityTags().contains("mx_krampus"))) {
			mech = m;
		}
		check("krampus is an invisible skeleton", mech != null && mech.isInvisible() && mech.getMainHandItem().isEmpty(), mech);
		check("krampus mech model: body and two rotors", mech != null && Krampus.partsAlive(coal, mech.getUUID()) == 3, mech == null ? -1 : Krampus.partsAlive(coal, mech.getUUID()));
		check("boss model files", SelfTest.class.getResource("/assets/millionxmas/models/item/krampus_mech.json") != null
			&& SelfTest.class.getResource("/assets/millionxmas/models/item/krampus_rotor.json") != null
			&& SelfTest.class.getResource("/assets/millionxmas/textures/item/krampus_palette.png") != null, "");
	}

	/**
	 * Author tool: if MILLIONXMAS_CAM is set, the joining player is moved through a list of camera spots
	 * so screenshots of the game can be taken. Format: "dimension x y z yaw pitch; ..." Players never have this set.
	 */
	public static void maybeTour(net.minecraft.server.level.ServerPlayer player) {
		String cam = System.getenv("MILLIONXMAS_CAM");
		if (cam == null) {
			return;
		}
		MinecraftServer server = player.level().getServer();
		if (System.getenv("MILLIONXMAS_CREATIVE") != null) {
			player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);   // so nothing attacks the camera
		}
		int step = 0;
		for (String stop : cam.split(";")) {
			String[] p = stop.trim().split(" +");
			if (p.length < 6) {
				continue;
			}
			ServerLevel level = p[0].equals("hub") ? server.overworld() : server.getLevel(ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, MillionXmas.id(p[0])));
			double x = Double.parseDouble(p[1]), y = Double.parseDouble(p[2]), z = Double.parseDouble(p[3]);
			float yaw = Float.parseFloat(p[4]), pitch = Float.parseFloat(p[5]);
			MillionXmas.later(40 + step * 300, () -> {
				player.teleportTo(level, x, y, z, java.util.Set.of(), yaw, pitch, true);
				MillionXmas.LOG.info("TOUR stop at {} {} {} {}", p[0], x, y, z);
			});
			step++;
		}
		if (System.getenv("MILLIONXMAS_DRONE") != null) {
			// Author tool: put all seven drones in the hotbar, fly one, and try it on three zombies.
			int fly = Integer.parseInt(System.getenv("MILLIONXMAS_DRONE"));
			for (int t = 1; t <= 7; t++) {
				player.getInventory().setItem(t + 1, new ItemStack(ModItems.DRONES[t - 1]));
			}
			MillionXmas.later(60, () -> Drones.toggle(player, fly));
			MillionXmas.later(300, () -> {
				ServerLevel level = player.level();
				java.util.List<Mob> zombies = new java.util.ArrayList<>();
				for (int i = 0; i < 3; i++) {
					Mob z = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.TRIGGERED);
					z.setPos(player.getX() + i - 1, player.getY(), player.getZ() - 5);
					z.setNoAi(true);
					level.addFreshEntity(z);
					zombies.add(z);
				}
				BlockPos lit = Drones.lightOf(player);
				MillionXmas.LOG.info("DRONETEST start: drone out={} light={} zombies={}", Drones.entityOf(player) != null, lit != null && level.getBlockState(lit).is(Blocks.LIGHT), zombies.size());
				MillionXmas.later(200, () -> {
					int alive = 0;
					float health = 0;
					for (Mob z : zombies) {
						if (z.isAlive()) {
							alive++;
							health += z.getHealth();
						}
					}
					MillionXmas.LOG.info("DRONETEST after 10 seconds: zombies alive={} total health left={} (they started with 60)", alive, health);
				});
			});
	}
		if (System.getenv("MILLIONXMAS_GUN") != null) {
			// Author tool: fire the held drone's laser every half second (every third shot fully charged), for pictures.
			int tier = Integer.parseInt(System.getenv("MILLIONXMAS_GUN"));
			player.getInventory().setItem(0, new ItemStack(ModItems.DRONES[tier - 1]));
			for (int i = 0; i < 400; i++) {
				final int n = i;
				MillionXmas.later(100 + i * 10, () -> DroneGun.shoot(player, tier, 1.0F, n % 3 == 2, n % 3 == 2 ? 1.3F : 0.5F));
			}
		}
		if (System.getenv("MILLIONXMAS_BENCH") != null) {
			// Author tool: open Santa's Workbench with a recipe laid out, for pictures. The number is the drone to show.
			int tier = Integer.parseInt(System.getenv("MILLIONXMAS_BENCH"));
			for (int t = 1; t < tier; t++) {
				player.addTag("mx_made_d" + t);
			}
			MillionXmas.later(Integer.parseInt(System.getenv().getOrDefault("MILLIONXMAS_BENCH_AT", "100")), () -> {
				WorkbenchMenu.open(player, null);
				if (player.containerMenu instanceof WorkbenchMenu menu) {
					BenchRecipes.Recipe recipe = BenchRecipes.find(tier);
					for (int r = 0; r < recipe.height(); r++) {
						for (int c = 0; c < recipe.width(); c++) {
							if (recipe.at(r, c) != null) {
								menu.testPut(r, c, new ItemStack(recipe.at(r, c)));
							}
						}
					}
				}
			});
		}
		if (System.getenv("MILLIONXMAS_CLICKTEST") != null) {
			// Author tool: hand over a drone and report its battery use every second, so real mouse clicks can be checked.
			ItemStack drone = new ItemStack(ModItems.DRONES[2]);
			player.getInventory().setItem(0, drone);
			for (int i = 1; i <= 90; i++) {
				MillionXmas.later(i * 20, () -> MillionXmas.LOG.info("CLICKTEST battery used = {} wingman out = {}", player.getInventory().getItem(0).getDamageValue(), Drones.hasDrone(player)));
			}
		}
		if (System.getenv("MILLIONXMAS_BOSS") != null) {
			// Author tool: call the boss during one camera stop (the number), to look at it and to try the boss music.
			// Add ",still" to make it stand still so pictures can be taken from all sides.
			String[] opt = System.getenv("MILLIONXMAS_BOSS").split(",");
			boolean still = opt.length > 1;
			MillionXmas.later(40 + Integer.parseInt(opt[0]) * 300 + 30, () -> {
				Krampus.summon(player.level(), player);
				if (still) {
					for (Mob m : player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(32), e -> e.entityTags().contains("mx_krampus"))) {
						m.setNoAi(true);
					}
				}
			});
		}
	}

	private static void runMachine(ServerLevel level, BlockPos pos, MachineBlockEntity be, int ticks) {
		for (int i = 0; i < ticks; i++) {
			MachineBlockEntity.serverTick(level, pos, level.getBlockState(pos), be);
		}
	}

	private static int countItems(ServerLevel level, BlockPos pos, Item item) {
		int n = 0;
		for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(4))) {
			if (e.getItem().is(item)) {
				n += e.getItem().getCount();
			}
		}
		return n;
	}

	private static void clearItems(ServerLevel level, BlockPos pos) {
		for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(6))) {
			e.discard();
		}
	}

	/** Writes the hub as a list of blocks so a picture of it can be drawn outside the game. */
	private static void dumpHub(ServerLevel level) throws Exception {
		try (PrintWriter out = new PrintWriter(Files.newBufferedWriter(Path.of("selftest_hub.csv")))) {
			for (int x = -40; x <= 40; x++) {
				for (int z = -40; z <= 40; z++) {
					for (int y = 56; y <= 102; y++) {
						BlockState state = level.getBlockState(new BlockPos(x, y, z));
						if (!state.isAir()) {
							out.println(x + "," + y + "," + z + "," + BuiltInRegistries.BLOCK.getKey(state.getBlock()));
						}
					}
				}
			}
		}
	}
}
