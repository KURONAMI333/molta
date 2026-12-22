package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.entity.ScavengerBotEntity;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModEntities;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.block.AbstractPipeBlock;
import com.kuronami.molta.registry.block.PipeConnection;
import com.kuronami.molta.registry.block.SteamScavengerDockBlock;
import com.kuronami.molta.registry.blockentity.SteamScavengerDockBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import com.kuronami.molta.transfer.MoltaItemInventory;

import java.util.List;
import java.util.Map;

@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaScavengerDockGameTests {

    private static void layFloor(GameTestHelper helper) {
        layFloor(helper, 0, 0, 5, 5);
    }

    private static void layFloor(GameTestHelper helper, int minX, int minZ, int maxX, int maxZ) {
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
    }

    private static void placeDock(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, ModBlocks.STEAM_SCAVENGER_DOCK.get().defaultBlockState()
                .setValue(SteamScavengerDockBlock.FACING, Direction.NORTH));
    }

    private static BlockState itemPipeState(Block block, Map<Direction, PipeConnection> connections) {
        BlockState state = block.defaultBlockState();
        for (Direction dir : Direction.values()) {
            state = state.setValue(AbstractPipeBlock.property(dir),
                    connections.getOrDefault(dir, PipeConnection.NONE));
        }
        return state;
    }

    private static boolean chestHas(ChestBlockEntity chest, net.minecraft.world.item.Item item) {
        for (int i = 0; i < chest.getContainerSize(); i++) {
            if (chest.getItem(i).is(item)) {
                return true;
            }
        }
        return false;
    }

    private static boolean cargoHas(ScavengerBotEntity bot, net.minecraft.world.item.Item item) {
        for (int slot = 0; slot < bot.getCargo().getSlots(); slot++) {
            if (bot.getCargo().getStackInSlot(slot).is(item)) {
                return true;
            }
        }
        return false;
    }

    private static int inventoryCount(SteamScavengerDockBlockEntity dock, net.minecraft.world.item.Item item) {
        int count = 0;
        for (int slot = 0; slot < dock.getInventory().getSlots(); slot++) {
            ItemStack stack = dock.getInventory().getStackInSlot(slot);
            if (stack.is(item)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 300)
    public static void scavengerDockDispatchesBotAndAutoPushesToPipe(GameTestHelper helper) {
        layFloor(helper);
        BlockPos dockPos = new BlockPos(2, 2, 2);
        BlockPos pipePos = new BlockPos(3, 2, 2);
        BlockPos chestPos = new BlockPos(4, 2, 2);
        placeDock(helper, dockPos);
        helper.setBlock(chestPos, Blocks.CHEST);
        helper.setBlock(pipePos, itemPipeState(ModBlocks.CAST_IRON_ITEM_PIPE.get(), Map.of(
                Direction.WEST, PipeConnection.NORMAL,
                Direction.EAST, PipeConnection.NORMAL)));
        SteamScavengerDockBlockEntity dock = helper.getBlockEntity(dockPos);
        dock.getSteamTank().fill(new MoltaFluidStack(ModFluids.STEAM.get(), 1000), MoltaFluidHandler.FluidAction.EXECUTE);

        BlockPos dockAbs = helper.absolutePos(dockPos);
        ItemEntity loot = new ItemEntity(helper.getLevel(), dockAbs.getX() + 0.5D, dockAbs.getY() + 1.1D,
                dockAbs.getZ() + 0.5D, new ItemStack(Items.COBBLESTONE, 4));
        loot.setNoPickUpDelay();
        helper.getLevel().addFreshEntity(loot);

        helper.succeedWhen(() -> {
            List<ScavengerBotEntity> bots = helper.getLevel().getEntitiesOfClass(ScavengerBotEntity.class,
                    new AABB(dockAbs).inflate(16.0D), bot -> dockAbs.equals(bot.getDockPos()));
            helper.assertTrue(!bots.isEmpty(), "scavenger bot was not deployed by the dock");
            helper.assertBlockEntityData(dockPos,
                    (SteamScavengerDockBlockEntity be) -> be.getSteamAmount() == 990,
                    () -> "scavenger bot did not spend 10 mB of dock steam for one pickup");
            helper.assertBlockEntityData(chestPos,
                    (ChestBlockEntity be) -> chestHas(be, Items.COBBLESTONE),
                    () -> "scavenged cobblestone did not reach the chest through the item pipe");
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void scavengerDockParksBotOnPedestal(GameTestHelper helper) {
        layFloor(helper);
        BlockPos dockPos = new BlockPos(2, 2, 2);
        placeDock(helper, dockPos);
        BlockPos dockAbs = helper.absolutePos(dockPos);

        helper.runAfterDelay(5, () -> {
            List<ScavengerBotEntity> bots = helper.getLevel().getEntitiesOfClass(ScavengerBotEntity.class,
                    new AABB(dockAbs).inflate(16.0D), bot -> dockAbs.equals(bot.getDockPos()));
            helper.assertTrue(!bots.isEmpty(), "scavenger bot was not deployed by the dock");
            ScavengerBotEntity bot = bots.get(0);
            helper.assertTrue(bot.isDocked(), "idle scavenger bot should be docked");
            double expectedY = dockAbs.getY() + 0.1875D;
            helper.assertTrue(Math.abs(bot.getY() - expectedY) < 0.05D,
                    "scavenger bot is not parked on the dock pedestal: y=" + bot.getY()
                            + " expected=" + expectedY);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void scavengerDockRemovalCleansUpBotAndDropsLoot(GameTestHelper helper) {
        layFloor(helper);
        BlockPos dockPos = new BlockPos(3, 2, 2);
        placeDock(helper, dockPos);
        SteamScavengerDockBlockEntity dock = helper.getBlockEntity(dockPos);
        dock.getSteamTank().fill(new MoltaFluidStack(ModFluids.STEAM.get(), 1000), MoltaFluidHandler.FluidAction.EXECUTE);
        dock.getInventory().setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 2));
        BlockPos dockAbs = helper.absolutePos(dockPos);

        helper.runAfterDelay(5, () -> {
            List<ScavengerBotEntity> bots = helper.getLevel().getEntitiesOfClass(ScavengerBotEntity.class,
                    new AABB(dockAbs).inflate(16.0D), bot -> dockAbs.equals(bot.getDockPos()));
            helper.assertTrue(!bots.isEmpty(), "scavenger bot was not deployed before dock removal");
            bots.get(0).getCargo().setStackInSlot(0, new ItemStack(Items.COBBLESTONE, 3));
            helper.setBlock(dockPos, Blocks.AIR.defaultBlockState());
            helper.runAfterDelay(10, () -> {
                List<ScavengerBotEntity> remaining = helper.getLevel().getEntitiesOfClass(ScavengerBotEntity.class,
                        new AABB(dockAbs).inflate(16.0D), bot -> dockAbs.equals(bot.getDockPos()));
                helper.assertTrue(remaining.isEmpty(), "scavenger bot survived dock removal");
                List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                        new AABB(dockAbs).inflate(3.0D));
                int iron = 0;
                int cobble = 0;
                for (ItemEntity drop : drops) {
                    if (drop.getItem().is(Items.IRON_INGOT)) {
                        iron += drop.getItem().getCount();
                    } else if (drop.getItem().is(Items.COBBLESTONE)) {
                        cobble += drop.getItem().getCount();
                    }
                }
                helper.assertTrue(iron == 2, "dock inventory loot was not dropped: iron=" + iron);
                helper.assertTrue(cobble == 3, "bot cargo was not dropped: cobblestone=" + cobble);
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 400)
    public static void scavengerBotBatchesStaggeredDropsBeforeReturning(GameTestHelper helper) {
        layFloor(helper);
        BlockPos dockPos = new BlockPos(2, 2, 2);
        placeDock(helper, dockPos);
        SteamScavengerDockBlockEntity dock = helper.getBlockEntity(dockPos);
        dock.getSteamTank().fill(new MoltaFluidStack(ModFluids.STEAM.get(), 2000), MoltaFluidHandler.FluidAction.EXECUTE);
        BlockPos dockAbs = helper.absolutePos(dockPos);

        ItemEntity cobble = new ItemEntity(helper.getLevel(), dockAbs.getX() + 1.5D, dockAbs.getY() + 0.5D,
                dockAbs.getZ() + 0.5D, new ItemStack(Items.COBBLESTONE, 4));
        cobble.setNoPickUpDelay();
        helper.getLevel().addFreshEntity(cobble);

        boolean[] cobblePicked = {false};
        boolean[] ironRequested = {false};
        boolean[] sawBothInCargo = {false};
        long[] cobblePickupTick = {-1L};

        helper.onEachTick(() -> {
            List<ScavengerBotEntity> bots = helper.getLevel().getEntitiesOfClass(ScavengerBotEntity.class,
                    new AABB(dockAbs).inflate(16.0D), bot -> dockAbs.equals(bot.getDockPos()));
            if (bots.isEmpty()) {
                return;
            }
            ScavengerBotEntity bot = bots.get(0);
            boolean hasCobble = cargoHas(bot, Items.COBBLESTONE);
            boolean hasIron = cargoHas(bot, Items.IRON_INGOT);
            if (!cobblePicked[0] && hasCobble) {
                cobblePicked[0] = true;
                cobblePickupTick[0] = helper.getTick();
                helper.assertFalse(bot.isReturning(),
                        "scavenger bot returned immediately after picking up the first drop");
                helper.assertFalse(bot.isDocked(),
                        "scavenger bot parked on the dock after the first pickup");
            }
            if (cobblePicked[0] && !ironRequested[0] && helper.getTick() - cobblePickupTick[0] >= 40L) {
                ironRequested[0] = true;
                ItemEntity iron = new ItemEntity(helper.getLevel(), bot.getX(), bot.getY() + 0.5D, bot.getZ(),
                        new ItemStack(Items.IRON_INGOT, 1));
                iron.setNoPickUpDelay();
                helper.getLevel().addFreshEntity(iron);
            }
            if (hasCobble && hasIron) {
                sawBothInCargo[0] = true;
            }
            if (cobblePicked[0] && !sawBothInCargo[0] && bot.isReturning()) {
                helper.fail("scavenger bot returned before picking up the staggered iron ingot");
            }
        });

        helper.succeedWhen(() -> {
            helper.assertTrue(cobblePicked[0], "bot never picked up cobblestone");
            helper.assertTrue(ironRequested[0], "iron ingot was never dropped after the patrol delay");
            helper.assertTrue(sawBothInCargo[0], "bot did not carry both drops before returning");
            int cobbleCount = inventoryCount(dock, Items.COBBLESTONE);
            int ironCount = inventoryCount(dock, Items.IRON_INGOT);
            helper.assertTrue(cobbleCount == 4, "cobblestone was not deposited in the dock buffer: " + cobbleCount);
            helper.assertTrue(ironCount == 1, "iron ingot was not deposited in the dock buffer: " + ironCount);
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 40)
    public static void scavengerBotMigratesLegacyFourSlotCargoNbtToNineSlots(GameTestHelper helper) {
        ScavengerBotEntity bot = ModEntities.SCAVENGER_BOT.get().create(helper.getLevel());
        helper.assertTrue(bot != null, "failed to create scavenger bot");
        MoltaItemInventory legacy = new MoltaItemInventory(4);
        legacy.setStackInSlot(0, new ItemStack(Items.COBBLESTONE, 12));
        legacy.setStackInSlot(1, new ItemStack(Items.IRON_INGOT, 5));
        legacy.setStackInSlot(2, new ItemStack(Items.COAL, 8));
        legacy.setStackInSlot(3, new ItemStack(Items.OAK_PLANKS, 16));

        CompoundTag tag = new CompoundTag();
        tag.put("Cargo", legacy.serializeNBT(helper.getLevel().registryAccess()));
        bot.readAdditionalSaveData(tag);

        helper.assertValueEqual(ScavengerBotEntity.CARGO_SLOTS, bot.getCargo().getSlots(),
                "legacy 4-slot cargo NBT must resize to 9 slots");
        helper.assertTrue(bot.getCargo().getStackInSlot(0).is(Items.COBBLESTONE)
                        && bot.getCargo().getStackInSlot(0).getCount() == 12,
                "slot 0 lost during legacy cargo migration");
        helper.assertTrue(bot.getCargo().getStackInSlot(3).is(Items.OAK_PLANKS)
                        && bot.getCargo().getStackInSlot(3).getCount() == 16,
                "slot 3 lost during legacy cargo migration");
        helper.assertTrue(bot.getCargo().getStackInSlot(8).isEmpty(),
                "new slot 8 must be accessible and empty");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 600)
    public static void scavengerBotSkipsUnreachableItemAndPicksNearbyItem(GameTestHelper helper) {
        layFloor(helper, 0, 0, 10, 9);
        BlockPos dockPos = new BlockPos(2, 2, 2);
        placeDock(helper, dockPos);
        SteamScavengerDockBlockEntity dock = helper.getBlockEntity(dockPos);
        dock.getSteamTank().fill(new MoltaFluidStack(ModFluids.STEAM.get(), 2000), MoltaFluidHandler.FluidAction.EXECUTE);

        // Sealed 3x3x3 stone chamber (shell at x 3..5, z 3..5, y 2..4; interior (4, 2..3, 4)).
        // It sits closer to the dock than the reachable item, so nearestItem targets the gold
        // first; the bot must mark it unreachable before going for the iron ingot.
        for (int x = 3; x <= 5; x++) {
            for (int z = 3; z <= 5; z++) {
                for (int y = 2; y <= 4; y++) {
                    boolean interior = x == 4 && z == 4 && y <= 3;
                    helper.setBlock(new BlockPos(x, y, z), interior ? Blocks.AIR : Blocks.STONE);
                }
            }
        }
        BlockPos dockAbs = helper.absolutePos(dockPos);
        ItemEntity walled = new ItemEntity(helper.getLevel(), dockAbs.getX() + 2.5D, dockAbs.getY() + 0.2D,
                dockAbs.getZ() + 2.5D, new ItemStack(Items.GOLD_INGOT, 1));
        walled.setDeltaMovement(Vec3.ZERO);
        walled.setNoPickUpDelay();
        helper.getLevel().addFreshEntity(walled);
        ItemEntity reachable = new ItemEntity(helper.getLevel(), dockAbs.getX() + 6.5D, dockAbs.getY() + 0.2D,
                dockAbs.getZ() + 0.5D, new ItemStack(Items.IRON_INGOT, 2));
        reachable.setDeltaMovement(Vec3.ZERO);
        reachable.setNoPickUpDelay();
        helper.getLevel().addFreshEntity(reachable);

        long[] ironDeliveredTick = {-1L};
        helper.onEachTick(() -> {
            if (ironDeliveredTick[0] < 0L && inventoryCount(dock, Items.IRON_INGOT) >= 2) {
                ironDeliveredTick[0] = helper.getTick();
            }
        });

        helper.succeedWhen(() -> {
            helper.assertTrue(walled.isAlive() && !walled.isRemoved(),
                    "scavenger bot collected an item sealed inside stone walls");
            helper.assertTrue(inventoryCount(dock, Items.IRON_INGOT) >= 2,
                    "scavenger bot did not deliver the reachable nearby item to the dock");
            helper.assertTrue(ironDeliveredTick[0] >= 0L && ironDeliveredTick[0] <= 400L,
                    "scavenger bot took too long to skip the sealed item and deliver the iron ingot: tick="
                            + ironDeliveredTick[0]);
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 400)
    public static void scavengerBotSmoothlyDocksWithoutFarWarp(GameTestHelper helper) {
        layFloor(helper, 0, 0, 6, 5);
        BlockPos dockPos = new BlockPos(2, 2, 2);
        placeDock(helper, dockPos);
        SteamScavengerDockBlockEntity dock = helper.getBlockEntity(dockPos);
        dock.getSteamTank().fill(new MoltaFluidStack(ModFluids.STEAM.get(), 1000), MoltaFluidHandler.FluidAction.EXECUTE);
        BlockPos dockAbs = helper.absolutePos(dockPos);
        Vec3 parking = dock.getParkingPos();

        ScavengerBotEntity bot = ModEntities.SCAVENGER_BOT.get().create(helper.getLevel());
        helper.assertTrue(bot != null, "failed to create scavenger bot");
        bot.setDockPos(dockAbs);
        bot.setPos(dockAbs.getX() + 4.5D, dockAbs.getY(), dockAbs.getZ() + 0.5D);
        for (int slot = 0; slot < bot.getCargo().getSlots(); slot++) {
            bot.getCargo().setStackInSlot(slot, new ItemStack(Items.COBBLESTONE, 64));
        }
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
            helper.assertTrue(dockedOnce[0], "scavenger bot did not return and dock");
            helper.assertTrue(sawSmoothApproach[0],
                    "scavenger bot was never observed undocked near the bay; it warped in");
            helper.assertTrue(lastUndockedDist[0] <= 0.5D,
                    "scavenger bot snapped to the dock from far away: last undocked distance="
                            + lastUndockedDist[0]);
            helper.assertTrue(maxStep[0] <= 0.75D,
                    "scavenger bot jumped toward the dock: max single-tick step=" + maxStep[0]);
            helper.assertTrue(inventoryCount(dock, Items.COBBLESTONE) > 0,
                    "scavenger bot did not deposit cargo into the dock buffer");
        });
    }
}
