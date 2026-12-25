package fishcake.millionxmas;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelData;

/** Moving the player between the hub and the three Christmas dimensions. */
public final class Travel {
	public static final ResourceKey<Level> NORTH_POLE = ResourceKey.create(Registries.DIMENSION, MillionXmas.id("north_pole"));
	public static final ResourceKey<Level> CANDY_KINGDOM = ResourceKey.create(Registries.DIMENSION, MillionXmas.id("candy_kingdom"));
	public static final ResourceKey<Level> COAL_REALM = ResourceKey.create(Registries.DIMENSION, MillionXmas.id("coal_realm"));

	// ---------------- NUMBERS YOU CAN TUNE ----------------
	/**
	 * Places where an arrival pad may be built (block x and z). The first one that is on dry land near sea level wins.
	 * This keeps the pad off mountain tops and out of the sea.
	 */
	private static final int[][] PAD_SPOTS = {{8, 8}, {72, 8}, {8, 72}, {-56, 8}, {8, -56}};
	/** Half the width of the pad. 3 means a 7 by 7 pad. */
	private static final int PAD_HALF = 3;
	/** Blocks around the pad that players cannot break. */
	private static final int PAD_PROTECT = 5;
	/** Height of the pad room in the Coal Realm (it is carved out of the rock). */
	private static final int COAL_PAD_Y = 64;
	/** The drone number you must carry to enter: Candy Kingdom needs the $100 drone (3), Coal Realm the $10,000 drone (5). */
	private static final int CANDY_NEEDS_TIER = 3;
	private static final int COAL_NEEDS_TIER = 5;

	/** Remembers where the Home Globe of each dimension's pad is. NO_PAD means "looked, there is none yet". */
	private static final Map<ResourceKey<Level>, BlockPos> PADS = new HashMap<>();
	private static final BlockPos NO_PAD = new BlockPos(0, -9999, 0);

	private Travel() {
	}

	public static void clear() {
		PADS.clear();
	}

	public static boolean isXmasDimension(ResourceKey<Level> key) {
		return key == NORTH_POLE || key == CANDY_KINGDOM || key == COAL_REALM;
	}

	/** Called when a player right-clicks a globe. */
	public static void useGlobe(ServerPlayer player, GlobeBlock.Dest dest) {
		if (player.isOnPortalCooldown()) {
			return;
		}
		player.setPortalCooldown(40);
		switch (dest) {
			case HOME -> home(player);
			case NORTH_POLE -> go(player, NORTH_POLE, 0, "the North Pole");
			case CANDY_KINGDOM -> go(player, CANDY_KINGDOM, CANDY_NEEDS_TIER, "the Candy Kingdom");
			case COAL_REALM -> go(player, COAL_REALM, COAL_NEEDS_TIER, "the Coal Realm");
		}
	}

	/** The best drone number (1 to 7) the player carries. 0 = none. */
	public static int bestDrone(ServerPlayer player) {
		int best = 0;
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			best = Math.max(best, ModItems.droneTier(player.getInventory().getItem(i)));
		}
		return best;
	}

	private static void go(ServerPlayer player, ResourceKey<Level> key, int needsTier, String name) {
		MinecraftServer server = player.level().getServer();
		ServerLevel dest = server.getLevel(key);
		if (dest == null) {
			player.sendSystemMessage(Component.literal("That dimension is missing. Make a new world with the mod installed.").withStyle(ChatFormatting.RED));
			return;
		}
		if (!player.isCreative() && bestDrone(player) < needsTier) {
			String price = Money.fmt(Money.VALUES[needsTier - 1]);
			player.sendSystemMessage(Component.literal("The globe stays dark. Carry a " + price + " AVEM (or better) to enter " + name + ".").withStyle(ChatFormatting.RED));
			player.level().playSound(null, player.blockPosition(), SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 1.0F, 1.0F);
			return;
		}
		BlockPos pad = ensurePad(dest);
		teleport(player, dest, pad.getX() + 0.5, pad.getY(), pad.getZ() + 2.5, 180.0F);
		player.sendOverlayMessage(Component.literal("Welcome to " + name + ". The Home Globe behind you takes you back.").withStyle(ChatFormatting.AQUA));
	}

	/** Sends the player to the world spawn of the overworld (the Snow Globe hub in the map). */
	public static void home(ServerPlayer player) {
		MinecraftServer server = player.level().getServer();
		ServerLevel overworld = server.overworld();
		if (ChristmasMode.isHubWorld()) {
			BlockPos spawn = ChristmasMode.HUB_SPAWN;
			teleport(player, overworld, spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, 180.0F);
		} else {
			LevelData.RespawnData data = overworld.getRespawnData();
			BlockPos spawn = data.globalPos().pos();
			overworld.getChunk(spawn.getX() >> 4, spawn.getZ() >> 4);
			int y = overworld.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spawn.getX(), spawn.getZ());
			teleport(player, overworld, spawn.getX() + 0.5, y, spawn.getZ() + 0.5, data.yaw());
		}
		player.sendOverlayMessage(Component.literal("Home sweet home.").withStyle(ChatFormatting.GREEN));
	}

	private static void teleport(ServerPlayer player, ServerLevel dest, double x, double y, double z, float yaw) {
		ServerLevel from = player.level();
		from.sendParticles(ParticleTypes.SNOWFLAKE, player.getX(), player.getY() + 1, player.getZ(), 40, 0.4, 0.8, 0.4, 0.05);
		player.teleportTo(dest, x, y, z, Set.of(), yaw, 0.0F, true);
		player.setPortalCooldown(40);
		// Five safe seconds after arriving, so nothing ambushes you while the world loads.
		player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 100, 4, true, false));
		dest.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.5F, 0.8F);
		dest.sendParticles(ParticleTypes.SNOWFLAKE, x, y + 1, z, 40, 0.4, 0.8, 0.4, 0.05);
	}

	/** Finds a pad that was built earlier (it looks for the Home Globe). Returns null if there is none. Never builds. */
	public static BlockPos padOf(ServerLevel level) {
		ResourceKey<Level> key = level.dimension();
		BlockPos known = PADS.get(key);
		if (known != null && known != NO_PAD && level.getBlockState(known).is(ModBlocks.HOME_GLOBE)) {
			return known;
		}
		if (known == NO_PAD) {
			return null;
		}
		for (int[] spot : PAD_SPOTS) {
			level.getChunk(spot[0] >> 4, spot[1] >> 4); // loads (or creates) the chunk
			for (int y = level.getMaxY(); y >= level.getMinY(); y--) {
				BlockPos pos = new BlockPos(spot[0], y, spot[1]);
				if (level.getBlockState(pos).is(ModBlocks.HOME_GLOBE)) {
					PADS.put(key, pos);
					return pos;
				}
			}
		}
		PADS.put(key, NO_PAD);
		return null;
	}

	/**
	 * Makes sure the arrival pad exists in a dimension and returns the spot of its Home Globe.
	 * The pad is a small platform with a Home Globe in the middle and lanterns on the corners.
	 * The player stands two blocks south of the globe.
	 */
	public static BlockPos ensurePad(ServerLevel level) {
		BlockPos existing = padOf(level);
		if (existing != null) {
			return existing;
		}
		ResourceKey<Level> key = level.dimension();
		int px = PAD_SPOTS[0][0];
		int pz = PAD_SPOTS[0][1];
		int y;
		BlockState floor;
		if (key == COAL_REALM) {
			y = COAL_PAD_Y;
			floor = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
		} else {
			// Score every candidate spot: dry land close to a little above sea level is best.
			int best = Integer.MAX_VALUE;
			y = level.getSeaLevel() + 1;
			for (int[] spot : PAD_SPOTS) {
				level.getChunk(spot[0] >> 4, spot[1] >> 4);
				int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spot[0], spot[1]);
				boolean wet = !level.getFluidState(new BlockPos(spot[0], top - 1, spot[1])).isEmpty();
				int score = Math.abs(top - (level.getSeaLevel() + 8)) + (wet ? 1000 : 0);
				if (score < best) {
					best = score;
					px = spot[0];
					pz = spot[1];
					y = Math.max(top, level.getSeaLevel() + 1);
				}
			}
			floor = key == CANDY_KINGDOM ? ModBlocks.FROSTING_BLOCK.defaultBlockState() : Blocks.PACKED_ICE.defaultBlockState();
		}
		for (int dx = -PAD_HALF; dx <= PAD_HALF; dx++) {
			for (int dz = -PAD_HALF; dz <= PAD_HALF; dz++) {
				BlockPos base = new BlockPos(px + dx, y - 1, pz + dz);
				level.setBlock(base, floor, 2);
				for (int h = 1; h <= 5; h++) {
					level.setBlock(base.above(h), Blocks.AIR.defaultBlockState(), 2);
				}
			}
		}
		BlockPos globe = new BlockPos(px, y, pz);
		level.setBlock(globe, ModBlocks.HOME_GLOBE.defaultBlockState(), 2);
		for (int sx = -1; sx <= 1; sx += 2) {
			for (int sz = -1; sz <= 1; sz += 2) {
				level.setBlock(new BlockPos(px + sx * PAD_HALF, y, pz + sz * PAD_HALF), Blocks.LANTERN.defaultBlockState(), 2);
			}
		}
		if (key == COAL_REALM) {
			// The Coal Realm is full of cliffs, so its pad gets a low wall with a gap in the middle of each side.
			int ring = PAD_HALF + 1;
			for (int dx = -ring; dx <= ring; dx++) {
				for (int dz = -ring; dz <= ring; dz++) {
					if (Math.abs(dx) != ring && Math.abs(dz) != ring) {
						continue;
					}
					BlockPos base = new BlockPos(px + dx, y - 1, pz + dz);
					level.setBlock(base, floor, 2);
					for (int h = 1; h <= 5; h++) {
						level.setBlock(base.above(h), Blocks.AIR.defaultBlockState(), 2);
					}
					boolean gap = Math.abs(dx) <= 1 || Math.abs(dz) <= 1;
					if (!gap) {
						level.setBlock(base.above(), Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState(), 3);
					}
				}
			}
		}
		PADS.put(key, globe);
		return globe;
	}

	/** True if this block is part of (or right next to) an arrival pad. Those blocks cannot be broken. */
	public static boolean inPadZone(Level level, BlockPos pos) {
		if (!isXmasDimension(level.dimension()) || !(level instanceof ServerLevel serverLevel)) {
			return false;
		}
		BlockPos pad = padOf(serverLevel);
		if (pad == null) {
			return false;
		}
		return Math.abs(pos.getX() - pad.getX()) <= PAD_PROTECT && Math.abs(pos.getZ() - pad.getZ()) <= PAD_PROTECT && Math.abs(pos.getY() - pad.getY()) <= 8;
	}
}
