package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.logic.MagmaCoreThermalLogic;
import com.kuronami.molta.machine.GeoVoxelShapeLoader;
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
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;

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

    /** Same 24 geo-rendered machines the client outlines on highlight. */
    private static final List<String> GEO_MACHINES = List.of(
            "steam_boiler", "magma_boiler", "steam_crusher", "steam_roller", "steam_furnace",
            "crucible_melter", "alloy_mixer", "casting_stamper", "ore_washer",
            "steam_saw", "steam_pump", "distillation_alembic", "quenching_bath",
            "subterranean_bore", "anchor_core", "subterranean_relay", "great_forge_press",
            "large_bronze_tank", "large_bronze_vault", "magma_core_controller",
            "pressure_drum", "steam_charging_stand", "steam_crafter", "steam_drone_port");

    @SuppressWarnings("unchecked")
    private static void clearGeoShapeCache() {
        try {
            Field field = GeoVoxelShapeLoader.class.getDeclaredField("GEO_SHAPES");
            field.setAccessible(true);
            ((Map<String, VoxelShape>) field.get(null)).clear();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("failed to clear GEO_SHAPES cache", e);
        }
    }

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
        core.getWaterTank().fill(new MoltaFluidStack(Fluids.WATER, MagmaCoreBlockEntity.WATER_CAPACITY_MB),
                MoltaFluidHandler.FluidAction.EXECUTE);
        core.getFuelTank().fill(new MoltaFluidStack(ModFluids.GEOTHERMAL_FUEL.get(),
                MagmaCoreBlockEntity.FUEL_CAPACITY_MB), MoltaFluidHandler.FluidAction.EXECUTE);
        if (coolant) {
            core.getCoolantTank().fill(new MoltaFluidStack(ModFluids.COOLANT_FLUID.get(),
                    MagmaCoreBlockEntity.COOLANT_CAPACITY_MB), MoltaFluidHandler.FluidAction.EXECUTE);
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
        core.getFuelTank().fill(new MoltaFluidStack(ModFluids.GEOTHERMAL_FUEL.get(),
                MagmaCoreBlockEntity.FUEL_CAPACITY_MB), MoltaFluidHandler.FluidAction.EXECUTE);
        core.getCoolantTank().fill(new MoltaFluidStack(ModFluids.COOLANT_FLUID.get(),
                MagmaCoreBlockEntity.COOLANT_CAPACITY_MB), MoltaFluidHandler.FluidAction.EXECUTE);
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
        core(helper).getOutputTank().fill(new MoltaFluidStack(ModFluids.SUPERHEATED_STEAM.get(),
                MagmaCoreBlockEntity.OUTPUT_CAPACITY_MB), MoltaFluidHandler.FluidAction.EXECUTE);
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

    /**
     * Every client-outlined geo machine and the magma core's 27 cells must
     * build within a bounded time so highlighting/placement never stalls.
     */
    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void allGeoMachinesBuildFullAndCellShapesFast(GameTestHelper helper) {
        clearGeoShapeCache();
        Direction[] facings = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
        long totalStart = System.nanoTime();
        long slowestMs = 0;
        String slowestMachine = "";
        StringBuilder timings = new StringBuilder();
        for (String machineId : GEO_MACHINES) {
            long start = System.nanoTime();
            for (Direction facing : facings) {
                VoxelShape full = GeoVoxelShapeLoader.geoFullMachineShape(machineId, facing);
                helper.assertFalse(full.isEmpty(),
                        machineId + " full shape is empty for facing " + facing);
            }
            if ("magma_core_controller".equals(machineId)) {
                int cells = 0;
                for (int up = 0; up <= 2; up++) {
                    for (int back = -1; back <= 1; back++) {
                        for (int right = -1; right <= 1; right++) {
                            VoxelShape cell = GeoVoxelShapeLoader.geoCellShape(
                                    machineId, Direction.NORTH, right, up, back);
                            helper.assertFalse(cell.isEmpty(), machineId + " cell ("
                                    + right + "," + up + "," + back + ") is empty");
                            cells++;
                        }
                    }
                }
                helper.assertTrue(cells == 27, "expected 27 magma core cells, found " + cells);
            }
            long elapsedMs = (System.nanoTime() - start) / 1_000_000L;
            timings.append(machineId).append('=').append(elapsedMs).append("ms ");
            helper.assertTrue(elapsedMs <= 500,
                    machineId + " shape build took " + elapsedMs + " ms (limit 500 ms)");
            if (elapsedMs > slowestMs) {
                slowestMs = elapsedMs;
                slowestMachine = machineId;
            }
        }
        long totalMs = (System.nanoTime() - totalStart) / 1_000_000L;
        String report = timings.toString().trim();
        Molta.LOGGER.info("Molta geo shape build timings: total {} ms, slowest {} ({} ms): {}",
                totalMs, slowestMachine, slowestMs, report);
        helper.assertTrue(totalMs <= 2000,
                "all geo machine shapes took " + totalMs + " ms (limit 2000 ms)");
        helper.succeed();
    }

    /**
     * Placing the magma core must unfold the 26 proxies and resolve every
     * cell's outline and collision shape without stalling the server.
     */
    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void magmaCorePlacementAndShapeResolutionDoNotStall(GameTestHelper helper) {
        helper.setBlock(CORE, ModBlocks.MAGMA_CORE_CONTROLLER.get());
        BlockState state = helper.getBlockState(CORE);
        ModBlocks.MAGMA_CORE_CONTROLLER.get().setPlacedBy(helper.getLevel(), helper.absolutePos(CORE),
                state, null, ItemStack.EMPTY);
        int proxies = 0;
        for (int dy = 0; dy <= 2; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0) {
                        continue;
                    }
                    if (helper.getBlockState(CORE.offset(dx, dy, dz)).is(ModBlocks.MACHINE_PART.get())) {
                        proxies++;
                    }
                }
            }
        }
        helper.assertTrue(proxies == 26, "expected 26 proxy cells, found " + proxies);

        clearGeoShapeCache();
        long start = System.nanoTime();
        int cells = 0;
        for (int dy = 0; dy <= 2; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos abs = helper.absolutePos(CORE.offset(dx, dy, dz));
                    BlockState cellState = helper.getLevel().getBlockState(abs);
                    VoxelShape shape = cellState.getShape(helper.getLevel(), abs, CollisionContext.empty());
                    VoxelShape collision = cellState.getCollisionShape(
                            helper.getLevel(), abs, CollisionContext.empty());
                    helper.assertFalse(shape.isEmpty(), "empty outline shape at cell ("
                            + dx + "," + dy + "," + dz + ")");
                    helper.assertFalse(collision.isEmpty(), "empty collision shape at cell ("
                            + dx + "," + dy + "," + dz + ")");
                    cells++;
                }
            }
        }
        long elapsedMs = (System.nanoTime() - start) / 1_000_000L;
        Molta.LOGGER.info("Molta magma core 27-cell placement shape resolution took {} ms", elapsedMs);
        helper.assertTrue(cells == 27, "expected 27 shaped cells, found " + cells);
        helper.assertTrue(elapsedMs <= 500,
                "magma core placement shape resolution took " + elapsedMs + " ms (limit 500 ms)");
        helper.succeed();
    }
}
