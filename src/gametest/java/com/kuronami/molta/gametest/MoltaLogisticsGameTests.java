package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.block.AbstractPipeBlock;
import com.kuronami.molta.registry.block.CastIronFluidPipeBlock;
import com.kuronami.molta.registry.block.CopperValveBlock;
import com.kuronami.molta.registry.block.PipeConnection;
import com.kuronami.molta.registry.blockentity.CastIronTankBlockEntity;
import com.kuronami.molta.registry.blockentity.FluidPipeBlockEntity;
import com.kuronami.molta.registry.blockentity.IPipeBlockedFaces;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Map;

@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaLogisticsGameTests {
    private static final BlockPos WATER_WEST = new BlockPos(0, 4, 4);
    private static final BlockPos WATER_BELOW = new BlockPos(1, 3, 4);
    private static final BlockPos INTAKE = new BlockPos(1, 4, 4);
    private static final BlockPos PIPE_UPSTREAM = new BlockPos(2, 4, 4);
    private static final BlockPos VALVE = new BlockPos(3, 4, 4);
    private static final BlockPos PIPE_DOWNSTREAM = new BlockPos(4, 4, 4);

    private static final BlockPos SOURCE_CHEST = new BlockPos(1, 4, 4);
    private static final BlockPos ITEM_PIPE_EXTRACT = new BlockPos(2, 4, 4);
    private static final BlockPos ITEM_PIPE_MIDDLE = new BlockPos(3, 4, 4);
    private static final BlockPos DEST_CHEST = new BlockPos(4, 4, 4);

    private static net.minecraft.world.InteractionResult hammer(GameTestHelper helper, BlockPos pos,
            double dx, double dy, double dz, Direction face) {
        var fakePlayer = FakePlayerFactory.getMinecraft(helper.getLevel());
        var hammer = new ItemStack(ModItems.SMITHING_HAMMER.get());
        BlockHitResult hit = new BlockHitResult(
                Vec3.atCenterOf(helper.absolutePos(pos)).add(dx, dy, dz),
                face, helper.absolutePos(pos), false);
        var ctx = new UseOnContext(helper.getLevel(), fakePlayer, InteractionHand.MAIN_HAND, hammer, hit);
        return ((CastIronFluidPipeBlock) ModBlocks.CAST_IRON_FLUID_PIPE.get()).onHammerUse(ctx);
    }

    private static boolean blocked(GameTestHelper helper, BlockPos pos, Direction dir) {
        return helper.getBlockEntity(pos) instanceof IPipeBlockedFaces faces && faces.isFaceBlocked(dir);
    }

    private static BlockState pipeState(Block block, Map<Direction, PipeConnection> connections) {
        BlockState state = block.defaultBlockState();
        for (Direction dir : Direction.values()) {
            state = state.setValue(AbstractPipeBlock.property(dir),
                    connections.getOrDefault(dir, PipeConnection.NONE));
        }
        return state;
    }

    private static void setupFluidLine(GameTestHelper helper, boolean valveOpen) {
        helper.setBlock(WATER_WEST, Blocks.WATER);
        helper.setBlock(WATER_BELOW, Blocks.WATER);
        helper.setBlock(INTAKE, ModBlocks.WATER_INTAKE.get());
        helper.setBlock(PIPE_UPSTREAM, pipeState(ModBlocks.CAST_IRON_FLUID_PIPE.get(), Map.of(
                Direction.WEST, PipeConnection.NORMAL,
                Direction.EAST, PipeConnection.NORMAL)));
        helper.setBlock(VALVE, ModBlocks.COPPER_VALVE.get().defaultBlockState()
                .setValue(CopperValveBlock.FACING, Direction.EAST)
                .setValue(CopperValveBlock.OPEN, valveOpen));
        helper.setBlock(PIPE_DOWNSTREAM, pipeState(ModBlocks.CAST_IRON_FLUID_PIPE.get(), Map.of(
                Direction.WEST, PipeConnection.NORMAL)));
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void waterReachesDownstreamThroughOpenValve(GameTestHelper helper) {
        setupFluidLine(helper, true);
        helper.succeedWhen(() -> helper.assertBlockEntityData(PIPE_DOWNSTREAM,
                (FluidPipeBlockEntity be) -> be.getFluidAmount() > 0,
                () -> "downstream fluid pipe received no water"));
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void closedValveKeepsDownstreamEmpty(GameTestHelper helper) {
        setupFluidLine(helper, false);
        helper.runAfterDelay(40, () -> {
            helper.assertBlockEntityData(PIPE_UPSTREAM,
                    (FluidPipeBlockEntity be) -> be.getFluidAmount() > 0,
                    () -> "upstream fluid pipe received no water");
            helper.assertBlockEntityData(PIPE_DOWNSTREAM,
                    (FluidPipeBlockEntity be) -> be.getFluidAmount() == 0,
                    () -> "downstream fluid pipe received water through a closed valve");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void itemsMoveThroughItemPipes(GameTestHelper helper) {
        helper.setBlock(SOURCE_CHEST, Blocks.CHEST);
        ChestBlockEntity source = helper.getBlockEntity(SOURCE_CHEST);
        source.setItem(0, new ItemStack(Items.COBBLESTONE, 8));
        helper.setBlock(ITEM_PIPE_EXTRACT, pipeState(ModBlocks.CAST_IRON_ITEM_PIPE.get(), Map.of(
                Direction.WEST, PipeConnection.EXTRACT,
                Direction.EAST, PipeConnection.NORMAL)));
        helper.setBlock(ITEM_PIPE_MIDDLE, pipeState(ModBlocks.CAST_IRON_ITEM_PIPE.get(), Map.of(
                Direction.WEST, PipeConnection.NORMAL,
                Direction.EAST, PipeConnection.NORMAL)));
        helper.setBlock(DEST_CHEST, Blocks.CHEST);
        helper.succeedWhen(() -> helper.assertBlockEntityData(DEST_CHEST,
                (ChestBlockEntity be) -> {
                    for (int i = 0; i < be.getContainerSize(); i++) {
                        if (be.getItem(i).is(Items.COBBLESTONE)) {
                            return true;
                        }
                    }
                    return false;
                },
                () -> "destination chest received no cobblestone"));
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void pipeComputesContinuousStraightAndJointShapes(GameTestHelper helper) {
        BlockPos westPos = new BlockPos(1, 2, 2);
        BlockPos midPos = new BlockPos(2, 2, 2);
        BlockPos eastPos = new BlockPos(3, 2, 2);
        BlockPos northPos = new BlockPos(2, 2, 1);

        helper.setBlock(midPos, ModBlocks.CAST_IRON_FLUID_PIPE.get());
        helper.assertTrue(helper.getBlockState(midPos).getValue(AbstractPipeBlock.SHAPE)
                        == com.kuronami.molta.registry.block.PipeVisual.JOINT,
                "isolated fluid pipe should start as JOINT");

        helper.setBlock(westPos, ModBlocks.CAST_IRON_FLUID_PIPE.get());
        helper.setBlock(eastPos, ModBlocks.CAST_IRON_FLUID_PIPE.get());
        helper.assertTrue(helper.getBlockState(midPos).getValue(AbstractPipeBlock.SHAPE)
                        == com.kuronami.molta.registry.block.PipeVisual.STRAIGHT_X,
                "E-W connected fluid pipe should become seamless STRAIGHT_X");

        // Hammer on a pipe-pipe face symmetrically blocks / reconnects both sides.
        helper.assertTrue(hammer(helper, midPos, 0.5, 0, 0, Direction.EAST).consumesAction(),
                "hammer use on connected face did not consume action");
        helper.assertTrue(helper.getBlockState(midPos).getValue(AbstractPipeBlock.EAST) == PipeConnection.NONE,
                "hammer did not block EAST toward neighbouring pipe");
        helper.assertTrue(helper.getBlockState(eastPos).getValue(AbstractPipeBlock.WEST) == PipeConnection.NONE,
                "hammer did not symmetrically block WEST on neighbouring pipe");
        helper.assertTrue(blocked(helper, midPos, Direction.EAST) && blocked(helper, eastPos, Direction.WEST),
                "blockedMask not set symmetrically on pipe-pipe hammer block");

        // Re-clicking the core face reconnects both sides (fully reversible).
        helper.assertTrue(hammer(helper, midPos, 0.5, 0, 0, Direction.EAST).consumesAction(),
                "hammer re-click on blocked face did not consume action");
        helper.assertTrue(helper.getBlockState(midPos).getValue(AbstractPipeBlock.EAST) == PipeConnection.NORMAL,
                "hammer did not reconnect EAST");
        helper.assertTrue(helper.getBlockState(eastPos).getValue(AbstractPipeBlock.WEST) == PipeConnection.NORMAL,
                "hammer did not symmetrically reconnect WEST on neighbouring pipe");
        helper.assertTrue(!blocked(helper, midPos, Direction.EAST) && !blocked(helper, eastPos, Direction.WEST),
                "blockedMask not cleared on reconnect");
        helper.assertTrue(helper.getBlockState(midPos).getValue(AbstractPipeBlock.SHAPE)
                        == com.kuronami.molta.registry.block.PipeVisual.STRAIGHT_X,
                "reconnected straight run should remain STRAIGHT_X");

        // Adding a branch north switches the middle block to JOINT.
        helper.setBlock(northPos, ModBlocks.CAST_IRON_FLUID_PIPE.get());
        helper.assertTrue(helper.getBlockState(midPos).getValue(AbstractPipeBlock.SHAPE)
                        == com.kuronami.molta.registry.block.PipeVisual.JOINT,
                "T-junction pipe should switch to JOINT");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void hammerNeverGrowsBranchIntoAir(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        helper.setBlock(pos, ModBlocks.CAST_IRON_FLUID_PIPE.get());
        for (Direction face : Direction.values()) {
            var result = hammer(helper, pos, 0, 0, 0, face);
            helper.assertTrue(result == net.minecraft.world.InteractionResult.PASS,
                    "hammer on isolated pipe face " + face + " should PASS, not grow a branch into air");
            helper.assertTrue(helper.getBlockState(pos).getValue(AbstractPipeBlock.property(face))
                            == PipeConnection.NONE,
                    "isolated pipe grew a branch toward " + face);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 300)
    public static void hammerCyclesTankEndpointAndExtractsWater(GameTestHelper helper) {
        BlockPos destTankPos = new BlockPos(0, 2, 2);
        BlockPos pipeAPos = new BlockPos(1, 2, 2);
        BlockPos pipeBPos = new BlockPos(2, 2, 2);
        BlockPos srcTankPos = new BlockPos(3, 2, 2);

        helper.setBlock(destTankPos, ModBlocks.CAST_IRON_TANK.get());
        helper.setBlock(pipeAPos, ModBlocks.CAST_IRON_FLUID_PIPE.get());
        helper.setBlock(pipeBPos, ModBlocks.CAST_IRON_FLUID_PIPE.get());
        helper.setBlock(srcTankPos, ModBlocks.CAST_IRON_TANK.get());

        helper.assertTrue(helper.getBlockState(pipeBPos).getValue(AbstractPipeBlock.EAST) == PipeConnection.NORMAL,
                "pipe beside tank should auto-connect NORMAL toward tank");

        // NORMAL -> EXTRACT
        helper.assertTrue(hammer(helper, pipeBPos, 0.5, 0, 0, Direction.EAST).consumesAction(),
                "hammer toward tank did not consume action");
        helper.assertTrue(helper.getBlockState(pipeBPos).getValue(AbstractPipeBlock.EAST) == PipeConnection.EXTRACT,
                "hammer did not cycle tank face NORMAL -> EXTRACT");
        helper.assertTrue(!blocked(helper, pipeBPos, Direction.EAST), "EXTRACT face must not be blocked");

        // EXTRACT -> NONE (blocked)
        hammer(helper, pipeBPos, 0.5, 0, 0, Direction.EAST);
        helper.assertTrue(helper.getBlockState(pipeBPos).getValue(AbstractPipeBlock.EAST) == PipeConnection.NONE,
                "hammer did not cycle tank face EXTRACT -> NONE");
        helper.assertTrue(blocked(helper, pipeBPos, Direction.EAST), "blocked tank face not marked blocked");

        // NONE(blocked) -> NORMAL via core-face re-click
        hammer(helper, pipeBPos, 0.5, 0, 0, Direction.EAST);
        helper.assertTrue(helper.getBlockState(pipeBPos).getValue(AbstractPipeBlock.EAST) == PipeConnection.NORMAL,
                "hammer did not cycle tank face NONE(blocked) -> NORMAL");
        helper.assertTrue(!blocked(helper, pipeBPos, Direction.EAST), "reconnected tank face still blocked");

        // Back to EXTRACT, fill source tank, water must be pulled through to destination tank.
        hammer(helper, pipeBPos, 0.5, 0, 0, Direction.EAST);
        helper.assertTrue(helper.getBlockState(pipeBPos).getValue(AbstractPipeBlock.EAST) == PipeConnection.EXTRACT,
                "hammer did not return tank face to EXTRACT");
        CastIronTankBlockEntity srcTank = helper.getBlockEntity(srcTankPos);
        int filled = srcTank.getFluidHandler().fill(new MoltaFluidStack(Fluids.WATER, 1000),
                MoltaFluidHandler.FluidAction.EXECUTE);
        helper.assertTrue(filled > 0, "source tank accepted no water in test setup");

        helper.succeedWhen(() -> helper.assertBlockEntityData(destTankPos,
                (CastIronTankBlockEntity be) -> be.getCombinedFluid().getAmount() > 0,
                () -> "water was not extracted from source tank through EXTRACT pipe"));
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void hammerOnNorthArmTopOfElbowSelectsNorthNotUp(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        BlockPos northPos = new BlockPos(2, 2, 1);
        BlockPos upPos = new BlockPos(2, 3, 2);
        helper.setBlock(pos, ModBlocks.CAST_IRON_FLUID_PIPE.get());
        helper.setBlock(northPos, ModBlocks.CAST_IRON_FLUID_PIPE.get());
        helper.setBlock(upPos, ModBlocks.CAST_IRON_FLUID_PIPE.get());
        helper.assertTrue(helper.getBlockState(pos).getValue(AbstractPipeBlock.NORTH) != PipeConnection.NONE,
                "elbow pipe did not connect NORTH");
        helper.assertTrue(helper.getBlockState(pos).getValue(AbstractPipeBlock.UP) != PipeConnection.NONE,
                "elbow pipe did not connect UP");
        // Top of the NORTH arm: ly=0.75, lz=0.15, clicked face UP.
        helper.assertTrue(hammer(helper, pos, 0, 0.25, -0.35, Direction.UP).consumesAction(),
                "hammer on north arm top did not consume action");
        helper.assertTrue(helper.getBlockState(pos).getValue(AbstractPipeBlock.NORTH) == PipeConnection.NONE,
                "hammer on north arm top did not toggle NORTH");
        helper.assertTrue(helper.getBlockState(pos).getValue(AbstractPipeBlock.UP) != PipeConnection.NONE,
                "hammer on north arm top must not toggle UP");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void fluidPipesAutoConnectToPressureDevicesOnAllFaces(GameTestHelper helper) {
        Block[] pipes = {
                ModBlocks.CAST_IRON_FLUID_PIPE.get(),
                ModBlocks.BRONZE_FLUID_PIPE.get(),
                ModBlocks.CINDER_GOLD_FLUID_PIPE.get()
        };
        Block[] devices = {
                ModBlocks.SAFETY_RELIEF_VALVE.get(),
                ModBlocks.PRESSURE_GAUGE.get(),
                ModBlocks.STEAM_WHISTLE.get(),
                ModBlocks.PRESSURE_REGULATOR.get(),
                ModBlocks.COPPER_PIPE_NOZZLE.get()
        };
        BlockPos devicePos = new BlockPos(4, 4, 4);
        for (Block pipeBlock : pipes) {
            for (Block deviceBlock : devices) {
                for (Direction dir : Direction.values()) {
                    BlockPos pipePos = devicePos.relative(dir);
                    Direction towardDevice = dir.getOpposite();
                    helper.setBlock(pipePos, Blocks.AIR);
                    helper.setBlock(devicePos, Blocks.AIR);
                    helper.setBlock(pipePos, pipeBlock);
                    helper.setBlock(devicePos, deviceBlock);
                    helper.assertTrue(
                            helper.getBlockState(pipePos).getValue(AbstractPipeBlock.property(towardDevice))
                                    == PipeConnection.NORMAL,
                            pipeBlock + " did not auto-connect toward " + deviceBlock + " on " + towardDevice);
                    helper.setBlock(devicePos, Blocks.AIR);
                    helper.assertTrue(
                            helper.getBlockState(pipePos).getValue(AbstractPipeBlock.property(towardDevice))
                                    == PipeConnection.NONE,
                            pipeBlock + " kept face " + towardDevice + " after removing " + deviceBlock);
                    helper.setBlock(devicePos, deviceBlock);
                    helper.assertTrue(
                            helper.getBlockState(pipePos).getValue(AbstractPipeBlock.property(towardDevice))
                                    == PipeConnection.NORMAL,
                            pipeBlock + " did not reconnect toward " + deviceBlock + " after re-adding it");
                    helper.setBlock(pipePos, Blocks.AIR);
                }
            }
        }
        helper.setBlock(devicePos, Blocks.AIR);
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void filledTankDoesNotPushIntoTankNormalFluidPipe(GameTestHelper helper) {
        BlockPos tankPos = new BlockPos(2, 2, 2);
        BlockPos pipePos = new BlockPos(3, 2, 2);
        helper.setBlock(pipePos, ModBlocks.CAST_IRON_FLUID_PIPE.get());
        helper.setBlock(tankPos, ModBlocks.CAST_IRON_TANK.get());
        helper.assertTrue(helper.getBlockState(pipePos).getValue(AbstractPipeBlock.WEST) == PipeConnection.NORMAL,
                "pipe beside tank should auto-connect NORMAL toward tank");
        CastIronTankBlockEntity tank = helper.getBlockEntity(tankPos);
        int filled = tank.getFluidHandler().fill(new MoltaFluidStack(Fluids.WATER, 1000),
                MoltaFluidHandler.FluidAction.EXECUTE);
        helper.assertTrue(filled > 0, "tank accepted no water in test setup");

        helper.runAfterDelay(30, () -> {
            FluidPipeBlockEntity pipe = helper.getBlockEntity(pipePos);
            helper.assertTrue(pipe.getFluidAmount() == 0,
                    "tank pushed water into a NORMAL fluid pipe; storage must need EXTRACT");
            helper.assertTrue(tank.getCombinedFluid().getAmount() == filled,
                    "tank drained into a NORMAL fluid pipe; storage must need EXTRACT");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void chestDoesNotPushIntoNormalItemPipe(GameTestHelper helper) {
        BlockPos sourceChestPos = new BlockPos(2, 2, 2);
        BlockPos pipePos = new BlockPos(3, 2, 2);
        BlockPos destChestPos = new BlockPos(4, 2, 2);
        helper.setBlock(sourceChestPos, Blocks.CHEST);
        ChestBlockEntity source = helper.getBlockEntity(sourceChestPos);
        source.setItem(0, new ItemStack(Items.COBBLESTONE, 8));
        helper.setBlock(pipePos, pipeState(ModBlocks.CAST_IRON_ITEM_PIPE.get(), Map.of(
                Direction.WEST, PipeConnection.NORMAL,
                Direction.EAST, PipeConnection.NORMAL)));
        helper.setBlock(destChestPos, Blocks.CHEST);

        helper.runAfterDelay(30, () -> {
            ChestBlockEntity dest = helper.getBlockEntity(destChestPos);
            boolean destEmpty = true;
            for (int i = 0; i < dest.getContainerSize(); i++) {
                if (!dest.getItem(i).isEmpty()) {
                    destEmpty = false;
                    break;
                }
            }
            helper.assertTrue(destEmpty,
                    "chest pushed items into a NORMAL item pipe; storage must need EXTRACT");
            helper.assertTrue(source.getItem(0).getCount() == 8,
                    "source chest lost items through a NORMAL item pipe");
            helper.succeed();
        });
    }
}
