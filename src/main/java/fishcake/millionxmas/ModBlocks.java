package fishcake.millionxmas;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/** Every block of the mod is created here. */
public final class ModBlocks {
	/** All blocks in the order they were made. ModItems turns each one into an item too. */
	public static final List<Block> ALL = new ArrayList<>();

	// ---- North Pole ----
	public static final Block CANDY_CANE_BLOCK = simple("candy_cane_block", props().mapColor(MapColor.COLOR_RED).strength(1.0F, 3.0F));
	public static final Block PEPPERMINT_ORE = simple("peppermint_ore", props().mapColor(MapColor.STONE).requiresCorrectToolForDrops().strength(3.0F, 3.0F));
	public static final Block HOLLY_LEAVES = simple("holly_leaves", props().mapColor(MapColor.PLANT).strength(0.2F).sound(BlockSoundSets.GRASS));

	// ---- Candy Kingdom ----
	public static final Block GINGERBREAD_BLOCK = simple("gingerbread_block", props().mapColor(MapColor.COLOR_BROWN).strength(0.8F, 2.0F));
	public static final Block FROSTING_BLOCK = simple("frosting_block", props().mapColor(MapColor.SNOW).strength(0.6F, 1.0F).sound(BlockSoundSets.SNOW));
	public static final Block CHOCOLATE_BLOCK = simple("chocolate_block", props().mapColor(MapColor.TERRACOTTA_BROWN).strength(0.8F, 2.0F));
	public static final Block GUMDROP_ORE = simple("gumdrop_ore", props().mapColor(MapColor.COLOR_BROWN).requiresCorrectToolForDrops().strength(3.0F, 3.0F));
	public static final Block GUMDROP_BLOCK_RED = simple("gumdrop_block_red", props().mapColor(MapColor.COLOR_RED).strength(0.5F).sound(BlockSoundSets.SLIME_BLOCK));
	public static final Block GUMDROP_BLOCK_GREEN = simple("gumdrop_block_green", props().mapColor(MapColor.COLOR_LIGHT_GREEN).strength(0.5F).sound(BlockSoundSets.SLIME_BLOCK));

	// ---- Coal Realm ----
	public static final Block COAL_STONE = simple("coal_stone", props().mapColor(MapColor.COLOR_BLACK).requiresCorrectToolForDrops().strength(1.5F, 6.0F));
	public static final Block STAR_ORE = simple("star_ore", props().mapColor(MapColor.COLOR_BLACK).requiresCorrectToolForDrops().strength(4.0F, 6.0F).lightLevel(s -> 9));

	// ---- Machines ----
	public static final Block CANDY_CRUSHER = machine("candy_crusher", MachineBlock.Kind.CRUSHER);
	public static final Block GIFT_WRAPPER = machine("gift_wrapper", MachineBlock.Kind.WRAPPER);
	public static final Block SANTAS_MAILBOX = machine("santas_mailbox", MachineBlock.Kind.MAILBOX);
	public static final Block ELF_BANK = machine("elf_bank", MachineBlock.Kind.BANK);

	// ---- Santa's Workbench: where the drones are made. Its crafting grid grows from 3 x 3 to 6 x 6. ----
	public static final Block SANTAS_WORKBENCH = register("santas_workbench", WorkbenchBlock::new,
		props().mapColor(MapColor.COLOR_RED).strength(2.0F, 6.0F).sound(BlockSoundSets.WOOD));

	// ---- Snow globe portals ----
	public static final Block NORTH_POLE_GLOBE = globe("north_pole_globe", GlobeBlock.Dest.NORTH_POLE);
	public static final Block CANDY_GLOBE = globe("candy_globe", GlobeBlock.Dest.CANDY_KINGDOM);
	public static final Block COAL_GLOBE = globe("coal_globe", GlobeBlock.Dest.COAL_REALM);
	public static final Block HOME_GLOBE = globe("home_globe", GlobeBlock.Dest.HOME);

	/** The one block entity type shared by the four machines (it stores their items and money). */
	public static final BlockEntityType<MachineBlockEntity> MACHINE_BE = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE,
		MillionXmas.id("machine"),
		FabricBlockEntityTypeBuilder.<MachineBlockEntity>create(MachineBlockEntity::new, CANDY_CRUSHER, GIFT_WRAPPER, SANTAS_MAILBOX, ELF_BANK).build()
	);

	private ModBlocks() {
	}

	/** Called once at start. Touching this class is enough to create everything above. */
	public static void init() {
	}

	private static BlockBehaviour.Properties props() {
		return BlockBehaviour.Properties.of();
	}

	private static Block simple(String name, BlockBehaviour.Properties properties) {
		return register(name, Block::new, properties);
	}

	private static Block machine(String name, MachineBlock.Kind kind) {
		return register(name, p -> new MachineBlock(kind, p), props().mapColor(MapColor.METAL).requiresCorrectToolForDrops().strength(3.0F, 6.0F).sound(BlockSoundSets.METAL));
	}

	private static Block globe(String name, GlobeBlock.Dest dest) {
		return register(name, p -> new GlobeBlock(dest, p), props().mapColor(MapColor.ICE).strength(1.5F, 1200.0F).sound(BlockSoundSets.GLASS).lightLevel(s -> 12));
	}

	private static Block register(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, MillionXmas.id(name));
		Block block = Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
		ALL.add(block);
		return block;
	}
}
