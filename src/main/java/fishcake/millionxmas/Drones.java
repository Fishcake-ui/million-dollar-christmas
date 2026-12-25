package fishcake.millionxmas;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.mojang.math.Transformation;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The drones. A drone is not a mob: it is the drone item shown floating in the air (a "display" entity),
 * moved by this file every tick. That is why it needs no extra code on the player's side.
 *
 * What a drone can do, and from which drone on (1 = $1 Drone ... 7 = $1,000,000 Christmas Drone):
 *   laser          all drones     shoots the nearest monster it can see (neon coloured beam)
 *   headlights     all drones     lights up the dark around it
 *   thrusters      all drones     flames at the back (looks only)
 *   item magnet    from $10       pulls dropped items to you, further with every drone
 *   slow field     from $100      monsters close to you are slowed
 *   boost + feed   from $1,000    you run faster and it keeps you fed
 *   shield + jump  from $10,000   protects you while monsters are close, and you jump higher
 *   repair         from $100,000  heals you slowly
 *   triple laser + star strike    only the $1,000,000 drone
 */
public final class Drones {
	// ---------------- NUMBERS YOU CAN TUNE (index 0 = $1 Drone ... index 6 = $1,000,000 Drone) ----------------
	/** Damage of one laser shot. */
	private static final float[] LASER_DAMAGE = {1, 2, 4, 7, 12, 20, 45};
	/** How far the laser reaches, in blocks. */
	private static final double[] LASER_RANGE = {6, 7, 8, 9, 10, 12, 16};
	/** Ticks between shots (20 ticks = 1 second). */
	private static final int[] LASER_COOLDOWN = {40, 36, 32, 28, 24, 20, 10};
	/** Colour of the laser beam, matching each drone's neon lines. */
	private static final int[] NEON_COLOUR = {0x3FA9FF, 0xFF5FA2, 0x7DFCFF, 0x7DFF9A, 0xFFF27A, 0xFFE45C, 0xFFFFFF};
	/** How far the item magnet reaches, in blocks. 0 = this drone has no magnet. */
	private static final double[] MAGNET_RANGE = {0, 4, 6, 8, 10, 12, 16};
	/** First drone number (1 to 7) that has each ability. */
	private static final int SLOW_FROM = 3;
	private static final int BOOST_FROM = 4;
	private static final int FEED_FROM = 4;
	private static final int JUMP_FROM = 5;
	private static final int SHIELD_FROM = 5;
	private static final int REPAIR_FROM = 6;
	private static final int STAR_STRIKE_FROM = 7;
	private static final double SLOW_RANGE = 6.0;
	private static final double SHIELD_RANGE = 8.0;
	private static final int STAR_STRIKE_EVERY_TICKS = 300;
	private static final float STAR_STRIKE_DAMAGE = 40.0F;
	/** Where the drone floats, measured from your feet: to your right, above the ground, in front of you. */
	private static final double HOVER_RIGHT = 1.7;
	private static final double HOVER_UP = 2.3;
	private static final double HOVER_FORWARD = 2.4;
	/** How big the drone is. 1.0 = one block from wing tip to wing tip. */
	private static final float DRONE_SCALE = 0.9F;
	/** How quickly it catches up with you. 1.0 = instantly, 0.1 = lazily. */
	private static final double FOLLOW_SPEED = 0.3;
	/** Turns the model so its headlight points the way the drone is looking. */
	private static final float MODEL_YAW_OFFSET = 0.0F;
	/** Brightness of the headlights, 0 to 15. */
	private static final int HEADLIGHT_LEVEL = 14;

	/** Everything remembered about one player's drone while it is out. */
	private static final class State {
		int tier;
		UUID entityId;
		ResourceKey<Level> dimension;
		Vec3 pos;
		float yaw;
		long nextShot;
		long nextStrike;
		BlockPos lightPos;
		ResourceKey<Level> lightDimension;
	}

	private static final Map<UUID, State> ACTIVE = new HashMap<>();

	private Drones() {
	}

	/** Forgets everything. Called after the game has closed. */
	public static void clear() {
		ACTIVE.clear();
	}

	/** The floating drone of a player, or null if none is out. */
	public static Entity entityOf(ServerPlayer player) {
		State state = ACTIVE.get(player.getUUID());
		if (state == null || state.entityId == null || state.dimension == null) {
			return null;
		}
		ServerLevel level = player.level().getServer().getLevel(state.dimension);
		return level == null ? null : level.getEntity(state.entityId);
	}

	/** Where a player's headlight is shining right now, or null. */
	public static BlockPos lightOf(ServerPlayer player) {
		State state = ACTIVE.get(player.getUUID());
		return state == null ? null : state.lightPos;
	}

	public static boolean hasDrone(ServerPlayer player) {
		return ACTIVE.containsKey(player.getUUID());
	}

	/** True if this entity is a drone that is out right now (used to tell it apart from a leftover one). */
	public static boolean isTracked(UUID entityId) {
		for (State state : ACTIVE.values()) {
			if (entityId.equals(state.entityId)) {
				return true;
			}
		}
		return false;
	}

	/** Sneak + right-click with a drone item: send it out, or call it back if that same drone is already out. */
	public static void toggle(ServerPlayer player, int tier) {
		State current = ACTIVE.get(player.getUUID());
		MinecraftServer server = player.level().getServer();
		if (current != null) {
			remove(server, player.getUUID());
			if (current.tier == tier) {
				player.level().playSound(null, player.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.6F, 1.6F);
				player.sendOverlayMessage(Component.literal("AVEM called back.").withStyle(ChatFormatting.YELLOW));
				return;
			}
		}
		State state = new State();
		state.tier = tier;
		state.pos = hoverSpot(player);
		state.yaw = player.getYRot();
		state.nextShot = MillionXmas.ticks() + 20;
		state.nextStrike = MillionXmas.ticks() + STAR_STRIKE_EVERY_TICKS;
		ACTIVE.put(player.getUUID(), state);
		spawn(player.level(), state);
		player.level().playSound(null, player.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.6F, 1.8F);
		player.sendOverlayMessage(Component.literal(new ItemStack(ModItems.DRONES[tier - 1]).getHoverName().getString() + " online.").withStyle(ChatFormatting.AQUA));
		Achievements.grant(player, Achievements.WINGMAN);
	}

	/** Creates the floating drone in the world. */
	private static void spawn(ServerLevel level, State state) {
		Display.ItemDisplay drone = EntityTypes.ITEM_DISPLAY.create(level, EntitySpawnReason.TRIGGERED);
		if (drone == null) {
			return;
		}
		drone.setItemStack(new ItemStack(ModItems.DRONES[state.tier - 1]));
		drone.setItemTransform(ItemDisplayContext.NONE);
		drone.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(DRONE_SCALE, DRONE_SCALE, DRONE_SCALE), new Quaternionf()));
		drone.setPosRotInterpolationDuration(2); // the game smooths every move over 2 ticks
		drone.setViewRange(2.0F);
		drone.snapTo(state.pos.x, state.pos.y, state.pos.z, state.yaw + MODEL_YAW_OFFSET, 0.0F);
		drone.addTag("mx");
		drone.addTag("mx_drone");
		state.entityId = drone.getUUID();   // remembered BEFORE it enters the world, so it is not mistaken for a leftover
		state.dimension = level.dimension();
		level.addFreshEntity(drone);
	}

	/** Takes a player's drone away (entity and headlight). */
	public static void remove(MinecraftServer server, UUID playerId) {
		State state = ACTIVE.remove(playerId);
		if (state == null) {
			return;
		}
		clearLight(server, state);
		ServerLevel level = state.dimension == null ? null : server.getLevel(state.dimension);
		Entity entity = level == null || state.entityId == null ? null : level.getEntity(state.entityId);
		if (entity != null) {
			level.sendParticles(ParticleTypes.POOF, entity.getX(), entity.getY(), entity.getZ(), 8, 0.2, 0.2, 0.2, 0.01);
			entity.discard();
		}
	}

	/** Called when the game closes: put every drone and headlight away so nothing is left in the saved world. */
	public static void removeAll(MinecraftServer server) {
		for (UUID id : new ArrayList<>(ACTIVE.keySet())) {
			remove(server, id);
		}
	}

	private static void clearLight(MinecraftServer server, State state) {
		if (state.lightPos != null && state.lightDimension != null) {
			ServerLevel level = server.getLevel(state.lightDimension);
			if (level != null && level.getBlockState(state.lightPos).is(Blocks.LIGHT)) {
				level.setBlock(state.lightPos, Blocks.AIR.defaultBlockState(), 2 | 16);
			}
		}
		state.lightPos = null;
		state.lightDimension = null;
	}

	/** The spot the drone wants to be at: front right of the player, a little above head height. */
	private static Vec3 hoverSpot(ServerPlayer player) {
		double yaw = Math.toRadians(player.getYRot());
		Vec3 forward = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
		Vec3 right = new Vec3(-forward.z, 0, forward.x);
		double bob = Math.sin(MillionXmas.ticks() / 12.0) * 0.12;
		return player.position().add(forward.scale(HOVER_FORWARD)).add(right.scale(HOVER_RIGHT)).add(0, HOVER_UP + bob, 0);
	}

	/** Runs every tick for every drone that is out. */
	public static void tick(MinecraftServer server) {
		if (ACTIVE.isEmpty()) {
			return;
		}
		long now = MillionXmas.ticks();
		for (Map.Entry<UUID, State> entry : new ArrayList<>(ACTIVE.entrySet())) {
			State state = entry.getValue();
			ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
			if (player == null || !player.isAlive() || (now % 20 == 0 && !carries(player, state.tier))) {
				remove(server, entry.getKey());
				continue;
			}
			update(server, player, state);
		}
	}

	/** Runs one tick of one player's drone, if they have one out. (The self test uses this directly.) */
	public static void tickFor(ServerPlayer player) {
		State state = ACTIVE.get(player.getUUID());
		if (state != null) {
			update(player.level().getServer(), player, state);
		}
	}

	/** One tick of one drone: follow, shoot, light the way, help the owner. */
	private static void update(MinecraftServer server, ServerPlayer player, State state) {
		long now = MillionXmas.ticks();
		ServerLevel level = player.level();
		Entity entity = state.dimension == level.dimension() && state.entityId != null ? level.getEntity(state.entityId) : null;
		if (entity == null) {
			// The player changed dimension (or the drone was lost): make a new one beside them.
			clearLight(server, state);
			ServerLevel old = state.dimension == null ? null : server.getLevel(state.dimension);
			Entity stale = old == null || state.entityId == null ? null : old.getEntity(state.entityId);
			if (stale != null) {
				stale.discard();
			}
			state.pos = hoverSpot(player);
			spawn(level, state);
			entity = state.entityId == null ? null : level.getEntity(state.entityId);
			if (entity == null) {
				return;
			}
		}

		// ---- follow the player ----
		Vec3 want = hoverSpot(player);
		state.pos = state.pos.distanceToSqr(want) > 24 * 24 ? want : state.pos.add(want.subtract(state.pos).scale(FOLLOW_SPEED));
		float wantYaw = player.getYRot();

		// ---- laser ----
		int t = state.tier - 1;
		if (now >= state.nextShot) {
			int shots = state.tier >= STAR_STRIKE_FROM ? 3 : 1;
			int fired = 0;
			for (LivingEntity enemy : nearestFirst(Combat.enemiesNear(level, state.pos, LASER_RANGE[t], player), state.pos)) {
				if (fired >= shots) {
					break;
				}
				Vec3 aim = enemy.position().add(0, enemy.getBbHeight() * 0.6, 0);
				if (level.clip(new ClipContext(state.pos, aim, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity)).getType() != HitResult.Type.MISS) {
					continue; // a wall is in the way
				}
				beam(level, state.pos, aim, NEON_COLOUR[t]);
				Combat.extraDamage(level, enemy, player, LASER_DAMAGE[t]);
				if (fired == 0) {
					Vec3 d = aim.subtract(state.pos);
					wantYaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
					level.playSound(null, BlockPos.containing(state.pos), SoundEvents.SHULKER_SHOOT, SoundSource.PLAYERS, 0.35F, 1.8F);
				}
				fired++;
			}
			state.nextShot = now + (fired > 0 ? LASER_COOLDOWN[t] : 5);
		}
		state.yaw = wantYaw;
		entity.teleportTo(state.pos.x, state.pos.y, state.pos.z);
		entity.setYRot(state.yaw + MODEL_YAW_OFFSET);

		// ---- thrusters: a little flame behind the drone ----
		if (now % 4 == 0) {
			double yaw = Math.toRadians(state.yaw);
			level.sendParticles(ParticleTypes.SMALL_FLAME,
				state.pos.x + Math.sin(yaw) * 0.42 * DRONE_SCALE, state.pos.y - 0.12, state.pos.z - Math.cos(yaw) * 0.42 * DRONE_SCALE, 1, 0.02, 0.02, 0.02, 0.0);
		}

		// ---- headlights: an invisible light that travels with the drone ----
		BlockPos here = BlockPos.containing(state.pos);
		if (!here.equals(state.lightPos) || state.lightDimension != level.dimension()) {
			clearLight(server, state);
			if (level.getBlockState(here).isAir()) {
				BlockState light = Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, HEADLIGHT_LEVEL);
				level.setBlock(here, light, 2 | 16);
				state.lightPos = here;
				state.lightDimension = level.dimension();
			}
		}

		// ---- the helper abilities ----
		if (MAGNET_RANGE[t] > 0 && now % 5 == 0) {
			AABB box = player.getBoundingBox().inflate(MAGNET_RANGE[t]);
			for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, box)) {
				Vec3 pull = player.position().add(0, 0.5, 0).subtract(item.position());
				if (pull.lengthSqr() > 1.0) {
					item.setDeltaMovement(pull.normalize().scale(0.45));
					item.needsSync = true;
				}
			}
		}
		if (state.tier >= SLOW_FROM && now % 20 == 0) {
			for (LivingEntity enemy : Combat.enemiesNear(level, player.position(), SLOW_RANGE, player)) {
				enemy.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 0));
			}
		}
		if (state.tier >= FEED_FROM && now % 200 == 0 && player.getFoodData().needsFood()) {
			player.getFoodData().eat(1, 0.3F);
		}
		if (now % 40 == 0) {
			if (state.tier >= BOOST_FROM) {
				player.addEffect(new MobEffectInstance(MobEffects.SPEED, 100, state.tier >= 6 ? 1 : 0, true, false));
			}
			if (state.tier >= JUMP_FROM) {
				player.addEffect(new MobEffectInstance(MobEffects.JUMP_BOOST, 100, 0, true, false));
			}
			if (state.tier >= SHIELD_FROM && !Combat.enemiesNear(level, player.position(), SHIELD_RANGE, player).isEmpty()) {
				player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 100, state.tier >= 7 ? 1 : 0, true, false));
			}
			if (state.tier >= REPAIR_FROM && player.getHealth() < player.getMaxHealth()) {
				player.heal(state.tier >= 7 ? 2.0F : 1.0F);
			}
		}
		if (state.tier >= STAR_STRIKE_FROM && now >= state.nextStrike) {
			List<LivingEntity> enemies = Combat.enemiesNear(level, state.pos, LASER_RANGE[t], player);
			if (!enemies.isEmpty()) {
				LivingEntity strongest = enemies.get(0);
				for (LivingEntity e : enemies) {
					if (e.getHealth() > strongest.getHealth()) {
						strongest = e;
					}
				}
				Combat.starStrike(level, strongest.position(), player, 4.0, STAR_STRIKE_DAMAGE, 1);
				state.nextStrike = now + STAR_STRIKE_EVERY_TICKS;
			}
		}
	}

	private static List<LivingEntity> nearestFirst(List<LivingEntity> list, Vec3 from) {
		List<LivingEntity> sorted = new ArrayList<>(list);
		sorted.sort((a, b) -> Double.compare(a.distanceToSqr(from), b.distanceToSqr(from)));
		return sorted;
	}

	/** Draws the laser as a line of coloured dots. */
	private static void beam(ServerLevel level, Vec3 from, Vec3 to, int colour) {
		DustParticleOptions dust = new DustParticleOptions(colour, 0.9F);
		Vec3 step = to.subtract(from);
		int dots = Math.max(4, (int) (step.length() * 3));
		for (int i = 1; i <= dots; i++) {
			Vec3 p = from.add(step.scale(i / (double) dots));
			level.sendParticles(dust, p.x, p.y, p.z, 1, 0, 0, 0, 0);
		}
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, to.x, to.y, to.z, 6, 0.2, 0.2, 0.2, 0.05);
	}

	/** Does the player still have this drone's item with them? If not, the drone goes home. */
	private static boolean carries(ServerPlayer player, int tier) {
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			if (player.getInventory().getItem(i).getItem() instanceof DroneItem drone && !drone.fake && drone.tier == tier) {
				return true;
			}
		}
		return false;
	}
}
