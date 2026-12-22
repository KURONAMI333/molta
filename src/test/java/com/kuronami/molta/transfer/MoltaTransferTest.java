package com.kuronami.molta.transfer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import io.netty.handler.codec.EncoderException;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class MoltaTransferTest {
    private static RegistryAccess registries;

    @BeforeAll
    static void bootstrap() {
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        try {
            // NeoForge marks network-synced registries at server startup; unit
            // tests run without that step, so enable syncing on the built-ins.
            java.lang.reflect.Method setSync = net.neoforged.neoforge.registries.BaseMappedRegistry.class
                    .getDeclaredMethod("setSync", boolean.class);
            setSync.setAccessible(true);
            for (net.minecraft.core.Registry<?> registry : BuiltInRegistries.REGISTRY) {
                setSync.invoke(registry, true);
            }
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
        registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
    }

    // ---------------------------------------------------------------- FluidTank

    private static class CountingTank extends MoltaFluidTank {
        int notifications;

        CountingTank(int capacity) {
            super(capacity);
        }

        CountingTank(int capacity, Predicate<MoltaFluidStack> validator) {
            super(capacity, validator);
        }

        @Override
        protected void onContentsChanged() {
            this.notifications++;
        }
    }

    @Test
    void tankFillDrainAndSimulate() {
        CountingTank tank = new CountingTank(1000);
        MoltaFluidStack water500 = new MoltaFluidStack(Fluids.WATER, 500);

        assertEquals(500, tank.fill(water500, MoltaFluidHandler.FluidAction.SIMULATE));
        assertEquals(500, tank.fill(water500, MoltaFluidHandler.FluidAction.SIMULATE));
        assertEquals(0, tank.getFluidAmount());
        assertEquals(0, tank.notifications);

        assertEquals(500, tank.fill(water500, MoltaFluidHandler.FluidAction.EXECUTE));
        assertEquals(500, tank.getFluidAmount());
        assertEquals(Fluids.WATER, tank.getFluid().getFluid());
        assertEquals(1, tank.notifications);
        assertEquals(500, tank.getSpace());

        // Same fluid and components top up to capacity.
        MoltaFluidStack water700 = new MoltaFluidStack(Fluids.WATER, 700);
        assertEquals(500, tank.fill(water700, MoltaFluidHandler.FluidAction.EXECUTE));
        assertEquals(1000, tank.getFluidAmount());
        assertEquals(0, tank.getSpace());
        assertEquals(2, tank.notifications);

        // Different fluid is rejected.
        assertEquals(0, tank.fill(new MoltaFluidStack(Fluids.LAVA, 100), MoltaFluidHandler.FluidAction.EXECUTE));
        assertEquals(1000, tank.getFluidAmount());

        // Drain simulate does not change state or notify.
        MoltaFluidStack simDrained = tank.drain(200, MoltaFluidHandler.FluidAction.SIMULATE);
        assertEquals(200, simDrained.getAmount());
        assertEquals(Fluids.WATER, simDrained.getFluid());
        assertEquals(1000, tank.getFluidAmount());
        assertEquals(2, tank.notifications);

        MoltaFluidStack drained = tank.drain(new MoltaFluidStack(Fluids.WATER, 300),
                MoltaFluidHandler.FluidAction.EXECUTE);
        assertEquals(300, drained.getAmount());
        assertEquals(700, tank.getFluidAmount());
        assertEquals(3, tank.notifications);

        // Drain with mismatched fluid returns empty.
        assertTrue(tank.drain(new MoltaFluidStack(Fluids.LAVA, 100), MoltaFluidHandler.FluidAction.EXECUTE).isEmpty());
        assertEquals(700, tank.getFluidAmount());

        // Draining more than present returns what is available.
        MoltaFluidStack rest = tank.drain(5000, MoltaFluidHandler.FluidAction.EXECUTE);
        assertEquals(700, rest.getAmount());
        assertTrue(tank.isEmpty());
        assertEquals(4, tank.notifications);
    }

    @Test
    void tankValidatorAndComponents() {
        CountingTank tank = new CountingTank(1000, stack -> stack.is(Fluids.WATER));
        assertEquals(0, tank.fill(new MoltaFluidStack(Fluids.LAVA, 100), MoltaFluidHandler.FluidAction.EXECUTE));
        assertTrue(tank.isFluidValid(0, new MoltaFluidStack(Fluids.WATER, 1)));
        assertFalse(tank.isFluidValid(0, new MoltaFluidStack(Fluids.LAVA, 1)));

        DataComponentPatch marked = DataComponentPatch.builder()
                .set(DataComponents.CUSTOM_NAME, Component.literal("Molta"))
                .build();
        MoltaFluidStack markedWater = new MoltaFluidStack(Fluids.WATER.builtInRegistryHolder(), 200, marked);
        assertEquals(200, tank.fill(markedWater, MoltaFluidHandler.FluidAction.EXECUTE));
        assertEquals(Component.literal("Molta"), tank.getFluid().get(DataComponents.CUSTOM_NAME));
        assertFalse(tank.getFluid().isComponentsPatchEmpty());

        // Same fluid but different components is a different fluid.
        MoltaFluidStack plainWater = new MoltaFluidStack(Fluids.WATER, 200);
        assertFalse(MoltaFluidStack.isSameFluidSameComponents(tank.getFluid(), plainWater));
        assertEquals(0, tank.fill(plainWater, MoltaFluidHandler.FluidAction.EXECUTE));
        assertEquals(0, tank.drain(plainWater, MoltaFluidHandler.FluidAction.EXECUTE).getAmount());
        assertTrue(MoltaFluidStack.isSameFluidSameComponents(tank.getFluid(), markedWater));
        assertTrue(MoltaFluidStack.isSameFluid(tank.getFluid(), plainWater));
        assertTrue(MoltaFluidStack.matches(tank.getFluid(), markedWater));
    }

    @Test
    void tankSnapshotRollbackRestoresWithoutNotification() {
        CountingTank tank = new CountingTank(1000);
        DataComponentPatch marked = DataComponentPatch.builder()
                .set(DataComponents.CUSTOM_NAME, Component.literal("Original"))
                .build();
        tank.fill(new MoltaFluidStack(Fluids.WATER.builtInRegistryHolder(), 400, marked), MoltaFluidHandler.FluidAction.EXECUTE);
        int before = tank.notifications;
        assertEquals(1, before);

        Object snapshot = tank.captureSnapshot();
        assertEquals(250, tank.drain(250, MoltaFluidHandler.FluidAction.EXECUTE).getAmount());
        assertEquals(150, tank.getFluidAmount());
        assertEquals(before, tank.notifications, "notifications are deferred during transaction");

        tank.restoreSnapshot(snapshot);
        assertEquals(400, tank.getFluidAmount());
        assertEquals(Component.literal("Original"), tank.getFluid().get(DataComponents.CUSTOM_NAME));
        assertEquals(before, tank.notifications, "restore must not notify");

        tank.onFinalCommit();
        assertEquals(before, tank.notifications, "aborted transaction must not notify on commit");
    }

    @Test
    void tankOnFinalCommitFlushesDeferredNotificationOnce() {
        CountingTank tank = new CountingTank(1000);
        Object snapshot = tank.captureSnapshot();
        assertNotNull(snapshot);
        assertEquals(300, tank.fill(new MoltaFluidStack(Fluids.WATER, 300), MoltaFluidHandler.FluidAction.EXECUTE));
        assertEquals(100, tank.fill(new MoltaFluidStack(Fluids.WATER, 100), MoltaFluidHandler.FluidAction.EXECUTE));
        assertEquals(0, tank.notifications);
        tank.onFinalCommit();
        assertEquals(1, tank.notifications);
        assertEquals(400, tank.getFluidAmount());

        // After commit, notifications are immediate again.
        tank.fill(new MoltaFluidStack(Fluids.WATER, 50), MoltaFluidHandler.FluidAction.EXECUTE);
        assertEquals(2, tank.notifications);
    }

    @Test
    void tankSetFluidValidatorAndNbtRoundTrip() {
        CountingTank tank = new CountingTank(2000);
        assertSame(tank, tank.setCapacity(1500));
        assertSame(tank, tank.setValidator(null));
        assertEquals(1500, tank.getCapacity());
        assertTrue(tank.isFluidValid(new MoltaFluidStack(Fluids.WATER, 100)));
        tank.setValidator(stack -> stack.getAmount() <= 1000);
        assertEquals(0, tank.fill(new MoltaFluidStack(Fluids.WATER, 1200), MoltaFluidHandler.FluidAction.EXECUTE));

        DataComponentPatch patch = DataComponentPatch.builder()
                .set(DataComponents.CUSTOM_NAME, Component.literal("TankFluid"))
                .build();
        MoltaFluidStack stored = new MoltaFluidStack(Fluids.WATER.builtInRegistryHolder(), 750, patch);
        tank.setFluid(stored);
        assertEquals(750, tank.getFluidInTank(0).getAmount());
        assertEquals(1500, tank.getTankCapacity(0));
        assertEquals(1, tank.getTanks());
        assertEquals(750, tank.getFluidAmount());

        CompoundTag tag = tank.writeToNBT(registries, new CompoundTag());
        assertTrue(tag.contains("Fluid"));
        CountingTank loaded = new CountingTank(1500);
        loaded.readFromNBT(registries, tag);
        assertEquals(750, loaded.getFluidAmount());
        assertEquals(Fluids.WATER, loaded.getFluid().getFluid());
        assertEquals(Component.literal("TankFluid"), loaded.getFluid().get(DataComponents.CUSTOM_NAME));
        assertTrue(MoltaFluidStack.matches(stored, loaded.getFluid()));

        CountingTank empty = new CountingTank(1500);
        CompoundTag emptyTag = empty.writeToNBT(registries, new CompoundTag());
        assertFalse(emptyTag.contains("Fluid"));
        assertEquals(0, emptyTag.size());
        empty.readFromNBT(registries, new CompoundTag());
        assertTrue(empty.isEmpty());
        tank.setFluid(MoltaFluidStack.EMPTY);
        assertEquals(MoltaFluidStack.EMPTY.getFluid(), tank.getFluid().getFluid());
        assertEquals(MoltaFluidStack.EMPTY, tank.getFluid());
    }

    // ----------------------------------------------------------- ItemInventory

    private static class CountingInventory extends MoltaItemInventory {
        final AtomicInteger notifications = new AtomicInteger();
        final List<Integer> slots = new ArrayList<>();
        int loads;

        CountingInventory(int size) {
            super(size);
        }

        @Override
        protected void onContentsChanged(int slot) {
            this.notifications.incrementAndGet();
            this.slots.add(slot);
        }

        @Override
        protected void onLoad() {
            this.loads++;
        }
    }

    @Test
    void inventoryInsertExtractLimitAndValidity() {
        CountingInventory inv = new CountingInventory(2);
        ItemStack stone = new ItemStack(Items.STONE, 64);

        // Simulate returns same remainder without mutating.
        assertTrue(inv.insertItem(0, stone.copy(), true).isEmpty());
        assertTrue(inv.getStackInSlot(0).isEmpty());

        assertEquals(0, inv.insertItem(0, stone.copy(), false).getCount());
        assertEquals(64, inv.getStackInSlot(0).getCount());
        assertEquals(1, inv.notifications.get());

        // Same item stacks up to slot limit (min of 99 and max stack size 64).
        ItemStack extra = new ItemStack(Items.STONE, 10);
        assertEquals(10, inv.insertItem(0, extra, false).getCount());
        assertEquals(64, inv.insertItem(0, stone.copy(), false).getCount());
        assertEquals(64, inv.getStackInSlot(0).getCount());

        // Different item does not merge.
        ItemStack dirt = new ItemStack(Items.DIRT, 3);
        assertEquals(3, inv.insertItem(0, dirt, false).getCount());

        // Extract simulate.
        ItemStack sim = inv.extractItem(0, 20, true);
        assertEquals(20, sim.getCount());
        assertEquals(64, inv.getStackInSlot(0).getCount());

        ItemStack extracted = inv.extractItem(0, 20, false);
        assertEquals(20, extracted.getCount());
        assertEquals(44, inv.getStackInSlot(0).getCount());

        ItemStack rest = inv.extractItem(0, 100, false);
        assertEquals(44, rest.getCount());
        assertTrue(inv.getStackInSlot(0).isEmpty());
        assertTrue(inv.extractItem(0, 10, false).isEmpty());
        assertTrue(inv.extractItem(0, 0, false).isEmpty());

        // isItemValid gating.
        CountingInventory filtered = new CountingInventory(1) {
            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return stack.is(Items.DIAMOND);
            }
        };
        assertEquals(1, filtered.insertItem(0, new ItemStack(Items.STONE, 1), false).getCount());
        assertTrue(filtered.getStackInSlot(0).isEmpty());
        assertEquals(0, filtered.insertItem(0, new ItemStack(Items.DIAMOND, 1), false).getCount());
        assertEquals(Item.ABSOLUTE_MAX_STACK_SIZE, filtered.getSlotLimit(0));
    }

    @Test
    void inventorySnapshotRollbackAndDeferredNotification() {
        CountingInventory inv = new CountingInventory(3);
        assertEquals(0, inv.insertItem(0, new ItemStack(Items.STONE, 10), false).getCount());
        int before = inv.notifications.get();
        assertEquals(1, before);

        Object snapshot = inv.captureSnapshot();
        inv.setStackInSlot(1, new ItemStack(Items.DIAMOND, 5));
        assertEquals(5, inv.extractItem(0, 5, false).getCount());
        assertEquals(0, inv.notifications.get() - before, "notifications deferred during transaction");

        inv.restoreSnapshot(snapshot);
        assertEquals(10, inv.getStackInSlot(0).getCount());
        assertTrue(inv.getStackInSlot(1).isEmpty());
        assertEquals(before, inv.notifications.get(), "restore must not notify");

        inv.onFinalCommit();
        assertEquals(before, inv.notifications.get(), "aborted transaction must not notify");

        // Commit path flushes one notification per changed slot.
        Object commitSnapshot = inv.captureSnapshot();
        assertNotNull(commitSnapshot);
        inv.insertItem(1, new ItemStack(Items.DIAMOND, 4), false);
        inv.insertItem(2, new ItemStack(Items.GOLD_INGOT, 2), false);
        assertEquals(before, inv.notifications.get());
        inv.onFinalCommit();
        assertEquals(before + 2, inv.notifications.get());
        assertEquals(4, inv.getStackInSlot(1).getCount());

        // Normal (non transactional) operations notify immediately.
        inv.setStackInSlot(2, ItemStack.EMPTY);
        assertEquals(before + 3, inv.notifications.get());
    }

    @Test
    void inventoryNbtMatchesNeoForgeItemStackHandlerAndResizes() {
        MoltaItemInventory inv = new MoltaItemInventory(3);
        inv.setStackInSlot(0, new ItemStack(Items.STONE, 5));
        inv.setStackInSlot(2, new ItemStack(Items.DIAMOND, 2));

        net.neoforged.neoforge.items.ItemStackHandler reference =
                new net.neoforged.neoforge.items.ItemStackHandler(3);
        reference.setStackInSlot(0, new ItemStack(Items.STONE, 5));
        reference.setStackInSlot(2, new ItemStack(Items.DIAMOND, 2));

        CompoundTag saved = inv.serializeNBT(registries);
        assertEquals(reference.serializeNBT(registries), saved);
        assertTrue(Arrays.equals(nbtBytes(saved), nbtBytes(reference.serializeNBT(registries))), "ItemStackHandler NBT bytes must match");
        assertEquals(3, saved.getInt("Size"));
        assertEquals(2, saved.getList("Items", Tag.TAG_COMPOUND).size());

        // MetalCrate-style Size key resize: loading a Size=3 tag into a 6-slot
        // inventory resizes it to 3 before reading slots.
        CountingInventory resized = new CountingInventory(6);
        resized.deserializeNBT(registries, saved);
        assertEquals(3, resized.getSlots());
        assertEquals(1, resized.loads);
        assertEquals(5, resized.getStackInSlot(0).getCount());
        assertEquals(2, resized.getStackInSlot(2).getCount());
        assertEquals(0, resized.notifications.get());

        // Loading a Size=6 tag into a 1-slot inventory grows it and keeps slot 5.
        CountingInventory small = new CountingInventory(1);
        CompoundTag bigger = new CompoundTag();
        bigger.putInt("Size", 6);
        ListTag items = new ListTag();
        CompoundTag entry = new CompoundTag();
        entry.putInt("Slot", 5);
        items.add(new ItemStack(Items.GOLD_INGOT, 7).save(registries, entry));
        bigger.put("Items", items);
        small.deserializeNBT(registries, bigger);
        assertEquals(6, small.getSlots());
        assertEquals(7, small.getStackInSlot(5).getCount());

        // A missing Size key keeps the current slot count.
        CompoundTag noSize = new CompoundTag();
        noSize.put("Items", new ListTag());
        CountingInventory keeps = new CountingInventory(4);
        keeps.deserializeNBT(registries, noSize);
        assertEquals(4, keeps.getSlots());

        // Out-of-range slot indices are ignored.
        CompoundTag outOfRange = bigger.copy();
        ListTag list = new ListTag();
        CompoundTag bad = new CompoundTag();
        bad.putInt("Slot", 99);
        list.add(new ItemStack(Items.STONE, 1).save(registries, bad));
        outOfRange.put("Items", list);
        outOfRange.putInt("Size", 2);
        CountingInventory clamped = new CountingInventory(5);
        clamped.deserializeNBT(registries, outOfRange);
        assertEquals(2, clamped.getSlots());
        assertTrue(clamped.getStackInSlot(0).isEmpty());
    }

    @Test
    void inventorySetSizeAndOnLoadAndInvalidSlot() {
        CountingInventory inv = new CountingInventory(2);
        inv.setSize(4);
        assertEquals(4, inv.getSlots());
        assertThrows(RuntimeException.class, () -> inv.getStackInSlot(4));
        assertThrows(RuntimeException.class, () -> inv.getStackInSlot(-1));

        CompoundTag tag = new CompoundTag();
        tag.putInt("Size", 1);
        inv.deserializeNBT(registries, tag);
        assertEquals(1, inv.loads);
        assertEquals(1, inv.getSlots());

        MoltaItemInventory fromList = new MoltaItemInventory(
                net.minecraft.core.NonNullList.of(ItemStack.EMPTY, ItemStack.EMPTY, new ItemStack(Items.STONE, 2)));
        assertEquals(2, fromList.getSlots());
        assertEquals(2, fromList.getStackInSlot(1).getCount());
        MoltaItemInventory defaulted = new MoltaItemInventory();
        assertEquals(1, defaulted.getSlots());
    }

    // ---------------------------------------------------------------- MoltaSlot

    @Test
    void slotContract() {
        MoltaItemInventory inv = new MoltaItemInventory(2);
        MoltaSlot slot = new MoltaSlot(inv, 0, 10, 20);
        MoltaSlot sameInventory = new MoltaSlot(inv, 1, 0, 0);
        MoltaSlot otherInventory = new MoltaSlot(new MoltaItemInventory(1), 0, 0, 0);

        assertFalse(slot.mayPlace(ItemStack.EMPTY));
        assertTrue(slot.mayPlace(new ItemStack(Items.STONE, 1)));
        assertTrue(slot.getItem().isEmpty());

        slot.set(new ItemStack(Items.STONE, 12));
        assertEquals(12, slot.getItem().getCount());
        assertEquals(12, inv.getStackInSlot(0).getCount());
        assertTrue(slot.mayPickup(null));
        assertEquals(Item.ABSOLUTE_MAX_STACK_SIZE, slot.getMaxStackSize());
        assertEquals(64, slot.getMaxStackSize(new ItemStack(Items.STONE, 16)));
        assertEquals(16, slot.getMaxStackSize(new ItemStack(Items.ENDER_PEARL, 1)));

        assertEquals(5, slot.remove(5).getCount());
        assertEquals(7, slot.getItem().getCount());
        assertTrue(slot.isSameInventory(sameInventory));
        assertFalse(slot.isSameInventory(otherInventory));
        assertFalse(slot.isSameInventory(new Slot(new SimpleContainer(1), 0, 0, 0)));
        assertSame(inv, slot.getItemHandler());

        slot.initialize(new ItemStack(Items.GOLD_INGOT, 3));
        assertEquals(3, inv.getStackInSlot(0).getCount());

        MoltaItemHandler nonModifiable = new MoltaItemHandler() {
            @Override
            public int getSlots() {
                return 1;
            }

            @Override
            public ItemStack getStackInSlot(int index) {
                return ItemStack.EMPTY;
            }

            @Override
            public ItemStack insertItem(int index, ItemStack stack, boolean simulate) {
                return stack;
            }

            @Override
            public ItemStack extractItem(int index, int amount, boolean simulate) {
                return ItemStack.EMPTY;
            }

            @Override
            public int getSlotLimit(int index) {
                return 64;
            }

            @Override
            public boolean isItemValid(int index, ItemStack stack) {
                return true;
            }
        };
        MoltaSlot readOnly = new MoltaSlot(nonModifiable, 0, 0, 0);
        assertFalse(readOnly.mayPickup(null));
        assertThrows(UnsupportedOperationException.class, () -> readOnly.set(new ItemStack(Items.STONE, 1)));
    }

    // ------------------------------------------------------------ MoltaTransfer

    @Test
    void transferInsertItemStackedAndHelpers() {
        MoltaItemInventory inv = new MoltaItemInventory(3);
        inv.setStackInSlot(1, new ItemStack(Items.STONE, 50));

        ItemStack remainder = MoltaTransfer.insertItemStacked(inv, new ItemStack(Items.STONE, 30), true);
        assertTrue(remainder.isEmpty());
        assertEquals(50, inv.getStackInSlot(1).getCount());
        assertTrue(inv.getStackInSlot(0).isEmpty());

        remainder = MoltaTransfer.insertItemStacked(inv, new ItemStack(Items.STONE, 30), false);
        assertTrue(remainder.isEmpty());
        assertEquals(64, inv.getStackInSlot(1).getCount());
        assertEquals(16, inv.getStackInSlot(0).getCount());

        assertTrue(MoltaTransfer.canItemStacksStack(new ItemStack(Items.STONE, 1), new ItemStack(Items.STONE, 5)));
        assertFalse(MoltaTransfer.canItemStacksStack(new ItemStack(Items.STONE, 1), new ItemStack(Items.DIRT, 1)));
        assertFalse(MoltaTransfer.canItemStacksStack(ItemStack.EMPTY, ItemStack.EMPTY));

        // Non-stackable items fill an empty slot, or remain when every slot is full.
        inv.setStackInSlot(2, new ItemStack(Items.DIRT, 64));
        ItemStack swordRemainder = MoltaTransfer.insertItemStacked(inv, new ItemStack(Items.IRON_SWORD, 1), true);
        assertEquals(1, swordRemainder.getCount());
        inv.setStackInSlot(2, ItemStack.EMPTY);
        assertTrue(MoltaTransfer.insertItemStacked(inv, new ItemStack(Items.IRON_SWORD, 1), true).isEmpty());
        assertTrue(MoltaTransfer.insertItemStacked(inv, ItemStack.EMPTY, false).isEmpty());

        MoltaTransfer.init(com.kuronami.molta.neoforge.adapter.NeoMoltaTransfer.INSTANCE);
        assertSame(com.kuronami.molta.neoforge.adapter.NeoMoltaTransfer.INSTANCE, MoltaTransfer.get());
        assertThrows(IllegalArgumentException.class, () -> MoltaTransfer.init(null));
    }

    // --------------------------------------------------------------- FluidUnits

    @Test
    void fluidUnitsConversion() {
        assertEquals(81L, FluidUnits.DROPLETS_PER_MB);
        assertEquals(81L, FluidUnits.mbToDroplets(1));
        assertEquals(81_000L, FluidUnits.mbToDroplets(1000));
        assertEquals(333, FluidUnits.dropletsToMbFloor(27_000L));
        assertEquals(27_000L, FluidUnits.mbToDroplets(333) + 27L);
        assertEquals(0, FluidUnits.dropletsToMbFloor(80L));
        assertEquals(1, FluidUnits.dropletsToMbFloor(81L));
        assertEquals(123, FluidUnits.dropletsToMbFloor(81L * 123 + 80));
        assertEquals(0, FluidUnits.dropletsToMbFloor(0L));
        assertEquals(0, FluidUnits.dropletsToMbFloor(-81L));
    }

    // ------------------------------------------------------------ MoltaFluidStack

    private static byte[] nbtBytes(CompoundTag tag) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            NbtIo.write(tag, new DataOutputStream(out));
            return out.toByteArray();
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static <T> byte[] encodeBytes(StreamCodec<RegistryFriendlyByteBuf, T> codec, T value) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
        try {
            codec.encode(buf, value);
            byte[] bytes = new byte[buf.readableBytes()];
            buf.readBytes(bytes);
            return bytes;
        } finally {
            buf.release();
        }
    }

    private static <T> T decodeBytes(StreamCodec<RegistryFriendlyByteBuf, T> codec, byte[] bytes) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(bytes), registries);
        try {
            return codec.decode(buf);
        } finally {
            buf.release();
        }
    }

    @Test
    void fluidStackJsonNbtAndStreamMatchNeoForge() {
        DataComponentPatch marked = DataComponentPatch.builder()
                .set(DataComponents.CUSTOM_NAME, Component.literal("Molta"))
                .build();

        MoltaFluidStack[] moltaStacks = {
                new MoltaFluidStack(Fluids.WATER, 1000),
                new MoltaFluidStack(Fluids.LAVA.builtInRegistryHolder(), 250, marked),
                MoltaFluidStack.EMPTY
        };
        net.neoforged.neoforge.fluids.FluidStack[] neoStacks = {
                new net.neoforged.neoforge.fluids.FluidStack(Fluids.WATER, 1000),
                new net.neoforged.neoforge.fluids.FluidStack(Fluids.LAVA.builtInRegistryHolder(), 250, marked),
                net.neoforged.neoforge.fluids.FluidStack.EMPTY
        };

        for (int i = 0; i < moltaStacks.length; i++) {
            MoltaFluidStack m = moltaStacks[i];
            net.neoforged.neoforge.fluids.FluidStack n = neoStacks[i];

            // Optional JSON codec: empty stacks encode as {}.
            JsonElement mJson = MoltaFluidStack.OPTIONAL_CODEC.encodeStart(JsonOps.INSTANCE, m)
                    .getOrThrow(msg -> new IllegalStateException(msg));
            JsonElement nJson = net.neoforged.neoforge.fluids.FluidStack.OPTIONAL_CODEC
                    .encodeStart(JsonOps.INSTANCE, n).getOrThrow(msg -> new IllegalStateException(msg));
            assertEquals(nJson, mJson);
            MoltaFluidStack parsedOptional = MoltaFluidStack.OPTIONAL_CODEC
                    .parse(JsonOps.INSTANCE, mJson).getOrThrow(msg -> new IllegalStateException(msg));
            assertTrue(MoltaFluidStack.matches(m, parsedOptional));
            assertEquals(m.isEmpty(), parsedOptional.isEmpty());
            if (m.isEmpty()) {
                assertEquals("{}", mJson.toString());
            } else {
                JsonElement mRequired = MoltaFluidStack.CODEC.encodeStart(JsonOps.INSTANCE, m)
                        .getOrThrow(msg -> new IllegalStateException(msg));
                JsonElement nRequired = net.neoforged.neoforge.fluids.FluidStack.CODEC
                        .encodeStart(JsonOps.INSTANCE, n).getOrThrow(msg -> new IllegalStateException(msg));
                assertEquals(nRequired, mRequired);
                MoltaFluidStack parsedRequired = MoltaFluidStack.CODEC
                        .parse(JsonOps.INSTANCE, mRequired).getOrThrow(msg -> new IllegalStateException(msg));
                assertTrue(MoltaFluidStack.matches(m, parsedRequired));
            }

            // Optional NBT save matches and empty saves to an empty tag.
            Tag mTag = m.saveOptional(registries);
            Tag nTag = n.saveOptional(registries);
            assertEquals(nTag, mTag);
            assertTrue(Arrays.equals(nbtBytes((CompoundTag) nTag), nbtBytes((CompoundTag) mTag)), "NBT bytes must match");
            if (m.isEmpty()) {
                assertTrue(((CompoundTag) mTag).isEmpty());
                assertTrue(MoltaFluidStack.parseOptional(registries, new CompoundTag()).isEmpty());
                assertThrows(IllegalStateException.class, () -> m.save(registries));
            } else {
                assertEquals(n.save(registries), m.save(registries));
                MoltaFluidStack parsed = MoltaFluidStack.parse(registries, mTag).orElseThrow();
                assertTrue(MoltaFluidStack.matches(m, parsed));
                assertTrue(MoltaFluidStack.matches(m, MoltaFluidStack.parseOptional(registries, (CompoundTag) mTag)));
                CompoundTag prefix = new CompoundTag();
                prefix.putString("keep", "me");
                Tag savedToPrefix = m.save(registries, prefix);
                assertSame(prefix, savedToPrefix);
                assertEquals("me", prefix.getString("keep"));
                CompoundTag stripped = prefix.copy();
                stripped.remove("keep");
                assertEquals(mTag, stripped);
            }

            // Stream codec bytes match NeoForge byte for byte.
            byte[] mBytes = encodeBytes(MoltaFluidStack.OPTIONAL_STREAM_CODEC, m);
            byte[] nBytes = encodeBytes(net.neoforged.neoforge.fluids.FluidStack.OPTIONAL_STREAM_CODEC, n);
            assertTrue(Arrays.equals(nBytes, mBytes));
            MoltaFluidStack decoded = decodeBytes(MoltaFluidStack.OPTIONAL_STREAM_CODEC, mBytes);
            assertTrue(MoltaFluidStack.matches(m, decoded));
            assertEquals(m.get(DataComponents.CUSTOM_NAME), decoded.get(DataComponents.CUSTOM_NAME));

            if (m.isEmpty()) {
                assertThrows(EncoderException.class, () -> encodeBytes(MoltaFluidStack.STREAM_CODEC, m));
                RegistryFriendlyByteBuf emptyBuf = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
                try {
                    emptyBuf.writeVarInt(0);
                    assertThrows(DecoderException.class, () -> MoltaFluidStack.STREAM_CODEC.decode(emptyBuf));
                } finally {
                    emptyBuf.release();
                }
            } else {
                byte[] mRequiredBytes = encodeBytes(MoltaFluidStack.STREAM_CODEC, m);
                byte[] nRequiredBytes = encodeBytes(net.neoforged.neoforge.fluids.FluidStack.STREAM_CODEC, n);
                assertTrue(Arrays.equals(nRequiredBytes, mRequiredBytes));
                MoltaFluidStack decoded2 = decodeBytes(MoltaFluidStack.STREAM_CODEC, mRequiredBytes);
                assertTrue(MoltaFluidStack.matches(m, decoded2));
            }
        }

        // Empty fluid id is rejected by the non-empty codec.
        JsonElement emptyFluidJson = new com.google.gson.JsonParser()
                .parse("{\"id\":\"minecraft:empty\",\"amount\":1}");
        assertTrue(MoltaFluidStack.CODEC.parse(JsonOps.INSTANCE, emptyFluidJson).error().isPresent());
        JsonElement zeroAmount = new com.google.gson.JsonParser()
                .parse("{\"id\":\"minecraft:water\",\"amount\":0}");
        assertTrue(MoltaFluidStack.CODEC.parse(JsonOps.INSTANCE, zeroAmount).error().isPresent());
    }

    @Test
    void fluidStackMutableOperationsAndComponents() {
        DataComponentPatch patch = DataComponentPatch.builder()
                .set(DataComponents.CUSTOM_NAME, Component.literal("X"))
                .build();
        MoltaFluidStack stack = new MoltaFluidStack(Fluids.WATER.builtInRegistryHolder(), 100, patch);
        assertEquals(100, stack.getAmount());
        assertEquals(Component.literal("X"), stack.get(DataComponents.CUSTOM_NAME));
        assertFalse(stack.isComponentsPatchEmpty());

        stack.grow(50);
        assertEquals(150, stack.getAmount());
        stack.shrink(30);
        assertEquals(120, stack.getAmount());
        stack.limitSize(100);
        assertEquals(100, stack.getAmount());
        stack.limitSize(200);
        assertEquals(100, stack.getAmount());

        MoltaFluidStack split = stack.split(40);
        assertEquals(40, split.getAmount());
        assertEquals(60, stack.getAmount());
        assertEquals(Component.literal("X"), split.get(DataComponents.CUSTOM_NAME));

        MoltaFluidStack cleared = stack.copyAndClear();
        assertEquals(60, cleared.getAmount());
        assertTrue(stack.isEmpty());
        assertTrue(stack.getComponentsPatch().isEmpty());
        assertTrue(stack.isComponentsPatchEmpty());

        MoltaFluidStack copy = cleared.copy();
        copy.setAmount(10);
        assertEquals(60, cleared.getAmount());
        assertEquals(10, copy.getAmount());
        assertEquals(999, copy.copyWithAmount(999).getAmount());
        assertEquals(10, copy.getAmount());

        MoltaFluidStack a = new MoltaFluidStack(Fluids.WATER, 10);
        MoltaFluidStack b = new MoltaFluidStack(Fluids.WATER, 10);
        assertTrue(MoltaFluidStack.matches(a, b));
        assertTrue(a.isFluidStackIdentical(b));
        assertEquals(MoltaFluidStack.hashFluidAndComponents(a), MoltaFluidStack.hashFluidAndComponents(b));
        assertEquals(0, MoltaFluidStack.hashFluidAndComponents(null));
        assertTrue(a.isFluidEqual(new MoltaFluidStack(Fluids.WATER, 99)));

        MoltaFluidStack mutated = new MoltaFluidStack(Fluids.WATER, 5);
        assertNull(mutated.set(DataComponents.CUSTOM_NAME, Component.literal("Y")));
        assertEquals(Component.literal("Y"), mutated.remove(DataComponents.CUSTOM_NAME));
        assertTrue(mutated.isComponentsPatchEmpty());
        mutated.applyComponents(patch);
        assertEquals(Component.literal("X"), mutated.get(DataComponents.CUSTOM_NAME));
        // setAll only adds supplied entries; it does not clear existing ones.
        mutated.applyComponents(DataComponentMap.EMPTY);
        assertEquals(Component.literal("X"), mutated.get(DataComponents.CUSTOM_NAME));

        MoltaFluidStack empty = MoltaFluidStack.EMPTY.copy();
        assertSame(MoltaFluidStack.EMPTY, empty);
        assertSame(MoltaFluidStack.EMPTY, MoltaFluidStack.EMPTY.copyWithAmount(5));
        assertSame(MoltaFluidStack.EMPTY, MoltaFluidStack.EMPTY.split(5));
        assertTrue(MoltaFluidStack.EMPTY.saveOptional(registries) instanceof CompoundTag);
    }

    @Test
    void simpleFluidContentMatchesNeoForge() {
        DataComponentPatch patch = DataComponentPatch.builder()
                .set(DataComponents.CUSTOM_NAME, Component.literal("Pot"))
                .build();

        MoltaSimpleFluidContent[] moltaContents = {
                MoltaSimpleFluidContent.EMPTY,
                MoltaSimpleFluidContent.copyOf(new MoltaFluidStack(Fluids.WATER.builtInRegistryHolder(), 333, patch))
        };
        net.neoforged.neoforge.fluids.SimpleFluidContent[] neoContents = {
                net.neoforged.neoforge.fluids.SimpleFluidContent.EMPTY,
                net.neoforged.neoforge.fluids.SimpleFluidContent.copyOf(
                        new net.neoforged.neoforge.fluids.FluidStack(Fluids.WATER.builtInRegistryHolder(), 333, patch))
        };

        for (int i = 0; i < moltaContents.length; i++) {
            MoltaSimpleFluidContent m = moltaContents[i];
            net.neoforged.neoforge.fluids.SimpleFluidContent n = neoContents[i];

            JsonElement mJson = MoltaSimpleFluidContent.CODEC.encodeStart(JsonOps.INSTANCE, m)
                    .getOrThrow(msg -> new IllegalStateException(msg));
            JsonElement nJson = net.neoforged.neoforge.fluids.SimpleFluidContent.CODEC
                    .encodeStart(JsonOps.INSTANCE, n).getOrThrow(msg -> new IllegalStateException(msg));
            assertEquals(nJson, mJson);
            MoltaSimpleFluidContent parsed = MoltaSimpleFluidContent.CODEC
                    .parse(JsonOps.INSTANCE, mJson).getOrThrow(msg -> new IllegalStateException(msg));
            assertEquals(m, parsed);
            assertEquals(m.getAmount(), parsed.getAmount());
            assertEquals(m.getFluid(), parsed.getFluid());
            assertEquals(m.isEmpty(), parsed.isEmpty());

            Tag mNbt = MoltaSimpleFluidContent.CODEC
                    .encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, m)
                    .getOrThrow(msg -> new IllegalStateException(msg));
            Tag nNbt = net.neoforged.neoforge.fluids.SimpleFluidContent.CODEC
                    .encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, n)
                    .getOrThrow(msg -> new IllegalStateException(msg));
            assertEquals(nNbt, mNbt);
            assertTrue(Arrays.equals(nbtBytes((CompoundTag) nNbt), nbtBytes((CompoundTag) mNbt)));

            byte[] mBytes = encodeBytes(MoltaSimpleFluidContent.STREAM_CODEC, m);
            byte[] nBytes = encodeBytes(net.neoforged.neoforge.fluids.SimpleFluidContent.STREAM_CODEC, n);
            assertTrue(Arrays.equals(nBytes, mBytes));
        }

        MoltaSimpleFluidContent content = MoltaSimpleFluidContent.copyOf(
                new MoltaFluidStack(Fluids.WATER.builtInRegistryHolder(), 333, patch));
        assertTrue(content.matches(new MoltaFluidStack(Fluids.WATER.builtInRegistryHolder(), 333, patch)));
        assertFalse(content.matches(new MoltaFluidStack(Fluids.WATER, 333)));
        assertTrue(content.isSameFluid(new MoltaFluidStack(Fluids.WATER, 333)));
        assertFalse(content.isSameFluidSameComponents(new MoltaFluidStack(Fluids.WATER, 333)));
        assertTrue(content.getComponents().has(DataComponents.CUSTOM_NAME));
        assertTrue(content.isSameFluidSameComponents(content));
        assertEquals(content.hashCode(), MoltaSimpleFluidContent.copyOf(
                new MoltaFluidStack(Fluids.WATER.builtInRegistryHolder(), 333, patch)).hashCode());
        MoltaFluidStack copied = content.copy();
        copied.setAmount(1);
        assertEquals(333, content.getAmount());
        assertSame(MoltaSimpleFluidContent.EMPTY, MoltaSimpleFluidContent.copyOf(MoltaFluidStack.EMPTY));
        assertTrue(content.is(Fluids.WATER));
        assertTrue(content.is(holder -> holder.value() == Fluids.WATER));
        assertTrue(content.is(Fluids.WATER.builtInRegistryHolder()));
        MoltaSimpleFluidContent parsedEmpty = MoltaSimpleFluidContent.CODEC
                .parse(JsonOps.INSTANCE, new com.google.gson.JsonParser().parse("{}"))
                .getOrThrow(msg -> new IllegalStateException(msg));
        assertTrue(parsedEmpty.isEmpty());
        assertEquals(MoltaSimpleFluidContent.EMPTY, parsedEmpty);
    }
}
