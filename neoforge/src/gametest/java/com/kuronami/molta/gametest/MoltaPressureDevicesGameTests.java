package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.logic.SteamPressureLogic;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.network.steam.SteamNetworkManager;
import com.kuronami.molta.network.steam.SteamSegment;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.block.AbstractPipeBlock;
import com.kuronami.molta.registry.block.CopperBellowsBlock;
import com.kuronami.molta.registry.block.PipeConnection;
import com.kuronami.molta.registry.block.PressureDrumBlock;
import com.kuronami.molta.registry.block.PressureRegulatorBlock;
import com.kuronami.molta.registry.block.SteamBoilerBlock;
import com.kuronami.molta.registry.block.SteamCrafterBlock;
import com.kuronami.molta.registry.block.SteamCrusherBlock;
import com.kuronami.molta.registry.blockentity.FluidPipeBlockEntity;
import com.kuronami.molta.registry.blockentity.PressureDrumBlockEntity;
import com.kuronami.molta.registry.blockentity.PressureRegulatorBlockEntity;
import com.kuronami.molta.registry.blockentity.SafetyReliefValveBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamCrafterBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamCrusherBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaPressureDevicesGameTests {

    private static BlockState pipeState(Block block, Map<Direction, PipeConnection> connections) {
        BlockState state = block.defaultBlockState();
        for (Direction dir : Direction.values()) {
            state = state.setValue(AbstractPipeBlock.property(dir),
                    connections.getOrDefault(dir, PipeConnection.NONE));
        }
        return AbstractPipeBlock.withComputedShape(state);
    }

    private static SteamSegment segmentAt(GameTestHelper helper, BlockPos pos) {
        ServerLevel level = (ServerLevel) helper.getLevel();
        return SteamNetworkManager.get(level).getSegment(level, helper.absolutePos(pos));
    }

    /** Fills {@code targetMb} more mB through a handler in rate-sized chunks. */
    private static int fillViaHandler(MoltaFluidHandler handler, int targetMb, int chunkMb) {
        int total = 0;
        int guard = 0;
        while (total < targetMb && guard++ < 2000) {
            int want = Math.min(chunkMb, targetMb - total);
            int accepted = handler.fill(new MoltaFluidStack(ModFluids.STEAM.get(), want),
                    MoltaFluidHandler.FluidAction.EXECUTE);
            if (accepted <= 0) {
                break;
            }
            total += accepted;
        }
        return total;
    }

    /** Drains {@code targetMb} through a handler in rate-sized chunks. */
    private static int drainViaHandler(MoltaFluidHandler handler, int targetMb, int chunkMb) {
        int total = 0;
        int guard = 0;
        while (total < targetMb && guard++ < 2000) {
            int want = Math.min(chunkMb, targetMb - total);
            MoltaFluidStack drained = handler.drain(want, MoltaFluidHandler.FluidAction.EXECUTE);
            if (drained.isEmpty()) {
                break;
            }
            total += drained.getAmount();
        }
        return total;
    }

    private static Set<BlockPos> occupiedCells(BlockPos controller, Direction facing,
            MachineFootprint footprint) {
        Set<BlockPos> cells = new HashSet<>();
        cells.add(controller);
        for (Vec3i offset : footprint.worldOffsets(facing)) {
            cells.add(controller.offset(offset));
        }
        return cells;
    }

    private static void placeParts(GameTestHelper helper, BlockPos pos, MachineFootprint footprint,
            Direction facing) {
        for (Vec3i offset : footprint.worldOffsets(facing)) {
            helper.setBlock(pos.offset(offset),
                    MachineFootprint.withOffset(ModBlocks.MACHINE_PART.get(), offset));
        }
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void drumJoinsPoolAtFullVolumeAndDrainBarelyMovesPressure(GameTestHelper helper) {
        BlockPos drumPos = new BlockPos(2, 1, 2);
        BlockState drumState = ModBlocks.PRESSURE_DRUM.get().defaultBlockState()
                .setValue(PressureDrumBlock.FACING, Direction.EAST);
        helper.setBlock(drumPos, drumState);
        ((PressureDrumBlock) ModBlocks.PRESSURE_DRUM.get()).setPlacedBy(
                helper.getLevel(), helper.absolutePos(drumPos), drumState, null, ItemStack.EMPTY);

        Set<BlockPos> occupied = occupiedCells(drumPos, Direction.EAST, PressureDrumBlock.FOOTPRINT);
        BlockPos pipePos = null;
        Direction pipeTowardsDrum = null;
        for (Direction dir : new Direction[]{Direction.SOUTH, Direction.NORTH, Direction.EAST,
                Direction.WEST, Direction.UP}) {
            BlockPos candidate = drumPos.relative(dir);
            if (candidate.getY() >= 1 && !occupied.contains(candidate)) {
                pipePos = candidate;
                pipeTowardsDrum = dir.getOpposite();
                break;
            }
        }
        helper.assertTrue(pipePos != null, "no free cell beside the drum for a pipe");
        helper.setBlock(pipePos, pipeState(ModBlocks.CAST_IRON_FLUID_PIPE.get(),
                Map.of(pipeTowardsDrum, PipeConnection.NORMAL)));
        BlockPos pipeRel = pipePos;

        helper.runAfterDelay(5, () -> {
            PressureDrumBlockEntity drum = helper.getBlockEntity(drumPos);
            SteamSegment before = segmentAt(helper, drumPos);
            helper.assertTrue(before != null, "drum has no pool segment");
            helper.assertTrue(segmentAt(helper, pipeRel) == before,
                    "pipe beside the drum is not in the drum segment");
            helper.assertValueEqual(before.ratedVolumeMb(), 97000L,
                    "rated volume must be drum 96000 + pipe 1000");
            helper.assertValueEqual(before.memberVolume(helper.absolutePos(drumPos)), 96000,
                    "drum controller must carry the whole rated volume");

            MoltaFluidHandler drumHandler = drum.handler(null);
            int filled = fillViaHandler(drumHandler, 96000, PressureDrumBlockEntity.MAX_FLOW_MB_PER_TICK);
            helper.assertValueEqual(filled, 96000, "drum handler fill");
            before.reportSupplyPressure(6000);
            double pressureBefore = before.pressureBar();
            int drained = drainViaHandler(drumHandler, 3200, PressureDrumBlockEntity.MAX_FLOW_MB_PER_TICK);
            helper.assertValueEqual(drained, 3200, "drum handler drain");
            double pressureAfter = before.pressureBar();
            helper.assertTrue(pressureBefore - pressureAfter > 0.0
                            && pressureBefore - pressureAfter < 0.35,
                    "3200 mB drain moved pressure by " + (pressureBefore - pressureAfter)
                            + " BAR, expected in (0, 0.35)");
            helper.assertValueEqual(before.amountMb(), 92800L, "pool amount after drain");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void reliefValveVentsSegmentAboveAutoThreshold(GameTestHelper helper) {
        for (int x = 1; x <= 3; x++) {
            PipeConnection west = x == 1 ? PipeConnection.NONE : PipeConnection.NORMAL;
            PipeConnection east = x == 3 ? PipeConnection.NONE : PipeConnection.NORMAL;
            helper.setBlock(new BlockPos(x, 1, 2), pipeState(ModBlocks.CAST_IRON_FLUID_PIPE.get(),
                    Map.of(Direction.WEST, west, Direction.EAST, east)));
        }
        helper.setBlock(new BlockPos(2, 2, 2), ModBlocks.SAFETY_RELIEF_VALVE.get());

        helper.runAfterDelay(5, () -> {
            FluidPipeBlockEntity pipe = helper.getBlockEntity(new BlockPos(1, 1, 2));
            int filled = fillViaHandler(pipe.handler(null), 4500,
                    FluidPipeBlockEntity.MAX_FLOW_MB_PER_TICK);
            helper.assertValueEqual(filled, 4500, "segment fill to 9.0 BAR");
            SteamSegment segment = segmentAt(helper, new BlockPos(2, 1, 2));
            helper.assertTrue(segment != null, "pipe segment missing");
            segment.reportSupplyPressure(9000);
            segment.recordSupplyFlow(filled);
            helper.assertTrue(Math.abs(segment.pressureBar() - 9.0) < 1.0E-6,
                    "pressure before vent is " + segment.pressureBar());
            helper.runAfterDelay(30, () -> {
                helper.assertTrue(segment.pressureBar() <= 8.2 + 1.0E-6,
                        "pressure after vent is " + segment.pressureBar());
                helper.assertValueEqual(segment.amountMb(), 2733L,
                        "segment must settle at the 8.2 BAR auto threshold target without starving");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void regulatorHoldsDownstreamPoolAtDetentCap(GameTestHelper helper) {
        helper.setBlock(new BlockPos(1, 1, 2), pipeState(ModBlocks.CAST_IRON_FLUID_PIPE.get(),
                Map.of(Direction.EAST, PipeConnection.NORMAL)));
        helper.setBlock(new BlockPos(2, 1, 2), pipeState(ModBlocks.CAST_IRON_FLUID_PIPE.get(),
                Map.of(Direction.WEST, PipeConnection.NORMAL, Direction.EAST, PipeConnection.EXTRACT)));
        BlockPos regulatorPos = new BlockPos(3, 1, 2);
        helper.setBlock(regulatorPos, ModBlocks.PRESSURE_REGULATOR.get().defaultBlockState()
                .setValue(PressureRegulatorBlock.FACING, Direction.EAST));
        helper.setBlock(new BlockPos(4, 1, 2), pipeState(ModBlocks.CAST_IRON_FLUID_PIPE.get(),
                Map.of(Direction.WEST, PipeConnection.NORMAL, Direction.EAST, PipeConnection.NORMAL)));
        helper.setBlock(new BlockPos(5, 1, 2), pipeState(ModBlocks.CAST_IRON_FLUID_PIPE.get(),
                Map.of(Direction.WEST, PipeConnection.NORMAL)));

        helper.runAfterDelay(5, () -> {
            PressureRegulatorBlockEntity regulator = helper.getBlockEntity(regulatorPos);
            regulator.setDetentIndex(1); // 3.5 BAR
            FluidPipeBlockEntity upstreamPipe = helper.getBlockEntity(new BlockPos(1, 1, 2));
            int filled = fillViaHandler(upstreamPipe.handler(null), 2666,
                    FluidPipeBlockEntity.MAX_FLOW_MB_PER_TICK);
            helper.assertValueEqual(filled, 2666, "upstream fill to ~8.0 BAR");
            SteamSegment upstream = segmentAt(helper, new BlockPos(1, 1, 2));
            SteamSegment downstream = segmentAt(helper, new BlockPos(4, 1, 2));
            helper.assertTrue(upstream != null && downstream != null, "both segments must exist");
            helper.assertTrue(upstream != downstream, "regulator must keep segments distinct");
            helper.runAfterDelay(60, () -> {
                helper.assertTrue(segmentAt(helper, new BlockPos(1, 1, 2)) != downstream,
                        "segments merged behind the regulator");
                helper.assertTrue(downstream.pressureMbar() <= 3600,
                        "downstream pressure " + downstream.pressureMbar() + " mbar exceeds the 3.5 BAR cap");
                helper.assertTrue(downstream.amountMb() > 0, "nothing reached the downstream pool");
                helper.assertTrue(upstream.amountMb() < 2666,
                        "upstream pool did not drain: " + upstream.amountMb());
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void crusherReadsHighBandFromPoolPressure(GameTestHelper helper) {
        BlockPos crusherPos = new BlockPos(2, 1, 2);
        helper.setBlock(crusherPos, ModBlocks.STEAM_CRUSHER.get().defaultBlockState()
                .setValue(SteamCrusherBlock.FACING, Direction.EAST));
        placeParts(helper, crusherPos, SteamCrusherBlock.FOOTPRINT, Direction.EAST);
        SteamCrusherBlockEntity crusher = helper.getBlockEntity(crusherPos);
        crusher.getInventory().setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 1));

        Set<BlockPos> occupied = occupiedCells(crusherPos, Direction.EAST, SteamCrusherBlock.FOOTPRINT);
        BlockPos pipePos = null;
        for (BlockPos cell : occupied) {
            BlockPos candidate = cell.relative(Direction.SOUTH);
            if (candidate.getY() >= 1 && !occupied.contains(candidate)) {
                pipePos = candidate;
                break;
            }
        }
        helper.assertTrue(pipePos != null, "no free cell south of the crusher for a pipe");
        // EXTRACT faces the crusher so the pipe tick can never push pool steam
        // into the crusher tank behind the pool-first accounting.
        helper.setBlock(pipePos, pipeState(ModBlocks.CAST_IRON_FLUID_PIPE.get(),
                Map.of(Direction.NORTH, PipeConnection.EXTRACT)));
        BlockPos feedPos = pipePos;

        helper.runAfterDelay(5, () -> {
            FluidPipeBlockEntity pipe = helper.getBlockEntity(feedPos);
            int filled = fillViaHandler(pipe.handler(null), 1250,
                    FluidPipeBlockEntity.MAX_FLOW_MB_PER_TICK);
            helper.assertValueEqual(filled, 1250, "single pipe fill to 7.5 BAR");
            SteamSegment segment = segmentAt(helper, feedPos);
            helper.assertTrue(segment != null, "feed pipe has no segment");
            segment.reportSupplyPressure(7500);
            segment.recordSupplyFlow(filled);
            helper.assertTrue(Math.abs(segment.pressureBar() - 7.5) < 1.0E-6,
                    "pool pressure is " + segment.pressureBar());
            helper.assertTrue(crusher.currentPressureBand() == SteamPressureLogic.Band.HIGH,
                    "crusher band is " + crusher.currentPressureBand());
            helper.runAfterDelay(30, () -> {
                helper.assertTrue(segment.amountMb() < 1250,
                        "crusher did not draw from the pool: " + segment.amountMb());
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void pressureDrumAcceptsSteamOnly(GameTestHelper helper) {
        BlockPos drumPos = new BlockPos(2, 1, 2);
        BlockState drumState = ModBlocks.PRESSURE_DRUM.get().defaultBlockState()
                .setValue(PressureDrumBlock.FACING, Direction.EAST);
        helper.setBlock(drumPos, drumState);
        ((PressureDrumBlock) ModBlocks.PRESSURE_DRUM.get()).setPlacedBy(
                helper.getLevel(), helper.absolutePos(drumPos), drumState, null, ItemStack.EMPTY);
        helper.runAfterDelay(5, () -> {
            PressureDrumBlockEntity drum = helper.getBlockEntity(drumPos);
            MoltaFluidHandler handler = drum.handler(null);
            int water = handler.fill(new MoltaFluidStack(net.minecraft.world.level.material.Fluids.WATER, 1000),
                    MoltaFluidHandler.FluidAction.EXECUTE);
            helper.assertValueEqual(0, water, "the pressure drum accepted water");
            int lava = handler.fill(new MoltaFluidStack(net.minecraft.world.level.material.Fluids.LAVA, 1000),
                    MoltaFluidHandler.FluidAction.EXECUTE);
            helper.assertValueEqual(0, lava, "the pressure drum accepted lava");
            int steam = handler.fill(new MoltaFluidStack(ModFluids.STEAM.get(), 1000),
                    MoltaFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(steam > 0, "the pressure drum refused steam: " + steam);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 300)
    public static void normalBoilerTankAndCrafterWithExtractNeverOverpressures(GameTestHelper helper) {
        BlockPos boilerPos = new BlockPos(1, 1, 2);
        helper.setBlock(boilerPos, ModBlocks.STEAM_BOILER.get().defaultBlockState()
                .setValue(SteamBoilerBlock.FACING, Direction.EAST));
        placeParts(helper, boilerPos, SteamBoilerBlock.FOOTPRINT, Direction.EAST);
        helper.setBlock(new BlockPos(0, 1, 2), ModBlocks.COPPER_BELLOWS.get().defaultBlockState()
                .setValue(CopperBellowsBlock.FACING, Direction.EAST));
        helper.setBlock(new BlockPos(1, 1, 1), ModBlocks.COPPER_BELLOWS.get().defaultBlockState()
                .setValue(CopperBellowsBlock.FACING, Direction.SOUTH));
        helper.setBlock(new BlockPos(2, 1, 2), ModBlocks.CAST_IRON_TANK.get());
        helper.setBlock(new BlockPos(3, 1, 2), pipeState(ModBlocks.CAST_IRON_FLUID_PIPE.get(),
                Map.of(Direction.WEST, PipeConnection.EXTRACT, Direction.EAST, PipeConnection.NORMAL)));

        BlockPos crafterPos = new BlockPos(4, 1, 2);
        helper.setBlock(crafterPos, ModBlocks.STEAM_CRAFTER.get().defaultBlockState()
                .setValue(SteamCrafterBlock.FACING, Direction.NORTH));
        placeParts(helper, crafterPos, SteamCrafterBlock.FOOTPRINT, Direction.NORTH);

        SteamBoilerBlockEntity boiler = helper.getBlockEntity(boilerPos);
        boiler.setOverdriveBypass(false);
        boiler.getWaterTank().fill(new MoltaFluidStack(Fluids.WATER, 8000), MoltaFluidHandler.FluidAction.EXECUTE);
        boiler.getInventory().setStackInSlot(0, new ItemStack(Items.LAVA_BUCKET, 1));

        SteamCrafterBlockEntity crafter = helper.getBlockEntity(crafterPos);
        for (int index : new int[] {0, 1, 3, 4}) {
            crafter.getCraftingGrid().setStackInSlot(index, new ItemStack(Items.OAK_PLANKS, 2));
        }

        helper.runAfterDelay(120, () -> {
            SteamSegment segment = segmentAt(helper, new BlockPos(3, 1, 2));
            helper.assertTrue(segment != null, "extract pipe has no segment");
            helper.assertTrue(segment.pressureMbar() > 0 && segment.pressureMbar() < 8500,
                    "expected pressurized non-overpressure segment, got " + segment.pressureMbar() + " mBAR");
            helper.assertTrue(!segment.isOverpressured(), "normal boiler + tank + extract entered overpressure");
            helper.assertTrue(crafter.currentPressureBar() < 8.5,
                    "crafter bar exceeded 8.5: " + crafter.currentPressureBar());
            helper.assertTrue(crafter.getInventory().getStackInSlot(SteamCrafterBlockEntity.OUTPUT_SLOT)
                            .is(Items.CRAFTING_TABLE),
                    "crafter did not craft via tank + extract pipe");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void pipeCountSingleVsTwentyLoopDoesNotDiluteSteadyPressure(GameTestHelper helper) {
        BlockPos boilerA = new BlockPos(1, 1, 1);
        helper.setBlock(boilerA, ModBlocks.STEAM_BOILER.get().defaultBlockState()
                .setValue(SteamBoilerBlock.FACING, Direction.EAST));
        placeParts(helper, boilerA, SteamBoilerBlock.FOOTPRINT, Direction.EAST);
        helper.setBlock(new BlockPos(2, 1, 1), pipeState(ModBlocks.CAST_IRON_FLUID_PIPE.get(),
                Map.of(Direction.WEST, PipeConnection.NORMAL)));

        BlockPos boilerB = new BlockPos(1, 1, 3);
        helper.setBlock(boilerB, ModBlocks.STEAM_BOILER.get().defaultBlockState()
                .setValue(SteamBoilerBlock.FACING, Direction.EAST));
        placeParts(helper, boilerB, SteamBoilerBlock.FOOTPRINT, Direction.EAST);
        for (int x = 2; x <= 7; x++) {
            for (int z = 3; z <= 8; z++) {
                boolean border = x == 2 || x == 7 || z == 3 || z == 8;
                if (!border) {
                    continue;
                }
                Map<Direction, PipeConnection> conns = new java.util.EnumMap<>(Direction.class);
                if (x > 2 && (z == 3 || z == 8)) {
                    conns.put(Direction.WEST, PipeConnection.NORMAL);
                }
                if (x < 7 && (z == 3 || z == 8)) {
                    conns.put(Direction.EAST, PipeConnection.NORMAL);
                }
                if (z > 3 && (x == 2 || x == 7)) {
                    conns.put(Direction.NORTH, PipeConnection.NORMAL);
                }
                if (z < 8 && (x == 2 || x == 7)) {
                    conns.put(Direction.SOUTH, PipeConnection.NORMAL);
                }
                if (x == 2 && z == 3) {
                    conns.put(Direction.WEST, PipeConnection.NORMAL);
                }
                helper.setBlock(new BlockPos(x, 1, z), pipeState(ModBlocks.CAST_IRON_FLUID_PIPE.get(), conns));
            }
        }

        for (BlockPos pos : new BlockPos[] {boilerA, boilerB}) {
            SteamBoilerBlockEntity boiler = helper.getBlockEntity(pos);
            boiler.setOverdriveBypass(false);
            boiler.getWaterTank().fill(new MoltaFluidStack(Fluids.WATER, 8000), MoltaFluidHandler.FluidAction.EXECUTE);
            boiler.getInventory().setStackInSlot(0, new ItemStack(Items.LAVA_BUCKET, 1));
        }

        helper.runAfterDelay(60, () -> {
            SteamSegment segA = segmentAt(helper, new BlockPos(2, 1, 1));
            SteamSegment segB = segmentAt(helper, new BlockPos(2, 1, 3));
            helper.assertTrue(segA != null && segB != null, "segments missing");
            helper.assertValueEqual(segA.ratedVolumeMb(), 1000L, "single pipe volume");
            helper.assertValueEqual(segB.ratedVolumeMb(), 20000L, "20-pipe loop volume");
            helper.assertValueEqual(segA.pressureMbar(), 4500, "single pipe steady pressure");
            helper.assertValueEqual(segB.pressureMbar(), 4500, "20-pipe loop steady pressure must not dilute");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 250)
    public static void reliefValveBelowThresholdBleedsZeroAndMachineRuns(GameTestHelper helper) {
        BlockPos boilerPos = new BlockPos(1, 1, 2);
        helper.setBlock(boilerPos, ModBlocks.STEAM_BOILER.get().defaultBlockState()
                .setValue(SteamBoilerBlock.FACING, Direction.EAST));
        placeParts(helper, boilerPos, SteamBoilerBlock.FOOTPRINT, Direction.EAST);
        helper.setBlock(new BlockPos(0, 1, 2), ModBlocks.COPPER_BELLOWS.get().defaultBlockState()
                .setValue(CopperBellowsBlock.FACING, Direction.EAST));
        helper.setBlock(new BlockPos(1, 1, 1), ModBlocks.COPPER_BELLOWS.get().defaultBlockState()
                .setValue(CopperBellowsBlock.FACING, Direction.SOUTH));
        helper.setBlock(new BlockPos(2, 1, 2), pipeState(ModBlocks.CAST_IRON_FLUID_PIPE.get(),
                Map.of(Direction.WEST, PipeConnection.NORMAL, Direction.EAST, PipeConnection.NORMAL)));
        helper.setBlock(new BlockPos(3, 1, 2), pipeState(ModBlocks.CAST_IRON_FLUID_PIPE.get(),
                Map.of(Direction.WEST, PipeConnection.NORMAL, Direction.EAST, PipeConnection.NORMAL)));
        BlockPos valvePos = new BlockPos(2, 2, 2);
        helper.setBlock(valvePos, ModBlocks.SAFETY_RELIEF_VALVE.get());

        BlockPos crafterPos = new BlockPos(4, 1, 2);
        helper.setBlock(crafterPos, ModBlocks.STEAM_CRAFTER.get().defaultBlockState()
                .setValue(SteamCrafterBlock.FACING, Direction.NORTH));
        placeParts(helper, crafterPos, SteamCrafterBlock.FOOTPRINT, Direction.NORTH);

        SteamBoilerBlockEntity boiler = helper.getBlockEntity(boilerPos);
        boiler.setOverdriveBypass(false);
        boiler.getWaterTank().fill(new MoltaFluidStack(Fluids.WATER, 8000), MoltaFluidHandler.FluidAction.EXECUTE);
        boiler.getInventory().setStackInSlot(0, new ItemStack(Items.LAVA_BUCKET, 1));

        SteamCrafterBlockEntity crafter = helper.getBlockEntity(crafterPos);
        for (int index : new int[] {0, 1, 3, 4}) {
            crafter.getCraftingGrid().setStackInSlot(index, new ItemStack(Items.OAK_PLANKS, 2));
        }

        helper.runAfterDelay(80, () -> {
            SafetyReliefValveBlockEntity valve = helper.getBlockEntity(valvePos);
            SteamSegment segment = segmentAt(helper, new BlockPos(2, 1, 2));
            helper.assertTrue(segment != null, "pipe segment missing");
            helper.assertTrue(!valve.isBleeding(), "relief valve bled steam below its 8.2 BAR threshold");
            helper.assertValueEqual(segment.pressureMbar(), 7000, "steady pressure with 2 bellows");
            helper.assertTrue(crafter.getInventory().getStackInSlot(SteamCrafterBlockEntity.OUTPUT_SLOT)
                            .is(Items.CRAFTING_TABLE),
                    "crafter did not operate with closed relief valve");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 250)
    public static void overdriveBypassWithReliefValveHoldsEightPointTwoBarWithoutStarving(GameTestHelper helper) {
        BlockPos boilerPos = new BlockPos(1, 1, 2);
        helper.setBlock(boilerPos, ModBlocks.STEAM_BOILER.get().defaultBlockState()
                .setValue(SteamBoilerBlock.FACING, Direction.EAST));
        placeParts(helper, boilerPos, SteamBoilerBlock.FOOTPRINT, Direction.EAST);
        helper.setBlock(new BlockPos(0, 1, 2), ModBlocks.COPPER_BELLOWS.get().defaultBlockState()
                .setValue(CopperBellowsBlock.FACING, Direction.EAST));
        helper.setBlock(new BlockPos(1, 1, 1), ModBlocks.COPPER_BELLOWS.get().defaultBlockState()
                .setValue(CopperBellowsBlock.FACING, Direction.SOUTH));
        helper.setBlock(new BlockPos(2, 1, 2), pipeState(ModBlocks.CAST_IRON_FLUID_PIPE.get(),
                Map.of(Direction.WEST, PipeConnection.NORMAL, Direction.EAST, PipeConnection.NORMAL)));
        helper.setBlock(new BlockPos(3, 1, 2), pipeState(ModBlocks.CAST_IRON_FLUID_PIPE.get(),
                Map.of(Direction.WEST, PipeConnection.NORMAL, Direction.EAST, PipeConnection.NORMAL)));
        helper.setBlock(new BlockPos(2, 2, 2), ModBlocks.SAFETY_RELIEF_VALVE.get());

        BlockPos crafterPos = new BlockPos(4, 1, 2);
        helper.setBlock(crafterPos, ModBlocks.STEAM_CRAFTER.get().defaultBlockState()
                .setValue(SteamCrafterBlock.FACING, Direction.NORTH));
        placeParts(helper, crafterPos, SteamCrafterBlock.FOOTPRINT, Direction.NORTH);

        SteamBoilerBlockEntity boiler = helper.getBlockEntity(boilerPos);
        boiler.setOverdriveBypass(true);
        boiler.getWaterTank().fill(new MoltaFluidStack(Fluids.WATER, 8000), MoltaFluidHandler.FluidAction.EXECUTE);
        boiler.getInventory().setStackInSlot(0, new ItemStack(Items.LAVA_BUCKET, 1));

        SteamCrafterBlockEntity crafter = helper.getBlockEntity(crafterPos);
        for (int index : new int[] {0, 1, 3, 4}) {
            crafter.getCraftingGrid().setStackInSlot(index, new ItemStack(Items.OAK_PLANKS, 2));
        }

        helper.runAfterDelay(100, () -> {
            SteamSegment segment = segmentAt(helper, new BlockPos(2, 1, 2));
            helper.assertTrue(segment != null, "pipe segment missing");
            helper.assertValueEqual(segment.pressureMbar(), 8200, "relief valve must stabilize bypass at 8.2 BAR");
            helper.assertTrue(!segment.isOverpressured(), "segment entered overpressure despite relief valve");
            helper.assertTrue(segment.amountMb() > 0, "relief valve starved the steam pool");
            helper.assertTrue(crafter.getInventory().getStackInSlot(SteamCrafterBlockEntity.OUTPUT_SLOT)
                            .is(Items.CRAFTING_TABLE),
                    "crafter did not operate under stabilized 8.2 BAR bypass");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 500)
    public static void boilerStopsAndCrusherConsumesDrumSteamWithoutManualInjection(GameTestHelper helper) {
        // Real boiler -> pipe -> pressure drum -> pipe -> crusher (no reportSupplyPressure injection).
        BlockPos boilerPos = new BlockPos(1, 1, 2);
        helper.setBlock(boilerPos, ModBlocks.STEAM_BOILER.get().defaultBlockState()
                .setValue(SteamBoilerBlock.FACING, Direction.EAST));
        placeParts(helper, boilerPos, SteamBoilerBlock.FOOTPRINT, Direction.EAST);
        BlockPos drumPos = new BlockPos(4, 1, 2);
        BlockState drumState = ModBlocks.PRESSURE_DRUM.get().defaultBlockState()
                .setValue(PressureDrumBlock.FACING, Direction.NORTH);
        helper.setBlock(drumPos, drumState);
        ((PressureDrumBlock) ModBlocks.PRESSURE_DRUM.get()).setPlacedBy(
                helper.getLevel(), helper.absolutePos(drumPos), drumState, null, ItemStack.EMPTY);

        helper.setBlock(new BlockPos(2, 1, 2), pipeState(ModBlocks.CAST_IRON_FLUID_PIPE.get(),
                Map.of(Direction.WEST, PipeConnection.NORMAL, Direction.EAST, PipeConnection.NORMAL)));
        // Use EXTRACT towards crusher so pipe push never fills crusher's internal tank;
        // the crusher must consume directly from the drum's segment pool via residual pressure.
        helper.setBlock(new BlockPos(6, 1, 2), pipeState(ModBlocks.CAST_IRON_FLUID_PIPE.get(),
                Map.of(Direction.WEST, PipeConnection.NORMAL, Direction.EAST, PipeConnection.EXTRACT)));

        BlockPos crusherPos = new BlockPos(7, 1, 2);
        helper.setBlock(crusherPos, ModBlocks.STEAM_CRUSHER.get().defaultBlockState()
                .setValue(SteamCrusherBlock.FACING, Direction.NORTH));
        placeParts(helper, crusherPos, SteamCrusherBlock.FOOTPRINT, Direction.NORTH);

        SteamBoilerBlockEntity boiler = helper.getBlockEntity(boilerPos);
        boiler.getWaterTank().fill(new MoltaFluidStack(Fluids.WATER, 8000), MoltaFluidHandler.FluidAction.EXECUTE);
        boiler.getInventory().setStackInSlot(0, new ItemStack(Items.LAVA_BUCKET, 1));

        SteamCrusherBlockEntity crusher = helper.getBlockEntity(crusherPos);

        helper.runAfterDelay(80, () -> {
            SteamSegment segment = segmentAt(helper, drumPos);
            helper.assertTrue(segment != null, "drum pool segment missing");
            helper.assertTrue(segment.amountMb() >= 2000,
                    "boiler did not store enough steam in drum pool: " + segment.amountMb());
            helper.assertValueEqual(segment.pressureMbar(), 4500,
                    "real 0-bellows boiler pressure mismatch");
            helper.assertValueEqual(crusher.getSteamAmount(), 0,
                    "crusher internal tank must stay empty");

            // Remove the boiler completely so supply reporting stops.
            helper.setBlock(boilerPos, Blocks.AIR);
            helper.setBlock(boilerPos.above(), Blocks.AIR);

            helper.runAfterDelay(100, () -> {
                SteamSegment postStop = segmentAt(helper, drumPos);
                helper.assertTrue(postStop != null, "drum pool vanished after boiler removal");
                helper.assertValueEqual(postStop.supplyRatedMbar(), 0,
                        "supply rating did not decay to 0 after boiler removal");
                helper.assertTrue(postStop.pressureMbar() > 0,
                        "residual stored pressure dropped to 0 while drum still had " + postStop.amountMb() + " mB");

                long steamBeforeCrush = postStop.amountMb();
                crusher.getInventory().setStackInSlot(0, new ItemStack(Items.RAW_IRON, 1));

                helper.succeedWhen(() -> {
                    boolean hasDust = crusher.getInventory().getStackInSlot(1).is(ModItems.IRON_DUST.get())
                            || crusher.getInventory().getStackInSlot(2).is(ModItems.IRON_DUST.get());
                    helper.assertTrue(hasDust, "crusher did not finish crushing using stored drum steam");
                    helper.assertTrue(postStop.amountMb() < steamBeforeCrush,
                            "crusher did not draw from stored drum steam");
                });
            });
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 300)
    public static void removingStricterReliefValveRestoresHigherValveCap(GameTestHelper helper) {
        BlockPos boilerPos = new BlockPos(1, 1, 2);
        helper.setBlock(boilerPos, ModBlocks.STEAM_BOILER.get().defaultBlockState()
                .setValue(SteamBoilerBlock.FACING, Direction.EAST));
        placeParts(helper, boilerPos, SteamBoilerBlock.FOOTPRINT, Direction.EAST);
        helper.setBlock(new BlockPos(2, 1, 2), pipeState(ModBlocks.CAST_IRON_FLUID_PIPE.get(),
                Map.of(Direction.WEST, PipeConnection.NORMAL, Direction.EAST, PipeConnection.NORMAL)));
        helper.setBlock(new BlockPos(3, 1, 2), pipeState(ModBlocks.CAST_IRON_FLUID_PIPE.get(),
                Map.of(Direction.WEST, PipeConnection.NORMAL, Direction.EAST, PipeConnection.NORMAL)));
        helper.setBlock(new BlockPos(4, 1, 2), pipeState(ModBlocks.CAST_IRON_FLUID_PIPE.get(),
                Map.of(Direction.WEST, PipeConnection.NORMAL)));

        BlockPos autoValvePos = new BlockPos(3, 2, 2);
        BlockPos lowValvePos = new BlockPos(4, 2, 2);
        helper.setBlock(autoValvePos, ModBlocks.SAFETY_RELIEF_VALVE.get());
        helper.setBlock(lowValvePos, ModBlocks.SAFETY_RELIEF_VALVE.get());
        SafetyReliefValveBlockEntity lowValve = helper.getBlockEntity(lowValvePos);
        lowValve.cycleDetent(); // 7.0 BAR
        lowValve.cycleDetent(); // 6.0 BAR

        SteamBoilerBlockEntity boiler = helper.getBlockEntity(boilerPos);
        boiler.setOverdriveBypass(true); // 9.0 BAR supply
        boiler.getWaterTank().fill(new MoltaFluidStack(Fluids.WATER, 8000), MoltaFluidHandler.FluidAction.EXECUTE);
        boiler.getInventory().setStackInSlot(0, new ItemStack(Items.LAVA_BUCKET, 1));

        helper.runAfterDelay(80, () -> {
            SteamSegment segment = segmentAt(helper, new BlockPos(3, 1, 2));
            helper.assertTrue(segment != null, "pipe segment missing");
            helper.assertValueEqual(segment.pressureMbar(), 6000,
                    "stricter 6.0 BAR valve must initially cap the segment");

            // Break the 6.0 BAR valve; only the 8.2 BAR AUTO valve remains.
            helper.setBlock(lowValvePos, Blocks.AIR);

            helper.runAfterDelay(10, () -> {
                helper.assertValueEqual(segment.pressureMbar(), 8200,
                        "segment cap stayed stuck at 6.0 BAR after removing stricter valve");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void loadSagPersistsAfterEndNetworkTickAndFollowsStoredAmount(GameTestHelper helper) {
        BlockPos drumPos = new BlockPos(4, 1, 2);
        BlockState drumState = ModBlocks.PRESSURE_DRUM.get().defaultBlockState()
                .setValue(PressureDrumBlock.FACING, Direction.NORTH);
        helper.setBlock(drumPos, drumState);
        placeParts(helper, drumPos, PressureDrumBlock.FOOTPRINT, Direction.NORTH);

        helper.runAfterDelay(5, () -> {
            PressureDrumBlockEntity drum = helper.getBlockEntity(drumPos);
            SteamSegment segment = segmentAt(helper, drumPos);
            helper.assertTrue(segment != null, "drum segment missing");

            int filled = fillViaHandler(drum.handler(null), 1000, PressureDrumBlockEntity.MAX_FLOW_MB_PER_TICK);
            helper.assertValueEqual(filled, 1000, "small drum fill");
            segment.reportSupplyPressure(6000);
            segment.recordDemandFlow(3200);
            segment.endNetworkTick();

            int afterEndTick = segment.pressureMbar();
            helper.assertValueEqual(afterEndTick, 0,
                    "nearly empty drum (1,000 mB) under 3,200 mB draw must sag to 0 even after endNetworkTick, got "
                            + afterEndTick);
            helper.succeed();
        });
    }
}
