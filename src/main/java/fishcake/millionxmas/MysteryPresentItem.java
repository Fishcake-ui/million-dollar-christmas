package fishcake.millionxmas;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.level.Level;

/**
 * The Mystery Present. Right-click to open it. Mostly nice, sometimes a small harmless prank.
 * Nothing in here breaks blocks or takes your things.
 */
public class MysteryPresentItem extends Item {
	public MysteryPresentItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer) {
			ItemStack stack = player.getItemInHand(hand);
			stack.consume(1, player);
			open(serverLevel, serverPlayer);
		}
		return InteractionResult.SUCCESS;
	}

	/** Money prizes are bigger in the harder dimensions. Returns {small, big, jackpot}. */
	private static long[] prizes(ServerLevel level) {
		if (level.dimension() == Travel.COAL_REALM) {
			return new long[] {2_000, 10_000, 25_000};
		}
		if (level.dimension() == Travel.CANDY_KINGDOM) {
			return new long[] {50, 300, 1_000};
		}
		return new long[] {5, 20, 100};
	}

	public static void open(ServerLevel level, ServerPlayer player) {
		RandomSource random = level.getRandom();
		long[] prize = prizes(level);
		int roll = random.nextInt(100);
		level.playSound(null, player.blockPosition(), SoundEvents.BUNDLE_INSERT, SoundSource.PLAYERS, 1.0F, 1.2F);

		if (roll < 35) {
			long amount = prize[0] + (long) (random.nextDouble() * (prize[1] - prize[0]));
			Money.give(player, amount);
			say(player, "Money! " + Money.fmt(Money.payable(amount)) + ". Santa is in a good mood.", ChatFormatting.GREEN);
		} else if (roll < 55) {
			Money.giveStack(player, new ItemStack(ModItems.CANDY_CANE, 8));
			Money.giveStack(player, new ItemStack(ModItems.GINGERBREAD_MAN, 2));
			say(player, "Snacks! Candy canes and gingerbread.", ChatFormatting.GREEN);
		} else if (roll < 70) {
			ItemStack coal = new ItemStack(Items.COAL);
			coal.set(DataComponents.CUSTOM_NAME, Component.literal("Lump of Coal (Naughty List Edition)"));
			Money.giveStack(player, coal);
			say(player, "Ho ho NO. You got coal.", ChatFormatting.DARK_GRAY);
		} else if (roll < 80) {
			// The classic: a creeper hiss with no creeper.
			level.playSound(null, player.blockPosition(), SoundEvents.CREEPER_PRIMED, SoundSource.HOSTILE, 1.0F, 0.5F);
			MillionXmas.later(35, () -> {
				say(player, "sssSSS... just kidding. Merry Christmas. Here is a dollar.", ChatFormatting.YELLOW);
				Money.give(player, 1);
			});
		} else if (roll < 88) {
			player.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 40, 4));
			player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 300, 0));
			say(player, "Reindeer test flight. You are welcome.", ChatFormatting.AQUA);
		} else if (roll < 95) {
			for (int i = 0; i < 3; i++) {
				Mob chicken = EntityTypes.CHICKEN.create(level, EntitySpawnReason.TRIGGERED);
				if (chicken != null) {
					chicken.setPos(player.getX() + random.nextDouble() * 2 - 1, player.getY(), player.getZ() + random.nextDouble() * 2 - 1);
					chicken.setCustomName(Component.literal("Budget Reindeer"));
					chicken.addTag("mx");
					level.addFreshEntity(chicken);
				}
			}
			say(player, "Three reindeer! Well. Budget reindeer.", ChatFormatting.YELLOW);
		} else if (roll < 99) {
			ItemStack socks = new ItemStack(Items.LEATHER_BOOTS);
			socks.set(DataComponents.DYED_COLOR, new DyedItemColor(0xC0392B));
			socks.set(DataComponents.CUSTOM_NAME, Component.literal("Christmas Socks (from Grandma)"));
			Money.giveStack(player, socks);
			say(player, "Socks. Every year. Socks.", ChatFormatting.GRAY);
		} else {
			Money.give(player, prize[2]);
			level.sendParticles(ParticleTypes.FIREWORK, player.getX(), player.getY() + 1, player.getZ(), 80, 0.6, 0.8, 0.6, 0.2);
			level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0F, 1.0F);
			say(player, "JACKPOT! " + Money.fmt(prize[2]) + "! Santa likes you.", ChatFormatting.GOLD);
		}
	}

	private static void say(ServerPlayer player, String text, ChatFormatting color) {
		player.sendSystemMessage(Component.literal("[Mystery Present] ").withStyle(ChatFormatting.RED).append(Component.literal(text).withStyle(color)));
	}
}
