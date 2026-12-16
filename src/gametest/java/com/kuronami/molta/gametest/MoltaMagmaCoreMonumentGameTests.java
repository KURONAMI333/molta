package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.block.MagmaCoreControllerBlock;
import com.kuronami.molta.registry.blockentity.MagmaCoreBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Magma Core monument: one placement unfolds the 3x3x3, the thermal model
 * reaches the 1,600 K band and forges moltanium while producing superheated
 * steam, and overheating dumps the core without breaking a block.
 */
@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaMagmaCoreMonumentGameTests {

    private static final BlockPos CORE = new BlockPos(3, 1, 3);

    private static void placeMonument(GameTestHelper helper) {
        helper.setBlock(CORE, ModBlocks.MAGMA_CORE_CONTROLLER.get());
        BlockState state = helper.getBlockState(CORE);
        ModBlocks.MAGMA_CORE_CONTROLLER.get().setPlacedBy(helper.getLevel(), helper.absolutePos(CORE),
                state, null, ItemStack.EMPTY);
    }

    private static MagmaCoreBlockEntity core(GameTestHelper helper) {
        return helper.getBlockEntity(CORE);
    }

    private static void fillCore(GameTestHelper helper, boolean coolant) {
        MagmaCoreBlockEntity core = core(helper);
        core.getSteamTank().fill(new FluidStack(ModFluids.SUPERHEATED_STEAM.get(),
                MagmaCoreBlockEntity.STEAM_CAPACITY_MB), IFluidHandler.FluidAction.EXECUTE);
        core.getFuelTank().fill(new FluidStack(ModFluids.GEOTHERMAL_FUEL.get(),
                MagmaCoreBlockEntity.FUEL_CAPACITY_MB), IFluidHandler.FluidAction.EXECUTE);
        if (coolant) {
            core.getCoolantTank().fill(new FluidStack(ModFluids.COOLANT_FLUID.get(),
                    MagmaCoreBlockEntity.COOLANT_CAPACITY_MB), IFluidHandler.FluidAction.EXECUTE);
        }
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void onePlacementUnfoldsAndBreakingCollapses(GameTestHelper helper) {
        placeMonument(helper);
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
        helper.assertTrue(parts == 26, "expected 26 proxy cells, found " + parts);
        helper.assertBlockPresent(ModBlocks.MAGMA_CORE_CONTROLLER.get(), CORE);
        helper.destroyBlock(CORE);
        helper.assertBlockNotPresent(ModBlocks.MAGMA_CORE_CONTROLLER.get(), CORE);
        for (int dy = 0; dy <= 2; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    helper.assertBlockNotPresent(ModBlocks.MACHINE_PART.get(), CORE.offset(dx, dy, dz));
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 1200)
    public static void forgeBandCreatesMoltaniumAndSuperheatedSteam(GameTestHelper helper) {
        helper.setBlock(CORE, ModBlocks.MAGMA_CORE_CONTROLLER.get());
        fillCore(helper, true);
        MagmaCoreBlockEntity core = core(helper);
        core.getInventory().setStackInSlot(0, new ItemStack(ModItems.TANTALUM_INGOT.get()));
        core.getInventory().setStackInSlot(1, new ItemStack(ModItems.PALLADIUM_INGOT.get()));
        core.getInventory().setStackInSlot(2, new ItemStack(ModItems.CINDER_GOLD_INGOT.get()));
        helper.runAfterDelay(1000, () -> {
            MagmaCoreBlockEntity finished = core(helper);
            helper.assertTrue(finished.getTemperatureK() >= 1550,
                    "temperature never reached the forge band: " + finished.getTemperatureK());
            helper.assertTrue(finished.isActive(), "core is not running in the forge band");
            helper.assertTrue(finished.getInventory().getStackInSlot(3).is(ModItems.MOLTANIUM_INGOT.get()),
                    "moltanium was not forged");
            helper.assertTrue(finished.getOutputAmount() > 0, "no superheated steam was produced");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 400)
    public static void overheatingDumpsTheCoreWithoutBreakingBlocks(GameTestHelper helper) {
        BlockPos marker = CORE.offset(1, 0, 2);
        helper.setBlock(marker, Blocks.STONE);
        helper.setBlock(CORE, ModBlocks.MAGMA_CORE_CONTROLLER.get());
        fillCore(helper, false);
        helper.runAfterDelay(200, () -> {
            MagmaCoreBlockEntity core = core(helper);
            helper.assertTrue(core.getScramCooldownTicks() > 0,
                    "core did not scram, temperature " + core.getTemperatureK());
            helper.assertBlockPresent(Blocks.STONE, marker);
            helper.assertBlockPresent(ModBlocks.MAGMA_CORE_CONTROLLER.get(), CORE);
            helper.succeed();
        });
    }
}
