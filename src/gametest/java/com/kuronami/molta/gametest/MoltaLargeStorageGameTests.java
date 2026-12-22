package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModDataComponents;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.blockentity.LargeBronzeTankBlockEntity;
import com.kuronami.molta.registry.blockentity.LargeBronzeVaultBlockEntity;
import com.kuronami.molta.registry.menu.LargeBronzeVaultMenu;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaSimpleFluidContent;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import com.kuronami.molta.transfer.MoltaItemHandler;

import java.util.UUID;

import com.kuronami.molta.transfer.MoltaTransfer;
/**
 * Large Bronze Tank and Large Bronze Vault monuments: one placement unfolds
 * the 3x3x3, the controller cell exposes the storage at every perimeter
 * proxy, the vault pages through its 540 slots and both machines collapse
 * cleanly with their contents returned.
 */
@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaLargeStorageGameTests {

    private static final BlockPos CORE = new BlockPos(3, 1, 3);

    private static void placeTank(GameTestHelper helper) {
        helper.setBlock(CORE, ModBlocks.LARGE_BRONZE_TANK.get());
        ModBlocks.LARGE_BRONZE_TANK.get().setPlacedBy(helper.getLevel(), helper.absolutePos(CORE),
                helper.getBlockState(CORE), null, ItemStack.EMPTY);
    }

    private static void placeVault(GameTestHelper helper) {
        helper.setBlock(CORE, ModBlocks.LARGE_BRONZE_VAULT.get());
        ModBlocks.LARGE_BRONZE_VAULT.get().setPlacedBy(helper.getLevel(), helper.absolutePos(CORE),
                helper.getBlockState(CORE), null, ItemStack.EMPTY);
    }

    private static int countParts(GameTestHelper helper) {
        int parts = 0;
        for (int dy = 0; dy <= 2; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0) {
                        continue;
                    }
                    if (helper.getBlockState(CORE.offset(dx, dy, dz)).is(ModBlocks.MACHINE_PART.get())) {
                        parts++;
                    }
                }
            }
        }
        return parts;
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void largeBronzeTankUnfoldsAndStoresAtPerimeter(GameTestHelper helper) {
        placeTank(helper);
        helper.assertTrue(countParts(helper) == 26, "expected 26 proxy cells, found " + countParts(helper));
        LargeBronzeTankBlockEntity tank = helper.getBlockEntity(CORE);
        int filled = tank.externalFluidHandler().fill(
                new MoltaFluidStack(Fluids.WATER, LargeBronzeTankBlockEntity.CAPACITY_MB),
                MoltaFluidHandler.FluidAction.EXECUTE);
        helper.assertValueEqual(LargeBronzeTankBlockEntity.CAPACITY_MB, filled,
                "tank did not accept its full capacity");
        helper.assertValueEqual(0,
                tank.externalFluidHandler().fill(new MoltaFluidStack(Fluids.WATER, 1000),
                        MoltaFluidHandler.FluidAction.EXECUTE),
                "tank accepted fluid beyond its capacity");

        BlockPos perimeter = CORE.offset(1, 1, 0);
        MoltaFluidHandler partHandler = MoltaTransfer.get().findBlockFluid(helper.getLevel(), helper.absolutePos(perimeter), null);
        helper.assertTrue(partHandler != null, "perimeter cell exposes no fluid handler");
        MoltaFluidStack drained = partHandler.drain(4000, MoltaFluidHandler.FluidAction.EXECUTE);
        helper.assertValueEqual(4000, drained.getAmount(), "perimeter drain did not reach the tank");
        helper.assertValueEqual(LargeBronzeTankBlockEntity.CAPACITY_MB - 4000, tank.getFluidAmount(),
                "tank amount after perimeter drain is wrong");
        helper.succeed();
    }

    /**
     * The bronze tank's refractory lining holds every fluid, including lava and
     * molten metal; only the cast-iron tank stays below 1,000 K.
     */
    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void largeBronzeTankAcceptsHotFluidsLikeLavaAndMoltenIron(GameTestHelper helper) {
        placeTank(helper);
        LargeBronzeTankBlockEntity tank = helper.getBlockEntity(CORE);
        MoltaFluidHandler handler = tank.externalFluidHandler();
        helper.assertValueEqual(1000,
                handler.fill(new MoltaFluidStack(Fluids.LAVA, 1000), MoltaFluidHandler.FluidAction.EXECUTE),
                "tank rejected lava");
        handler.drain(1000, MoltaFluidHandler.FluidAction.EXECUTE);
        helper.assertValueEqual(1000,
                handler.fill(new MoltaFluidStack(ModFluids.MOLTEN_IRON.get(), 1000), MoltaFluidHandler.FluidAction.EXECUTE),
                "tank rejected molten iron");
        handler.drain(1000, MoltaFluidHandler.FluidAction.EXECUTE);
        helper.assertValueEqual(1000,
                handler.fill(new MoltaFluidStack(ModFluids.STEAM.get(), 1000), MoltaFluidHandler.FluidAction.EXECUTE),
                "tank rejected steam");
        handler.drain(1000, MoltaFluidHandler.FluidAction.EXECUTE);
        helper.assertValueEqual(1000,
                handler.fill(new MoltaFluidStack(Fluids.WATER, 1000), MoltaFluidHandler.FluidAction.EXECUTE),
                "tank rejected water");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void largeBronzeTankBreakingACellCollapsesTheMonument(GameTestHelper helper) {
        placeTank(helper);
        helper.destroyBlock(CORE.offset(-1, 2, -1));
        for (int dy = 0; dy <= 2; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    helper.assertBlockNotPresent(ModBlocks.MACHINE_PART.get(), CORE.offset(dx, dy, dz));
                }
            }
        }
        helper.assertBlockNotPresent(ModBlocks.LARGE_BRONZE_TANK.get(), CORE);
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void largeBronzeTankKeepsItsFluidWhenMoved(GameTestHelper helper) {
        placeTank(helper);
        LargeBronzeTankBlockEntity tank = helper.getBlockEntity(CORE);
        int stored = 64_000;
        tank.externalFluidHandler().fill(new MoltaFluidStack(Fluids.WATER, stored), MoltaFluidHandler.FluidAction.EXECUTE);
        BlockPos abs = helper.absolutePos(CORE);
        helper.destroyBlock(CORE);
        ItemStack dropped = ItemStack.EMPTY;
        for (ItemEntity entity : helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                new AABB(abs).inflate(3.0))) {
            if (entity.getItem().is(ModItems.LARGE_BRONZE_TANK.get())) {
                dropped = entity.getItem().copy();
                entity.discard();
            }
        }
        helper.assertTrue(!dropped.isEmpty(), "tank controller item was not dropped");
        MoltaSimpleFluidContent saved = dropped.get(ModDataComponents.TANK_FLUID.get());
        helper.assertTrue(saved != null && saved.copy().getAmount() == stored,
                "the tank's fluid was not saved on the dropped item");
        helper.setBlock(CORE, ModBlocks.LARGE_BRONZE_TANK.get());
        ModBlocks.LARGE_BRONZE_TANK.get().setPlacedBy(helper.getLevel(), abs,
                helper.getBlockState(CORE), null, dropped);
        LargeBronzeTankBlockEntity restored = helper.getBlockEntity(CORE);
        helper.assertValueEqual(stored, restored.getFluidAmount(),
                "the tank did not restore its saved fluid on placement");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void largeBronzeVaultStoresAtPerimeterAndPages(GameTestHelper helper) {
        placeVault(helper);
        helper.assertTrue(countParts(helper) == 26, "expected 26 proxy cells, found " + countParts(helper));
        LargeBronzeVaultBlockEntity vault = helper.getBlockEntity(CORE);
        helper.assertValueEqual(LargeBronzeVaultBlockEntity.TOTAL_SLOTS, vault.externalItemHandler().getSlots(),
                "vault slot count is wrong");

        BlockPos perimeter = CORE.offset(0, 2, 1);
        MoltaItemHandler partHandler = MoltaTransfer.get().findBlockItem(helper.getLevel(), helper.absolutePos(perimeter), null);
        helper.assertTrue(partHandler != null, "perimeter cell exposes no item handler");
        ItemStack remainder = partHandler.insertItem(0, new ItemStack(Items.IRON_INGOT, 16), false);
        helper.assertTrue(remainder.isEmpty(), "perimeter insert left remainder: " + remainder);
        helper.assertTrue(vault.getUsedSlots() == 1, "vault used slots not updated: " + vault.getUsedSlots());

        // Fill every page slot and prove the 541st insert overflows.
        for (int slot = 0; slot < LargeBronzeVaultBlockEntity.TOTAL_SLOTS; slot++) {
            vault.getInventory().setStackInSlot(slot, new ItemStack(Items.STONE, 64));
        }
        ItemStack overflow = vault.externalItemHandler().insertItem(0, new ItemStack(Items.DIRT, 1), false);
        helper.assertTrue(!overflow.isEmpty(), "a full vault accepted more items");

        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(),
                new GameProfile(UUID.randomUUID(), "vault_pager"));
        LargeBronzeVaultMenu menu = new LargeBronzeVaultMenu(0, player.getInventory(), vault);
        helper.assertValueEqual(0, menu.page(), "vault did not open on page 0");
        menu.clickMenuButton(player, LargeBronzeVaultMenu.BUTTON_NEXT_PAGE);
        helper.assertValueEqual(1, menu.page(), "next-page button did not advance the page");
        menu.clickMenuButton(player, LargeBronzeVaultMenu.BUTTON_PREVIOUS_PAGE);
        helper.assertValueEqual(0, menu.page(), "previous-page button did not return the page");
        menu.clickMenuButton(player, LargeBronzeVaultMenu.BUTTON_PREVIOUS_PAGE);
        helper.assertValueEqual(0, menu.page(), "page underflowed below 0");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void largeBronzeVaultDropsEveryStackWhenBroken(GameTestHelper helper) {
        placeVault(helper);
        LargeBronzeVaultBlockEntity vault = helper.getBlockEntity(CORE);
        int inserted = 0;
        for (int slot = 0; slot < 12; slot++) {
            vault.getInventory().setStackInSlot(slot, new ItemStack(Items.GOLD_INGOT, 32));
            inserted += 32;
        }
        BlockPos abs = helper.absolutePos(CORE);
        helper.destroyBlock(CORE);
        int dropped = 0;
        for (ItemEntity entity : helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                new AABB(abs).inflate(3.0))) {
            if (entity.getItem().is(Items.GOLD_INGOT)) {
                dropped += entity.getItem().getCount();
            }
        }
        helper.assertValueEqual(inserted, dropped, "vault contents were not fully dropped on break");
        helper.succeed();
    }
}
