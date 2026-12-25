package fishcake.millionxmas;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** Ring this in the Coal Realm to call the boss, Krampus. Anywhere else nobody comes. */
public class KrampusBellItem extends Item {
	public KrampusBellItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer) {
			level.playSound(null, player.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 2.0F, 0.6F);
			if (serverLevel.dimension() != Travel.COAL_REALM) {
				serverPlayer.sendSystemMessage(Component.literal("You ring the bell. Nobody comes. RX 8 only answers in the Coal Realm.").withStyle(ChatFormatting.GRAY));
				player.getCooldowns().addCooldown(player.getItemInHand(hand), 60);
				return InteractionResult.SUCCESS;
			}
			if (Krampus.isAliveNear(serverLevel, player.position(), 96)) {
				serverPlayer.sendSystemMessage(Component.literal("RX 8 is already here. One is enough.").withStyle(ChatFormatting.RED));
				return InteractionResult.SUCCESS;
			}
			player.getItemInHand(hand).consume(1, player);
			Krampus.summon(serverLevel, serverPlayer);
		}
		return InteractionResult.SUCCESS;
	}
}
