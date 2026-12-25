package fishcake.millionxmas;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/**
 * The mod's own soundtrack. Five songs, one per place plus the boss fight.
 * The four place songs are started by the game itself: each biome file names its song
 * (see "background_music" in tools/gen_data.py). The boss song is started by Krampus.java.
 * The sound files live in assets/millionxmas/sounds/music/ and are listed in assets/millionxmas/sounds.json.
 */
public final class ModSounds {
	/** The opening theme: the title screen song, and the first song in the Snow Globe hub. */
	public static final Holder<SoundEvent> MUSIC_OPENING_THEME = register("music.opening_theme");
	/** The main theme: shuffled with the opening theme in the hub (see HubMusic.java). */
	public static final Holder<SoundEvent> MUSIC_MAIN_THEME = register("music.main_theme");
	/** One second of silence. The hub biome names it as its music so the game's own music stays quiet there. */
	public static final Holder<SoundEvent> MUSIC_HUB_QUIET = register("music.hub_quiet");
	public static final Holder<SoundEvent> MUSIC_NORTH_POLE = register("music.north_pole");
	public static final Holder<SoundEvent> MUSIC_CANDY_KINGDOM = register("music.candy_kingdom");
	public static final Holder<SoundEvent> MUSIC_COAL_REALM = register("music.coal_realm");
	public static final Holder<SoundEvent> MUSIC_KRAMPUS = register("music.krampus");

	private ModSounds() {
	}

	public static void init() {
	}

	private static Holder<SoundEvent> register(String name) {
		Identifier id = MillionXmas.id(name);
		return Registry.registerForHolder(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}
}
