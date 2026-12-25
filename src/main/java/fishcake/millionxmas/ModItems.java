package fishcake.millionxmas;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.Block;

/** Every item of the mod is created here. */
public final class ModItems {
	public static final List<Item> ALL = new ArrayList<>();

	/** Drones are repaired (recharged) with money on an anvil. Any bill works. */
	public static final TagKey<Item> MONEY_TAG = TagKey.create(Registries.ITEM, MillionXmas.id("money"));

	// ---------------- money ----------------
	static {
		String[] names = {"dollar_1", "dollar_10", "dollar_100", "dollar_1000", "dollar_10000", "dollar_100000", "dollar_1000000"};
		for (int i = 0; i < names.length; i++) {
			Item.Properties p = new Item.Properties();
			if (i >= 5) {
				p = p.rarity(i == 6 ? Rarity.EPIC : Rarity.RARE).fireResistant();
			}
			if (i == 6) {
				p = p.component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
			}
			Money.ITEMS[i] = register(names[i], Item::new, p);
		}
	}

	// ---------------- drones (one 3D model, a different colour texture for each) ----------------
	// In the game a drone is called an AVEM. The code and the file names keep the word "drone".
	public static final String[] DRONE_IDS = {
		"dollar_drone", "ten_dollar_drone", "hundred_dollar_drone", "thousand_dollar_drone",
		"ten_thousand_dollar_drone", "hundred_thousand_dollar_drone", "million_dollar_drone"
	};
	/** The three lines every drone shows first: how to use it. */
	private static final String[] DRONE_CONTROLS = {
		"Left click: red laser.",
		"Hold right click: charged shot (1.5x battery).",
		"Sneak + right click: flies beside you.",
	};
	/** What each drone adds, shown under the controls. */
	private static final String[][] DRONE_LORE = {
		{"It cost one dollar. It mostly works."},
		{"Wingman adds: Item Magnet (4 blocks)."},
		{"Charged shots freeze.", "Wingman adds: slows monsters. Magnet 6."},
		{"Wingman adds: Thruster Boost (run faster)", "and it feeds you. Magnet 8."},
		{"Full charge bursts where it lands.", "Wingman adds: Shield, higher jumps. Magnet 10."},
		{"Wingman adds: Repair (heals you). Magnet 12."},
		{"Full charge calls down stars.", "Wingman: everything, plus Triple Laser", "and Star Strike. Magnet 16."},
	};
	public static final Item[] DRONES = new Item[7];

	static {
		for (int i = 0; i < 7; i++) {
			final int tier = i + 1;
			List<String> lines = new ArrayList<>(List.of(DRONE_CONTROLS));
			lines.addAll(List.of(DRONE_LORE[i]));
			// The durability bar is the drone's battery. Money repairs it on an anvil.
			Item.Properties p = new Item.Properties().durability(DroneGun.BATTERY[i]).repairable(MONEY_TAG)
				.component(DataComponents.LORE, lore(lines.toArray(new String[0])));
			if (tier >= 4) {
				p = p.rarity(tier >= 6 ? Rarity.EPIC : Rarity.RARE);
			}
			if (tier >= 6) {
				p = p.fireResistant();
			}
			DRONES[i] = register(DRONE_IDS[i], props -> new DroneItem(tier, false, props), p);
		}
	}

	/** The troll drone. Looks like a million dollars. Shoots glitter. */
	public static final Item KNOCKOFF_DRONE = register("knockoff_million_dollar_drone", props -> new DroneItem(7, true, props),
		new Item.Properties().stacksTo(1).component(DataComponents.LORE, lore("100% real. Trust me.", "Made by an elf in a hurry.", "No refunds.")));

	/** The boss model and its spinning blades. They are only shown by the boss, so they are kept off the creative page. */
	public static final Item KRAMPUS_MECH = registerHidden("krampus_mech");
	public static final Item KRAMPUS_ROTOR = registerHidden("krampus_rotor");

	// ---------------- things you find, cook and craft ----------------
	public static final Item CANDY_CANE = candy("candy_cane", 2, 0.2F);
	public static final Item PEPPERMINT = candy("peppermint", 1, 0.1F);
	public static final Item HOLLY_BERRIES = food("holly_berries", 1, 0.1F);
	public static final Item WOODEN_TOY = plain("wooden_toy");
	public static final Item GUMDROP = candy("gumdrop", 3, 0.3F);
	public static final Item GINGERBREAD_MAN = candy("gingerbread_man", 6, 0.6F);
	public static final Item JINGLE_BELL = plain("jingle_bell");
	public static final Item NUTCRACKER_TOY = plain("nutcracker_toy");
	public static final Item STAR_SHARD = register("star_shard", Item::new, new Item.Properties().rarity(Rarity.UNCOMMON));
	public static final Item REINDEER_ANTLER = plain("reindeer_antler");
	public static final Item SNOW_GLOBE_TOY = register("snow_globe_toy", Item::new, new Item.Properties().rarity(Rarity.UNCOMMON));
	public static final Item KRAMPUS_HORN = register("krampus_horn", Item::new, new Item.Properties().rarity(Rarity.EPIC).fireResistant());
	public static final Item CHRISTMAS_SPIRIT = register("christmas_spirit", Item::new,
		new Item.Properties().rarity(Rarity.RARE).component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true));
	public static final Item WRAPPING_PAPER = plain("wrapping_paper");
	public static final Item GOLDEN_WRAPPING_PAPER = register("golden_wrapping_paper", Item::new, new Item.Properties().rarity(Rarity.UNCOMMON));
	public static final Item PRESENT = register("present", Item::new, new Item.Properties());
	public static final Item MYSTERY_PRESENT = register("mystery_present", MysteryPresentItem::new,
		new Item.Properties().rarity(Rarity.UNCOMMON).component(DataComponents.LORE, lore("Right-click to open.", "Could be money.", "Could be... not money.")));
	public static final Item KRAMPUS_BELL = register("krampus_bell", KrampusBellItem::new,
		new Item.Properties().stacksTo(1).rarity(Rarity.RARE).component(DataComponents.LORE, lore("Ring it in the Coal Realm.", "Bring your best AVEM.")));

	// ---------------- block items ----------------
	/** Candy blocks can be eaten too: hunger points for each. Hold the block and right-click in the air. */
	private static final Map<Block, Integer> EDIBLE_BLOCKS = Map.of(
		ModBlocks.CANDY_CANE_BLOCK, 4, ModBlocks.GINGERBREAD_BLOCK, 5, ModBlocks.FROSTING_BLOCK, 3,
		ModBlocks.CHOCOLATE_BLOCK, 5, ModBlocks.GUMDROP_BLOCK_RED, 4, ModBlocks.GUMDROP_BLOCK_GREEN, 4);

	static {
		for (Block block : ModBlocks.ALL) {
			ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, BuiltInRegistries.BLOCK.getKey(block));
			Item.Properties p = new Item.Properties().setId(key).useBlockDescriptionPrefix();
			Integer hunger = EDIBLE_BLOCKS.get(block);
			Item item = hunger == null ? new BlockItem(block, p) : new Candy.CandyBlockItem(block, p.food(Candy.food(hunger, 0.3F)));
			ALL.add(Registry.register(BuiltInRegistries.ITEM, key, item));
		}
	}

	/** The mod's own page in the creative inventory. */
	public static final CreativeModeTab TAB = Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, MillionXmas.id("main"),
		FabricCreativeModeTab.builder()
			.title(Component.translatable("itemGroup.millionxmas"))
			.icon(() -> new ItemStack(DRONES[6]))
			.displayItems((params, output) -> {
				for (Item item : ALL) {
					output.accept(item);
				}
			})
			.build());

	private ModItems() {
	}

	public static void init() {
	}

	/** Which drone number (1 to 7) this stack is. 0 = not one of our drones (the knockoff also counts as 0). */
	public static int droneTier(ItemStack stack) {
		return stack.getItem() instanceof DroneItem drone && !drone.fake ? drone.tier : 0;
	}

	public static ItemLore lore(String... lines) {
		List<Component> list = new ArrayList<>();
		for (String line : lines) {
			list.add(Component.literal(line).withStyle(ChatFormatting.GRAY));
		}
		return new ItemLore(list);
	}

	private static Item plain(String name) {
		return register(name, Item::new, new Item.Properties());
	}

	private static Item food(String name, int hunger, float saturation) {
		return register(name, Item::new, new Item.Properties().food(new FoodProperties.Builder().nutrition(hunger).saturationModifier(saturation).build()));
	}

	/** Candy: always edible, and Santa complains (see Candy.java). */
	private static Item candy(String name, int hunger, float saturation) {
		return register(name, Candy.CandyItem::new, new Item.Properties().food(Candy.food(hunger, saturation)));
	}

	/** An item that exists but is not listed on the creative page. */
	private static Item registerHidden(String name) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, MillionXmas.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, new Item(new Item.Properties().setId(key)));
	}

	private static Item register(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, MillionXmas.id(name));
		Item item = Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
		ALL.add(item);
		return item;
	}
}
