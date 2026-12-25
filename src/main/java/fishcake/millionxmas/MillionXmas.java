package fishcake.millionxmas;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Million Dollar Christmas.
 * This is the start file of the mod. Minecraft calls onInitialize() once when the game loads.
 * It registers every block and item and hooks up the events (ticks, joins, deaths).
 */
public class MillionXmas implements ModInitializer {
	public static final String MOD_ID = "millionxmas";
	public static final Logger LOG = LoggerFactory.getLogger("MillionDollarChristmas");

	/** Small list of "do this later" jobs. Each job waits a number of ticks (20 ticks = 1 second). */
	private static final List<Delayed> DELAYED = new ArrayList<>();

	private record Delayed(long runAtTick, Runnable job) {
	}

	private static long serverTicks = 0;

	/** Makes a name like "millionxmas:candy_cane". */
	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	/** Run a job after some ticks. Used for jokes with a pause and for timed effects. */
	public static void later(int ticks, Runnable job) {
		DELAYED.add(new Delayed(serverTicks + ticks, job));
	}

	public static long ticks() {
		return serverTicks;
	}

	@Override
	public void onInitialize() {
		ModBlocks.init();
		ModItems.init();
		ModSounds.init();

		// Commands: /xmas guide, /xmas next, /xmas home, /xmas hub, /xmas money
		CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> XmasCommands.register(dispatcher));

		// When the world has finished loading: build the snow globe hub if this is a Snow Globe world.
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			ChristmasMode.onServerStarted(server);
			SelfTest.maybeRun(server);
		});
		// Just before the world is saved on closing: put drones and their headlights away.
		ServerLifecycleEvents.SERVER_STOPPING.register(Drones::removeAll);
		ServerPlayerEvents.LEAVE.register(player -> {
			Drones.remove(player.level().getServer(), player.getUUID());
			HubMusic.onLeave(player);
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			DELAYED.clear();
			Krampus.clear();
			Drones.clear();
			DroneGun.clear();
			HubMusic.clear();
			Candy.clear();
			Travel.clear();
		});

		// Every tick: delayed jobs, boss bar, game mode guard, drones.
		ServerTickEvents.END_SERVER_TICK.register(MillionXmas::tick);

		// Player joins: give the guide book and the first dollar.
		ServerPlayerEvents.JOIN.register(ChristmasMode::onJoin);
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> ChristmasMode.onRespawn(newPlayer));
		// Dying must not forget how many drones you have made (that decides the size of your workbench).
		ServerPlayerEvents.COPY_FROM.register((oldPlayer, newPlayer, alive) -> Directions.copyProgress(oldPlayer, newPlayer));

		// The drone laser fires on a left click. Right-clicking a block, an entity or an item also swings the arm,
		// so those are reported to the gun first and it ignores that swing.
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			DroneGun.ignoreNextSwing(player);
			return InteractionResult.PASS;
		});
		UseItemCallback.EVENT.register((player, level, hand) -> {
			if (!(player.getItemInHand(hand).getItem() instanceof DroneItem)) {
				DroneGun.ignoreNextSwing(player);
			}
			return InteractionResult.PASS;
		});

		// Mobs: dress them up in the Christmas dimensions, and pay out when they die.
		ServerEntityEvents.ENTITY_LOAD.register(Mobs::onLoad);
		ServerLivingEntityEvents.AFTER_DEATH.register(Mobs::onDeath);

		// Protection: the hub and the arrival pads cannot be broken (unless you are in creative mode).
		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) -> ChristmasMode.mayBreak(level, player, pos));

		// Protection: item frames in the hub (the recipe pictures) cannot be emptied or turned.
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> ChristmasMode.entityProtected(player, entity) ? InteractionResult.FAIL : InteractionResult.PASS);
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			DroneGun.ignoreNextSwing(player);
			return ChristmasMode.entityProtected(player, entity) ? InteractionResult.FAIL : InteractionResult.PASS;
		});

		LOG.info("Million Dollar Christmas loaded. Ho ho ho.");
	}

	private static void tick(MinecraftServer server) {
		serverTicks++;
		if (!DELAYED.isEmpty()) {
			// Copy the due jobs out first, so a job may add new delayed jobs safely.
			List<Runnable> due = new ArrayList<>();
			for (Iterator<Delayed> it = DELAYED.iterator(); it.hasNext();) {
				Delayed d = it.next();
				if (d.runAtTick() <= serverTicks) {
					due.add(d.job());
					it.remove();
				}
			}
			for (Runnable job : due) {
				try {
					job.run();
				} catch (Exception e) {
					LOG.warn("A delayed job failed", e);
				}
			}
		}
		ChristmasMode.tick(server);
		Krampus.tick(server);
		Drones.tick(server);
		DroneGun.tick(server);
		HubMusic.tick(server);
	}
}
