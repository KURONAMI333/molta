package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.logic.SteamDiagnosticsLogic;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.network.steam.SteamNetworkManager;
import com.kuronami.molta.network.steam.SteamSegment;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.block.AbstractPipeBlock;
import com.kuronami.molta.registry.block.CopperValveBlock;
import com.kuronami.molta.registry.block.PipeConnection;
import com.kuronami.molta.registry.block.SteamBoilerBlock;
import com.kuronami.molta.registry.block.SteamCrusherBlock;
import com.kuronami.molta.registry.blockentity.CopperValveBlockEntity;
import com.kuronami.molta.registry.blockentity.FluidPipeBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamCrusherBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaSteamPoolNetworkGameTests {

    private static BlockState pipeState(Block block, Map<Direction, PipeConnection> connections) {
        BlockState state = block.defaultBlockState();
        for (Direction dir : Direction.values()) {
            state = state.setValue(AbstractPipeBlock.property(dir),
                    connections.getOrDefault(dir, PipeConnection.NONE));
        }
        return AbstractPipeBlock.withComputedShape(state);
    }

    private static BlockPos linePos(int x) {
        return new BlockPos(x, 2, 2);
    }

    private static void placePipeLine(GameTestHelper helper, int fromX, int toX) {
        for (int x = fromX; x <= toX; x++) {
            PipeConnection west = x == fromX ? PipeConnection.NONE : PipeConnection.NORMAL;
            PipeConnection east = x == toX ? PipeConnection.NONE : PipeConnection.NORMAL;
            helper.setBlock(linePos(x), pipeState(ModBlocks.CAST_IRON_FLUID_PIPE.get(),
                    Map.of(Direction.WEST, west, Direction.EAST, east)));
        }
    }

    private static SteamNetworkManager manager(GameTestHelper helper) {
        return SteamNetworkManager.get((ServerLevel) helper.getLevel());
    }

    private static SteamSegment segmentAt(GameTestHelper helper, BlockPos pos) {
        return manager(helper).getSegment((ServerLevel) helper.getLevel(), helper.absolutePos(pos));
    }

    /** Fills through the pipe handler in rate-sized chunks; returns mB accepted. */
    private static int fillViaPipe(GameTestHelper helper, BlockPos pos, int targetMb) {
        FluidPipeBlockEntity pipe = helper.getBlockEntity(pos);
        MoltaFluidHandler handler = pipe.handler(null);
        int total = 0;
        int guard = 0;
        while (total < targetMb && guard++ < 1000) {
            int want = Math.min(FluidPipeBlockEntity.MAX_FLOW_MB_PER_TICK, targetMb - total);
            int accepted = handler.fill(new MoltaFluidStack(ModFluids.STEAM.get(), want),
                    MoltaFluidHandler.FluidAction.EXECUTE);
            if (accepted <= 0) {
                break;
            }
            total += accepted;
        }
        return total;
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void unifiedPoolAndCompressionToNineBar(GameTestHelper helper) {
        placePipeLine(helper, 1, 6);
        helper.runAfterDelay(5, () -> {
            SteamSegment west = segmentAt(helper, linePos(1));
            SteamSegment east = segmentAt(helper, linePos(6));
            helper.assertTrue(west != null, "west pipe has no pool segment");
            helper.assertTrue(west == east, "line ends are not one shared pool segment");
            helper.assertValueEqual(west.ratedVolumeMb(), 6000L, "rated volume of 6 pipes");
            helper.assertValueEqual(west.members().size(), 6, "segment member count");

            int filled = fillViaPipe(helper, linePos(1), 9000);
            helper.assertValueEqual(filled, 9000, "steam accepted through west pipe handler");
            // The far end reads the same pool amount immediately.
            FluidPipeBlockEntity eastPipe = helper.getBlockEntity(linePos(6));
            helper.assertValueEqual(eastPipe.handler(null).getFluidInTank(0).getAmount(), 9000,
                    "east pipe handler pool amount");
            helper.assertValueEqual(eastPipe.getFluidAmount(), 1500, "east pipe pool share");
            SteamSegment after = segmentAt(helper, linePos(1));
            after.reportSupplyPressure(9000);
            after.recordSupplyFlow(filled);
            helper.assertValueEqual(after.amountMb(), 9000L, "pool amount at 1.5x compression");
            helper.assertTrue(Math.abs(after.pressureBar() - 9.0) < 1.0E-6,
                    "compressed pressure is " + after.pressureBar() + " BAR, expected 9.0");
            int rejected = eastPipe.handler(null).fill(
                    new MoltaFluidStack(ModFluids.STEAM.get(), 200), MoltaFluidHandler.FluidAction.EXECUTE);
            helper.assertValueEqual(rejected, 0, "fill past 1.5x must be rejected");
            helper.succeed();
        });
    }

    private static void hammerValve(GameTestHelper helper, BlockPos pos) {
        var fakePlayer = FakePlayerFactory.getMinecraft(helper.getLevel());
        var hammer = new ItemStack(ModItems.SMITHING_HAMMER.get());
        BlockHitResult hit = new BlockHitResult(
                Vec3.atCenterOf(helper.absolutePos(pos)).add(0.5, 0, 0),
                Direction.EAST, helper.absolutePos(pos), false);
        var ctx = new UseOnContext(helper.getLevel(), fakePlayer, InteractionHand.MAIN_HAND, hammer, hit);
        ((CopperValveBlock) ModBlocks.COPPER_VALVE.get()).onHammerUse(ctx);
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void valveSplitAndMergeConservesExactly(GameTestHelper helper) {
        BlockPos valvePos = linePos(3);
        placePipeLine(helper, 1, 2);
        helper.setBlock(valvePos, ModBlocks.COPPER_VALVE.get().defaultBlockState()
                .setValue(CopperValveBlock.FACING, Direction.EAST)
                .setValue(CopperValveBlock.OPEN, false));
        placePipeLine(helper, 4, 5);
        helper.runAfterDelay(5, () -> {
            SteamSegment leftClosed = segmentAt(helper, linePos(1));
            SteamSegment rightClosed = segmentAt(helper, linePos(5));
            helper.assertTrue(leftClosed != null && rightClosed != null && leftClosed != rightClosed,
                    "closed valve must keep both sides in separate segments");
            int leftFilled = fillViaPipe(helper, linePos(1), 2400);
            int rightFilled = fillViaPipe(helper, linePos(5), 1000);
            helper.assertValueEqual(leftFilled, 2400, "left segment steam");
            helper.assertValueEqual(rightFilled, 1000, "right segment steam");
            helper.assertValueEqual(segmentAt(helper, linePos(1)).amountMb(), 2400L,
                    "left pool amount while valve closed");
            helper.assertValueEqual(segmentAt(helper, linePos(5)).amountMb(), 1000L,
                    "right pool amount while valve closed");
            helper.assertTrue(segmentAt(helper, linePos(1)) != segmentAt(helper, linePos(5)),
                    "sides merged while valve still closed");

            // First hammer steps 0% -> 25% (throttled boundary, not merged yet).
            hammerValve(helper, valvePos);
            helper.assertValueEqual(helper.getBlockState(valvePos).getValue(CopperValveBlock.STAGE), 1,
                    "first hammer from closed should step to stage 1 (25%)");
            helper.assertTrue(segmentAt(helper, linePos(1)) != segmentAt(helper, linePos(5)),
                    "throttled valve at 25% must remain a pool boundary");

            // Three more clicks advance 25% -> 50% -> 75% -> 100% (stage 4), merging both sides.
            hammerValve(helper, valvePos);
            hammerValve(helper, valvePos);
            hammerValve(helper, valvePos);
            helper.assertValueEqual(helper.getBlockState(valvePos).getValue(CopperValveBlock.STAGE), 4,
                    "four hammers from closed should reach stage 4 (100%)");
            SteamSegment merged = segmentAt(helper, linePos(1));
            helper.assertTrue(merged != null, "no merged segment after opening valve");
            helper.assertTrue(merged == segmentAt(helper, valvePos)
                            && merged == segmentAt(helper, linePos(5)),
                    "valve and both sides are not one segment after opening");
            helper.assertValueEqual(merged.amountMb(), 3400L,
                    "merged amount must equal left + right exactly");
            helper.assertValueEqual(merged.ratedVolumeMb(), 5000L, "merged rated volume");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void valveOneWayBlocksReverseAndAllowsForward(GameTestHelper helper) {
        BlockPos valvePos = linePos(3);
        placePipeLine(helper, 1, 2);
        helper.setBlock(valvePos, ModBlocks.COPPER_VALVE.get().defaultBlockState()
                .setValue(CopperValveBlock.FACING, Direction.EAST)
                .setValue(CopperValveBlock.OPEN, true)
                .setValue(CopperValveBlock.STAGE, 4)
                .setValue(CopperValveBlock.ONE_WAY, true));
        placePipeLine(helper, 4, 5);
        helper.runAfterDelay(5, () -> {
            // Fill downstream (EAST) higher than upstream (WEST): reverse flow must be blocked.
            fillViaPipe(helper, linePos(5), 1000);
            helper.runAfterDelay(10, () -> {
                long westAfterReverse = segmentAt(helper, linePos(1)).amountMb();
                helper.assertValueEqual(westAfterReverse, 0L,
                        "one-way valve facing EAST must block reverse steam flow from EAST to WEST");
                // Now fill upstream (WEST) higher than downstream: forward flow must succeed.
                fillViaPipe(helper, linePos(1), 2800);
                helper.runAfterDelay(12, () -> {
                    long eastAfterForward = segmentAt(helper, linePos(5)).amountMb();
                    helper.assertTrue(eastAfterForward > 1000L,
                            "one-way valve facing EAST must allow forward steam flow, got east=" + eastAfterForward);
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void pipeBreakSplitsWithExactConservation(GameTestHelper helper) {
        placePipeLine(helper, 1, 5);
        helper.runAfterDelay(5, () -> {
            int filled = fillViaPipe(helper, linePos(1), 5000);
            helper.assertValueEqual(filled, 5000, "steam filled before break");
            BlockPos midPos = linePos(3);
            int destroyedShare = segmentAt(helper, midPos).shareFor(helper.absolutePos(midPos)).getAmount();
            helper.assertValueEqual(destroyedShare, 1000, "middle pipe share before break");

            helper.destroyBlock(midPos);
            helper.runAfterDelay(5, () -> {
                SteamSegment left = segmentAt(helper, linePos(1));
                SteamSegment right = segmentAt(helper, linePos(5));
                helper.assertTrue(left != null && right != null, "split segments missing after break");
                helper.assertTrue(left != right, "sides still merged after middle pipe break");
                helper.assertValueEqual(left.ratedVolumeMb(), 2000L, "left rated volume after split");
                helper.assertValueEqual(right.ratedVolumeMb(), 2000L, "right rated volume after split");
                long surviving = left.amountMb() + right.amountMb();
                helper.assertValueEqual(surviving + destroyedShare, 5000L,
                        "surviving + destroyed share must equal the original pool exactly");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void unloadReloadKeepsPressureAndAmount(GameTestHelper helper) {
        placePipeLine(helper, 1, 4);
        helper.runAfterDelay(5, () -> {
            int filled = fillViaPipe(helper, linePos(1), 5466);
            helper.assertValueEqual(filled, 5466, "steam filled for 8.2 BAR run");
            SteamSegment before = segmentAt(helper, linePos(1));
            helper.assertValueEqual(before.amountMb(), 5466L, "pool amount before unload");
            helper.assertTrue(before.pressureMbar() <= 8500,
                    "pressure before unload exceeds 8.5 BAR: " + before.pressureMbar());

            BlockPos unloadPos = linePos(2);
            FluidPipeBlockEntity pipe = helper.getBlockEntity(unloadPos);
            pipe.onChunkUnloaded();
            SteamSegment remaining = segmentAt(helper, linePos(1));
            helper.assertTrue(remaining != null, "segment gone after partial unload");
            helper.assertValueEqual(remaining.ratedVolumeMb(), 3000L, "rated volume after unload");
            helper.assertValueEqual(remaining.amountMb(), 4099L, "amount after unload subtraction");
            helper.assertTrue(remaining.pressureMbar() <= 8500,
                    "pressure jumped after unload: " + remaining.pressureMbar() + " mBAR");
            helper.assertValueEqual(pipe.getSavedPoolShare().getAmount(), 1367,
                    "saved share written on unload");

            pipe.onLoad();
            SteamSegment restored = segmentAt(helper, linePos(1));
            helper.assertTrue(restored != null, "segment missing after reload");
            helper.assertValueEqual(restored.ratedVolumeMb(), 4000L, "rated volume after reload");
            helper.assertValueEqual(restored.amountMb(), 5466L,
                    "pool amount after reload must match exactly");
            helper.assertTrue(restored.pressureMbar() <= 8500,
                    "pressure after reload exceeds 8.5 BAR: " + restored.pressureMbar());
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 400)
    public static void saveLoadRoundTripConservesPoolExactly(GameTestHelper helper) {
        placePipeLine(helper, 1, 4);
        helper.runAfterDelay(5, () -> {
            int filled = fillViaPipe(helper, linePos(1), 5001);
            helper.assertValueEqual(filled, 5001, "steam filled for round-trip run");
            var provider = helper.getLevel().registryAccess();
            List<CompoundTag> tags = new ArrayList<>();
            List<FluidPipeBlockEntity> pipes = new ArrayList<>();
            for (int x = 1; x <= 4; x++) {
                FluidPipeBlockEntity pipe = helper.getBlockEntity(linePos(x));
                pipes.add(pipe);
                tags.add(pipe.saveWithFullMetadata(provider));
            }
            // Unload in coordinate order: each saved share is the pool share
            // at unload time, so the four shares must rebuild the total.
            for (FluidPipeBlockEntity pipe : pipes) {
                pipe.onChunkUnloaded();
            }
            long savedTotal = 0;
            for (FluidPipeBlockEntity pipe : pipes) {
                savedTotal += pipe.getSavedPoolShare().getAmount();
            }
            helper.assertValueEqual(savedTotal, 5001L, "saved shares must sum to the pool exactly");

            for (int i = 0; i < pipes.size(); i++) {
                pipes.get(i).loadWithComponents(tags.get(i), provider);
                pipes.get(i).onLoad();
            }
            SteamSegment restored = segmentAt(helper, linePos(1));
            helper.assertTrue(restored != null, "segment missing after round-trip reload");
            helper.assertValueEqual(restored.ratedVolumeMb(), 4000L, "rated volume after round-trip");
            helper.assertValueEqual(restored.amountMb(), 5001L, "pool amount after round-trip");

            // Let one dirty flush run, then prove a pool-only change still
            // marks the chunk changed within a flush interval.
            helper.runAfterDelay(10, () -> {
                var chunk = helper.getLevel().getChunkAt(helper.absolutePos(linePos(1)));
                chunk.setUnsaved(false);
                int accepted = restored.fill(new MoltaFluidStack(ModFluids.STEAM.get(), 100),
                        MoltaFluidHandler.FluidAction.EXECUTE, 100);
                helper.assertValueEqual(accepted, 100, "pool-only fill accepted");
                helper.assertTrue(restored.isDirty(), "pool-only fill must dirty the segment");
                helper.succeedWhen(() -> {
                    helper.assertValueEqual(restored.amountMb(), 5101L, "pool amount after pool-only fill");
                    helper.assertTrue(!restored.isDirty(), "segment still dirty after flush");
                    helper.assertTrue(chunk.isUnsaved(), "dirty flush did not mark the chunk changed");
                });
            });
        });
    }

    private static void placeBoiler(GameTestHelper helper, BlockPos pos, Direction facing) {
        helper.setBlock(pos, ModBlocks.STEAM_BOILER.get().defaultBlockState()
                .setValue(SteamBoilerBlock.FACING, facing));
        helper.setBlock(pos.above(), MachineFootprint.withOffset(
                ModBlocks.MACHINE_PART.get(), new Vec3i(0, 1, 0)));
    }

    private static void placeCrusher(GameTestHelper helper, BlockPos pos, Direction facing) {
        helper.setBlock(pos, ModBlocks.STEAM_CRUSHER.get().defaultBlockState()
                .setValue(SteamCrusherBlock.FACING, facing));
        for (Vec3i offset : SteamCrusherBlock.FOOTPRINT.worldOffsets(facing)) {
            helper.setBlock(pos.offset(offset),
                    MachineFootprint.withOffset(ModBlocks.MACHINE_PART.get(), offset));
        }
    }

    private static BlockState valveState(Direction facing, boolean open, int stage, boolean oneWay) {
        return ModBlocks.COPPER_VALVE.get().defaultBlockState()
                .setValue(CopperValveBlock.FACING, facing)
                .setValue(CopperValveBlock.OPEN, open)
                .setValue(CopperValveBlock.STAGE, stage)
                .setValue(CopperValveBlock.ONE_WAY, oneWay);
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void valveClosedInSeriesDoesNotLeak(GameTestHelper helper) {
        // pipe -> valve A (25%) -> valve B (closed) -> pipe
        helper.setBlock(linePos(1), pipeState(ModBlocks.CAST_IRON_FLUID_PIPE.get(),
                Map.of(Direction.EAST, PipeConnection.NORMAL)));
        helper.setBlock(linePos(2), valveState(Direction.EAST, true, 1, false));
        helper.setBlock(linePos(3), valveState(Direction.EAST, false, 4, false));
        helper.setBlock(linePos(4), pipeState(ModBlocks.CAST_IRON_FLUID_PIPE.get(),
                Map.of(Direction.WEST, PipeConnection.NORMAL)));
        helper.runAfterDelay(5, () -> {
            int filled = fillViaPipe(helper, linePos(1), 1000);
            helper.assertTrue(filled > 0, "left pipe accepted no steam");
            helper.runAfterDelay(20, () -> {
                SteamSegment right = segmentAt(helper, linePos(4));
                long rightAmount = right == null ? 0L : right.amountMb();
                helper.assertValueEqual(rightAmount, 0L,
                        "throttled valve leaked steam past a closed valve in series");
                helper.assertTrue(segmentAt(helper, linePos(1)).amountMb() > 0L,
                        "left pipe lost steam across a closed valve");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void valveDoesNotJumpToAdjacentUnconnectedPipe(GameTestHelper helper) {
        helper.setBlock(linePos(1), pipeState(ModBlocks.CAST_IRON_FLUID_PIPE.get(),
                Map.of(Direction.EAST, PipeConnection.NORMAL)));
        helper.setBlock(linePos(2), valveState(Direction.EAST, true, 2, false));
        BlockPos sidePipePos = linePos(3).south();
        helper.setBlock(sidePipePos, pipeState(ModBlocks.CAST_IRON_FLUID_PIPE.get(),
                Map.of(Direction.WEST, PipeConnection.NORMAL, Direction.EAST, PipeConnection.NORMAL)));
        helper.runAfterDelay(5, () -> {
            int filled = fillViaPipe(helper, linePos(1), 1000);
            helper.assertTrue(filled > 0, "left pipe accepted no steam");
            helper.runAfterDelay(20, () -> {
                SteamSegment side = segmentAt(helper, sidePipePos);
                long sideAmount = side == null ? 0L : side.amountMb();
                helper.assertValueEqual(sideAmount, 0L,
                        "valve moved steam into an unrelated pipe touching its empty outlet sideways");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void valveThrottleRespectsRateCapAndBidirectionalSupply(GameTestHelper helper) {
        placePipeLine(helper, 1, 2);
        helper.setBlock(linePos(3), valveState(Direction.EAST, true, 2, false));
        placePipeLine(helper, 4, 5);
        helper.runAfterDelay(5, () -> {
            SteamSegment left = segmentAt(helper, linePos(1));
            SteamSegment right = segmentAt(helper, linePos(5));
            helper.assertTrue(left != null && right != null && left != right,
                    "50% valve must keep both sides as separate pool segments");
            // Fill the FACING (east) side, where a boiler would sit, with a supply rating.
            int rightFilled = fillViaPipe(helper, linePos(5), 1000);
            int leftFilled = fillViaPipe(helper, linePos(1), 500);
            helper.assertTrue(rightFilled > 0 && leftFilled > 0, "both sides must accept steam");
            right.reportSupplyPressure(6500);
            long leftBefore = left.amountMb();
            long rightBefore = right.amountMb();
            helper.runAfterDelay(1, () -> {
                long leftAfter = left.amountMb();
                long rightAfter = right.amountMb();
                long moved = leftAfter - leftBefore;
                helper.assertTrue(moved > 0 && moved <= 100,
                        "50% valve moved " + moved + " mB in one tick (cap 100)");
                helper.assertValueEqual(rightBefore - rightAfter, moved,
                        "bidirectional transfer must conserve steam");
                helper.assertTrue(left.supplyRatedMbar() >= 6500,
                        "supply pressure from the FACING side did not propagate across the "
                                + "bidirectional valve, left rated=" + left.supplyRatedMbar());
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void valveOneWayForwardNoFalseBlockAndEquilibrium(GameTestHelper helper) {
        placePipeLine(helper, 1, 2);
        helper.setBlock(linePos(3), valveState(Direction.EAST, true, 4, true));
        placePipeLine(helper, 4, 5);
        helper.runAfterDelay(5, () -> {
            int filled = fillViaPipe(helper, linePos(1), 2800);
            helper.assertValueEqual(filled, 2800, "upstream steam filled");
            helper.runAfterDelay(6, () -> {
                CopperValveBlockEntity valve = helper.getBlockEntity(linePos(3));
                helper.assertTrue(!valve.isReverseBlocked(),
                        "one-way valve reported reverse blocked while flowing forward");
                helper.runAfterDelay(30, () -> {
                    SteamSegment left = segmentAt(helper, linePos(1));
                    SteamSegment right = segmentAt(helper, linePos(5));
                    helper.assertTrue(left.amountMb() > 0L && right.amountMb() > 0L,
                            "one-way forward flow acted as a pump: left=" + left.amountMb()
                                    + " right=" + right.amountMb());
                    helper.assertValueEqual(left.amountMb() + right.amountMb(), 2800L,
                            "equilibrium transfer must conserve steam");
                    helper.assertTrue(!valve.isReverseBlocked(),
                            "one-way valve at equilibrium falsely reported reverse blocked");
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 300)
    public static void pipeMiddleFlowDirectionAndActiveDiagnostics(GameTestHelper helper) {
        placeBoiler(helper, linePos(0), Direction.EAST);
        placePipeLine(helper, 1, 3);
        placeCrusher(helper, linePos(4), Direction.EAST);
        SteamBoilerBlockEntity boiler = helper.getBlockEntity(linePos(0));
        boiler.getWaterTank().fill(new MoltaFluidStack(net.minecraft.world.level.material.Fluids.WATER, 4000),
                MoltaFluidHandler.FluidAction.EXECUTE);
        boiler.getInventory().setStackInSlot(0, new ItemStack(Items.COAL, 1));
        SteamCrusherBlockEntity crusher = helper.getBlockEntity(linePos(4));
        crusher.getInventory().setStackInSlot(0, new ItemStack(Items.RAW_IRON, 4));
        helper.runAfterDelay(3, () -> {
            FluidPipeBlockEntity middle = helper.getBlockEntity(linePos(2));
            SteamSegment segment = segmentAt(helper, linePos(2));
            helper.assertTrue(segment != null, "middle pipe has no pool segment");
            helper.succeedWhen(() -> {
                helper.assertValueEqual(middle.getFlowDirOrdinal(), Direction.EAST.ordinal(),
                        "middle pipe should show EAST flow from boiler to machine");
                helper.assertTrue(segment.amountMb() > 0L, "pipeline holds no steam");
                boolean isSteam = segment.isCompressibleSteam() || segment.isSteamOrWasSteam();
                var diag = SteamDiagnosticsLogic.classifyPipe(isSteam,
                        (int) Math.min(segment.amountMb(), Integer.MAX_VALUE),
                        (int) Math.min(segment.ratedVolumeMb(), Integer.MAX_VALUE),
                        segment.pressureBar(), segment.isOverpressured(),
                        segment.hasReliefValve((ServerLevel) helper.getLevel()),
                        (int) Math.min(segment.effectiveSupplyMb(), Integer.MAX_VALUE),
                        (int) Math.min(segment.effectiveDemandMb(), Integer.MAX_VALUE),
                        false);
                helper.assertTrue(diag.code() == SteamDiagnosticsLogic.DiagnosticCode.NONE,
                        "active pipeline diagnostics should be NONE but was " + diag.code()
                                + " supply=" + segment.effectiveSupplyMb()
                                + " demand=" + segment.effectiveDemandMb());
            });
        });
    }
}
