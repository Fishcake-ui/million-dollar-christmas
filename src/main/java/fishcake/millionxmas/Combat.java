package fishcake.millionxmas;

import java.util.List;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Small fighting helpers shared by the drones and the boss: find enemies, hurt them, freeze them, push them. */
public final class Combat {
	private Combat() {
	}

	/** All hostile mobs within a distance of a point. The player and pets are never included. */
	public static List<LivingEntity> enemiesNear(ServerLevel level, Vec3 center, double radius, Entity owner) {
		AABB box = new AABB(center.x - radius, center.y - radius, center.z - radius, center.x + radius, center.y + radius, center.z + radius);
		return level.getEntitiesOfClass(LivingEntity.class, box,
			e -> e instanceof Enemy && e.isAlive() && e != owner && e.distanceToSqr(center) <= radius * radius);
	}

	/** Deals extra damage that counts as the attacker's hit (so kills and loot still work). */
	public static void extraDamage(ServerLevel level, LivingEntity target, LivingEntity attacker, float amount) {
		DamageSource source = attacker instanceof Player player ? level.damageSources().playerAttack(player) : level.damageSources().mobAttack(attacker);
		target.setInvulnerableTime(0); // lets this hit land even if the mob was just hit
		target.hurtServer(level, source, amount);
	}

	public static void freeze(ServerLevel level, LivingEntity target, int ticks) {
		target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, 3));
		target.setTicksFrozen(target.getTicksRequiredToFreeze() + ticks);
		level.sendParticles(ParticleTypes.SNOWFLAKE, target.getX(), target.getY() + 1, target.getZ(), 15, 0.4, 0.6, 0.4, 0.02);
	}

	public static void bounce(LivingEntity target, double up) {
		Vec3 v = target.getDeltaMovement();
		target.setDeltaMovement(v.x, up, v.z);
		target.needsSync = true;
	}

	/** Pushes a mob away from a point. */
	public static void push(LivingEntity target, Vec3 from, double strength) {
		Vec3 dir = target.position().subtract(from);
		if (dir.lengthSqr() < 0.0001) {
			dir = new Vec3(0, 0, 1);
		}
		dir = dir.normalize().scale(strength);
		target.setDeltaMovement(target.getDeltaMovement().add(dir.x, 0.3, dir.z));
		target.needsSync = true;
	}

	/** The point the player is looking at, up to a maximum distance. Stops at the first block. */
	public static Vec3 lookSpot(Player player, double reach) {
		Vec3 eye = player.getEyePosition();
		Vec3 end = eye.add(player.getLookAngle().scale(reach));
		HitResult hit = player.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		return hit.getType() == HitResult.Type.MISS ? end : hit.getLocation();
	}

	/**
	 * A star strike: lightning that is only for show (no fire, no block damage) plus real damage to enemies near it.
	 * bolts = how many lightning flashes to show.
	 */
	public static void starStrike(ServerLevel level, Vec3 spot, LivingEntity owner, double radius, float damage, int bolts) {
		for (int i = 0; i < bolts; i++) {
			LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
			if (bolt != null) {
				double ox = i == 0 ? 0 : (level.getRandom().nextDouble() - 0.5) * radius * 1.5;
				double oz = i == 0 ? 0 : (level.getRandom().nextDouble() - 0.5) * radius * 1.5;
				bolt.setPos(spot.x + ox, spot.y, spot.z + oz);
				bolt.setVisualOnly(true);
				level.addFreshEntity(bolt);
			}
		}
		level.sendParticles(ParticleTypes.END_ROD, spot.x, spot.y + 1, spot.z, 60, radius / 2, 1.0, radius / 2, 0.15);
		for (LivingEntity enemy : enemiesNear(level, spot, radius, owner)) {
			extraDamage(level, enemy, owner, damage);
			enemy.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0));
		}
	}
}
