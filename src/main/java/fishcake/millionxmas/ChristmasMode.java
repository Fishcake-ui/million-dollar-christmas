package fishcake.millionxmas;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.gamerules.GameRules;

/**
 * "Christmas Mode": the custom game mode rules of the Snow Globe map.
 *
 *  - Inside the Snow Globe hub you are in ADVENTURE mode, so you cannot break or place blocks there.
 *  - In the three Christmas dimensions you are in SURVIVAL mode, so you can mine and build.
 *  - The arrival pads in the dimensions can never be broken.
 *  - Players in creative or spectator mode are left alone.
 *
 * These rules only switch on in a world made with the "Christmas Snow Globe" world type (or the map).
 * In a normal world the mod never touches your game mode.
 */
public final class ChristmasMode {
	// ---------------- NUMBERS YOU CAN TUNE ----------------
	/** Where players appear in the hub: in front of the giant drone, looking at it. */
	public static final BlockPos HUB_SPAWN = new BlockPos(0, 64, 14);
	/** Everything within this many blocks of the hub centre is protected. */
	private static final int HUB_PROTECT_RADIUS = 48;

	public static final ResourceKey<Biome> SNOW_GLOBE_BIOME = ResourceKey.create(Registries.BIOME, MillionXmas.id("snow_globe"));

	private static boolean hubWorld = false;
	/** True if the hub was built during this start of the game (and not loaded from an existing map). */
	private static boolean hubBuiltNow = false;

	public static boolean hubBuiltNow() {
		return hubBuiltNow;
	}

	private ChristmasMode() {
	}

	/** True when this world is a Snow Globe world (the map, or a new world with that world type). */
	public static boolean isHubWorld() {
		return hubWorld;
	}

	public static void onServerStarted(MinecraftServer server) {
		ServerLevel overworld = server.overworld();
		hubWorld = overworld.getBiome(new BlockPos(0, 64, 0)).is(SNOW_GLOBE_BIOME);
		if (hubWorld && !HubBuilder.isBuilt(overworld)) {
			MillionXmas.LOG.info("Snow Globe world found. Building the hub...");
			HubBuilder.build(overworld);
			hubBuiltNow = true;
			// Friendly rules for the map. They are set once; you can change them later with /gamerule.
			GameRules rules = server.getGameRules();
			rules.set(GameRules.KEEP_INVENTORY, true, server);
			rules.set(GameRules.RESPAWN_RADIUS, 0, server);
			rules.set(GameRules.SPAWN_PHANTOMS, false, server);
			rules.set(GameRules.SPAWN_PATROLS, false, server);
			rules.set(GameRules.SPAWN_WANDERING_TRADERS, false, server);
			MillionXmas.LOG.info("Hub built.");
		}
	}

	public static void onJoin(ServerPlayer player) {
		MinecraftServer server = player.level().getServer();
		// Show every recipe of the mod in the recipe book from the start.
		List<RecipeHolder<?>> recipes = new ArrayList<>();
		for (RecipeHolder<?> holder : server.getRecipeManager().getRecipes()) {
			if (holder.id().identifier().getNamespace().equals(MillionXmas.MOD_ID)) {
				recipes.add(holder);
			}
		}
		player.awardRecipes(recipes);

		if (player.entityTags().contains("mx_joined")) {
			return;
		}
		player.addTag("mx_joined");
		Money.giveStack(player, Guide.book());
		Money.give(player, 1);
		if (hubWorld) {
			toHubSpawn(player);
		}
		player.sendSystemMessage(Component.literal("[Santa] Welcome. Here is a guide book and your first dollar. Do not spend it all at once.").withStyle(ChatFormatting.RED));
		SelfTest.maybeTour(player);
		// The credits: a big title in the middle of the screen, once, the first time you join.
		MillionXmas.later(30, () -> showCredits(player));
		MillionXmas.later(60, () -> Directions.firstSteps(player));
		MillionXmas.later(100, () -> player.sendSystemMessage(
			Component.literal("[Santa] Also, you are on the Naughty List. Just kidding. Probably.").withStyle(ChatFormatting.RED)));
	}

	/** The credits shown on the first join. Change CREDIT_NAME to change the name. */
	public static final String CREDIT_NAME = "Fishcake #84134";
	/** The second credit line, shown after the first. */
	public static final String SPECIAL_THANKS = "Alan Walker and all the Walkers";

	public static void showCredits(ServerPlayer player) {
		if (player.hasDisconnected()) {
			return;
		}
		// Three big titles, one after the other: the name of the mod, who made it, and the special thanks. Titles must stay short or they run off the screen.
		// The three numbers are: fade in, stay, fade out, in ticks (20 ticks = 1 second).
		player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 50, 10));
		player.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal("CHRISTMAS").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD)));
		player.connection.send(new ClientboundSetTitleTextPacket(Component.literal("MILLION DOLLAR").withStyle(ChatFormatting.RED, ChatFormatting.BOLD)));
		MillionXmas.later(75, () -> {
			if (!player.hasDisconnected()) {
				player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 80, 20));
				player.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(CREDIT_NAME).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)));
				player.connection.send(new ClientboundSetTitleTextPacket(Component.literal("Made by").withStyle(ChatFormatting.WHITE)));
			}
		});
		MillionXmas.later(190, () -> {
			if (!player.hasDisconnected()) {
				player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 80, 20));
				player.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(SPECIAL_THANKS).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)));
				player.connection.send(new ClientboundSetTitleTextPacket(Component.literal("Special Thanks").withStyle(ChatFormatting.WHITE)));
			}
		});
		player.sendSystemMessage(Component.literal("Million Dollar Christmas. Made by " + CREDIT_NAME).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
		player.sendSystemMessage(Component.literal("Special thanks: " + SPECIAL_THANKS).withStyle(ChatFormatting.AQUA));
	}

	/** After dying with no bed: go back to the hub spawn (the normal game would put you on top of the glass dome). */
	public static void onRespawn(ServerPlayer player) {
		player.addTag("mx_joined");
		if (hubWorld && player.getRespawnConfig() == null) {
			toHubSpawn(player);
		}
	}

	public static void toHubSpawn(ServerPlayer player) {
		ServerLevel overworld = player.level().getServer().overworld();
		player.teleportTo(overworld, HUB_SPAWN.getX() + 0.5, HUB_SPAWN.getY(), HUB_SPAWN.getZ() + 0.5, java.util.Set.of(), 180.0F, 0.0F, true);
	}

	private static boolean inHub(Level level, double x, double z) {
		return hubWorld && level.dimension() == Level.OVERWORLD && x * x + z * z <= (double) HUB_PROTECT_RADIUS * HUB_PROTECT_RADIUS;
	}

	/** Runs every tick. Twice a second it checks each player's game mode. It also makes it snow inside the globe. */
	public static void tick(MinecraftServer server) {
		if (!hubWorld) {
			return;
		}
		long now = MillionXmas.ticks();
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			ServerLevel level = player.level();
			boolean inHub = inHub(level, player.getX(), player.getZ());
			if (now % 10 == 0) {
				GameType mode = player.gameMode();
				if (inHub && mode == GameType.SURVIVAL) {
					player.setGameMode(GameType.ADVENTURE);
					player.sendOverlayMessage(Component.literal("Snow Globe: Adventure mode. Nothing here can be broken.").withStyle(ChatFormatting.AQUA));
				} else if (!inHub && mode == GameType.ADVENTURE) {
					player.setGameMode(GameType.SURVIVAL);
					player.sendOverlayMessage(Component.literal("Survival mode. You can mine and build here.").withStyle(ChatFormatting.GREEN));
				}
			}
			if (inHub && now % 4 == 0) {
				level.sendParticles(ParticleTypes.SNOWFLAKE, player.getX(), player.getY() + 5, player.getZ(), 6, 7.0, 3.0, 7.0, 0.0);
			}
		}
	}

	/** Asked before a player hits or right-clicks an entity. True = stop it. Keeps the recipe frames in the hub safe. */
	public static boolean entityProtected(Player player, Entity entity) {
		return !player.isCreative() && entity instanceof HangingEntity && inHub(entity.level(), entity.getX(), entity.getZ());
	}

	/** Asked before a player breaks a block. Returning false stops it. */
	public static boolean mayBreak(Level level, Player player, BlockPos pos) {
		if (player.isCreative()) {
			return true;
		}
		if (inHub(level, pos.getX(), pos.getZ())) {
			return false;
		}
		return !Travel.inPadZone(level, pos);
	}
}
