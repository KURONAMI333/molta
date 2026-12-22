package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.block.HeavyBlastDoorBlock;
import com.kuronami.molta.registry.block.SteamBoilerBlock;
import com.kuronami.molta.registry.block.SteamRollerBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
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
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaPlacementGameTests {

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void multiCellMachinesStayPlacedWhenSetPlacedByRuns(GameTestHelper helper) {
        // Steam boiler (1x2x1): controller at (2,2,2), proxy directly above.
        BlockPos boilerPos = new BlockPos(2, 2, 2);
        Direction boilerFacing = Direction.NORTH;
        BlockState boilerState = ModBlocks.STEAM_BOILER.get().defaultBlockState()
                .setValue(SteamBoilerBlock.FACING, boilerFacing);
        helper.setBlock(boilerPos, boilerState);
        ModBlocks.STEAM_BOILER.get().setPlacedBy(helper.getLevel(), helper.absolutePos(boilerPos),
                boilerState, null, ItemStack.EMPTY);
        helper.assertTrue(helper.getBlockState(boilerPos).is(ModBlocks.STEAM_BOILER.get()),
                "steam boiler controller vanished after setPlacedBy");
        helper.getBlockEntity(boilerPos);
        for (Vec3i offset : SteamBoilerBlock.FOOTPRINT.worldOffsets(boilerFacing)) {
            helper.assertTrue(
                    helper.getBlockState(boilerPos.offset(offset)).is(ModBlocks.MACHINE_PART.get()),
                    "steam boiler proxy missing at offset " + offset);
        }

        // Steam roller (2 wide): controller at (4,2,2).
        BlockPos rollerPos = new BlockPos(4, 2, 2);
        Direction rollerFacing = Direction.EAST;
        BlockState rollerState = ModBlocks.STEAM_ROLLER.get().defaultBlockState()
                .setValue(SteamRollerBlock.FACING, rollerFacing);
        helper.setBlock(rollerPos, rollerState);
        ModBlocks.STEAM_ROLLER.get().setPlacedBy(helper.getLevel(), helper.absolutePos(rollerPos),
                rollerState, null, ItemStack.EMPTY);
        helper.assertTrue(helper.getBlockState(rollerPos).is(ModBlocks.STEAM_ROLLER.get()),
                "steam roller controller vanished after setPlacedBy");
        helper.getBlockEntity(rollerPos);
        for (Vec3i offset : SteamRollerBlock.FOOTPRINT.worldOffsets(rollerFacing)) {
            helper.assertTrue(
                    helper.getBlockState(rollerPos.offset(offset)).is(ModBlocks.MACHINE_PART.get()),
                    "steam roller proxy missing at offset " + offset);
        }

        // Heavy blast door (3x3x1): controller at (2,2,6), eight blast door parts.
        BlockPos doorPos = new BlockPos(2, 2, 6);
        Direction doorFacing = Direction.NORTH;
        BlockState doorState = ModBlocks.HEAVY_BLAST_DOOR.get().defaultBlockState()
                .setValue(HeavyBlastDoorBlock.FACING, doorFacing);
        helper.setBlock(doorPos, doorState);
        ModBlocks.HEAVY_BLAST_DOOR.get().setPlacedBy(helper.getLevel(), helper.absolutePos(doorPos),
                doorState, null, ItemStack.EMPTY);
        helper.assertTrue(helper.getBlockState(doorPos).is(ModBlocks.HEAVY_BLAST_DOOR.get()),
                "heavy blast door controller vanished after setPlacedBy");
        helper.getBlockEntity(doorPos);
        for (Vec3i offset : HeavyBlastDoorBlock.FOOTPRINT.worldOffsets(doorFacing)) {
            helper.assertTrue(
                    helper.getBlockState(doorPos.offset(offset)).is(ModBlocks.BLAST_DOOR_PART.get()),
                    "heavy blast door part missing at offset " + offset);
        }

        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void multiCellPlacementBlockedWhenSpaceOccupied(GameTestHelper helper) {
        BlockPos masterPos = new BlockPos(3, 2, 3);
        // Occupy the boiler's upper proxy cell (0,1,0) with stone.
        helper.setBlock(masterPos.above(), Blocks.STONE);

        var fakePlayer = FakePlayerFactory.getMinecraft(helper.getLevel());
        BlockHitResult hit = new BlockHitResult(
                Vec3.atCenterOf(helper.absolutePos(masterPos)),
                Direction.UP, helper.absolutePos(masterPos), false);
        BlockPlaceContext context = new BlockPlaceContext(fakePlayer, InteractionHand.MAIN_HAND,
                new ItemStack(ModBlocks.STEAM_BOILER.get()), hit);

        boolean canPlace = SteamBoilerBlock.FOOTPRINT.canPlace(
                helper.getLevel(), helper.absolutePos(masterPos), Direction.NORTH, context);
        helper.assertTrue(!canPlace,
                "boiler footprint accepted placement with its upper cell occupied by stone");
        BlockState placementState = ModBlocks.STEAM_BOILER.get().getStateForPlacement(context);
        helper.assertTrue(placementState == null,
                "boiler getStateForPlacement accepted placement with its upper cell occupied by stone");
        helper.succeed();
    }
}
