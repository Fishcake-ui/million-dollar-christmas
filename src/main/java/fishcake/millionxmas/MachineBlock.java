package fishcake.millionxmas;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The block for all four machines. They have no screen: you use them with right-clicks.
 *  - Right-click holding an item: puts it in.
 *  - Right-click with an empty hand: shows what is inside.
 *  - Sneak + right-click with an empty hand: takes everything back out (the Elf Bank pays out its balance).
 * Hoppers work too: a hopper on top or on a side feeds it, a hopper underneath collects the results.
 */
public class MachineBlock extends BaseEntityBlock {
	public enum Kind {
		CRUSHER("Candy Crusher"), WRAPPER("Gift Wrapper"), MAILBOX("Santa's Mailbox"), BANK("Elf Bank");

		public final String title;

		Kind(String title) {
			this.title = title;
		}
	}

	public final Kind kind;

	public MachineBlock(Kind kind, BlockBehaviour.Properties properties) {
		super(properties);
		this.kind = kind;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new MachineBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		// Machines only think on the server side.
		return level.isClientSide() ? null : createTickerHelper(type, ModBlocks.MACHINE_BE, MachineBlockEntity::serverTick);
	}

	@Override
	protected InteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (held.isEmpty()) {
			return InteractionResult.TRY_WITH_EMPTY_HAND;
		}
		if (level.getBlockEntity(pos) instanceof MachineBlockEntity machine && player instanceof ServerPlayer serverPlayer) {
			machine.insertFromPlayer(serverPlayer, held);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level.getBlockEntity(pos) instanceof MachineBlockEntity machine && player instanceof ServerPlayer serverPlayer) {
			machine.emptyHandClick(serverPlayer);
		}
		return InteractionResult.SUCCESS;
	}
}
