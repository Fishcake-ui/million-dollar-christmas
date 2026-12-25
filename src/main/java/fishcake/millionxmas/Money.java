package fishcake.millionxmas;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Everything about dollars: what each bill is worth and how to pay money out. */
public final class Money {
	/** Worth of each money item, smallest first. The same list is used for the seven drone prices. */
	public static final long[] VALUES = {1, 10, 100, 1_000, 10_000, 100_000, 1_000_000};
	/** The money items, filled in by ModItems. Same order as VALUES. */
	public static final Item[] ITEMS = new Item[VALUES.length];

	private Money() {
	}

	/** Worth of ONE item of this stack in dollars. 0 means it is not money. */
	public static long valueOfOne(ItemStack stack) {
		if (stack.isEmpty()) {
			return 0;
		}
		for (int i = 0; i < ITEMS.length; i++) {
			if (stack.is(ITEMS[i])) {
				return VALUES[i];
			}
		}
		return 0;
	}

	/** Turns an amount into bills, biggest bills first. At most 64 of each kind. */
	public static List<ItemStack> toBills(long amount) {
		List<ItemStack> out = new ArrayList<>();
		for (int i = VALUES.length - 1; i >= 0 && amount > 0; i--) {
			long count = Math.min(64, amount / VALUES[i]);
			if (count > 0) {
				out.add(new ItemStack(ITEMS[i], (int) count));
				amount -= count * VALUES[i];
			}
		}
		return out;
	}

	/** How many dollars toBills() really pays for this amount (it differs only for giant amounts). */
	public static long payable(long amount) {
		long paid = 0;
		for (ItemStack s : toBills(amount)) {
			paid += valueOfOne(s) * s.getCount();
		}
		return paid;
	}

	/** Writes 1234567 as "$1,234,567". */
	public static String fmt(long amount) {
		return "$" + NumberFormat.getIntegerInstance(Locale.US).format(amount);
	}

	/** Drops bills in the world at a spot. They pop up a little. */
	public static void drop(ServerLevel level, Vec3 pos, long amount) {
		for (ItemStack bill : toBills(amount)) {
			ItemEntity e = new ItemEntity(level, pos.x, pos.y, pos.z, bill);
			e.setDeltaMovement((level.getRandom().nextDouble() - 0.5) * 0.1, 0.25, (level.getRandom().nextDouble() - 0.5) * 0.1);
			e.setDefaultPickUpDelay();
			level.addFreshEntity(e);
		}
	}

	/** Puts bills straight into the player's bag. Anything that does not fit drops at their feet. */
	public static void give(ServerPlayer player, long amount) {
		for (ItemStack bill : toBills(amount)) {
			giveStack(player, bill);
		}
	}

	public static void giveStack(ServerPlayer player, ItemStack stack) {
		if (!player.getInventory().add(stack) && !stack.isEmpty()) {
			ItemEntity e = new ItemEntity(player.level(), player.getX(), player.getY() + 0.5, player.getZ(), stack.copy());
			e.setNoPickUpDelay();
			player.level().addFreshEntity(e);
			stack.setCount(0);
		}
	}
}
