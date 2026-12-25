package fishcake.millionxmas;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/**
 * Candy you can eat: candy canes, peppermint, gumdrops, gingerbread men, and even the candy BLOCKS
 * (hold one and right-click in the air to eat it, right-click on the ground to place it).
 * Candy can be eaten even when you are not hungry. Santa has an opinion about that.
 */
public final class Candy {
	// ---------------- NUMBERS YOU CAN TUNE ----------------
	/** Santa complains at most once every this many ticks, so the chat is not flooded (20 ticks = 1 second). */
	private static final int COMPLAIN_EVERY_TICKS = 60;
	/** Every this many candies you get a sugar rush. */
	private static final int SUGAR_RUSH_EVERY = 5;
	private static final int SUGAR_RUSH_TICKS = 200;

	private static final Map<UUID, Long> LAST_COMPLAINT = new HashMap<>();
	private static final Map<UUID, Integer> EATEN = new HashMap<>();

	private Candy() {
	}

	public static void clear() {
		LAST_COMPLAINT.clear();
		EATEN.clear();
	}

	/** Food numbers for a candy. hunger = half drumsticks filled. Candy is always edible. */
	public static FoodProperties food(int hunger, float saturation) {
		return new FoodProperties.Builder().nutrition(hunger).saturationModifier(saturation).alwaysEdible().build();
	}

	/** Called when a player finishes eating any candy. */
	public static void onEaten(ServerPlayer player) {
		long now = MillionXmas.ticks();
		Achievements.grant(player, Achievements.NOT_HALLOWEEN);
		Long last = LAST_COMPLAINT.get(player.getUUID());
		if (last == null || now - last >= COMPLAIN_EVERY_TICKS) {
			LAST_COMPLAINT.put(player.getUUID(), now);
			player.sendSystemMessage(Component.literal("[Santa] Stop eating your own candy, it isn't Halloween!").withStyle(ChatFormatting.RED));
		}
		int eaten = EATEN.merge(player.getUUID(), 1, Integer::sum);
		if (eaten % SUGAR_RUSH_EVERY == 0) {
			player.addEffect(new MobEffectInstance(MobEffects.SPEED, SUGAR_RUSH_TICKS, 1));
			player.addEffect(new MobEffectInstance(MobEffects.JUMP_BOOST, SUGAR_RUSH_TICKS, 0));
			player.sendSystemMessage(Component.literal("[Santa] " + eaten + " candies. Now you have a sugar rush. Happy?").withStyle(ChatFormatting.RED));
		}
	}

	/** A candy item (candy cane, peppermint, gumdrop, gingerbread man). */
	public static class CandyItem extends Item {
		public CandyItem(Item.Properties properties) {
			super(properties);
		}

		@Override
		public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
			if (entity instanceof ServerPlayer player) {
				onEaten(player);
			}
			return super.finishUsingItem(stack, level, entity);
		}
	}

	/** A candy block in item form. Still places like a block, but can also be eaten. */
	public static class CandyBlockItem extends BlockItem {
		public CandyBlockItem(Block block, Item.Properties properties) {
			super(block, properties);
		}

		@Override
		public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
			if (entity instanceof ServerPlayer player) {
				onEaten(player);
			}
			return super.finishUsingItem(stack, level, entity);
		}
	}
}
