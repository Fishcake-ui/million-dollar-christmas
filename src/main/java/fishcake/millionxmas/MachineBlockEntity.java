package fishcake.millionxmas;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * The "brain" and storage of a machine block.
 * It has three slots: IN (the thing to work on), AUX (wrapping paper, only for the Gift Wrapper) and OUT (the result).
 * The Elf Bank also keeps a dollar balance.
 */
public class MachineBlockEntity extends BlockEntity implements WorldlyContainer {
	// ---------------- NUMBERS YOU CAN TUNE (20 ticks = 1 second) ----------------
	private static final int CRUSH_TICKS = 40;
	private static final int WRAP_TICKS = 60;
	private static final int MAIL_TICKS = 20;
	/** Small troll: chance that the mailbox also spits out a lump of coal with a note. */
	private static final float MAILBOX_COAL_CHANCE = 0.04F;

	public static final int IN = 0;
	public static final int AUX = 1;
	public static final int OUT = 2;
	private static final int[] SLOTS_FILL = {IN, AUX};
	private static final int[] SLOTS_TAKE = {OUT};

	private final NonNullList<ItemStack> items = NonNullList.withSize(3, ItemStack.EMPTY);
	private int progress = 0;
	private long balance = 0;

	public MachineBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlocks.MACHINE_BE, pos, state);
	}

	public MachineBlock.Kind kind() {
		return getBlockState().getBlock() instanceof MachineBlock machine ? machine.kind : MachineBlock.Kind.CRUSHER;
	}

	public long balance() {
		return balance;
	}

	// =========================== the work, once per tick ===========================

	public static void serverTick(Level level, BlockPos pos, BlockState state, MachineBlockEntity be) {
		if (!(level instanceof ServerLevel serverLevel)) {
			return;
		}
		switch (be.kind()) {
			case CRUSHER -> be.tickCrusher(serverLevel, pos);
			case WRAPPER -> be.tickWrapper(serverLevel, pos);
			case MAILBOX -> be.tickMailbox(serverLevel, pos);
			case BANK -> be.tickBank(serverLevel, pos);
		}
		be.pushOutResult(serverLevel, pos);
	}

	private void tickCrusher(ServerLevel level, BlockPos pos) {
		ItemStack result = MachineRecipes.crush(items.get(IN));
		if (result.isEmpty() || !fitsInOutput(result)) {
			progress = 0;
			return;
		}
		progress++;
		if (progress % 8 == 0) {
			level.sendParticles(ParticleTypes.CRIT, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 4, 0.2, 0.1, 0.2, 0.05);
			level.playSound(null, pos, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.3F, 1.4F);
		}
		if (progress >= CRUSH_TICKS) {
			progress = 0;
			items.get(IN).shrink(1);
			addToOutput(result);
			setChanged();
		}
	}

	private void tickWrapper(ServerLevel level, BlockPos pos) {
		long value = Presents.giftValue(items.get(IN));
		ItemStack paper = items.get(AUX);
		if (value <= 0 || paper.isEmpty()) {
			progress = 0;
			return;
		}
		long multiplier = paper.is(ModItems.GOLDEN_WRAPPING_PAPER) ? Presents.GOLDEN_MULTIPLIER : 1;
		ItemStack present = Presents.make(value * multiplier);
		if (!fitsInOutput(present)) {
			progress = 0;
			return;
		}
		progress++;
		if (progress % 10 == 0) {
			level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 3, 0.25, 0.1, 0.25, 0.0);
		}
		if (progress >= WRAP_TICKS) {
			progress = 0;
			items.get(IN).shrink(1);
			paper.shrink(1);
			addToOutput(present);
			level.playSound(null, pos, SoundEvents.BUNDLE_INSERT, SoundSource.BLOCKS, 0.8F, 1.3F);
			setChanged();
		}
	}

	private void tickMailbox(ServerLevel level, BlockPos pos) {
		ItemStack in = items.get(IN);
		if (!in.is(ModItems.PRESENT)) {
			progress = 0;
			return;
		}
		progress++;
		if (progress >= MAIL_TICKS) {
			progress = 0;
			long value = Presents.valueOf(in);
			in.shrink(1);
			Vec3 top = new Vec3(pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5);
			Money.drop(level, top, value);
			level.playSound(null, pos, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 0.6F, 1.8F);
			level.sendParticles(ParticleTypes.HAPPY_VILLAGER, top.x, top.y, top.z, 6, 0.3, 0.2, 0.3, 0.0);
			if (level.getRandom().nextFloat() < MAILBOX_COAL_CHANCE) {
				// Troll: you still get paid in full, plus a free lump of coal and a note.
				ItemStack coal = new ItemStack(Items.COAL);
				ItemEntity e = new ItemEntity(level, top.x, top.y, top.z, coal);
				e.setDefaultPickUpDelay();
				level.addFreshEntity(e);
				Player near = level.getNearestPlayer(top.x, top.y, top.z, 8.0, false);
				if (near instanceof ServerPlayer player) {
					player.sendSystemMessage(Component.literal("[Santa] I checked the list. Twice. Have some coal with that.").withStyle(ChatFormatting.RED));
				}
			}
			setChanged();
		}
	}

	private void tickBank(ServerLevel level, BlockPos pos) {
		ItemStack in = items.get(IN);
		long each = Money.valueOfOne(in);
		if (each > 0) {
			balance += each * in.getCount();
			items.set(IN, ItemStack.EMPTY);
			level.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.5F, 1.2F);
			setChanged();
		}
	}

	/** If a result is waiting and there is no chest or hopper below to collect it, pop it out on top. */
	private void pushOutResult(ServerLevel level, BlockPos pos) {
		ItemStack out = items.get(OUT);
		if (out.isEmpty() || level.getBlockEntity(pos.below()) instanceof Container) {
			return;
		}
		ItemEntity e = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, out.copy());
		e.setDeltaMovement(0, 0.2, 0);
		e.setDefaultPickUpDelay();
		level.addFreshEntity(e);
		items.set(OUT, ItemStack.EMPTY);
		setChanged();
	}

	private boolean fitsInOutput(ItemStack result) {
		ItemStack out = items.get(OUT);
		return out.isEmpty() || (ItemStack.isSameItemSameComponents(out, result) && out.getCount() + result.getCount() <= out.getMaxStackSize());
	}

	private void addToOutput(ItemStack result) {
		ItemStack out = items.get(OUT);
		if (out.isEmpty()) {
			items.set(OUT, result);
		} else {
			out.grow(result.getCount());
		}
	}

	// =========================== right-clicks ===========================

	/** Which slot an item belongs in for this machine. -1 = this machine does not take it. */
	private int slotFor(ItemStack stack) {
		return switch (kind()) {
			case CRUSHER -> MachineRecipes.crush(stack).isEmpty() ? -1 : IN;
			case WRAPPER -> stack.is(ModItems.WRAPPING_PAPER) || stack.is(ModItems.GOLDEN_WRAPPING_PAPER) ? AUX : (Presents.giftValue(stack) > 0 ? IN : -1);
			case MAILBOX -> stack.is(ModItems.PRESENT) ? IN : -1;
			case BANK -> Money.valueOfOne(stack) > 0 ? IN : -1;
		};
	}

	public void insertFromPlayer(ServerPlayer player, ItemStack held) {
		MachineBlock.Kind kind = kind();
		int slot = slotFor(held);
		if (slot < 0) {
			String hint = switch (kind) {
				case CRUSHER -> "The Candy Crusher only takes ores, candy cane blocks, holly and a few other blocks.";
				case WRAPPER -> "The Gift Wrapper takes Wrapping Paper plus a toy or treat (candy cane, peppermint, gumdrop, toys...).";
				case MAILBOX -> "Santa's Mailbox only takes Presents. Make them in the Gift Wrapper.";
				case BANK -> "The Elf Bank only takes money.";
			};
			player.sendOverlayMessage(Component.literal(hint).withStyle(ChatFormatting.RED));
			return;
		}
		ItemStack current = items.get(slot);
		int moved;
		if (current.isEmpty()) {
			moved = held.getCount();
			items.set(slot, held.copy());
			held.setCount(0);
		} else if (ItemStack.isSameItemSameComponents(current, held)) {
			moved = Math.min(held.getCount(), current.getMaxStackSize() - current.getCount());
			current.grow(moved);
			held.shrink(moved);
		} else {
			player.sendOverlayMessage(Component.literal(kind.title + " is busy with " + current.getHoverName().getString()
				+ ". Sneak + right-click with an empty hand to take it out.").withStyle(ChatFormatting.RED));
			return;
		}
		if (moved > 0) {
			setChanged();
			if (kind == MachineBlock.Kind.BANK) {
				// Count it right away so the message shows the new balance.
				ItemStack in = items.get(IN);
				balance += Money.valueOfOne(in) * in.getCount();
				items.set(IN, ItemStack.EMPTY);
				player.sendOverlayMessage(Component.literal("Deposited. Elf Bank balance: " + Money.fmt(balance)).withStyle(ChatFormatting.GOLD));
				player.level().playSound(null, getBlockPos(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.5F, 1.2F);
			} else {
				player.sendOverlayMessage(Component.literal(kind.title + ": added " + moved + ".").withStyle(ChatFormatting.GREEN));
				if (kind == MachineBlock.Kind.WRAPPER) {
					if (items.get(AUX).isEmpty()) {
						player.sendOverlayMessage(Component.literal("Gift Wrapper: now add Wrapping Paper.").withStyle(ChatFormatting.YELLOW));
					} else if (items.get(IN).isEmpty()) {
						player.sendOverlayMessage(Component.literal("Gift Wrapper: now add a toy or treat.").withStyle(ChatFormatting.YELLOW));
					}
				}
			}
		} else {
			player.sendOverlayMessage(Component.literal(kind.title + " is full.").withStyle(ChatFormatting.RED));
		}
	}

	public void emptyHandClick(ServerPlayer player) {
		MachineBlock.Kind kind = kind();
		if (kind == MachineBlock.Kind.BANK) {
			if (player.isShiftKeyDown()) {
				if (balance <= 0) {
					player.sendOverlayMessage(Component.literal("The Elf Bank is empty. The elves look sad.").withStyle(ChatFormatting.RED));
					return;
				}
				// Pays out in the BIGGEST bills. This is how you turn ten $100,000 bills into one $1,000,000 bill.
				long paid = Money.payable(balance);
				Money.give(player, balance);
				balance -= paid;
				setChanged();
				player.sendOverlayMessage(Component.literal("Withdrew " + Money.fmt(paid) + " in the biggest bills.").withStyle(ChatFormatting.GOLD));
				player.level().playSound(null, getBlockPos(), SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.4F, 1.6F);
			} else {
				player.sendOverlayMessage(Component.literal("Elf Bank balance: " + Money.fmt(balance) + ". Sneak + right-click to withdraw.").withStyle(ChatFormatting.GOLD));
			}
			return;
		}
		if (player.isShiftKeyDown()) {
			boolean any = false;
			for (int i = 0; i < items.size(); i++) {
				if (!items.get(i).isEmpty()) {
					Money.giveStack(player, items.get(i));
					items.set(i, ItemStack.EMPTY);
					any = true;
				}
			}
			progress = 0;
			setChanged();
			player.sendOverlayMessage(Component.literal(any ? kind.title + ": took everything out." : kind.title + " is empty.").withStyle(ChatFormatting.YELLOW));
			return;
		}
		String in = items.get(IN).isEmpty() ? "nothing" : items.get(IN).getCount() + " x " + items.get(IN).getHoverName().getString();
		String text = kind.title + " holds " + in;
		if (kind == MachineBlock.Kind.WRAPPER) {
			text += items.get(AUX).isEmpty() ? " and NO wrapping paper" : " and " + items.get(AUX).getCount() + " paper";
		}
		player.sendOverlayMessage(Component.literal(text + ". Right-click with an item to add it.").withStyle(ChatFormatting.AQUA));
	}

	// =========================== saving ===========================

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		ContainerHelper.saveAllItems(output, items);
		output.putInt("Progress", progress);
		output.putLong("Balance", balance);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		items.clear();
		ContainerHelper.loadAllItems(input, items);
		progress = input.getIntOr("Progress", 0);
		balance = input.getLongOr("Balance", 0L);
	}

	/** When the machine block is broken: drop what is inside, and pay out the bank balance as bills. */
	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		if (level instanceof ServerLevel serverLevel) {
			Containers.dropContents(serverLevel, pos, this);
			while (balance > 0) {
				long paid = Money.payable(balance);
				Money.drop(serverLevel, Vec3.atCenterOf(pos), balance);
				balance -= paid;
				if (paid <= 0) {
					break;
				}
			}
		}
	}

	// =========================== container rules (for hoppers) ===========================

	@Override
	public int getContainerSize() {
		return items.size();
	}

	@Override
	public boolean isEmpty() {
		for (ItemStack stack : items) {
			if (!stack.isEmpty()) {
				return false;
			}
		}
		return true;
	}

	@Override
	public ItemStack getItem(int slot) {
		return items.get(slot);
	}

	@Override
	public ItemStack removeItem(int slot, int count) {
		ItemStack taken = ContainerHelper.removeItem(items, slot, count);
		if (!taken.isEmpty()) {
			setChanged();
		}
		return taken;
	}

	@Override
	public ItemStack removeItemNoUpdate(int slot) {
		return ContainerHelper.takeItem(items, slot);
	}

	@Override
	public void setItem(int slot, ItemStack stack) {
		items.set(slot, stack);
		setChanged();
	}

	@Override
	public boolean stillValid(Player player) {
		return Container.stillValidBlockEntity(this, player);
	}

	@Override
	public void clearContent() {
		items.clear();
	}

	@Override
	public boolean canPlaceItem(int slot, ItemStack stack) {
		return slot != OUT && slotFor(stack) == slot;
	}

	@Override
	public int[] getSlotsForFace(Direction side) {
		return side == Direction.DOWN ? SLOTS_TAKE : SLOTS_FILL;
	}

	@Override
	public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) {
		return canPlaceItem(slot, stack);
	}

	@Override
	public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
		return slot == OUT;
	}
}
