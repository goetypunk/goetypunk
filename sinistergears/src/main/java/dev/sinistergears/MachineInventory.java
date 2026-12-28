package dev.sinistergears;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import java.util.function.Predicate;

/** Automation may insert only a valid ingredient and extract only completed goods. */
final class MachineInventory extends ItemStackHandler implements IItemHandler {
    private final Predicate<ItemStack> accepts;
    private final Runnable update;
    MachineInventory(int slots, Predicate<ItemStack> accepts, Runnable update) {
        super(slots);
        this.accepts = accepts;
        this.update = update;
    }

    @Override protected void onContentsChanged(int slot) { update.run(); }
    @Override public boolean isItemValid(int slot, ItemStack stack) {
        return slot == 0 && !stack.isEmpty() && accepts.test(stack);
    }
    @Override public ItemStack extractItem(int slot, int count, boolean simulate) {
        return slot == 0 ? ItemStack.EMPTY : super.extractItem(slot, count, simulate);
    }

    ItemStack input() { return getStackInSlot(0); }
    ItemStack output() { return getSlots() == 1 ? ItemStack.EMPTY : getStackInSlot(1); }
    void consume() { super.extractItem(0, 1, false); }

    boolean fits(ItemStack stack) {
        var out = output();
        return (out.isEmpty() || ItemStack.isSameItemSameTags(out, stack))
                && out.getCount() + stack.getCount() <= Math.min(getSlotLimit(1), stack.getMaxStackSize());
    }
    void finish(ItemStack stack) {
        consume();
        setStackInSlot(1, stack.copyWithCount(stack.getCount() + output().getCount()));
    }
    boolean use(Player player, ItemStack held) {
        if (held.isEmpty()) {
            int slot = output().isEmpty() || player.isShiftKeyDown() ? 0 : 1;
            if (getStackInSlot(slot).isEmpty()) return false;
            var removed = super.extractItem(slot, 64, false);
            if (!player.addItem(removed)) player.drop(removed, false);
            return true;
        }
        var remainder = insertItem(0, held.copy(), false);
        if (remainder.getCount() == held.getCount()) return false;
        if (!player.getAbilities().instabuild) held.setCount(remainder.getCount());
        return true;
    }
}
