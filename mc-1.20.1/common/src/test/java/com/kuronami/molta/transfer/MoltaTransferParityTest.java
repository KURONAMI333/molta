package com.kuronami.molta.transfer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Parity contract between {@link MoltaItemInventory} and {@link MoltaFluidTank}
 * transaction snapshots: nested capture/restore must restore the outer
 * transaction depth and pending slot set, and only the outer transaction's
 * commit may flush slot notifications.
 */
class MoltaTransferParityTest {

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static final class CountingItemInventory extends MoltaItemInventory {
        int notifications;

        CountingItemInventory(int capacity) {
            super(capacity);
        }

        @Override
        protected void onContentsChanged(int slot) {
            notifications++;
        }
    }

    @Test
    void itemInventoryNestedAbortRestoresOuterTransactionState() {
        CountingItemInventory inv = new CountingItemInventory(4);
        inv.insertItem(0, new ItemStack(Items.STONE, 10), false);
        assertEquals(1, inv.notifications);

        // Outer transaction T1.
        Object outer = inv.captureSnapshot();
        inv.setStackInSlot(1, new ItemStack(Items.DIAMOND, 5));
        assertEquals(1, inv.notifications, "outer transaction must defer notifications");

        // Inner transaction T2.
        Object inner = inv.captureSnapshot();
        inv.setStackInSlot(2, new ItemStack(Items.GOLD_INGOT, 2));
        assertEquals(1, inv.notifications, "inner transaction must defer notifications");

        // Inner abort restores the T1 state (slot 1 diamond survives, slot 2 gold does not).
        inv.restoreSnapshot(inner);
        assertEquals(10, inv.getStackInSlot(0).getCount());
        assertEquals(5, inv.getStackInSlot(1).getCount());
        assertEquals(0, inv.getStackInSlot(2).getCount());
        assertEquals(1, inv.notifications, "inner abort must fire no notifications");

        // Outer commit after inner abort must still fire ONLY the outer pending slot (slot 1).
        inv.onFinalCommit();
        assertEquals(2, inv.notifications, "outer commit after inner abort must notify outer changed slot once");
        assertEquals(10, inv.getStackInSlot(0).getCount());
        assertEquals(5, inv.getStackInSlot(1).getCount());
        assertEquals(0, inv.getStackInSlot(2).getCount());

        // Reset slot 1 and verify outer abort restores the pre-T1 state cleanly.
        inv.setStackInSlot(1, ItemStack.EMPTY);
        assertEquals(3, inv.notifications);
        Object outer2 = inv.captureSnapshot();
        inv.setStackInSlot(1, new ItemStack(Items.DIAMOND, 5));
        Object inner2 = inv.captureSnapshot();
        inv.setStackInSlot(2, new ItemStack(Items.GOLD_INGOT, 2));
        inv.restoreSnapshot(inner2);
        inv.restoreSnapshot(outer2);
        assertEquals(10, inv.getStackInSlot(0).getCount());
        assertEquals(0, inv.getStackInSlot(1).getCount());
        assertEquals(0, inv.getStackInSlot(2).getCount());
        assertEquals(3, inv.notifications, "outer abort must fire no notifications");

        // Commit path: only outer transaction changes notify, once per slot.
        Object committed = inv.captureSnapshot();
        inv.setStackInSlot(1, new ItemStack(Items.DIAMOND, 5));
        inv.setStackInSlot(2, new ItemStack(Items.GOLD_INGOT, 2));
        assertEquals(3, inv.notifications, "mutations inside commit transaction must defer notifications");
        inv.onFinalCommit();
        assertEquals(5, inv.notifications, "onFinalCommit must flush one notification per changed slot");
        assertEquals(10, inv.getStackInSlot(0).getCount());
        assertEquals(5, inv.getStackInSlot(1).getCount());
        assertEquals(2, inv.getStackInSlot(2).getCount());
        assertNotNull(committed);
        assertNotNull(outer);
    }

    @Test
    void itemInventorySnapshotRoundTripPreservesSlotStacks() {
        CountingItemInventory inv = new CountingItemInventory(3);
        inv.insertItem(0, new ItemStack(Items.STONE, 10), false);
        inv.insertItem(1, new ItemStack(Items.DIAMOND, 5), false);
        Object snapshot = inv.captureSnapshot();
        inv.setStackInSlot(0, ItemStack.EMPTY);
        inv.setStackInSlot(1, ItemStack.EMPTY);
        inv.restoreSnapshot(snapshot);
        assertEquals(10, inv.getStackInSlot(0).getCount());
        assertEquals(5, inv.getStackInSlot(1).getCount());
        assertEquals(2, inv.notifications, "restore must not notify");
    }
}
