package fishcake.millionxmas;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** A snow globe you right-click to travel. Each globe block knows one destination. */
public class GlobeBlock extends Block {
	public enum Dest {
		NORTH_POLE, CANDY_KINGDOM, COAL_REALM, HOME
	}

	public final Dest dest;

	public GlobeBlock(Dest dest, BlockBehaviour.Properties properties) {
		super(properties);
		this.dest = dest;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player instanceof ServerPlayer serverPlayer) {
			Travel.useGlobe(serverPlayer, dest);
		}
		return InteractionResult.SUCCESS;
	}
}
