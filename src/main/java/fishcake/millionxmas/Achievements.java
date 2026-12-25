package fishcake.millionxmas;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.server.level.ServerPlayer;

/**
 * The mod's achievements (the game calls them "advancements"). They have their own tab,
 * "Million Dollar Christmas", in the Advancements screen (press L).
 *
 * Most of them are plain data files written by tools/gen_data.py: getting a drone
 * into your inventory is noticed by the game itself. The few below cannot be noticed that way,
 * so the mod hands them out with grant().
 */
public final class Achievements {
	public static final String FIRST_SHOT = "first_shot";          // fire the laser once
	public static final String CHARGED_SHOT = "charged_shot";      // fire a fully charged shot
	public static final String WINGMAN = "wingman";                // send a drone out to fly beside you
	public static final String BIGGER_BENCH = "bigger_bench";      // the workbench grows for the first time
	public static final String BIGGEST_BENCH = "biggest_bench";    // the workbench reaches 6 x 6
	public static final String NOT_HALLOWEEN = "not_halloween";    // eat your own candy
	public static final String KRAMPUS_DOWN = "krampus_down";      // beat the boss
	/** Every achievement that is handed out by code. tools/gen_data.py has the same list with the titles. */
	public static final String[] BY_CODE = {FIRST_SHOT, CHARGED_SHOT, WINGMAN, BIGGER_BENCH, BIGGEST_BENCH, NOT_HALLOWEEN, KRAMPUS_DOWN};

	private Achievements() {
	}

	/** Gives the player an achievement. Doing it twice is harmless. */
	public static void grant(ServerPlayer player, String name) {
		AdvancementHolder holder = player.level().getServer().getAdvancements().get(MillionXmas.id(name));
		if (holder != null) {
			player.getAdvancements().award(holder, "done");
		}
	}

	/** Has the player got this achievement? */
	public static boolean has(ServerPlayer player, String name) {
		AdvancementHolder holder = player.level().getServer().getAdvancements().get(MillionXmas.id(name));
		return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
	}
}
