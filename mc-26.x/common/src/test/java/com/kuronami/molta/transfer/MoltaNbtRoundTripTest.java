package com.kuronami.molta.transfer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.function.Consumer;
import com.kuronami.molta.MoltaTestBootstrap;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * NBT round-trip compatibility for the transfer layer (DESIGN_PLAN §5.1,
 * P2-4). The saved key layout must stay identical to the 1.21.1 baseline so
 * world saves survive a version hop:
 *
 * <ul>
 *   <li>{@link MoltaFluidTank}: {@code Fluid} -> {@code id} / {@code amount} /
 *       {@code components} (component patch omitted when empty).</li>
 *   <li>{@link MoltaItemInventory}: {@code Items} list of entries carrying
 *       {@code Slot} plus the {@link ItemStack} fields ({@code id} /
 *       {@code count} / {@code components}) and a {@code Size} key.</li>
 * </ul>
 *
 * <p>Both the modern {@link ValueInput} / {@link ValueOutput}
 * ({@link TagValueInput} / {@link TagValueOutput}) path and the legacy
 * {@link CompoundTag} path are exercised and must agree.</p>
 */
class MoltaNbtRoundTripTest {

    private static HolderLookup.Provider registries;

    @BeforeAll
    static void bootstrap() {
        registries = MoltaTestBootstrap.registries();
    }

    private static CompoundTag writeTag(Consumer<ValueOutput> writer) {
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        writer.accept(output);
        return output.buildResult();
    }

    private static ValueInput readTag(CompoundTag tag) {
        return TagValueInput.create(ProblemReporter.DISCARDING, registries, tag);
    }

    // ------------------------------------------------------------- fluid tank

    @Test
    void fluidTankValueRoundTripKeepsBaselineKeys() {
        MoltaFluidTank tank = new MoltaFluidTank(1000);
        tank.setFluid(new MoltaFluidStack(Fluids.WATER, 500));

        CompoundTag tag = writeTag(tank::save);

        assertTrue(tag.get("Fluid") instanceof CompoundTag, "tank NBT must use the 'Fluid' key");
        CompoundTag fluidTag = tag.getCompoundOrEmpty("Fluid");
        assertEquals("minecraft:water", fluidTag.getStringOr("id", ""));
        assertEquals(500, fluidTag.getIntOr("amount", 0));
        assertFalse(fluidTag.contains("components"), "plain fluids carry no component patch");

        MoltaFluidTank loaded = new MoltaFluidTank(1000);
        loaded.load(readTag(tag));
        assertSame(Fluids.WATER, loaded.getFluid().getFluid());
        assertEquals(500, loaded.getFluidAmount());
    }

    @Test
    void fluidTankLegacyCompoundTagMatchesValuePath() {
        MoltaFluidTank tank = new MoltaFluidTank(1000);
        tank.setFluid(new MoltaFluidStack(Fluids.LAVA.builtInRegistryHolder(), 750,
                net.minecraft.core.component.DataComponentPatch.builder()
                        .set(DataComponents.CUSTOM_NAME, Component.literal("Molta Lava"))
                        .build()));

        CompoundTag valueTag = writeTag(tank::save);
        CompoundTag legacyTag = tank.writeToNBT(registries, new CompoundTag());
        assertEquals(legacyTag, valueTag);

        CompoundTag fluidTag = valueTag.getCompoundOrEmpty("Fluid");
        assertEquals("minecraft:lava", fluidTag.getStringOr("id", ""));
        assertEquals(750, fluidTag.getIntOr("amount", 0));
        assertTrue(fluidTag.get("components") instanceof CompoundTag,
                "a component patch must round-trip under 'components'");

        MoltaFluidTank fromLegacy = new MoltaFluidTank(1000).readFromNBT(registries, legacyTag);
        assertEquals(750, fromLegacy.getFluidAmount());
        assertEquals(Component.literal("Molta Lava"),
                fromLegacy.getFluid().get(DataComponents.CUSTOM_NAME));

        MoltaFluidTank fromValue = new MoltaFluidTank(1000);
        fromValue.load(readTag(valueTag));
        assertEquals(750, fromValue.getFluidAmount());
        assertTrue(MoltaFluidStack.matches(tank.getFluid(), fromValue.getFluid()));
    }

    @Test
    void emptyFluidTankRoundTripsWithoutFluidKey() {
        MoltaFluidTank tank = new MoltaFluidTank(1000);

        CompoundTag tag = writeTag(tank::save);
        assertFalse(tag.contains("Fluid"), "empty tank omits 'Fluid' like the 1.21.1 baseline");

        MoltaFluidTank loaded = new MoltaFluidTank(1000);
        loaded.setFluid(new MoltaFluidStack(Fluids.WATER, 100));
        loaded.load(readTag(tag));
        assertTrue(loaded.isEmpty());
    }

    // ------------------------------------------------------------- inventory

    @Test
    void itemInventoryValueRoundTripKeepsBaselineKeys() {
        MoltaItemInventory inventory = new MoltaItemInventory(4);
        inventory.setStackInSlot(0, new ItemStack(Items.STONE, 5));
        ItemStack named = new ItemStack(Items.IRON_INGOT, 2);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Molta Ingot"));
        inventory.setStackInSlot(3, named);

        CompoundTag tag = writeTag(inventory::save);

        assertEquals(4, tag.getIntOr("Size", -1), "inventory NBT must carry 'Size'");
        ListTag items = tag.getListOrEmpty("Items");
        assertEquals(2, items.size(), "only non-empty slots are written");
        CompoundTag first = items.getCompoundOrEmpty(0);
        assertEquals(0, first.getIntOr("Slot", -1), "entries carry 'Slot'");
        assertEquals("minecraft:stone", first.getStringOr("id", ""));
        assertEquals(5, first.getIntOr("count", 0));
        CompoundTag second = items.getCompoundOrEmpty(1);
        assertEquals(3, second.getIntOr("Slot", -1));
        assertTrue(second.get("components") instanceof CompoundTag,
                "item components round-trip inside the slot entry");

        MoltaItemInventory loaded = new MoltaItemInventory(1);
        loaded.load(readTag(tag));
        assertEquals(4, loaded.getSlots(), "'Size' resizes the inventory on load");
        assertEquals(5, loaded.getStackInSlot(0).getCount());
        assertSame(Items.STONE, loaded.getStackInSlot(0).getItem());
        assertEquals(2, loaded.getStackInSlot(3).getCount());
        assertEquals(Component.literal("Molta Ingot"),
                loaded.getStackInSlot(3).get(DataComponents.CUSTOM_NAME));
        assertTrue(loaded.getStackInSlot(1).isEmpty());
    }

    @Test
    void itemInventoryLegacyCompoundTagMatchesValuePath() {
        MoltaItemInventory inventory = new MoltaItemInventory(3);
        inventory.setStackInSlot(1, new ItemStack(Items.DIAMOND, 7));

        CompoundTag valueTag = writeTag(inventory::save);
        CompoundTag legacyTag = inventory.serializeNBT(registries);
        // Both writers emit the same keys; the Slot width differs (byte via the
        // codec, int via putInt), so compare the values rather than the raw tags.
        assertEquals(legacyTag.getIntOr("Size", -1), valueTag.getIntOr("Size", -1));
        assertEquals(legacyTag.getListOrEmpty("Items").size(),
                valueTag.getListOrEmpty("Items").size());
        assertEquals(legacyTag.getListOrEmpty("Items").getCompoundOrEmpty(0).getIntOr("Slot", -1),
                valueTag.getListOrEmpty("Items").getCompoundOrEmpty(0).getIntOr("Slot", -1));

        MoltaItemInventory fromLegacy = new MoltaItemInventory(1);
        fromLegacy.deserializeNBT(registries, legacyTag);
        assertEquals(3, fromLegacy.getSlots());
        assertEquals(7, fromLegacy.getStackInSlot(1).getCount());
        assertSame(Items.DIAMOND, fromLegacy.getStackInSlot(1).getItem());

        // Cross-reader compatibility: the Value-written tag loads through the
        // legacy CompoundTag reader and vice versa.
        MoltaItemInventory valueTagViaLegacyReader = new MoltaItemInventory(1);
        valueTagViaLegacyReader.deserializeNBT(registries, valueTag);
        assertEquals(3, valueTagViaLegacyReader.getSlots());
        assertEquals(7, valueTagViaLegacyReader.getStackInSlot(1).getCount());

        MoltaItemInventory fromValue = new MoltaItemInventory(1);
        fromValue.load(readTag(valueTag));
        assertEquals(3, fromValue.getSlots());
        assertEquals(7, fromValue.getStackInSlot(1).getCount());
        MoltaItemInventory legacyTagViaValueReader = new MoltaItemInventory(1);
        legacyTagViaValueReader.load(readTag(legacyTag));
        assertEquals(3, legacyTagViaValueReader.getSlots());
        assertEquals(7, legacyTagViaValueReader.getStackInSlot(1).getCount());
    }
}
