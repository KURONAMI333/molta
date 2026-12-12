package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.block.AbstractPipeBlock;
import com.kuronami.molta.registry.block.CastIronFluidPipeBlock;
import com.kuronami.molta.registry.block.CopperValveBlock;
import com.kuronami.molta.registry.block.PipeConnection;
import com.kuronami.molta.registry.blockentity.FluidPipeBlockEntity;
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

        // Hammer on a connected face toggles NORMAL <-> EXTRACT while keeping STRAIGHT_X.
        var fakePlayer = FakePlayerFactory.getMinecraft(helper.getLevel());
        var hammer = new ItemStack(ModItems.SMITHING_HAMMER.get());
        BlockHitResult hit = new BlockHitResult(
                Vec3.atCenterOf(helper.absolutePos(midPos)).add(0.5, 0, 0),
                Direction.EAST, helper.absolutePos(midPos), false);
        var ctx = new UseOnContext(helper.getLevel(), fakePlayer, InteractionHand.MAIN_HAND, hammer, hit);
        helper.assertTrue(((CastIronFluidPipeBlock) ModBlocks.CAST_IRON_FLUID_PIPE.get())
                        .onHammerUse(ctx).consumesAction(),
                "hammer use on connected face did not consume action");
        helper.assertTrue(helper.getBlockState(midPos).getValue(AbstractPipeBlock.EAST) == PipeConnection.EXTRACT,
                "hammer did not toggle EAST to EXTRACT");
        helper.assertTrue(helper.getBlockState(midPos).getValue(AbstractPipeBlock.SHAPE)
                        == com.kuronami.molta.registry.block.PipeVisual.STRAIGHT_X,
                "straight run with extract collar should remain STRAIGHT_X");

        // Adding a branch north switches the middle block to JOINT.
        helper.setBlock(northPos, ModBlocks.CAST_IRON_FLUID_PIPE.get());
        helper.assertTrue(helper.getBlockState(midPos).getValue(AbstractPipeBlock.SHAPE)
                        == com.kuronami.molta.registry.block.PipeVisual.JOINT,
                "T-junction pipe should switch to JOINT");
        helper.succeed();
    }
}
