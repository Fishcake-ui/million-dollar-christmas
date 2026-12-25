package fishcake.millionxmas;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

import net.minecraft.core.Holder;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;

/**
 * The music of the Snow Globe hub.
 *
 * The game's own music player picks songs at random and cannot be told which one comes first.
 * So in the hub the mod starts the songs itself:
 *   - the first song after you join the world is always the Opening Theme;
 *   - after that the Opening Theme and the Main Theme are shuffled, with a short quiet gap between songs;
 *   - when you leave the hub for a dimension the hub song stops, and that dimension's own song takes over.
 * The songs follow the "Music" volume slider like all other music.
 * (The hub biome itself only names a one second silent clip, see tools/gen_data.py.)
 */
public final class HubMusic {
	/** One song: its sound, and how long it is in ticks (seconds times 20). tools/add_music.sh prints the seconds. */
	private record Song(Holder<SoundEvent> sound, int lengthTicks, String name) {
	}

	// ---------------- NUMBERS YOU CAN TUNE ----------------
	/** The songs of the hub. Number 0 is the one that always plays first. */
	private static final Song[] SONGS = {
		new Song(ModSounds.MUSIC_OPENING_THEME, 1147, "Opening Theme"),   // 57.3 seconds
		new Song(ModSounds.MUSIC_MAIN_THEME, 3963, "Main Theme"),         // 198.1 seconds
	};
	/** Ticks after joining the world before the first song starts (20 ticks = 1 second). */
	private static final int START_DELAY_TICKS = 60;
	/** Quiet ticks between two songs. */
	private static final int GAP_TICKS = 80;
	/** The same song is never played more than this many times in a row. */
	private static final int MAX_REPEATS = 2;

	/** What is remembered about each player. */
	private static final class State {
		int playing = -1;        // which song is playing now, -1 = none
		long endsAt;             // tick at which the current song is over
		long nextStart;          // tick from which the next song may start
		boolean firstDone;       // has the Opening Theme been played first since this player joined?
		int last = -1;           // the song played before this one
		int repeats;             // how many times in a row "last" has played
	}

	private static final Map<UUID, State> STATES = new HashMap<>();
	private static final Random RANDOM = new Random();

	private HubMusic() {
	}

	public static void clear() {
		STATES.clear();
	}

	/** Called when a player leaves the game: forget them, so the Opening Theme comes first again next time. */
	public static void onLeave(ServerPlayer player) {
		STATES.remove(player.getUUID());
	}

	/**
	 * Picks the next song. first = nothing has been played yet since the player joined.
	 * last = the song before, repeats = how many times in a row it has played.
	 */
	static int pick(boolean first, int last, int repeats, Random random) {
		if (first) {
			return 0;
		}
		int choice = random.nextInt(SONGS.length);
		if (choice == last && repeats >= MAX_REPEATS) {
			choice = (choice + 1) % SONGS.length;   // enough of that one, play another
		}
		return choice;
	}

	/** Runs every tick. Starts, follows and stops the hub songs for every player. */
	public static void tick(MinecraftServer server) {
		if (!ChristmasMode.isHubWorld()) {
			return;
		}
		long now = MillionXmas.ticks();
		if (now % 5 != 0) {
			return;
		}
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			State state = STATES.get(player.getUUID());
			if (state == null) {
				state = new State();
				state.nextStart = now + START_DELAY_TICKS;
				STATES.put(player.getUUID(), state);
			}
			boolean inHub = player.level().dimension() == Level.OVERWORLD;
			if (!inHub) {
				if (state.playing >= 0) {
					stop(player);
					state.playing = -1;
					MillionXmas.LOG.info("Hub music stopped for {} (left the hub)", player.getName().getString());
				}
				state.nextStart = now + START_DELAY_TICKS;   // a short wait after coming back
				continue;
			}
			if (state.playing >= 0 && now >= state.endsAt) {
				state.playing = -1;
				state.nextStart = now + GAP_TICKS;
			}
			if (state.playing < 0 && now >= state.nextStart) {
				int song = pick(!state.firstDone, state.last, state.repeats, RANDOM);
				state.repeats = song == state.last ? state.repeats + 1 : 1;
				state.last = song;
				state.firstDone = true;
				state.playing = song;
				state.endsAt = now + SONGS[song].lengthTicks();
				// "On the player" means the song follows them around instead of staying in one spot.
				player.connection.send(new ClientboundSoundEntityPacket(SONGS[song].sound(), SoundSource.MUSIC, player, 1.0F, 1.0F, RANDOM.nextLong()));
				MillionXmas.LOG.info("Hub music: {} started for {}", SONGS[song].name(), player.getName().getString());
			}
		}
	}

	private static void stop(ServerPlayer player) {
		for (Song song : SONGS) {
			player.connection.send(new ClientboundStopSoundPacket(song.sound().value().location(), SoundSource.MUSIC));
		}
	}
}
