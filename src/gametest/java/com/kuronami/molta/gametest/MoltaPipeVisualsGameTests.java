package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.block.AbstractPipeBlock;
import com.kuronami.molta.registry.block.PipeConnection;
import com.kuronami.molta.registry.blockentity.CastIronTankBlockEntity;
import com.kuronami.molta.registry.blockentity.FluidPipeBlockEntity;
import com.kuronami.molta.registry.blockentity.ItemPipeBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Map;

@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaPipeVisualsGameTests {

    private static InteractionResult hammer(GameTestHelper helper, BlockPos pos,
            double dx, double dy, double dz, Direction face) {
        var fakePlayer = FakePlayerFactory.getMinecraft(helper.getLevel());
        var hammer = new ItemStack(ModItems.SMITHING_HAMMER.get());
        BlockHitResult hit = new BlockHitResult(
                Vec3.atCenterOf(helper.absolutePos(pos)).add(dx, dy, dz),
                face, helper.absolutePos(pos), false);
        var ctx = new UseOnContext(helper.getLevel(), fakePlayer, InteractionHand.MAIN_HAND, hammer, hit);
        return ((AbstractPipeBlock) helper.getBlockState(pos).getBlock()).onHammerUse(ctx);
    }

    private static InteractionResult hammerSneakCentre(GameTestHelper helper, BlockPos pos) {
        var fakePlayer = FakePlayerFactory.getMinecraft(helper.getLevel());
        var hammerItem = new ItemStack(ModItems.SMITHING_HAMMER.get());
        BlockHitResult hit = new BlockHitResult(
                Vec3.atCenterOf(helper.absolutePos(pos)),
                Direction.EAST, helper.absolutePos(pos), false);
        var ctx = new UseOnContext(helper.getLevel(), fakePlayer, InteractionHand.MAIN_HAND, hammerItem, hit);
        fakePlayer.setShiftKeyDown(true);
        try {
            return ((AbstractPipeBlock) helper.getBlockState(pos).getBlock()).onHammerUse(ctx);
        } finally {
            fakePlayer.setShiftKeyDown(false);
        }
    }

    private static BlockState pipeState(Block block, Map<Direction, PipeConnection> connections) {
        BlockState state = block.defaultBlockState();
        for (Direction dir : Direction.values()) {
            state = state.setValue(AbstractPipeBlock.property(dir),
                    connections.getOrDefault(dir, PipeConnection.NONE));
        }
        return state;
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void allFluidPipeTiersDefaultToWindowed(GameTestHelper helper) {
        BlockPos castPos = new BlockPos(1, 2, 2);
        BlockPos bronzePos = new BlockPos(2, 2, 2);
        BlockPos cinderPos = new BlockPos(3, 2, 2);
        helper.setBlock(castPos, ModBlocks.CAST_IRON_FLUID_PIPE.get());
        helper.setBlock(bronzePos, ModBlocks.BRONZE_FLUID_PIPE.get());
        helper.setBlock(cinderPos, ModBlocks.CINDER_GOLD_FLUID_PIPE.get());
        helper.assertTrue(helper.getBlockState(castPos).getValue(AbstractPipeBlock.WINDOWED),
                "cast iron fluid pipe should default to windowed");
        helper.assertTrue(helper.getBlockState(bronzePos).getValue(AbstractPipeBlock.WINDOWED),
                "bronze fluid pipe should default to windowed");
        helper.assertTrue(helper.getBlockState(cinderPos).getValue(AbstractPipeBlock.WINDOWED),
                "cinder gold fluid pipe should default to windowed");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void sneakCentreHammerTogglesWindowWithoutBreakingExtract(GameTestHelper helper) {
        BlockPos destTankPos = new BlockPos(0, 2, 2);
        BlockPos pipePos = new BlockPos(1, 2, 2);
        BlockPos srcTankPos = new BlockPos(2, 2, 2);
        helper.setBlock(destTankPos, ModBlocks.CAST_IRON_TANK.get());
        helper.setBlock(pipePos, ModBlocks.CAST_IRON_FLUID_PIPE.get());
        helper.setBlock(srcTankPos, ModBlocks.CAST_IRON_TANK.get());

        helper.assertTrue(helper.getBlockState(pipePos).getValue(AbstractPipeBlock.WINDOWED),
                "pipe should start windowed");
        helper.assertTrue(helper.getBlockState(pipePos).getValue(AbstractPipeBlock.EAST)
                        == PipeConnection.NORMAL,
                "pipe beside tank should auto-connect NORMAL toward tank");

        // Sneak + centred click: window off, connection untouched.
        helper.assertTrue(hammerSneakCentre(helper, pipePos).consumesAction(),
                "sneak centre hammer did not consume action");
        helper.assertTrue(!helper.getBlockState(pipePos).getValue(AbstractPipeBlock.WINDOWED),
                "sneak centre hammer did not turn the window off");
        helper.assertTrue(helper.getBlockState(pipePos).getValue(AbstractPipeBlock.EAST)
                        == PipeConnection.NORMAL,
                "window toggle must not disturb the EAST connection");

        // Plain edge hammer still cycles NORMAL -> EXTRACT (window state preserved).
        helper.assertTrue(hammer(helper, pipePos, 0.5, 0, 0, Direction.EAST).consumesAction(),
                "edge hammer toward tank did not consume action");
        helper.assertTrue(helper.getBlockState(pipePos).getValue(AbstractPipeBlock.EAST)
                        == PipeConnection.EXTRACT,
                "edge hammer did not cycle tank face NORMAL -> EXTRACT after window toggle");
        helper.assertTrue(!helper.getBlockState(pipePos).getValue(AbstractPipeBlock.WINDOWED),
                "arm cycling must not change the window state");

        // Sneak + centred click again: window back on, EXTRACT preserved.
        helper.assertTrue(hammerSneakCentre(helper, pipePos).consumesAction(),
                "second sneak centre hammer did not consume action");
        helper.assertTrue(helper.getBlockState(pipePos).getValue(AbstractPipeBlock.WINDOWED),
                "second sneak centre hammer did not turn the window back on");
        helper.assertTrue(helper.getBlockState(pipePos).getValue(AbstractPipeBlock.EAST)
                        == PipeConnection.EXTRACT,
                "window re-enable must not disturb the EXTRACT face");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 300)
    public static void windowedFluidPipeSyncsRenderFluidOnInflow(GameTestHelper helper) {
        BlockPos destTankPos = new BlockPos(0, 2, 2);
        BlockPos pipeAPos = new BlockPos(1, 2, 2);
        BlockPos pipeBPos = new BlockPos(2, 2, 2);
        BlockPos srcTankPos = new BlockPos(3, 2, 2);

        helper.setBlock(destTankPos, ModBlocks.CAST_IRON_TANK.get());
        helper.setBlock(pipeAPos, ModBlocks.CAST_IRON_FLUID_PIPE.get());
        helper.setBlock(pipeBPos, ModBlocks.CAST_IRON_FLUID_PIPE.get());
        helper.setBlock(srcTankPos, ModBlocks.CAST_IRON_TANK.get());

        helper.assertTrue(helper.getBlockState(pipeBPos).getValue(AbstractPipeBlock.WINDOWED),
                "extract pipe should be windowed by default");
        helper.assertTrue(hammer(helper, pipeBPos, 0.5, 0, 0, Direction.EAST).consumesAction(),
                "hammer toward tank did not consume action");
        helper.assertTrue(helper.getBlockState(pipeBPos).getValue(AbstractPipeBlock.EAST)
                        == PipeConnection.EXTRACT,
                "hammer did not cycle tank face to EXTRACT");

        CastIronTankBlockEntity srcTank = helper.getBlockEntity(srcTankPos);
        int filled = srcTank.getFluidHandler().fill(new MoltaFluidStack(Fluids.WATER, 1000),
                MoltaFluidHandler.FluidAction.EXECUTE);
        helper.assertTrue(filled > 0, "source tank accepted no water in test setup");

        helper.succeedWhen(() -> {
            helper.assertBlockEntityData(pipeBPos,
                    (FluidPipeBlockEntity be) -> !be.getRenderFluid().isEmpty()
                            && be.getRenderFluid().getAmount() > 0,
                    () -> "windowed pipe did not sync a render fluid on inflow");
            helper.assertBlockEntityData(destTankPos,
                    (CastIronTankBlockEntity be) -> be.getCombinedFluid().getAmount() > 0,
                    () -> "water never reached the destination tank");
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void bentItemTubeRouteReconstructsAndDelivers(GameTestHelper helper) {
        BlockPos sourceChestPos = new BlockPos(1, 2, 2);
        BlockPos pipeStartPos = new BlockPos(2, 2, 2);
        BlockPos pipeMidPos = new BlockPos(3, 2, 2);
        BlockPos pipeTurnPos = new BlockPos(4, 2, 2);
        BlockPos pipeArrivalPos = new BlockPos(4, 2, 1);
        BlockPos destChestPos = new BlockPos(4, 2, 0);

        helper.setBlock(sourceChestPos, Blocks.CHEST);
        ChestBlockEntity source = helper.getBlockEntity(sourceChestPos);
        source.setItem(0, new ItemStack(Items.COBBLESTONE, 8));
        helper.setBlock(pipeStartPos, pipeState(ModBlocks.CAST_IRON_ITEM_PIPE.get(), Map.of(
                Direction.WEST, PipeConnection.EXTRACT,
                Direction.EAST, PipeConnection.NORMAL)));
        helper.setBlock(pipeMidPos, pipeState(ModBlocks.CAST_IRON_ITEM_PIPE.get(), Map.of(
                Direction.WEST, PipeConnection.NORMAL,
                Direction.EAST, PipeConnection.NORMAL)));
        helper.setBlock(pipeTurnPos, pipeState(ModBlocks.CAST_IRON_ITEM_PIPE.get(), Map.of(
                Direction.WEST, PipeConnection.NORMAL,
                Direction.NORTH, PipeConnection.NORMAL)));
        helper.setBlock(pipeArrivalPos, pipeState(ModBlocks.CAST_IRON_ITEM_PIPE.get(), Map.of(
                Direction.SOUTH, PipeConnection.NORMAL,
                Direction.NORTH, PipeConnection.NORMAL)));
        helper.setBlock(destChestPos, Blocks.CHEST);

        // Route reconstruction: start pipe -> east -> east -> north -> arrival pipe.
        ItemPipeBlockEntity startPipe = helper.getBlockEntity(pipeStartPos);
        var routes = startPipe.collectDestinationsWithPaths((ServerLevel) helper.getLevel());
        BlockPos arrivalWorld = helper.absolutePos(pipeArrivalPos);
        boolean found = false;
        for (ItemPipeBlockEntity.Destination route : routes) {
            if (route.pipePos().equals(arrivalWorld)) {
                found = true;
                helper.assertTrue(route.dirSteps().length == 3,
                        "bent tube route should have 3 steps, got " + route.dirSteps().length);
                helper.assertTrue(route.dirSteps()[0] == (byte) Direction.EAST.ordinal(),
                        "bent tube route step 0 should be EAST");
                helper.assertTrue(route.dirSteps()[1] == (byte) Direction.EAST.ordinal(),
                        "bent tube route step 1 should be EAST");
                helper.assertTrue(route.dirSteps()[2] == (byte) Direction.NORTH.ordinal(),
                        "bent tube route step 2 should be NORTH");
            }
        }
        helper.assertTrue(found, "no destination route ended at the arrival pipe");

        helper.succeedWhen(() -> helper.assertBlockEntityData(destChestPos,
                (ChestBlockEntity be) -> {
                    for (int i = 0; i < be.getContainerSize(); i++) {
                        if (be.getItem(i).is(Items.COBBLESTONE)) {
                            return true;
                        }
                    }
                    return false;
                },
                () -> "destination chest received no cobblestone through the bent tube"));
    }
}
