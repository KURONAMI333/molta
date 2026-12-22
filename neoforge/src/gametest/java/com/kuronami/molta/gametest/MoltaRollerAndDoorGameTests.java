package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.block.HeavyBlastDoorBlock;
import com.kuronami.molta.registry.block.SteamRollerBlock;
import com.kuronami.molta.registry.blockentity.HeavyBlastDoorBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamRollerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaRollerAndDoorGameTests {

    private static void placeFloor(GameTestHelper helper) {
        for (int x = 2; x <= 6; x++) {
            for (int z = 1; z <= 7; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
    }

    private static HeavyBlastDoorBlockEntity placeDoor(GameTestHelper helper, BlockPos pos,
            Direction facing, boolean autoMode) {
        helper.setBlock(pos, ModBlocks.HEAVY_BLAST_DOOR.get().defaultBlockState()
                .setValue(HeavyBlastDoorBlock.FACING, facing)
                .setValue(HeavyBlastDoorBlock.AUTO_MODE, autoMode));
        for (Vec3i offset : HeavyBlastDoorBlock.FOOTPRINT.worldOffsets(facing)) {
            helper.setBlock(pos.offset(offset),
                    MachineFootprint.withOffset(ModBlocks.BLAST_DOOR_PART.get(), offset));
        }
        return helper.getBlockEntity(pos);
    }

    private static boolean doorOpen(GameTestHelper helper, BlockPos pos) {
        BlockState state = helper.getBlockState(pos);
        return state.is(ModBlocks.HEAVY_BLAST_DOOR.get()) && state.getValue(HeavyBlastDoorBlock.OPEN);
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 300)
    public static void steamRollerRollsIngotToPlateOneToOne(GameTestHelper helper) {
        BlockPos rollerPos = new BlockPos(2, 2, 2);
        Direction facing = Direction.EAST;
        helper.setBlock(rollerPos, ModBlocks.STEAM_ROLLER.get().defaultBlockState()
                .setValue(SteamRollerBlock.FACING, facing));
        for (Vec3i offset : SteamRollerBlock.FOOTPRINT.worldOffsets(facing)) {
            helper.setBlock(rollerPos.offset(offset),
                    MachineFootprint.withOffset(ModBlocks.MACHINE_PART.get(), offset));
        }
        SteamRollerBlockEntity roller = helper.getBlockEntity(rollerPos);
        roller.getSteamTank().fill(new MoltaFluidStack(ModFluids.STEAM.get(), 4000), MoltaFluidHandler.FluidAction.EXECUTE);
        roller.getInventory().setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 1));
        helper.succeedWhen(() -> helper.assertBlockEntityData(rollerPos,
                (SteamRollerBlockEntity be) -> be.getInventory().getStackInSlot(1).is(ModItems.IRON_PLATE.get())
                        && be.getInventory().getStackInSlot(0).isEmpty(),
                () -> "steam roller did not roll one iron ingot into one iron plate"));
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void blastDoorIgnoresHostileMob(GameTestHelper helper) {
        placeFloor(helper);
        BlockPos doorPos = new BlockPos(4, 2, 4);
        placeDoor(helper, doorPos, Direction.NORTH, true);
        LivingEntity zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(4, 2, 2));
        zombie.setInvulnerable(true);
        int[] observedTicks = {0};
        boolean[] everOpened = {false};
        helper.succeedWhen(() -> {
            observedTicks[0]++;
            if (doorOpen(helper, doorPos)) {
                everOpened[0] = true;
            }
            helper.assertTrue(!everOpened[0], "blast door opened for a hostile mob");
            helper.assertTrue(observedTicks[0] >= 40, "still observing the hostile mob");
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void blastDoorAutoOpensForActiveSteamAutomaton(GameTestHelper helper) {
        placeFloor(helper);
        BlockPos doorPos = new BlockPos(4, 2, 4);
        placeDoor(helper, doorPos, Direction.NORTH, true);
        var automaton = com.kuronami.molta.registry.ModEntities.STEAM_AUTOMATON.get().create(helper.getLevel());
        helper.assertTrue(automaton != null, "failed to create steam automaton");
        BlockPos absSpawn = helper.absolutePos(new BlockPos(4, 2, 2));
        automaton.moveTo(absSpawn.getX() + 0.5, absSpawn.getY(), absSpawn.getZ() + 0.5, 0.0F, 0.0F);
        automaton.setSteamMb(4000);
        automaton.setBehaviorMode(com.kuronami.molta.entity.SteamAutomatonEntity.BehaviorMode.WAIT);
        helper.getLevel().addFreshEntity(automaton);
        helper.succeedWhen(() -> helper.assertTrue(doorOpen(helper, doorPos),
                "blast door did not auto-open for active steam automaton"));
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void blastDoorRefusesCloseWhileEntityInside(GameTestHelper helper) {
        placeFloor(helper);
        BlockPos doorPos = new BlockPos(4, 2, 4);
        HeavyBlastDoorBlockEntity door = placeDoor(helper, doorPos, Direction.NORTH, false);
        helper.assertTrue(door.setOpen(true), "blast door refused to open while empty");
        helper.spawnWithNoFreeWill(EntityType.PIG, doorPos);
        helper.assertTrue(!door.setOpen(false),
                "blast door agreed to close while an entity stood in the doorway");
        helper.assertTrue(doorOpen(helper, doorPos),
                "blast door closed while an entity stood in the doorway");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void blastDoorOpenClearsPassageCollision(GameTestHelper helper) {
        placeFloor(helper);
        BlockPos doorPos = new BlockPos(4, 2, 4);
        Direction facing = Direction.NORTH;
        HeavyBlastDoorBlockEntity door = placeDoor(helper, doorPos, facing, false);

        BlockPos centreMid = doorPos.above(1);
        BlockPos centreTop = doorPos.above(2);
        // Closed: the leaf is thin (geo-matched), not a full block, but solid.
        for (BlockPos cellPos : occupiedCells(doorPos, facing)) {
            VoxelShape shape = collisionAt(helper, cellPos);
            helper.assertTrue(!shape.isEmpty(),
                    "closed blast door cell at " + cellPos + " is not solid");
        }
        VoxelShape closedCentre = collisionAt(helper, centreMid);
        helper.assertTrue(closedCentre.bounds().maxZ - closedCentre.bounds().minZ < 1.0,
                "closed blast door leaf is not thin: " + closedCentre.bounds());

        helper.assertTrue(door.setOpen(true), "blast door refused to open while empty");

        // Open centre: no outline and no collision left behind.
        BlockState centreState = helper.getBlockState(centreMid);
        helper.assertTrue(centreState.getShape(helper.getLevel(), centreMid, CollisionContext.empty()).isEmpty(),
                "open blast door centre (0,1,0) outline is not empty");
        helper.assertTrue(collisionAt(helper, centreMid).isEmpty(),
                "open blast door centre (0,1,0) still collides");
        // Open controller: empty collision over a thin 2px threshold outline.
        helper.assertTrue(collisionAt(helper, doorPos).isEmpty(),
                "open blast door controller cell still collides");
        VoxelShape threshold = helper.getBlockState(doorPos)
                .getShape(helper.getLevel(), doorPos, CollisionContext.empty());
        helper.assertTrue(!threshold.isEmpty(), "open blast door threshold outline is missing");
        helper.assertTrue(threshold.bounds().maxY <= 2.0 / 16.0 + 1e-9,
                "open blast door threshold is thicker than 2px: " + threshold.bounds());
        // Open lintel and side columns (slid-in leaves) stay solid and outlined.
        helper.assertTrue(!helper.getBlockState(centreTop)
                        .getShape(helper.getLevel(), centreTop, CollisionContext.empty()).isEmpty(),
                "open blast door lintel (0,2,0) outline is empty");
        helper.assertTrue(!collisionAt(helper, centreTop).isEmpty(),
                "open blast door lintel (0,2,0) collision is empty");
        for (BlockPos column : new BlockPos[] {
                doorPos.west(), doorPos.east(), doorPos.west().above(), doorPos.east().above()}) {
            helper.assertTrue(!collisionAt(helper, column).isEmpty(),
                    "open blast door side column at " + column + " lost its collision");
            helper.assertTrue(!helper.getBlockState(column)
                            .getShape(helper.getLevel(), column, CollisionContext.empty()).isEmpty(),
                    "open blast door side column at " + column + " lost its outline");
        }
        helper.succeed();
    }

    private static java.util.List<BlockPos> occupiedCells(BlockPos masterPos, Direction facing) {
        java.util.List<BlockPos> cells = new java.util.ArrayList<>();
        cells.add(masterPos);
        for (Vec3i offset : HeavyBlastDoorBlock.FOOTPRINT.worldOffsets(facing)) {
            cells.add(masterPos.offset(offset));
        }
        return cells;
    }

    private static VoxelShape collisionAt(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockState(pos)
                .getCollisionShape(helper.getLevel(), pos, CollisionContext.empty());
    }
}
