package fishcake.millionxmas;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The laser gun part of the drones: what happens when you click while HOLDING a drone.
 *
 *   left click                 a red laser. It hits the first mob you are looking at.
 *   hold right click, let go   a charged shot. The longer you hold (up to 1.5 seconds) the harder it hits,
 *                              up to 3 times a normal shot. A full charge goes through every mob in the line.
 *   battery                    the drone's durability bar is its battery. A normal shot costs 2,
 *                              a charged shot costs 3 (1.5 times). The drone never breaks: an empty battery
 *                              just stops it shooting. It recharges slowly by itself, and money repairs it on an anvil.
 */
public final class DroneGun {
	// ---------------- NUMBERS YOU CAN TUNE (index 0 = $1 Drone ... index 6 = $1,000,000 Drone) ----------------
	/** Battery size (the durability bar). */
	public static final int[] BATTERY = {200, 400, 700, 1200, 2000, 4000, 9000};
	/** Damage of one normal shot. */
	private static final float[] SHOT_DAMAGE = {3, 5, 8, 12, 18, 30, 70};
	/** How far the laser reaches, in blocks. */
	private static final double[] SHOT_RANGE = {16, 18, 20, 22, 24, 28, 36};
	/** Ticks you must wait between normal shots (20 ticks = 1 second). */
	private static final int[] SHOT_COOLDOWN = {10, 10, 9, 9, 8, 7, 5};
	/** Battery points that come back every 2 seconds while the drone is in your inventory. */
	private static final int[] RECHARGE = {2, 2, 3, 4, 5, 8, 20};
	/** Battery cost of a normal shot. */
	public static final int SHOT_COST = 2;
	/** Battery cost of a charged shot: 1.5 times a normal shot. */
	public static final int CHARGED_COST = 3;
	/** Holding for less than this is not a charged shot (it fires a normal one instead). */
	private static final int MIN_CHARGE_TICKS = 6;
	/** Holding this long gives the full charge. */
	private static final int FULL_CHARGE_TICKS = 30;
	/** How much stronger a full charge is than a normal shot. */
	private static final float FULL_CHARGE_MULTIPLIER = 3.0F;
	/** The laser is red, whatever the drone's own neon colour is. */
	private static final int LASER_RED = 0xFF1E14;
	private static final int LASER_HOT = 0xFFD0A0;
	/** How fat the dots of the beam are: a normal shot, and the thinnest charged shot (it grows by up to 0.5 more). */
	private static final float NORMAL_BEAM = 0.5F;
	private static final float CHARGED_BEAM = 0.8F;
	/** Extras of the charged shot, and the first drone number (1 to 7) that has each one. */
	private static final int FREEZE_FROM = 3;        // any charged shot freezes what it hits
	private static final int SHOCKWAVE_FROM = 5;     // a FULL charge also bursts where it lands
	private static final int STARFALL_FROM = 7;      // a FULL charge of the $1,000,000 drone calls down stars
	private static final double SHOCKWAVE_RADIUS = 3.5;
	private static final float STARFALL_DAMAGE = 60.0F;
	/** The small troll: the $1 Drone sputters instead of shooting once in this many clicks. */
	private static final int DOLLAR_DRONE_SPUTTER_ONE_IN = 8;

	/** What is remembered about each player between ticks. */
	private static final class State {
		Object lastSwing;      // the arm swing seen last tick (a new one means a new left click)
		long nextShot;         // tick from which the next normal shot is allowed
		long ignoreSwingUntil; // swings before this tick came from opening a chest or a door, not from a left click
		int lastBar = -1;      // last charge bar shown, so the same bar is not sent twice
	}

	private static final Map<UUID, State> STATES = new HashMap<>();

	private DroneGun() {
	}

	public static void clear() {
		STATES.clear();
	}

	private static State state(ServerPlayer player) {
		return STATES.computeIfAbsent(player.getUUID(), id -> new State());
	}

	/** Called when the player right-clicks a block, an entity or uses an item: that arm swing is not a shot. */
	public static void ignoreNextSwing(Player player) {
		if (player instanceof ServerPlayer serverPlayer) {
			state(serverPlayer).ignoreSwingUntil = MillionXmas.ticks() + 2;
		}
	}

	/** Self test only: lets the next shot happen at once. */
	static void testResetCooldown(ServerPlayer player) {
		state(player).nextShot = 0;
	}

	/** Battery points left in this drone. */
	public static int battery(ItemStack stack) {
		return stack.getMaxDamage() - stack.getDamageValue();
	}

	public static boolean hasBattery(ItemStack stack, int cost) {
		return battery(stack) >= cost;
	}

	public static void sayEmpty(ServerPlayer player) {
		player.sendOverlayMessage(Component.literal("Battery empty. It recharges by itself (or use money on an anvil).").withStyle(ChatFormatting.RED));
		player.level().playSound(null, player.blockPosition(), SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.6F, 1.4F);
	}

	/** Runs every tick: notices left clicks, shows the charge bar, refills batteries. */
	public static void tick(MinecraftServer server) {
		long now = MillionXmas.ticks();
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			State state = state(player);
			ItemStack held = player.getMainHandItem();

			// ---- left click ----
			// The game does not tell mods about a left click in the air. But every left click swings the arm,
			// and the game remembers the current swing. A swing we have not seen before = a new left click.
			Object swing = player.getCurrentSwing();
			if (swing != null && swing != state.lastSwing && held.getItem() instanceof DroneItem drone
				&& now >= state.ignoreSwingUntil && !player.isUsingItem() && !player.isSpectator()) {
				fireNormal(player, held, drone.tier);
			}
			state.lastSwing = swing;

			// ---- charge bar while the right button is held ----
			if (player.isUsingItem() && player.getUseItem().getItem() instanceof DroneItem) {
				int ticks = player.getTicksUsingItem();
				int bar = Math.min(10, ticks * 10 / FULL_CHARGE_TICKS);
				if (bar != state.lastBar) {
					state.lastBar = bar;
					boolean full = bar >= 10;
					player.sendOverlayMessage(Component.literal("Charging ").withStyle(ChatFormatting.GRAY)
						.append(Component.literal("|".repeat(bar)).withStyle(full ? ChatFormatting.GOLD : ChatFormatting.RED))
						.append(Component.literal("|".repeat(10 - bar)).withStyle(ChatFormatting.DARK_GRAY))
						.append(Component.literal(full ? "  FULL: let go!" : "").withStyle(ChatFormatting.GOLD)));
					player.level().playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 0.25F, 0.6F + bar * 0.13F);
				}
				if (now % 2 == 0) {
					Vec3 muzzle = muzzle(player);
					player.level().sendParticles(new DustParticleOptions(bar >= 10 ? LASER_HOT : LASER_RED, 0.6F), muzzle.x, muzzle.y, muzzle.z, 2, 0.08, 0.08, 0.08, 0.0);
				}
			} else {
				state.lastBar = -1;
			}

			// ---- batteries refill slowly ----
			if (now % 40 == 0) {
				for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
					ItemStack stack = player.getInventory().getItem(i);
					if (stack.getItem() instanceof DroneItem drone && stack.getDamageValue() > 0 && !(player.isUsingItem() && stack == player.getUseItem())) {
						stack.setDamageValue(Math.max(0, stack.getDamageValue() - RECHARGE[drone.tier - 1]));
					}
				}
			}
		}
	}

	/** A left click with a drone in the hand. Returns true if a shot was fired. */
	public static boolean fireNormal(ServerPlayer player, ItemStack stack, int tier) {
		State state = state(player);
		long now = MillionXmas.ticks();
		if (now < state.nextShot) {
			return false;
		}
		if (!hasBattery(stack, SHOT_COST)) {
			state.nextShot = now + 10;
			sayEmpty(player);
			return false;
		}
		state.nextShot = now + SHOT_COOLDOWN[tier - 1];
		if (isFake(stack)) {
			glitter(player);
			return false;
		}
		if (tier == 1 && player.getRandom().nextInt(DOLLAR_DRONE_SPUTTER_ONE_IN) == 0) {
			// It cost one dollar. What did you expect?
			Vec3 m = muzzle(player);
			player.level().sendParticles(ParticleTypes.SMOKE, m.x, m.y, m.z, 8, 0.05, 0.05, 0.05, 0.01);
			player.level().playSound(null, player.blockPosition(), SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.5F, 0.7F);
			player.sendOverlayMessage(Component.literal("Pfft. The $1 AVEM coughs.").withStyle(ChatFormatting.GRAY));
			return false;
		}
		shoot(player, tier, SHOT_DAMAGE[tier - 1], false, NORMAL_BEAM);
		spend(player, stack, SHOT_COST);
		Achievements.grant(player, Achievements.FIRST_SHOT);
		return true;
	}

	/** The knockoff drone: looks like a million dollars, shoots glitter. */
	public static boolean isFake(ItemStack stack) {
		return stack.getItem() instanceof DroneItem drone && drone.fake;
	}

	private static void glitter(ServerPlayer player) {
		Vec3 m = muzzle(player);
		Vec3 look = player.getLookAngle();
		for (int i = 0; i < 12; i++) {
			Vec3 p = m.add(look.scale(i * 0.35));
			player.level().sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 1, 0.1, 0.1, 0.1, 0.01);
		}
		player.level().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8F, 1.6F);
		player.sendOverlayMessage(Component.literal("It shoots glitter. Glitter does not hurt.").withStyle(ChatFormatting.LIGHT_PURPLE));
	}

	/** The right button was let go after heldTicks ticks. Returns true if a shot was fired. */
	public static boolean fireCharged(ServerPlayer player, ItemStack stack, int tier, int heldTicks) {
		if (heldTicks < MIN_CHARGE_TICKS) {
			return fireNormal(player, stack, tier); // a quick tap is just a normal shot
		}
		if (isFake(stack)) {
			glitter(player);
			return false;
		}
		if (!hasBattery(stack, CHARGED_COST)) {
			sayEmpty(player);
			return false;
		}
		float charge = Math.min(1.0F, heldTicks / (float) FULL_CHARGE_TICKS);              // 0.2 ... 1.0
		float damage = SHOT_DAMAGE[tier - 1] * (1.0F + (FULL_CHARGE_MULTIPLIER - 1.0F) * charge);
		boolean full = charge >= 1.0F;
		shoot(player, tier, damage, full, CHARGED_BEAM + charge * 0.5F);
		spend(player, stack, CHARGED_COST);
		state(player).nextShot = MillionXmas.ticks() + SHOT_COOLDOWN[tier - 1];
		Achievements.grant(player, Achievements.FIRST_SHOT);
		if (full) {
			Achievements.grant(player, Achievements.CHARGED_SHOT);
		}
		return true;
	}

	/** Uses battery and shows what is left. The drone is never destroyed. */
	private static void spend(ServerPlayer player, ItemStack stack, int cost) {
		stack.setDamageValue(Math.min(stack.getMaxDamage(), stack.getDamageValue() + cost));
		int left = battery(stack);
		if (left < stack.getMaxDamage() / 5) {
			player.sendOverlayMessage(Component.literal("Battery " + left + " / " + stack.getMaxDamage()).withStyle(ChatFormatting.YELLOW));
		}
	}

	/** Where the laser starts: at the drone in the right hand, so the beam runs from the lower right to the crosshair. */
	private static Vec3 muzzle(ServerPlayer player) {
		Vec3 look = player.getLookAngle();
		Vec3 right = new Vec3(-look.z, 0, look.x);
		if (right.lengthSqr() > 1.0E-6) {
			right = right.normalize();
		}
		return player.getEyePosition().add(look.scale(0.7)).add(right.scale(0.42)).add(0, -0.3, 0);
	}

	/** Who the laser may hurt: any living mob, but never players or armour stands. */
	private static boolean canHit(Entity entity) {
		return entity instanceof LivingEntity living && living.isAlive() && !(entity instanceof Player)
			&& !(entity instanceof ArmorStand);
	}

	/**
	 * Fires the laser along the player's line of sight.
	 * pierce = false: stops at the first mob. pierce = true: hurts every mob on the line.
	 * Returns how many mobs were hit.
	 */
	public static int shoot(ServerPlayer player, int tier, float damage, boolean pierce, float thickness) {
		ServerLevel level = player.level();
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getLookAngle();
		Vec3 end = eye.add(look.scale(SHOT_RANGE[tier - 1]));
		// A wall stops the laser.
		BlockHitResult wall = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		if (wall.getType() != HitResult.Type.MISS) {
			end = wall.getLocation();
		}
		AABB search = new AABB(eye, end).inflate(1.5);
		List<LivingEntity> hits = new ArrayList<>();
		if (pierce) {
			for (Entity entity : level.getEntities(player, search, DroneGun::canHit)) {
				if (entity.getBoundingBox().inflate(0.35).clip(eye, end).isPresent() || entity.getBoundingBox().contains(eye)) {
					hits.add((LivingEntity) entity);
				}
			}
		} else {
			EntityHitResult hit = ProjectileUtil.getEntityHitResult(player, eye, end, search, DroneGun::canHit, eye.distanceToSqr(end) + 1.0);
			if (hit != null) {
				hits.add((LivingEntity) hit.getEntity());
				end = hit.getLocation();
			}
		}
		beam(level, muzzle(player), end, thickness, pierce);
		boolean charged = thickness >= CHARGED_BEAM;
		for (LivingEntity target : hits) {
			Combat.extraDamage(level, target, player, damage);
			level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + target.getBbHeight() * 0.6, target.getZ(), 8, 0.25, 0.3, 0.25, 0.2);
			if (charged && tier >= FREEZE_FROM && target.isAlive()) {
				Combat.freeze(level, target, 60);
			}
		}
		if (pierce && tier >= SHOCKWAVE_FROM) {
			// the burst where a full charge lands: half damage to everything close to that spot
			for (LivingEntity near : Combat.enemiesNear(level, end, SHOCKWAVE_RADIUS, player)) {
				if (!hits.contains(near)) {
					Combat.extraDamage(level, near, player, damage * 0.5F);
				}
				Combat.push(near, end, 0.6);
			}
			level.sendParticles(ParticleTypes.FLAME, end.x, end.y, end.z, 40, 0.6, 0.6, 0.6, 0.08);
		}
		if (pierce && tier >= STARFALL_FROM) {
			Combat.starStrike(level, end, player, 5.0, STARFALL_DAMAGE, 3);
		}
		if (pierce) {
			level.playSound(null, player.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 0.5F, 1.6F);
			level.sendParticles(ParticleTypes.LAVA, end.x, end.y, end.z, 10, 0.2, 0.2, 0.2, 0.0);
		} else {
			level.playSound(null, player.blockPosition(), SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 0.5F, thickness >= CHARGED_BEAM ? 1.2F : 1.9F);
		}
		return hits.size();
	}

	/** Draws the laser as a line of red dots. A full charge gets a hot white core. */
	private static void beam(ServerLevel level, Vec3 from, Vec3 to, float thickness, boolean hot) {
		DustParticleOptions red = new DustParticleOptions(LASER_RED, thickness);
		DustParticleOptions core = new DustParticleOptions(LASER_HOT, thickness * 0.6F);
		Vec3 step = to.subtract(from);
		int dots = Math.max(6, (int) (step.length() * 5));
		for (int i = 0; i <= dots; i++) {
			Vec3 p = from.add(step.scale(i / (double) dots));
			level.sendParticles(red, p.x, p.y, p.z, 1, 0, 0, 0, 0);
			if (hot && i % 2 == 0) {
				level.sendParticles(core, p.x, p.y, p.z, 1, 0, 0, 0, 0);
			}
		}
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, to.x, to.y, to.z, hot ? 14 : 5, 0.15, 0.15, 0.15, 0.05);
	}
}
