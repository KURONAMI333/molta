package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.machine.GeoVoxelShapeLoader;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.block.LargeBronzeTankBlock;
import com.kuronami.molta.registry.block.SteamBoilerBlock;
import com.kuronami.molta.registry.block.SteamBreakerBlock;
import com.kuronami.molta.registry.block.SubterraneanBoreBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaCoreRegressionGameTests {

    private static Direction placementFacing(GameTestHelper helper, BlockPos target, Block block,
            float yRot, boolean sneaking) {
        var player = FakePlayerFactory.getMinecraft(helper.getLevel());
        player.setXRot(0.0F);
        player.setYRot(yRot);
        player.setYHeadRot(yRot);
        player.setShiftKeyDown(sneaking);
        try {
            BlockPos abs = helper.absolutePos(target);
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false);
            BlockPlaceContext context = new BlockPlaceContext(player, InteractionHand.MAIN_HAND,
                    new ItemStack(block), hit);
            BlockState state = block.getStateForPlacement(context);
            return state == null ? null : state.getValue(SteamBreakerBlock.FACING);
        } finally {
            player.setShiftKeyDown(false);
        }
    }

    private static Direction boreFacing(GameTestHelper helper, BlockPos target, float yRot, boolean sneaking) {
        var player = FakePlayerFactory.getMinecraft(helper.getLevel());
        player.setXRot(0.0F);
        player.setYRot(yRot);
        player.setYHeadRot(yRot);
        player.setShiftKeyDown(sneaking);
        try {
            BlockPos abs = helper.absolutePos(target);
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false);
            BlockPlaceContext context = new BlockPlaceContext(player, InteractionHand.MAIN_HAND,
                    new ItemStack(ModBlocks.SUBTERRANEAN_BORE.get()), hit);
            BlockState state = ModBlocks.SUBTERRANEAN_BORE.get().getStateForPlacement(context);
            return state == null ? null : state.getValue(SubterraneanBoreBlock.FACING);
        } finally {
            player.setShiftKeyDown(false);
        }
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void proxyCollisionShapeMatchesGeoForCachedLookup(GameTestHelper helper) {
        // Steam boiler proxy above the controller: the 2-arg cached lookup must
        // evaluate the geo cell shape, never a cached full block.
        BlockPos boilerPos = new BlockPos(2, 2, 2);
        BlockState boilerState = ModBlocks.STEAM_BOILER.get().defaultBlockState()
                .setValue(SteamBoilerBlock.FACING, Direction.NORTH);
        helper.setBlock(boilerPos, boilerState);
        ModBlocks.STEAM_BOILER.get().setPlacedBy(helper.getLevel(), helper.absolutePos(boilerPos),
                boilerState, null, ItemStack.EMPTY);
        BlockPos proxyPos = boilerPos.above();
        helper.assertTrue(helper.getBlockState(proxyPos).is(ModBlocks.MACHINE_PART.get()),
                "steam boiler proxy missing");
        BlockPos absProxy = helper.absolutePos(proxyPos);
        VoxelShape cached = helper.getLevel().getBlockState(absProxy)
                .getCollisionShape(helper.getLevel(), absProxy);
        VoxelShape expected = GeoVoxelShapeLoader.geoCellShape("steam_boiler", Direction.NORTH, 0, 1, 0);
        helper.assertTrue(!expected.isEmpty(), "steam boiler upper geo cell is unexpectedly empty");
        helper.assertTrue(cached.toAabbs().equals(expected.toAabbs()),
                "cached proxy collision " + cached.toAabbs() + " != geo cell " + expected.toAabbs());
        helper.assertTrue(!cached.toAabbs().equals(Shapes.block().toAabbs()),
                "cached proxy collision collapsed to a full block");

        // Large bronze tank hollow centre cell keeps a full-block fallback.
        BlockPos tankPos = new BlockPos(6, 5, 5);
        BlockState tankState = ModBlocks.LARGE_BRONZE_TANK.get().defaultBlockState()
                .setValue(LargeBronzeTankBlock.FACING, Direction.NORTH);
        helper.setBlock(tankPos, tankState);
        ModBlocks.LARGE_BRONZE_TANK.get().setPlacedBy(helper.getLevel(), helper.absolutePos(tankPos),
                tankState, null, ItemStack.EMPTY);
        BlockPos centrePos = tankPos.above();
        helper.assertTrue(helper.getBlockState(centrePos).is(ModBlocks.MACHINE_PART.get()),
                "large bronze tank centre proxy missing");
        BlockPos absCentre = helper.absolutePos(centrePos);
        VoxelShape tankCached = helper.getLevel().getBlockState(absCentre)
                .getCollisionShape(helper.getLevel(), absCentre);
        helper.assertTrue(tankCached.toAabbs().equals(Shapes.block().toAabbs()),
                "hollow tank centre proxy collision is not the full-block fallback: " + tankCached.toAabbs());
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void steamBreakerPlacementFollowsConnectionPriority(GameTestHelper helper) {
        float eastYaw = -90.0F;
        Block breaker = ModBlocks.STEAM_BREAKER.get();
        Block pipe = ModBlocks.CAST_IRON_FLUID_PIPE.get();

        // Single connectable neighbour on the north side -> face its opposite (south).
        BlockPos p1 = new BlockPos(1, 2, 2);
        helper.setBlock(p1.north(), pipe);
        helper.assertTrue(placementFacing(helper, p1, breaker, eastYaw, false) == Direction.SOUTH,
                "steam breaker did not face away from a single steam pipe");

        // Same pipe but sneaking disables connection priority -> fallback keeps nearest (east).
        BlockPos p2 = new BlockPos(3, 2, 2);
        helper.setBlock(p2.north(), pipe);
        helper.assertTrue(placementFacing(helper, p2, breaker, eastYaw, true) == Direction.EAST,
                "sneaking steam breaker did not keep nearest looking direction");

        // No connectable neighbour: non-sneak reverses nearest, sneak keeps it.
        BlockPos p3 = new BlockPos(5, 2, 2);
        helper.assertTrue(placementFacing(helper, p3, breaker, eastYaw, false) == Direction.WEST,
                "non-sneaking steam breaker fallback was not reversed");
        BlockPos p4 = new BlockPos(7, 2, 2);
        helper.assertTrue(placementFacing(helper, p4, breaker, eastYaw, true) == Direction.EAST,
                "sneaking steam breaker fallback was not kept");

        // Non-fluid neighbour is ignored.
        BlockPos p5 = new BlockPos(1, 4, 2);
        helper.setBlock(p5.north(), Blocks.STONE);
        helper.assertTrue(placementFacing(helper, p5, breaker, eastYaw, false) == Direction.WEST,
                "non-connectable stone neighbour affected steam breaker facing");

        // Connectable neighbours on two axes fall back to nearest looking direction.
        BlockPos p6 = new BlockPos(3, 4, 2);
        helper.setBlock(p6.north(), pipe);
        helper.setBlock(p6.east(), pipe);
        helper.assertTrue(placementFacing(helper, p6, breaker, eastYaw, false) == Direction.WEST,
                "two-axis connections must fall back to nearest looking direction");

        // Generic water cauldrons and multi-fluid tanks must NOT hijack steam drill facing.
        BlockPos p7 = new BlockPos(6, 4, 2);
        helper.setBlock(p7.north(), Blocks.WATER_CAULDRON.defaultBlockState());
        helper.assertTrue(placementFacing(helper, p7, breaker, eastYaw, false) == Direction.WEST,
                "water cauldron hijacked steam breaker facing");

        BlockPos p8 = new BlockPos(4, 4, 4);
        helper.setBlock(p8.north(), ModBlocks.CAST_IRON_TANK.get().defaultBlockState());
        helper.assertTrue(placementFacing(helper, p8, breaker, eastYaw, false) == Direction.WEST,
                "generic cast iron tank hijacked steam breaker facing");

        // Steam-network devices (copper valve / pressure regulator) count as steam connections.
        BlockPos p9 = new BlockPos(6, 4, 6);
        helper.setBlock(p9.north(), ModBlocks.COPPER_VALVE.get().defaultBlockState());
        helper.assertTrue(placementFacing(helper, p9, breaker, eastYaw, false) == Direction.SOUTH,
                "steam valve neighbour did not influence steam breaker facing");

        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void subterraneanBorePlacementKeepsSneakHorizontalDirection(GameTestHelper helper) {
        float eastYaw = -90.0F;
        BlockPos target = new BlockPos(4, 3, 4);
        helper.assertTrue(boreFacing(helper, target, eastYaw, false) == Direction.WEST,
                "non-sneaking subterranean bore did not reverse the horizontal direction");
        helper.assertTrue(boreFacing(helper, target, eastYaw, true) == Direction.EAST,
                "sneaking subterranean bore did not keep the horizontal direction");

        helper.setBlock(target.above(), Blocks.STONE);
        helper.assertTrue(boreFacing(helper, target, eastYaw, false) == null,
                "subterranean bore accepted placement with an occupied footprint cell");
        helper.succeed();
    }
}
