package fishcake.millionxmas;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.monster.cubemob.MagmaCube;
import net.minecraft.world.entity.monster.cubemob.Slime;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.monster.skeleton.WitherSkeleton;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.level.Level;

/**
 * Christmas mobs. We do not add new monster types. Instead, normal monsters that appear in the
 * three Christmas dimensions get a costume, a new name, more health in the harder dimensions,
 * and they drop money when a player kills them.
 */
public final class Mobs {
	// ---------------- NUMBERS YOU CAN TUNE ----------------
	/** Health and damage multipliers per dimension: North Pole, Candy Kingdom, Coal Realm. */
	private static final double[] HEALTH_MULT = {1.0, 2.5, 5.0};
	private static final double[] DAMAGE_MULT = {1.0, 1.5, 2.5};
	/** The bill each dimension's mobs drop (index into Money.VALUES) and the most bills per kill. */
	private static final int[] DROP_BILL = {0, 1, 3};
	private static final int[] DROP_MAX = {3, 4, 2};
	private static final float MONEY_CHANCE = 0.75F;
	private static final float SPECIAL_CHANCE = 0.30F;
	private static final float MYSTERY_PRESENT_CHANCE = 0.06F;

	private Mobs() {
	}

	/** 0 = North Pole, 1 = Candy Kingdom, 2 = Coal Realm, -1 = somewhere else. */
	public static int dimensionTier(ResourceKey<Level> key) {
		if (key == Travel.NORTH_POLE) {
			return 0;
		}
		if (key == Travel.CANDY_KINGDOM) {
			return 1;
		}
		return key == Travel.COAL_REALM ? 2 : -1;
	}

	/** Called for every entity that appears in a world. Dresses up new monsters. */
	public static void onLoad(Entity entity, ServerLevel level) {
		if (entity.entityTags().contains("mx_krampus") && entity instanceof Mob boss) {
			Krampus.track(boss);
			return;
		}
		if (entity.entityTags().contains("mx_temp") || entity.entityTags().contains("mx_drone")) {
			// A drone or a piece of the boss that is out right now is left alone. One left over from before the game
			// was closed (nobody is tracking it any more) is removed.
			if (!Drones.isTracked(entity.getUUID()) && !Krampus.isTracked(entity.getUUID())) {
				MillionXmas.later(1, entity::discard);
			}
			return;
		}
		int tier = dimensionTier(level.dimension());
		if (tier < 0 || !(entity instanceof Mob mob) || !(entity instanceof Enemy) || entity.entityTags().contains("mx")) {
			return;
		}
		mob.addTag("mx");
		mob.addTag("mx_t" + tier);
		dressUp(mob, tier);
		scale(mob, Attributes.MAX_HEALTH, HEALTH_MULT[tier]);
		scale(mob, Attributes.ATTACK_DAMAGE, DAMAGE_MULT[tier]);
		mob.setHealth(mob.getMaxHealth());
	}

	private static void scale(Mob mob, Holder<Attribute> attribute, double factor) {
		AttributeInstance instance = mob.getAttribute(attribute);
		if (instance != null && factor != 1.0) {
			instance.setBaseValue(instance.getBaseValue() * factor);
		}
	}

	private static void size(Mob mob, double scale) {
		AttributeInstance instance = mob.getAttribute(Attributes.SCALE);
		if (instance != null) {
			instance.setBaseValue(scale);
		}
	}

	private static void name(Mob mob, String name, ChatFormatting color) {
		mob.setCustomName(Component.literal(name).withStyle(color));
	}

	/** Puts a piece of clothing on a mob. It never drops it. */
	private static void wear(Mob mob, EquipmentSlot slot, Item item, int color) {
		ItemStack stack = new ItemStack(item);
		if (color >= 0) {
			stack.set(DataComponents.DYED_COLOR, new DyedItemColor(color));
		}
		mob.setItemSlot(slot, stack);
		mob.setDropChance(slot, 0.0F);
	}

	private static void dressUp(Mob mob, int tier) {
		if (tier == 0) {
			if (mob instanceof Zombie) {
				name(mob, "Naughty Elf", ChatFormatting.GREEN);
				size(mob, 0.7);
				wear(mob, EquipmentSlot.HEAD, Items.LEATHER_HELMET, 0xC0392B);
				wear(mob, EquipmentSlot.CHEST, Items.LEATHER_CHESTPLATE, 0x2E8B57);
				wear(mob, EquipmentSlot.LEGS, Items.LEATHER_LEGGINGS, 0x2E8B57);
			} else if (mob instanceof AbstractSkeleton) {
				name(mob, "Frosty Archer", ChatFormatting.AQUA);
				wear(mob, EquipmentSlot.HEAD, Items.LEATHER_HELMET, 0xFFFFFF);
			} else if (mob instanceof Creeper) {
				name(mob, "Fruitcake Creeper", ChatFormatting.DARK_GREEN);
			} else if (mob instanceof Spider) {
				name(mob, "Tinsel Spider", ChatFormatting.GRAY);
			}
		} else if (tier == 1) {
			if (mob instanceof Zombie) {
				name(mob, "Gingerbread Brute", ChatFormatting.GOLD);
				size(mob, 1.2);
				wear(mob, EquipmentSlot.HEAD, Items.LEATHER_HELMET, 0x8B4513);
				wear(mob, EquipmentSlot.CHEST, Items.LEATHER_CHESTPLATE, 0x8B4513);
				wear(mob, EquipmentSlot.LEGS, Items.LEATHER_LEGGINGS, 0x8B4513);
				wear(mob, EquipmentSlot.FEET, Items.LEATHER_BOOTS, 0xFFFFFF);
			} else if (mob instanceof AbstractSkeleton) {
				name(mob, "Nutcracker Soldier", ChatFormatting.RED);
				wear(mob, EquipmentSlot.HEAD, Items.GOLDEN_HELMET, -1);
				wear(mob, EquipmentSlot.CHEST, Items.LEATHER_CHESTPLATE, 0xC0392B);
				wear(mob, EquipmentSlot.LEGS, Items.LEATHER_LEGGINGS, 0x1F3A93);
				wear(mob, EquipmentSlot.MAINHAND, Items.IRON_SWORD, -1);
			} else if (mob instanceof Slime) {
				name(mob, "Gumdrop Slime", ChatFormatting.LIGHT_PURPLE);
			} else if (mob instanceof Witch) {
				name(mob, "Sugar Plum Witch", ChatFormatting.LIGHT_PURPLE);
			} else if (mob instanceof Creeper) {
				name(mob, "Candy Bomb", ChatFormatting.LIGHT_PURPLE);
			}
		} else {
			if (mob instanceof WitherSkeleton) {
				name(mob, "RX 8 Minion", ChatFormatting.DARK_RED);
				wear(mob, EquipmentSlot.HEAD, Items.CHAINMAIL_HELMET, -1);
				wear(mob, EquipmentSlot.CHEST, Items.CHAINMAIL_CHESTPLATE, -1);
			} else if (mob instanceof Blaze) {
				name(mob, "Ember Spirit", ChatFormatting.GOLD);
			} else if (mob instanceof MagmaCube) {
				name(mob, "Hot Coal", ChatFormatting.DARK_GRAY);
			} else if (mob instanceof AbstractSkeleton) {
				name(mob, "Soot Archer", ChatFormatting.DARK_GRAY);
				wear(mob, EquipmentSlot.HEAD, Items.LEATHER_HELMET, 0x222222);
			}
		}
	}

	/** Called after any living thing dies. Pays out money and special drops for Christmas mobs. */
	public static void onDeath(LivingEntity dead, DamageSource source) {
		if (!(dead.level() instanceof ServerLevel level) || !(source.getEntity() instanceof ServerPlayer player)) {
			return;
		}
		if (dead.entityTags().contains("mx_krampus")) {
			Krampus.onDeath(level, dead, player);
			return;
		}
		int tier = -1;
		for (int i = 0; i < 3; i++) {
			if (dead.entityTags().contains("mx_t" + i)) {
				tier = i;
			}
		}
		if (tier < 0) {
			return;
		}
		RandomSource random = level.getRandom();
		if (random.nextFloat() < MONEY_CHANCE) {
			int count = 1 + random.nextInt(DROP_MAX[tier]);
			dead.spawnAtLocation(level, new ItemStack(Money.ITEMS[DROP_BILL[tier]], count));
		}
		if (random.nextFloat() < SPECIAL_CHANCE) {
			Item special = tier == 0 ? ModItems.CANDY_CANE : tier == 1 ? ModItems.JINGLE_BELL : ModItems.REINDEER_ANTLER;
			dead.spawnAtLocation(level, new ItemStack(special));
		}
		if (dead instanceof Slime && tier == 1 && random.nextFloat() < 0.5F) {
			dead.spawnAtLocation(level, new ItemStack(ModItems.GUMDROP));
		}
		if (random.nextFloat() < MYSTERY_PRESENT_CHANCE) {
			dead.spawnAtLocation(level, new ItemStack(ModItems.MYSTERY_PRESENT));
		}
	}
}
