package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.logic.MagmaCoreThermalLogic;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.block.AbstractPipeBlock;
import com.kuronami.molta.registry.block.PipeConnection;
import com.kuronami.molta.registry.blockentity.FluidPipeBlockEntity;
import com.kuronami.molta.registry.blockentity.MagmaCoreBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Magma Core monument: one placement unfolds the 3x3x3, water + geothermal
 * fuel + coolant drive the 1,600 K band, the core forges moltanium while
 * producing superheated steam into its output tank and neighbouring pipes,
 * and without coolant overheating dumps the core without breaking a block.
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

    /** A pipe whose face towards the machine accepts fluid (a fresh pipe has no open faces). */
    private static BlockState pipeFacing(Direction side) {
        BlockState state = ModBlocks.CAST_IRON_FLUID_PIPE.get().defaultBlockState();
        return AbstractPipeBlock.withComputedShape(
                state.setValue(AbstractPipeBlock.property(side), PipeConnection.NORMAL));
    }

    private static void fillCore(GameTestHelper helper, boolean coolant) {
        MagmaCoreBlockEntity core = core(helper);
        core.getWaterTank().fill(new FluidStack(Fluids.WATER, MagmaCoreBlockEntity.WATER_CAPACITY_MB),
                IFluidHandler.FluidAction.EXECUTE);
        core.getFuelTank().fill(new FluidStack(ModFluids.GEOTHERMAL_FUEL.get(),
                MagmaCoreBlockEntity.FUEL_CAPACITY_MB), IFluidHandler.FluidAction.EXECUTE);
        if (coolant) {
            core.getCoolantTank().fill(new FluidStack(ModFluids.COOLANT_FLUID.get(),
                    MagmaCoreBlockEntity.COOLANT_CAPACITY_MB), IFluidHandler.FluidAction.EXECUTE);
        }
    }

    /** Refills the supply tanks every 80 ticks: one full tank lasts 125 ticks of firing. */
    private static void keepSupplied(GameTestHelper helper, boolean coolant, int refills) {
        if (refills <= 0) {
            return;
        }
        helper.runAfterDelay(80, () -> {
            fillCore(helper, coolant);
            keepSupplied(helper, coolant, refills - 1);
        });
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
        keepSupplied(helper, true, 12);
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

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 300)
    public static void magmaCoreMakesNoSteamWithoutWater(GameTestHelper helper) {
        helper.setBlock(CORE, ModBlocks.MAGMA_CORE_CONTROLLER.get());
        MagmaCoreBlockEntity core = core(helper);
        core.getFuelTank().fill(new FluidStack(ModFluids.GEOTHERMAL_FUEL.get(),
                MagmaCoreBlockEntity.FUEL_CAPACITY_MB), IFluidHandler.FluidAction.EXECUTE);
        core.getCoolantTank().fill(new FluidStack(ModFluids.COOLANT_FLUID.get(),
                MagmaCoreBlockEntity.COOLANT_CAPACITY_MB), IFluidHandler.FluidAction.EXECUTE);
        helper.runAfterDelay(200, () -> {
            MagmaCoreBlockEntity finished = core(helper);
            helper.assertValueEqual(0, finished.getOutputAmount(),
                    "core produced superheated steam with an empty water tank");
            helper.assertTrue(finished.getTemperatureK() < MagmaCoreThermalLogic.BAND_MIN_K,
                    "core reached the forge band without water: " + finished.getTemperatureK());
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void magmaCorePushesSuperheatedSteamToSideAndTopPipes(GameTestHelper helper) {
        placeMonument(helper);
        BlockPos sidePipe = CORE.offset(2, 1, 0);
        BlockPos topPipe = CORE.offset(0, 3, 0);
        helper.setBlock(sidePipe, pipeFacing(Direction.WEST));
        helper.setBlock(topPipe, pipeFacing(Direction.DOWN));
        core(helper).getOutputTank().fill(new FluidStack(ModFluids.SUPERHEATED_STEAM.get(),
                MagmaCoreBlockEntity.OUTPUT_CAPACITY_MB), IFluidHandler.FluidAction.EXECUTE);
        helper.runAfterDelay(100, () -> {
            FluidPipeBlockEntity side = helper.getBlockEntity(sidePipe);
            FluidPipeBlockEntity top = helper.getBlockEntity(topPipe);
            helper.assertTrue(side.getFluidAmount() > 0, "side pipe received no superheated steam");
            helper.assertTrue(top.getFluidAmount() > 0, "top pipe received no superheated steam");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 400)
    public static void overheatingDumpsTheCoreWithoutBreakingBlocks(GameTestHelper helper) {
        BlockPos marker = CORE.offset(1, 0, 2);
        helper.setBlock(marker, Blocks.STONE);
        helper.setBlock(CORE, ModBlocks.MAGMA_CORE_CONTROLLER.get());
        fillCore(helper, false);
        keepSupplied(helper, false, 4);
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
