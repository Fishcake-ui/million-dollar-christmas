package fishcake.millionxmas;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import com.mojang.math.Transformation;
import net.minecraft.util.Brightness;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemDisplayContext;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * The boss. In the game he is called RX 8; the code and the file names keep his first name, Krampus.
 * RX 8 is a six block tall walker mech with horns, glowing eyes and two spinning shoulder rotors.
 *
 * How it is built: the thing that walks, fights and takes damage is an invisible giant wither skeleton.
 * What you SEE is the mech model, shown by three "display" entities that this file moves onto the
 * skeleton every tick: the body and the two rotor blades. That way no extra code is needed on the player's side.
 */
public final class Krampus {
	// ---------------- NUMBERS YOU CAN TUNE ----------------
	private static final double HEALTH = 600.0;
	/** Damage of one hit. */
	private static final double DAMAGE = 14.0;
	/** Size of the invisible skeleton inside. 2.5 makes its hit box 6 blocks tall, the same as the mech. */
	private static final double SIZE = 2.5;
	/** How big the mech model is drawn. The model is 3 blocks tall at 1.0, so 2.0 = 6 blocks. */
	private static final float MODEL_SCALE = 2.0F;
	/** Numbers from tools/make_boss.py (it prints them): the model's height, and where the rotors sit, in cubes. */
	private static final float MODEL_CUBES_BELOW_CENTRE = 24.0F;   // the feet are this far under the model's middle
	private static final float ROTOR_SIDE = 13.0F;                 // left and right of the middle
	private static final float ROTOR_UP = 38.0F;                   // above the feet
	private static final float ROTOR_BACK = 3.5F;                  // behind the middle
	/** The blades turn this many degrees every ROTOR_STEP_TICKS ticks. Keep it under 180 or they seem to turn backwards. */
	private static final float ROTOR_STEP_DEGREES = 100.0F;
	private static final int ROTOR_STEP_TICKS = 2;
	/** The mech is lit at least this brightly (0 to 15), so the black armour can be seen in the dark Coal Realm. */
	private static final int MODEL_MIN_LIGHT = 9;
	/** Money Krampus drops, on top of the Krampus Horn. */
	private static final long REWARD = 50_000;
	private static final int MINION_EVERY_TICKS = 200;
	private static final int MAX_MINIONS = 6;
	private static final int BARRAGE_EVERY_TICKS = 160;
	/** Length of the boss song in ticks (20 ticks = 1 second). When it ends it starts again. The song is 145 seconds long. */
	private static final int BOSS_SONG_TICKS = 2920;
	/** Players this close to Krampus hear the boss song. */
	private static final double BOSS_SONG_RANGE = 64.0;

	private static final Map<UUID, ServerBossEvent> BARS = new HashMap<>();
	private static final Map<UUID, ServerLevel> LEVELS = new HashMap<>();
	/** Bosses that already told their half-health joke. */
	private static final Set<UUID> JOKED = new HashSet<>();
	/** Players who are hearing the boss song, and the tick it started for them. */
	private static final Map<UUID, Long> BOSS_SONG = new HashMap<>();
	/** The three display entities of each boss: body, left rotor, right rotor. */
	private static final Map<UUID, UUID[]> PARTS = new HashMap<>();
	private static float rotorAngle = 0.0F;

	private Krampus() {
	}

	public static void clear() {
		for (ServerBossEvent bar : BARS.values()) {
			bar.removeAllPlayers();
		}
		BARS.clear();
		LEVELS.clear();
		JOKED.clear();
		BOSS_SONG.clear();
		PARTS.clear();
	}

	/** True if this entity is a piece of a boss that is alive right now (so it is not cleaned up as a leftover). */
	public static boolean isTracked(UUID entityId) {
		for (UUID[] ids : PARTS.values()) {
			for (UUID id : ids) {
				if (entityId.equals(id)) {
					return true;
				}
			}
		}
		return false;
	}

	/** How many model pieces of this boss exist in the world right now (the self test checks for 3). */
	public static int partsAlive(ServerLevel level, UUID bossId) {
		UUID[] ids = PARTS.get(bossId);
		int alive = 0;
		if (ids != null) {
			for (UUID id : ids) {
				if (id != null && level.getEntity(id) != null) {
					alive++;
				}
			}
		}
		return alive;
	}

	/** Where a model piece sits and how it is turned. part 0 = body, 1 = left rotor, 2 = right rotor. */
	private static Transformation partTransform(int part) {
		float unit = MODEL_SCALE / 16.0F;                       // one model cube, in blocks
		Vector3f scale = new Vector3f(MODEL_SCALE, MODEL_SCALE, MODEL_SCALE);
		if (part == 0) {
			// lift the body so its feet stand on the ground
			return new Transformation(new Vector3f(0, MODEL_CUBES_BELOW_CENTRE * unit, 0), new Quaternionf(), scale, new Quaternionf());
		}
		float side = part == 1 ? ROTOR_SIDE : -ROTOR_SIDE;
		float spin = (float) Math.toRadians(part == 1 ? rotorAngle : -rotorAngle);   // the two rotors turn opposite ways
		return new Transformation(new Vector3f(side * unit, ROTOR_UP * unit, -ROTOR_BACK * unit), new Quaternionf().rotationZ(spin), scale, new Quaternionf());
	}

	private static Entity spawnPart(ServerLevel level, Mob boss, int part, UUID[] ids) {
		Display.ItemDisplay display = EntityTypes.ITEM_DISPLAY.create(level, EntitySpawnReason.TRIGGERED);
		if (display == null) {
			return null;
		}
		display.setItemStack(new ItemStack(part == 0 ? ModItems.KRAMPUS_MECH : ModItems.KRAMPUS_ROTOR));
		display.setItemTransform(ItemDisplayContext.NONE);
		display.setTransformation(partTransform(part));
		display.setPosRotInterpolationDuration(2);
		display.setViewRange(6.0F);
		display.setBrightnessOverride(new Brightness(MODEL_MIN_LIGHT, MODEL_MIN_LIGHT));
		display.setGlowColorOverride(0xFF2A12);
		display.snapTo(boss.getX(), boss.getY(), boss.getZ(), boss.yBodyRot, 0.0F);
		display.addTag("mx");
		display.addTag("mx_temp");
		ids[part] = display.getUUID();   // remembered BEFORE it enters the world, so it is not mistaken for a leftover
		level.addFreshEntity(display);
		return display;
	}

	/** Every tick: keep the mech model on top of the invisible skeleton, facing the same way, with the blades turning. */
	private static void updateModel(ServerLevel level, Mob boss) {
		UUID[] ids = PARTS.computeIfAbsent(boss.getUUID(), id -> new UUID[3]);
		boolean stepRotors = MillionXmas.ticks() % ROTOR_STEP_TICKS == 0;
		for (int part = 0; part < 3; part++) {
			Entity piece = ids[part] == null ? null : level.getEntity(ids[part]);
			if (piece == null) {
				piece = spawnPart(level, boss, part, ids);
				if (piece == null) {
					continue;
				}
			}
			piece.teleportTo(boss.getX(), boss.getY(), boss.getZ());
			piece.setYRot(boss.yBodyRot);
			if (piece instanceof Display.ItemDisplay display) {
				if (part == 0) {
					display.setGlowingTag(boss.hurtTime > 0);   // a red outline flashes when he is hit
				} else if (stepRotors) {
					display.setTransformationInterpolationDelay(0);
					display.setTransformationInterpolationDuration(ROTOR_STEP_TICKS);
					display.setTransformation(partTransform(part));
				}
			}
		}
		// smoke from the rotors and embers at his feet
		if (MillionXmas.ticks() % 4 == 0) {
			level.sendParticles(ParticleTypes.LARGE_SMOKE, boss.getX(), boss.getY() + 5.2, boss.getZ(), 2, 1.6, 0.2, 1.6, 0.01);
			level.sendParticles(ParticleTypes.FLAME, boss.getX(), boss.getY() + 0.2, boss.getZ(), 2, 0.8, 0.1, 0.8, 0.01);
		}
	}

	private static void removeModel(ServerLevel level, UUID bossId) {
		UUID[] ids = PARTS.remove(bossId);
		if (ids == null || level == null) {
			return;
		}
		for (UUID id : ids) {
			Entity piece = id == null ? null : level.getEntity(id);
			if (piece != null) {
				level.sendParticles(ParticleTypes.EXPLOSION, piece.getX(), piece.getY() + 3, piece.getZ(), 6, 1.2, 2.0, 1.2, 0.0);
				piece.discard();
			}
		}
	}

	/**
	 * Boss music. Once a second: players near a living Krampus get the boss song (and the calm
	 * Coal Realm song is switched off for them); everyone else who was hearing it gets it stopped.
	 */
	private static void tickMusic(MinecraftServer server) {
		long now = MillionXmas.ticks();
		Set<UUID> near = new HashSet<>();
		for (Map.Entry<UUID, ServerLevel> entry : LEVELS.entrySet()) {
			ServerLevel level = entry.getValue();
			Entity boss = level.getEntity(entry.getKey());
			if (boss == null || !boss.isAlive()) {
				continue;
			}
			for (ServerPlayer player : level.players()) {
				if (player.distanceToSqr(boss) > BOSS_SONG_RANGE * BOSS_SONG_RANGE) {
					continue;
				}
				near.add(player.getUUID());
				player.connection.send(new ClientboundStopSoundPacket(ModSounds.MUSIC_COAL_REALM.value().location(), SoundSource.MUSIC));
				Long started = BOSS_SONG.get(player.getUUID());
				if (started == null || now - started >= BOSS_SONG_TICKS) {
					// "On the player" means the song follows them around instead of staying in one spot.
					player.connection.send(new ClientboundSoundEntityPacket(ModSounds.MUSIC_KRAMPUS, SoundSource.MUSIC, player, 1.0F, 1.0F, level.getRandom().nextLong()));
					BOSS_SONG.put(player.getUUID(), now);
					MillionXmas.LOG.info("Boss song started for {}", player.getName().getString());
				}
			}
		}
		for (Iterator<UUID> it = BOSS_SONG.keySet().iterator(); it.hasNext();) {
			UUID id = it.next();
			if (!near.contains(id)) {
				ServerPlayer player = server.getPlayerList().getPlayer(id);
				if (player != null) {
					player.connection.send(new ClientboundStopSoundPacket(ModSounds.MUSIC_KRAMPUS.value().location(), SoundSource.MUSIC));
					MillionXmas.LOG.info("Boss song stopped for {}", player.getName().getString());
				}
				it.remove();
			}
		}
	}

	/** Starts showing a boss bar for this Krampus. */
	public static void track(Mob boss) {
		if (boss.level() instanceof ServerLevel level && !BARS.containsKey(boss.getUUID())) {
			ServerBossEvent bar = new ServerBossEvent(boss.getUUID(), Component.literal("RX 8").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
				BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
			bar.setDarkenScreen(true);
			BARS.put(boss.getUUID(), bar);
			LEVELS.put(boss.getUUID(), level);
		}
	}

	public static boolean isAliveNear(ServerLevel level, Vec3 pos, double range) {
		for (Map.Entry<UUID, ServerLevel> entry : LEVELS.entrySet()) {
			if (entry.getValue() == level) {
				Entity e = level.getEntity(entry.getKey());
				if (e != null && e.isAlive() && e.distanceToSqr(pos) < range * range) {
					return true;
				}
			}
		}
		return false;
	}

	public static void summon(ServerLevel level, ServerPlayer player) {
		Mob boss = EntityTypes.WITHER_SKELETON.create(level, EntitySpawnReason.MOB_SUMMONED);
		if (boss == null) {
			return;
		}
		Vec3 look = player.getLookAngle();
		boss.setPos(player.getX() + look.x * 6, player.getY() + 0.5, player.getZ() + look.z * 6);
		boss.addTag("mx");
		boss.addTag("mx_krampus");
		boss.setCustomName(Component.literal("RX 8").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
		boss.setCustomNameVisible(true);
		boss.setPersistenceRequired();
		set(boss.getAttribute(Attributes.MAX_HEALTH), HEALTH);
		set(boss.getAttribute(Attributes.ATTACK_DAMAGE), DAMAGE);
		set(boss.getAttribute(Attributes.SCALE), SIZE);
		set(boss.getAttribute(Attributes.KNOCKBACK_RESISTANCE), 1.0);
		set(boss.getAttribute(Attributes.ARMOR), 10.0);
		set(boss.getAttribute(Attributes.FOLLOW_RANGE), 64.0);
		boss.setHealth((float) HEALTH);
		// The skeleton itself is never seen: no items in its hands, and invisible for ever.
		boss.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
		boss.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
		boss.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, MobEffectInstance.INFINITE_DURATION, 0, false, false));
		boss.setInvisible(true);   // at once, without waiting for the effect to start
		boss.setCustomNameVisible(false);
		boss.setTarget(player);
		level.addFreshEntity(boss);
		track(boss);
		updateModel(level, boss);

		level.playSound(null, boss.blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 1.5F, 0.7F);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, boss.getX(), boss.getY() + 2, boss.getZ(), 120, 1.0, 2.0, 1.0, 0.05);
		say(level, "You rang? I got an upgrade.");
	}

	private static void set(AttributeInstance instance, double value) {
		if (instance != null) {
			instance.setBaseValue(value);
		}
	}

	private static void say(ServerLevel level, String text) {
		level.getServer().getPlayerList().broadcastSystemMessage(
			Component.literal("<RX 8> ").withStyle(ChatFormatting.DARK_RED).append(Component.literal(text).withStyle(ChatFormatting.WHITE)), false);
	}

	/** Runs every tick. Updates the boss bars and lets Krampus use his tricks. */
	public static void tick(MinecraftServer server) {
		long now = MillionXmas.ticks();
		if (now % 20 == 0 && (!BARS.isEmpty() || !BOSS_SONG.isEmpty())) {
			tickMusic(server);
		}
		if (BARS.isEmpty()) {
			return;
		}
		rotorAngle = (rotorAngle + ROTOR_STEP_DEGREES / ROTOR_STEP_TICKS) % 360.0F;
		for (Iterator<Map.Entry<UUID, ServerBossEvent>> it = BARS.entrySet().iterator(); it.hasNext();) {
			Map.Entry<UUID, ServerBossEvent> entry = it.next();
			ServerBossEvent bar = entry.getValue();
			ServerLevel level = LEVELS.get(entry.getKey());
			Entity entity = level == null ? null : level.getEntity(entry.getKey());
			if (!(entity instanceof Mob boss) || !boss.isAlive()) {
				bar.removeAllPlayers();
				removeModel(level, entry.getKey());
				LEVELS.remove(entry.getKey());
				it.remove();
				continue;
			}
			updateModel(level, boss);
			bar.setProgress(Math.max(0.0F, Math.min(1.0F, boss.getHealth() / boss.getMaxHealth())));
			if (now % 20 == 0) {
				// Show the bar to players close to the fight, hide it from the rest.
				for (ServerPlayer player : level.players()) {
					if (player.distanceToSqr(boss) < 64 * 64) {
						bar.addPlayer(player);
					} else {
						bar.removePlayer(player);
					}
				}
			}
			LivingEntity target = boss.getTarget();

			// Half health: the "lag" joke, then he gets angry for real.
			if (boss.getHealth() < boss.getMaxHealth() / 2 && JOKED.add(boss.getUUID())) {
				say(level, "lag");
				MillionXmas.later(40, () -> {
					if (boss.isAlive()) {
						say(level, "jk. Now I am angry.");
						boss.addEffect(new MobEffectInstance(MobEffects.SPEED, 20 * 600, 1));
						boss.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 20 * 600, 0));
						level.playSound(null, boss.blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 1.0F, 1.4F);
					}
				});
			}
			if (now % MINION_EVERY_TICKS == 0 && target != null) {
				int minions = level.getEntitiesOfClass(Mob.class, boss.getBoundingBox().inflate(32), m -> m.entityTags().contains("mx_minion") && m.isAlive()).size();
				for (int i = 0; i < 2 && minions + i < MAX_MINIONS; i++) {
					Mob minion = EntityTypes.WITHER_SKELETON.create(level, EntitySpawnReason.MOB_SUMMONED);
					if (minion != null) {
						minion.setPos(boss.getX() + (level.getRandom().nextDouble() - 0.5) * 4, boss.getY(), boss.getZ() + (level.getRandom().nextDouble() - 0.5) * 4);
						minion.addTag("mx_minion");
						minion.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.STONE_SWORD));
						minion.setTarget(target);
						level.addFreshEntity(minion); // the normal Christmas costume code names it "RX 8 Minion"
						level.sendParticles(ParticleTypes.SMOKE, minion.getX(), minion.getY() + 1, minion.getZ(), 20, 0.3, 0.8, 0.3, 0.02);
					}
				}
			}
			if (now % BARRAGE_EVERY_TICKS == 80 && target != null && target.distanceToSqr(boss) < 24 * 24) {
				// Coal Barrage: a show-only lightning bolt, some damage and a short slow.
				Combat.starStrike(level, target.position(), boss, 0.0, 0.0F, 1);
				target.hurtServer(level, level.damageSources().mobAttack(boss), 8.0F);
				target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1));
			}
		}
	}

	public static void onDeath(ServerLevel level, LivingEntity boss, ServerPlayer killer) {
		removeModel(level, boss.getUUID());
		Achievements.grant(killer, Achievements.KRAMPUS_DOWN);
		boss.spawnAtLocation(level, new ItemStack(ModItems.KRAMPUS_HORN));
		Money.drop(level, boss.position().add(0, 1, 0), REWARD);
		boss.spawnAtLocation(level, new ItemStack(ModItems.MYSTERY_PRESENT, 2));
		level.sendParticles(ParticleTypes.FIREWORK, boss.getX(), boss.getY() + 2, boss.getZ(), 200, 2.0, 2.0, 2.0, 0.2);
		level.playSound(null, boss.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 2.0F, 0.8F);
		say(level, "gg. I am telling Santa.");
		level.getServer().getPlayerList().broadcastSystemMessage(
			Component.literal(killer.getName().getString() + " defeated RX 8! The RX 8 Horn is the last piece of the $1,000,000 AVEM.").withStyle(ChatFormatting.GOLD), false);
	}
}
