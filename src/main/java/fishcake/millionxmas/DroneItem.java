package fishcake.millionxmas;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;

/**
 * A drone, as an item. tier 1 = $1 Drone ... tier 7 = $1,000,000 Christmas Drone.
 *
 * In your hand it is a laser gun:
 *   left click                  one red laser shot                    (see DroneGun.java)
 *   hold right click, let go    a charged shot, up to 3 times as strong, costs 1.5 times the battery
 *   sneak + right click         send the drone out to fly beside you, or call it back (see Drones.java)
 */
public class DroneItem extends Item {
	public final int tier;
	/** true only for the knockoff drone from the troll recipe. It looks like the best one and does nothing useful. */
	public final boolean fake;

	public DroneItem(int tier, boolean fake, Item.Properties properties) {
		super(properties);
		this.tier = tier;
		this.fake = fake;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player.isShiftKeyDown()) {
			if (player instanceof ServerPlayer serverPlayer) {
				DroneGun.ignoreNextSwing(serverPlayer);
				if (fake) {
					serverPlayer.sendOverlayMessage(net.minecraft.network.chat.Component.literal("It is made of cardboard. It does not fly."));
				} else {
					Drones.toggle(serverPlayer, tier);
				}
				player.getCooldowns().addCooldown(stack, 10);
			}
			return InteractionResult.CONSUME; // CONSUME = done, and do not swing the arm
		}
		if (!fake && !DroneGun.hasBattery(stack, DroneGun.CHARGED_COST)) {
			if (player instanceof ServerPlayer serverPlayer) {
				DroneGun.sayEmpty(serverPlayer);
			}
			return InteractionResult.FAIL;
		}
		player.startUsingItem(hand); // from here the game counts how long the button is held, like a bow
		return InteractionResult.CONSUME;
	}

	/** Makes the arm hold the drone like a drawn bow while charging. */
	@Override
	public ItemUseAnimation getUseAnimation(ItemStack stack) {
		return ItemUseAnimation.BOW;
	}

	/** How long the button may be held, in ticks. Same number a bow uses (one hour). */
	@Override
	public int getUseDuration(ItemStack stack, LivingEntity user) {
		return 72000;
	}

	/** Called when the right mouse button is let go. remainingTime counts down from getUseDuration. */
	@Override
	public boolean releaseUsing(ItemStack stack, Level level, LivingEntity entity, int remainingTime) {
		if (entity instanceof ServerPlayer player) {
			int heldTicks = getUseDuration(stack, entity) - remainingTime;
			DroneGun.fireCharged(player, stack, tier, heldTicks);
		}
		return true;
	}
}
