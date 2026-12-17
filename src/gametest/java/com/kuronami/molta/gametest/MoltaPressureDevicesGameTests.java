package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.logic.SteamPressureLogic;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.network.steam.SteamNetworkManager;
import com.kuronami.molta.network.steam.SteamSegment;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.block.AbstractPipeBlock;
import com.kuronami.molta.registry.block.PipeConnection;
import com.kuronami.molta.registry.block.PressureDrumBlock;
import com.kuronami.molta.registry.block.PressureRegulatorBlock;
import com.kuronami.molta.registry.block.SteamCrusherBlock;
import com.kuronami.molta.registry.blockentity.FluidPipeBlockEntity;
import com.kuronami.molta.registry.blockentity.PressureDrumBlockEntity;
import com.kuronami.molta.registry.blockentity.PressureRegulatorBlockEntity;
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
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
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
    private static int fillViaHandler(IFluidHandler handler, int targetMb, int chunkMb) {
        int total = 0;
        int guard = 0;
        while (total < targetMb && guard++ < 2000) {
            int want = Math.min(chunkMb, targetMb - total);
            int accepted = handler.fill(new FluidStack(ModFluids.STEAM.get(), want),
                    IFluidHandler.FluidAction.EXECUTE);
            if (accepted <= 0) {
                break;
            }
            total += accepted;
        }
        return total;
    }

    /** Drains {@code targetMb} through a handler in rate-sized chunks. */
    private static int drainViaHandler(IFluidHandler handler, int targetMb, int chunkMb) {
        int total = 0;
        int guard = 0;
        while (total < targetMb && guard++ < 2000) {
            int want = Math.min(chunkMb, targetMb - total);
            FluidStack drained = handler.drain(want, IFluidHandler.FluidAction.EXECUTE);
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

            IFluidHandler drumHandler = drum.handler(null);
            int filled = fillViaHandler(drumHandler, 48000, PressureDrumBlockEntity.MAX_FLOW_MB_PER_TICK);
            helper.assertValueEqual(filled, 48000, "drum handler fill");
            double pressureBefore = before.pressureBar();
            int drained = drainViaHandler(drumHandler, 3200, PressureDrumBlockEntity.MAX_FLOW_MB_PER_TICK);
            helper.assertValueEqual(drained, 3200, "drum handler drain");
            double pressureAfter = before.pressureBar();
            helper.assertTrue(pressureBefore - pressureAfter >= 0.0
                            && pressureBefore - pressureAfter < 0.35,
                    "3200 mB drain moved pressure by " + (pressureBefore - pressureAfter)
                            + " BAR, expected under 0.35");
            helper.assertValueEqual(before.amountMb(), 44800L, "pool amount after drain");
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
            helper.assertTrue(Math.abs(segment.pressureBar() - 9.0) < 1.0E-6,
                    "pressure before vent is " + segment.pressureBar());
            helper.runAfterDelay(30, () -> {
                helper.assertTrue(segment.pressureBar() <= 8.4 + 1.0E-6,
                        "pressure after vent is " + segment.pressureBar());
                helper.assertValueEqual(segment.amountMb(), 4200L,
                        "segment must settle exactly at the 8.4 BAR auto threshold");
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
            IFluidHandler handler = drum.handler(null);
            int water = handler.fill(new FluidStack(net.minecraft.world.level.material.Fluids.WATER, 1000),
                    IFluidHandler.FluidAction.EXECUTE);
            helper.assertValueEqual(0, water, "the pressure drum accepted water");
            int lava = handler.fill(new FluidStack(net.minecraft.world.level.material.Fluids.LAVA, 1000),
                    IFluidHandler.FluidAction.EXECUTE);
            helper.assertValueEqual(0, lava, "the pressure drum accepted lava");
            int steam = handler.fill(new FluidStack(ModFluids.STEAM.get(), 1000),
                    IFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(steam > 0, "the pressure drum refused steam: " + steam);
            helper.succeed();
        });
    }
}
