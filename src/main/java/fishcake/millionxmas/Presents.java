package fishcake.millionxmas;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

/** Presents: what each toy or treat is worth when wrapped, and how the value is stored on the Present item. */
public final class Presents {
	/** Golden Wrapping Paper multiplies the value of the gift by this. */
	public static final int GOLDEN_MULTIPLIER = 3;
	private static final String KEY = "mx_value";
	private static final Map<Item, Long> GIFT_VALUES = new HashMap<>();

	private Presents() {
	}

	/** Dollar worth of each thing the Gift Wrapper accepts. Change the numbers to tune the economy. */
	private static Map<Item, Long> values() {
		if (GIFT_VALUES.isEmpty()) {
			// North Pole
			GIFT_VALUES.put(ModItems.CANDY_CANE, 1L);
			GIFT_VALUES.put(ModItems.HOLLY_BERRIES, 2L);
			GIFT_VALUES.put(ModItems.PEPPERMINT, 5L);
			GIFT_VALUES.put(ModItems.WOODEN_TOY, 15L);
			// Candy Kingdom
			GIFT_VALUES.put(ModItems.GINGERBREAD_MAN, 20L);
			GIFT_VALUES.put(ModItems.GUMDROP, 40L);
			GIFT_VALUES.put(ModItems.JINGLE_BELL, 150L);
			GIFT_VALUES.put(ModItems.NUTCRACKER_TOY, 600L);
			// Coal Realm
			GIFT_VALUES.put(ModItems.REINDEER_ANTLER, 1_500L);
			GIFT_VALUES.put(ModItems.STAR_SHARD, 3_000L);
			GIFT_VALUES.put(ModItems.SNOW_GLOBE_TOY, 10_000L);
		}
		return GIFT_VALUES;
	}

	/** Worth of one of these items as a gift. 0 = the Gift Wrapper will not take it. */
	public static long giftValue(ItemStack stack) {
		return stack.isEmpty() ? 0 : values().getOrDefault(stack.getItem(), 0L);
	}

	/** Makes a Present item that remembers how many dollars it is worth. */
	public static ItemStack make(long value) {
		ItemStack stack = new ItemStack(ModItems.PRESENT);
		CompoundTag tag = new CompoundTag();
		tag.putLong(KEY, value);
		stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
		stack.set(DataComponents.LORE, new ItemLore(List.of(
			Component.literal("Worth " + Money.fmt(value)).withStyle(ChatFormatting.GOLD),
			Component.literal("Post it in Santa's Mailbox.").withStyle(ChatFormatting.GRAY))));
		return stack;
	}

	/** Reads the dollar worth back from a Present. A Present with no value is worth $1. */
	public static long valueOf(ItemStack stack) {
		if (!stack.is(ModItems.PRESENT)) {
			return 0;
		}
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		long value = data == null ? 0 : data.copyTag().getLongOr(KEY, 0L);
		return Math.max(1, value);
	}
}
