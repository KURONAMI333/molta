package com.kuronami.molta.neoforge.adapter;

import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.transfer.MoltaFluidTank;
import com.kuronami.molta.transfer.MoltaItemInventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Two adapters wrapping the same delegate must share one snapshot journal:
 * NeoForge closes journals in registration order, so independent journals
 * would let the second adapter restore a post-first-adapter state on abort.
 */
class SharedJournalAbortTest {

    @BeforeAll
    static void bootstrapRegistries() {
        TestRegistryBootstrap.registries();
    }

    private static final class CountingInventory extends MoltaItemInventory {
        private int notifications;

        private CountingInventory(int size) {
            super(size);
        }

        @Override
        protected void onContentsChanged(int slot) {
            this.notifications++;
        }
    }

    @Test
    void abortWithTwoAdaptersRestoresInitialStateAndSkipsNotifications() {
        CountingInventory delegate = new CountingInventory(2);
        NeoItemHandlerAdapter first = new NeoItemHandlerAdapter(delegate);
        NeoItemHandlerAdapter second = new NeoItemHandlerAdapter(delegate);

        try (Transaction transaction = Transaction.openRoot()) {
            assertTrue(first.insert(0, ItemResource.of(new ItemStack(Items.DIRT)), 5, transaction) > 0);
            assertTrue(second.insert(1, ItemResource.of(new ItemStack(Items.GOLD_INGOT)), 3, transaction) > 0);
        }

        assertEquals(ItemStack.EMPTY, delegate.getStackInSlot(0));
        assertEquals(ItemStack.EMPTY, delegate.getStackInSlot(1));
        assertEquals(0, delegate.notifications);
    }

    @Test
    void commitWithTwoAdaptersNotifiesOnce() {
        CountingInventory delegate = new CountingInventory(2);
        NeoItemHandlerAdapter first = new NeoItemHandlerAdapter(delegate);
        NeoItemHandlerAdapter second = new NeoItemHandlerAdapter(delegate);

        try (Transaction transaction = Transaction.openRoot()) {
            first.insert(0, ItemResource.of(new ItemStack(Items.DIRT)), 5, transaction);
            second.insert(1, ItemResource.of(new ItemStack(Items.GOLD_INGOT)), 3, transaction);
            transaction.commit();
        }

        assertEquals(5, delegate.getStackInSlot(0).getCount());
        assertEquals(3, delegate.getStackInSlot(1).getCount());
        assertEquals(2, delegate.notifications);
    }

    @Test
    void smithingHammerKeepsItselfAsCraftingRemainder() {
        ItemStack hammer = new ItemStack(ModItems.SMITHING_HAMMER.get());

        ItemStackTemplate remainder = hammer.getCraftingRemainder();

        assertNotNull(remainder);
        assertEquals(hammer.getItem(), remainder.item().value());
    }

    @Test
    void emptyContainerSwapsFilledBucketForEmptyBucket() {
        MoltaFluidTank destination = new MoltaFluidTank(2000);
        ItemStack steamBucket = new ItemStack(ModItems.STEAM_BUCKET.get());

        Optional<ItemStack> emptied = NeoMoltaTransfer.INSTANCE.tryEmptyContainer(
                steamBucket, destination, 1000, null, true);

        assertTrue(emptied.isPresent());
        assertEquals(Items.BUCKET, emptied.get().getItem());
        assertEquals(1000, destination.getFluidInTank(0).getAmount());
    }
}
