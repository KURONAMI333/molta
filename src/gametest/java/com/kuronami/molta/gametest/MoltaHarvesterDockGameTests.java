package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.entity.HarvesterBotEntity;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModEntities;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.block.AbstractPipeBlock;
import com.kuronami.molta.registry.block.PipeConnection;
import com.kuronami.molta.registry.block.SteamHarvesterDockBlock;
import com.kuronami.molta.registry.blockentity.SteamHarvesterDockBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import com.kuronami.molta.transfer.MoltaItemInventory;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaHarvesterDockGameTests {

    private static final int PLATFORM_Y = 1;

    private static void placeDock(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, ModBlocks.STEAM_HARVESTER_DOCK.get().defaultBlockState()
                .setValue(SteamHarvesterDockBlock.FACING, Direction.NORTH));
    }

    /** Solid ground under the dock, the pipe and the crops. */
    private static void placePlatform(GameTestHelper helper, BlockPos center) {
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                helper.setBlock(center.offset(dx, PLATFORM_Y - center.getY(), dz), Blocks.DIRT);
            }
        }
    }

    private static BlockState itemPipeState(Map<Direction, PipeConnection> connections) {
        BlockState state = ModBlocks.CAST_IRON_ITEM_PIPE.get().defaultBlockState();
        for (Direction dir : Direction.values()) {
            state = state.setValue(AbstractPipeBlock.property(dir),
                    connections.getOrDefault(dir, PipeConnection.NONE));
        }
        return AbstractPipeBlock.withComputedShape(state);
    }

    private static void fillSteam(SteamHarvesterDockBlockEntity dock) {
        dock.getSteamTank().fill(new MoltaFluidStack(ModFluids.STEAM.get(), 4000),
                MoltaFluidHandler.FluidAction.EXECUTE);
    }

    private static boolean bufferIsEmpty(SteamHarvesterDockBlockEntity dock) {
        for (int slot = 0; slot < dock.getInventory().getSlots(); slot++) {
            if (!dock.getInventory().getStackInSlot(slot).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 600)
    public static void harvesterDockHarvestsReplantsAndPushesToPipe(GameTestHelper helper) {
        BlockPos dockPos = new BlockPos(4, 2, 2);
        BlockPos pipePos = new BlockPos(3, 2, 2);
        BlockPos chestPos = new BlockPos(2, 2, 2);
        BlockPos cropPos = new BlockPos(6, 2, 2);

        placePlatform(helper, dockPos);
        placeDock(helper, dockPos);
        helper.setBlock(pipePos, itemPipeState(Map.of(
                Direction.WEST, PipeConnection.NORMAL,
                Direction.EAST, PipeConnection.NORMAL)));
        helper.setBlock(chestPos, Blocks.CHEST);
        helper.setBlock(cropPos.relative(Direction.DOWN), Blocks.FARMLAND);
        helper.setBlock(cropPos, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 7));

        SteamHarvesterDockBlockEntity dock = helper.getBlockEntity(dockPos);
        fillSteam(dock);

        helper.succeedWhen(() -> {
            BlockState cropState = helper.getBlockState(cropPos);
            helper.assertTrue(cropState.is(Blocks.WHEAT) && cropState.getValue(CropBlock.AGE) == 0,
                    "mature wheat was not replanted at age 0, state=" + cropState);
            helper.assertBlockEntityData(chestPos, (ChestBlockEntity be) -> {
                for (int slot = 0; slot < be.getContainerSize(); slot++) {
                    if (be.getItem(slot).is(Items.WHEAT)) {
                        return true;
                    }
                }
                return false;
            }, () -> "harvested wheat did not reach the pipe destination chest");
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void harvesterDockParksBotOnPedestal(GameTestHelper helper) {
        BlockPos dockPos = new BlockPos(4, 2, 2);
        placePlatform(helper, dockPos);
        placeDock(helper, dockPos);
        BlockPos dockAbs = helper.absolutePos(dockPos);

        helper.runAfterDelay(5, () -> {
            List<HarvesterBotEntity> bots = helper.getLevel().getEntitiesOfClass(HarvesterBotEntity.class,
                    new AABB(dockAbs).inflate(16.0D), bot -> dockAbs.equals(bot.getDockPos()));
            helper.assertTrue(!bots.isEmpty(), "harvester bot was not deployed by the dock");
            HarvesterBotEntity bot = bots.get(0);
            helper.assertTrue(bot.isDocked(), "idle harvester bot should be docked");
            double expectedY = dockAbs.getY() + 0.1875D;
            helper.assertTrue(Math.abs(bot.getY() - expectedY) < 0.05D,
                    "harvester bot is not parked on the dock pedestal: y=" + bot.getY()
                            + " expected=" + expectedY);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 400)
    public static void harvesterDockIgnoresImmatureCropsAndLogs(GameTestHelper helper) {
        BlockPos dockPos = new BlockPos(4, 2, 2);
        BlockPos immaturePos = new BlockPos(6, 2, 2);
        BlockPos logPos = new BlockPos(4, 2, 5);
        BlockPos saplingPos = new BlockPos(2, 2, 2);

        placePlatform(helper, dockPos);
        placeDock(helper, dockPos);
        helper.setBlock(immaturePos.relative(Direction.DOWN), Blocks.FARMLAND);
        helper.setBlock(immaturePos, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 3));
        helper.setBlock(logPos.relative(Direction.DOWN), Blocks.DIRT);
        helper.setBlock(logPos, Blocks.OAK_LOG);
        helper.setBlock(saplingPos.relative(Direction.DOWN), Blocks.DIRT);
        helper.setBlock(saplingPos, Blocks.OAK_SAPLING);

        SteamHarvesterDockBlockEntity dock = helper.getBlockEntity(dockPos);
        fillSteam(dock);

        helper.runAfterDelay(220, () -> {
            helper.assertTrue(helper.getBlockState(immaturePos).is(Blocks.WHEAT)
                            && helper.getBlockState(immaturePos).getValue(CropBlock.AGE) == 3,
                    "immature wheat was harvested");
            helper.assertTrue(helper.getBlockState(logPos).is(Blocks.OAK_LOG),
                    "the bot cut down a log");
            helper.assertTrue(helper.getBlockState(saplingPos).is(Blocks.OAK_SAPLING),
                    "the bot removed a sapling");
            helper.assertTrue(bufferIsEmpty(dock), "the dock buffer holds items the bot must not harvest");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 600)
    public static void harvesterDockHarvestsSweetBerriesWithoutDoubling(GameTestHelper helper) {
        BlockPos dockPos = new BlockPos(4, 2, 2);
        BlockPos bushPos = new BlockPos(6, 2, 2);

        placePlatform(helper, dockPos);
        placeDock(helper, dockPos);
        helper.setBlock(bushPos, Blocks.SWEET_BERRY_BUSH.defaultBlockState()
                .setValue(SweetBerryBushBlock.AGE, 3));

        SteamHarvesterDockBlockEntity dock = helper.getBlockEntity(dockPos);
        fillSteam(dock);

        helper.succeedWhen(() -> {
            BlockState bush = helper.getBlockState(bushPos);
            helper.assertTrue(bush.is(Blocks.SWEET_BERRY_BUSH)
                            && bush.getValue(SweetBerryBushBlock.AGE) == 1,
                    "sweet berry bush was not reset to AGE=1: " + bush);
            int berries = 0;
            for (int slot = 0; slot < dock.getInventory().getSlots(); slot++) {
                ItemStack stack = dock.getInventory().getStackInSlot(slot);
                if (stack.is(Items.SWEET_BERRIES)) {
                    berries += stack.getCount();
                }
            }
            helper.assertTrue(berries >= 2 && berries <= 3,
                    "sweet berry yield outside 2..3 (double-drop regression?): " + berries);
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 600)
    public static void harvesterBotBatchHarvestsMultipleCropsBeforeReturning(GameTestHelper helper) {
        BlockPos dockPos = new BlockPos(4, 2, 2);
        BlockPos[] crops = {
                new BlockPos(6, 2, 0),
                new BlockPos(6, 2, 1),
                new BlockPos(6, 2, 2),
                new BlockPos(6, 2, 3)
        };
        placePlatform(helper, dockPos);
        placeDock(helper, dockPos);
        for (BlockPos cropPos : crops) {
            helper.setBlock(cropPos.below(), Blocks.FARMLAND);
            helper.setBlock(cropPos, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 7));
        }
        SteamHarvesterDockBlockEntity dock = helper.getBlockEntity(dockPos);
        fillSteam(dock);
        BlockPos dockAbs = helper.absolutePos(dockPos);
        boolean[] sawPartialHarvest = {false};

        helper.onEachTick(() -> {
            int harvested = 0;
            for (BlockPos cropPos : crops) {
                BlockState state = helper.getBlockState(cropPos);
                if (state.is(Blocks.WHEAT) && state.getValue(CropBlock.AGE) == 0) {
                    harvested++;
                }
            }
            if (harvested == 0 || harvested == crops.length) {
                return;
            }
            List<HarvesterBotEntity> bots = helper.getLevel().getEntitiesOfClass(HarvesterBotEntity.class,
                    new AABB(dockAbs).inflate(16.0D), bot -> dockAbs.equals(bot.getDockPos()));
            if (bots.isEmpty()) {
                return;
            }
            sawPartialHarvest[0] = true;
            helper.assertFalse(bots.get(0).isReturning(),
                    "harvester bot started returning after only " + harvested + " of " + crops.length + " crops");
        });

        helper.succeedWhen(() -> {
            for (BlockPos cropPos : crops) {
                BlockState state = helper.getBlockState(cropPos);
                helper.assertTrue(state.is(Blocks.WHEAT) && state.getValue(CropBlock.AGE) == 0,
                        "crop at " + cropPos + " was not harvested: " + state);
            }
            helper.assertTrue(sawPartialHarvest[0], "test never observed a partial harvest");
            int wheat = 0;
            for (int slot = 0; slot < dock.getInventory().getSlots(); slot++) {
                ItemStack stack = dock.getInventory().getStackInSlot(slot);
                if (stack.is(Items.WHEAT)) {
                    wheat += stack.getCount();
                }
            }
            helper.assertTrue(wheat >= crops.length,
                    "harvested wheat was not batched into the dock buffer: wheat=" + wheat);
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 400)
    public static void harvesterBotSkipsProtectedCropAndContinuesToNextCrop(GameTestHelper helper) {
        BlockPos dockPos = new BlockPos(4, 2, 2);
        BlockPos protectedCrop = new BlockPos(5, 2, 2);
        BlockPos openCrop = new BlockPos(6, 2, 2);

        placePlatform(helper, dockPos);
        placeDock(helper, dockPos);
        helper.setBlock(protectedCrop.below(), Blocks.FARMLAND);
        helper.setBlock(protectedCrop, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 7));
        helper.setBlock(openCrop.below(), Blocks.FARMLAND);
        helper.setBlock(openCrop, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 7));

        SteamHarvesterDockBlockEntity dock = helper.getBlockEntity(dockPos);
        fillSteam(dock);

        BlockPos protectedAbs = helper.absolutePos(protectedCrop);
        int[] cancelCount = {0};
        Consumer<BlockEvent.BreakEvent> protector = event -> {
            if (event.getPos().equals(protectedAbs)) {
                cancelCount[0]++;
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(protector);

        helper.succeedWhen(() -> {
            BlockState protectedState = helper.getBlockState(protectedCrop);
            BlockState openState = helper.getBlockState(openCrop);
            helper.assertTrue(protectedState.is(Blocks.WHEAT) && protectedState.getValue(CropBlock.AGE) == 7,
                    "protected wheat must remain untouched");
            helper.assertTrue(openState.is(Blocks.WHEAT) && openState.getValue(CropBlock.AGE) == 0,
                    "harvester bot stalled on protected crop instead of harvesting the next crop");
            int wheat = 0;
            for (int slot = 0; slot < dock.getInventory().getSlots(); slot++) {
                ItemStack stack = dock.getInventory().getStackInSlot(slot);
                if (stack.is(Items.WHEAT)) {
                    wheat += stack.getCount();
                }
            }
            helper.assertTrue(wheat >= 1, "harvested wheat from open crop was not returned to dock");
            helper.assertTrue(cancelCount[0] <= 3,
                    "protected crop was retried too many times instead of cooling down: " + cancelCount[0]);
            NeoForge.EVENT_BUS.unregister(protector);
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void harvesterBotStaysDockedAfterJumpReturnWithoutDrifting(GameTestHelper helper) {
        BlockPos dockPos = new BlockPos(4, 2, 2);
        placePlatform(helper, dockPos);
        placeDock(helper, dockPos);
        BlockPos dockAbs = helper.absolutePos(dockPos);
        HarvesterBotEntity[] trackedBot = {null};
        Vec3[] trackedParking = {null};
        double[] maxDrift = {0.0D};
        boolean[] trackingDrift = {false};
        helper.onEachTick(() -> {
            if (!trackingDrift[0] || trackedBot[0] == null) {
                return;
            }
            maxDrift[0] = Math.max(maxDrift[0], Math.sqrt(trackedBot[0].distanceToSqr(trackedParking[0])));
        });

        helper.runAfterDelay(10, () -> {
            List<HarvesterBotEntity> bots = helper.getLevel().getEntitiesOfClass(HarvesterBotEntity.class,
                    new AABB(dockAbs).inflate(16.0D), bot -> dockAbs.equals(bot.getDockPos()));
            helper.assertTrue(!bots.isEmpty(), "harvester bot was not deployed by the dock");
            HarvesterBotEntity bot = bots.get(0);
            SteamHarvesterDockBlockEntity dock = helper.getBlockEntity(dockPos);
            Vec3 parking = dock.getParkingPos();

            // Recreate the old failure mode: drive the MoveControl into JUMPING (obstacle in front
            // of the bot) and then re-seat the bot on the bay with gravity disabled.
            BlockPos staging = new BlockPos(6, 2, 2);
            BlockPos stagingAbs = helper.absolutePos(staging);
            helper.setBlock(staging, Blocks.STONE);
            bot.setPos(stagingAbs.getX() + 0.5D, stagingAbs.getY(), stagingAbs.getZ() + 0.5D);
            bot.getMoveControl().setWantedPosition(stagingAbs.getX() + 4.5D, stagingAbs.getY(),
                    stagingAbs.getZ() + 0.5D, 1.0D);
            bot.getMoveControl().tick();
            helper.setBlock(staging, Blocks.AIR);
            bot.getJumpControl().jump();
            bot.snapToDock(dock);
            helper.assertFalse(bot.getMoveControl().hasWanted(),
                    "snapToDock left a pending move-control target that would drive the bot forward");
            helper.assertFalse(bot.isJumpingFlag(), "snapToDock left the jumping flag set");

            trackedBot[0] = bot;
            trackedParking[0] = parking;
            maxDrift[0] = Math.sqrt(bot.distanceToSqr(parking));
            trackingDrift[0] = true;

            helper.runAfterDelay(40, () -> {
                trackingDrift[0] = false;
                maxDrift[0] = Math.max(maxDrift[0], Math.sqrt(bot.distanceToSqr(parking)));
                helper.assertTrue(bot.isDocked(),
                        "harvester bot lost its docked state after re-seating from a jump");
                helper.assertTrue(maxDrift[0] <= 0.05D,
                        "harvester bot drifted off the dock pedestal after re-seating: maxDrift="
                                + maxDrift[0]);
                double drift = Math.sqrt(bot.distanceToSqr(parking));
                helper.assertTrue(drift < 0.1D,
                        "harvester bot drifted off the dock pedestal after re-seating: drift=" + drift);
                helper.assertTrue(Math.abs(bot.getY() - parking.y) < 0.05D,
                        "harvester bot left the pedestal height: y=" + bot.getY() + " expected=" + parking.y);
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 400)
    public static void harvesterBotSmoothlyDocksWithoutFarWarp(GameTestHelper helper) {
        BlockPos dockPos = new BlockPos(4, 2, 2);
        placePlatform(helper, dockPos);
        placeDock(helper, dockPos);
        SteamHarvesterDockBlockEntity dock = helper.getBlockEntity(dockPos);
        fillSteam(dock);
        BlockPos dockAbs = helper.absolutePos(dockPos);
        Vec3 parking = dock.getParkingPos();

        HarvesterBotEntity bot = ModEntities.HARVESTER_BOT.get().create(helper.getLevel());
        helper.assertTrue(bot != null, "failed to create harvester bot");
        bot.setPos(dockAbs.getX() + 3.5D, dockAbs.getY(), dockAbs.getZ() + 0.5D);
        MoltaItemInventory cargo = new MoltaItemInventory(HarvesterBotEntity.CARGO_SLOTS);
        for (int slot = 0; slot < cargo.getSlots(); slot++) {
            cargo.setStackInSlot(slot, new ItemStack(Items.WHEAT, 64));
        }
        CompoundTag tag = new CompoundTag();
        tag.put("Cargo", cargo.serializeNBT(helper.getLevel().registryAccess()));
        tag.putBoolean("Docked", false);
        tag.putBoolean("Returning", true);
        bot.readAdditionalSaveData(tag);
        bot.setDockPos(dockAbs);
        helper.getLevel().addFreshEntity(bot);

        double[] maxStep = {0.0D};
        double[] lastUndockedDist = {Double.MAX_VALUE};
        boolean[] sawSmoothApproach = {false};
        boolean[] dockedOnce = {false};
        Vec3[] previous = {bot.position()};
        helper.onEachTick(() -> {
            if (dockedOnce[0]) {
                return;
            }
            Vec3 current = bot.position();
            if (bot.isDocked()) {
                dockedOnce[0] = true;
                previous[0] = current;
                return;
            }
            maxStep[0] = Math.max(maxStep[0], current.distanceTo(previous[0]));
            double parkingDist = Math.sqrt(current.distanceToSqr(parking));
            lastUndockedDist[0] = parkingDist;
            if (parkingDist > 0.5D && parkingDist <= 2.0D) {
                sawSmoothApproach[0] = true;
            }
            previous[0] = current;
        });

        helper.succeedWhen(() -> {
            helper.assertTrue(dockedOnce[0], "harvester bot did not return and dock");
            helper.assertTrue(sawSmoothApproach[0],
                    "harvester bot was never observed undocked near the bay; it warped in");
            helper.assertTrue(lastUndockedDist[0] <= 0.5D,
                    "harvester bot snapped to the dock from far away: last undocked distance="
                            + lastUndockedDist[0]);
            helper.assertTrue(maxStep[0] <= 0.75D,
                    "harvester bot jumped toward the dock: max single-tick step=" + maxStep[0]);
            int wheat = 0;
            for (int slot = 0; slot < dock.getInventory().getSlots(); slot++) {
                ItemStack stack = dock.getInventory().getStackInSlot(slot);
                if (stack.is(Items.WHEAT)) {
                    wheat += stack.getCount();
                }
            }
            helper.assertTrue(wheat > 0, "harvester bot did not deposit cargo into the dock buffer");
        });
    }
}
