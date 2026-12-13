package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.block.BrassSconceBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaArchitectureGameTests {

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void emberGrateAndBrassSconceEmitForgeLight(GameTestHelper helper) {
        BlockPos gratePos = new BlockPos(1, 2, 1);
        BlockPos floorPos = new BlockPos(3, 2, 1);
        BlockPos wallPos = new BlockPos(5, 2, 1);
        BlockPos wallEastPos = new BlockPos(7, 2, 1);
        helper.setBlock(gratePos, ModBlocks.EMBER_GRATE.get());
        helper.setBlock(floorPos, ModBlocks.BRASS_SCONCE.get().defaultBlockState());
        helper.setBlock(wallPos, ModBlocks.BRASS_SCONCE.get().defaultBlockState()
                .setValue(BrassSconceBlock.WALL, true)
                .setValue(BrassSconceBlock.FACING, Direction.NORTH));
        helper.setBlock(wallEastPos, ModBlocks.BRASS_SCONCE.get().defaultBlockState()
                .setValue(BrassSconceBlock.WALL, true)
                .setValue(BrassSconceBlock.FACING, Direction.EAST));

        helper.assertTrue(helper.getBlockState(gratePos).getLightEmission(
                        helper.getLevel(), helper.absolutePos(gratePos)) == 12,
                "ember grate light emission is not 12");
        helper.assertTrue(helper.getBlockState(floorPos).getLightEmission(
                        helper.getLevel(), helper.absolutePos(floorPos)) == 14,
                "brass sconce light emission is not 14");

        var floorShape = helper.getBlockState(floorPos)
                .getShape(helper.getLevel(), helper.absolutePos(floorPos));
        helper.assertTrue(!floorShape.isEmpty(), "floor brass sconce shape is empty");
        AABB floorBounds = floorShape.bounds();
        helper.assertTrue(floorBounds.maxY > 0.7 && floorBounds.maxY < 0.9,
                "floor brass sconce bounds wrong: " + floorBounds);
        helper.assertTrue(floorBounds.minX > 0.15 && floorBounds.maxX < 0.85
                        && floorBounds.minZ > 0.15 && floorBounds.maxZ < 0.85,
                "floor brass sconce bounds not model-sized: " + floorBounds);

        var wallShape = helper.getBlockState(wallPos)
                .getShape(helper.getLevel(), helper.absolutePos(wallPos));
        helper.assertTrue(!wallShape.isEmpty(), "wall brass sconce shape is empty");
        AABB wallBounds = wallShape.bounds();
        helper.assertTrue(wallBounds.maxZ > 0.9 && wallBounds.minZ > 0.25,
                "north wall brass sconce not compact against back wall: " + wallBounds);

        var wallEastShape = helper.getBlockState(wallEastPos)
                .getShape(helper.getLevel(), helper.absolutePos(wallEastPos));
        AABB wallEastBounds = wallEastShape.bounds();
        helper.assertTrue(wallEastBounds.minX < 0.05 && wallEastBounds.maxX < 0.8,
                "east wall brass sconce shape not rotated to east: " + wallEastBounds);

        // Placement poses: clicking a sturdy horizontal face mounts on the wall, otherwise floor-standing.
        var fakePlayer = FakePlayerFactory.getMinecraft(helper.getLevel());
        BlockPos targetPos = new BlockPos(4, 2, 3);
        helper.setBlock(targetPos, Blocks.STONE);
        var wallHit = new BlockHitResult(Vec3.atCenterOf(helper.absolutePos(targetPos)),
                Direction.NORTH, helper.absolutePos(targetPos), false);
        var wallContext = new BlockPlaceContext(fakePlayer, InteractionHand.MAIN_HAND,
                new ItemStack(ModItems.BRASS_SCONCE.get()), wallHit);
        var wallState = ModBlocks.BRASS_SCONCE.get().getStateForPlacement(wallContext);
        helper.assertTrue(wallState != null && wallState.getValue(BrassSconceBlock.WALL)
                        && wallState.getValue(BrassSconceBlock.FACING) == Direction.NORTH,
                "brass sconce horizontal-face placement did not mount on wall facing north");
        var rotated = wallState.rotate(net.minecraft.world.level.block.Rotation.CLOCKWISE_90);
        helper.assertTrue(rotated.getValue(BrassSconceBlock.FACING) == Direction.EAST
                        && rotated.getValue(BrassSconceBlock.WALL),
                "brass sconce rotate() did not rotate FACING");

        var floorHit = new BlockHitResult(Vec3.atCenterOf(helper.absolutePos(targetPos)),
                Direction.UP, helper.absolutePos(targetPos), false);
        var floorContext = new BlockPlaceContext(fakePlayer, InteractionHand.MAIN_HAND,
                new ItemStack(ModItems.BRASS_SCONCE.get()), floorHit);
        var floorState = ModBlocks.BRASS_SCONCE.get().getStateForPlacement(floorContext);
        helper.assertTrue(floorState != null && !floorState.getValue(BrassSconceBlock.WALL),
                "brass sconce top-face placement did not floor-stand");

        // Support the wall sconces so survival updates do not pop them before assertions finish.
        helper.setBlock(wallPos.south(), Blocks.STONE);
        helper.setBlock(wallEastPos.west(), Blocks.STONE);
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void forgedPillarAndGildedTilesPlaceAndDrop(GameTestHelper helper) {
        BlockPos pillarPos = new BlockPos(1, 2, 1);
        BlockPos tilesPos = new BlockPos(3, 2, 1);
        BlockPos ventPos = new BlockPos(5, 2, 1);
        BlockPos keystonePos = new BlockPos(7, 2, 1);

        helper.setBlock(pillarPos, ModBlocks.FORGED_PILLAR.get().defaultBlockState()
                .setValue(BlockStateProperties.AXIS, Direction.Axis.X));
        helper.assertTrue(helper.getBlockState(pillarPos).getValue(BlockStateProperties.AXIS)
                        == Direction.Axis.X,
                "forged pillar axis was not preserved");

        helper.setBlock(tilesPos, ModBlocks.GILDED_FORGE_TILES.get());
        helper.setBlock(ventPos, ModBlocks.STEAM_VENT_GRATE.get());
        helper.setBlock(keystonePos, ModBlocks.CARVED_DWARVEN_KEYSTONE.get());
        helper.assertTrue(helper.getBlockState(tilesPos).is(ModBlocks.GILDED_FORGE_TILES.get()),
                "gilded forge tiles did not place");
        helper.assertTrue(helper.getBlockState(ventPos).is(ModBlocks.STEAM_VENT_GRATE.get()),
                "steam vent grate did not place");
        helper.assertTrue(helper.getBlockState(keystonePos).is(ModBlocks.CARVED_DWARVEN_KEYSTONE.get()),
                "carved dwarven keystone did not place");

        helper.getLevel().destroyBlock(helper.absolutePos(tilesPos), true);
        helper.succeedWhen(() -> {
            var drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                    new AABB(helper.absolutePos(tilesPos)).inflate(2.0));
            boolean found = drops.stream().anyMatch(entity ->
                    entity.getItem().is(ModItems.GILDED_FORGE_TILES.get()));
            helper.assertTrue(found, "gilded forge tiles drop missing after break: " + drops);
        });
    }
}
