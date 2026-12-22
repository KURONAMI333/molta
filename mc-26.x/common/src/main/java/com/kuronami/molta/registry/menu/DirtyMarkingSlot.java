package com.kuronami.molta.registry.menu;

import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import com.kuronami.molta.transfer.MoltaItemHandler;
import com.kuronami.molta.transfer.MoltaSlot;

import javax.annotation.Nullable;

/**
 * Machine storage slot that marks its owning block entity dirty and updates the
 * comparator signal whenever the slot changes. Vanilla {@code SlotItemHandler}
 * forwards {@link #setChanged()} to an empty dummy container, so partial stack
 * merges during shift-clicking would never persist the handler otherwise.
 */
public class DirtyMarkingSlot extends MoltaSlot {
    @Nullable
    private final BlockEntity owner;

    public DirtyMarkingSlot(@Nullable BlockEntity owner, MoltaItemHandler handler, int slot, int x, int y) {
        super(handler, slot, x, y);
        this.owner = owner;
    }

    @Override
    public void setChanged() {
        super.setChanged();
        if (owner == null) {
            return;
        }
        owner.setChanged();
        Level level = owner.getLevel();
        if (level != null && !level.isClientSide() && !owner.isRemoved()) {
            level.updateNeighbourForOutputSignal(owner.getBlockPos(), owner.getBlockState().getBlock());
        }
    }
}
