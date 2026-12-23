package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.logic.FilterStockLogic;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.block.AbstractPipeBlock;
import com.kuronami.molta.registry.block.ItemFilterBlock;
import com.kuronami.molta.registry.block.PipeConnection;
import com.kuronami.molta.registry.block.SlagDrainBlock;
import com.kuronami.molta.registry.block.SteamPlacerBlock;
import com.kuronami.molta.registry.block.SteamSawBlock;
import com.kuronami.molta.registry.blockentity.GreatForgePressBlockEntity;
import com.kuronami.molta.registry.blockentity.ItemFilterBlockEntity;
import com.kuronami.molta.registry.blockentity.ItemPipeBlockEntity;
import com.kuronami.molta.registry.blockentity.SlagDrainBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamHarvesterDockBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamPlacerBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamSawBlockEntity;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;

@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaPart2AutomationGameTests {

    private static BlockState itemPipeState(Map<Direction, PipeConnection> connections) {
        BlockState state = ModBlocks.CAST_IRON_ITEM_PIPE.get().defaultBlockState();
        for (Map.Entry<Direction, PipeConnection> entry : connections.entrySet()) {
            state = state.setValue(AbstractPipeBlock.property(entry.getKey()), entry.getValue());
        }
        return state;
    }

    private static int countItem(ChestBlockEntity chest, net.minecraft.world.item.Item item) {
        int total = 0;
        for (int i = 0; i < chest.getContainerSize(); i++) {
            ItemStack s = chest.getItem(i);
            if (!s.isEmpty() && s.is(item)) {
                total += s.getCount();
            }
        }
        return total;
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void itemPipeRoundRobinDistributesEvenly(GameTestHelper helper) {
        BlockPos srcPos = new BlockPos(2, 2, 3);
        BlockPos pipePos = new BlockPos(3, 2, 3);
        BlockPos dstEastPos = new BlockPos(4, 2, 3);
        BlockPos dstSouthPos = new BlockPos(3, 2, 4);

        helper.setBlock(srcPos, Blocks.CHEST.defaultBlockState());
        helper.setBlock(dstEastPos, Blocks.CHEST.defaultBlockState());
        helper.setBlock(dstSouthPos, Blocks.CHEST.defaultBlockState());
        helper.setBlock(pipePos, itemPipeState(Map.of(
                Direction.WEST, PipeConnection.EXTRACT,
                Direction.EAST, PipeConnection.NORMAL,
                Direction.SOUTH, PipeConnection.NORMAL)));

        ChestBlockEntity src = (ChestBlockEntity) helper.getBlockEntity(srcPos);
        src.setItem(0, new ItemStack(Items.IRON_INGOT, 4));
        src.setItem(1, new ItemStack(Items.COPPER_INGOT, 4));

        ItemPipeBlockEntity pipe = (ItemPipeBlockEntity) helper.getBlockEntity(pipePos);
        pipe.setRoundRobin(true);

        helper.runAfterDelay(40, () -> {
            ChestBlockEntity east = (ChestBlockEntity) helper.getBlockEntity(dstEastPos);
            ChestBlockEntity south = (ChestBlockEntity) helper.getBlockEntity(dstSouthPos);
            int eastTotal = countItem(east, Items.IRON_INGOT) + countItem(east, Items.COPPER_INGOT);
            int southTotal = countItem(south, Items.IRON_INGOT) + countItem(south, Items.COPPER_INGOT);
            helper.assertTrue(eastTotal >= 4 && southTotal >= 4,
                    "Expected both destinations to receive items via round-robin, got east="
                            + eastTotal + " south=" + southTotal);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void itemFilterPriorityAndStockLimit(GameTestHelper helper) {
        BlockPos srcPos = new BlockPos(2, 2, 3);
        BlockPos pipePos = new BlockPos(3, 2, 3);
        BlockPos highFilterPos = new BlockPos(4, 2, 3);
        BlockPos highChestPos = new BlockPos(5, 2, 3);
        BlockPos lowFilterPos = new BlockPos(3, 2, 4);
        BlockPos lowChestPos = new BlockPos(3, 2, 5);

        helper.setBlock(srcPos, Blocks.CHEST.defaultBlockState());
        helper.setBlock(highChestPos, Blocks.CHEST.defaultBlockState());
        helper.setBlock(lowChestPos, Blocks.CHEST.defaultBlockState());
        helper.setBlock(highFilterPos, ModBlocks.ITEM_FILTER.get().defaultBlockState()
                .setValue(ItemFilterBlock.FACING, Direction.EAST));
        helper.setBlock(lowFilterPos, ModBlocks.ITEM_FILTER.get().defaultBlockState()
                .setValue(ItemFilterBlock.FACING, Direction.SOUTH));
        helper.setBlock(pipePos, itemPipeState(Map.of(
                Direction.WEST, PipeConnection.EXTRACT,
                Direction.EAST, PipeConnection.NORMAL,
                Direction.SOUTH, PipeConnection.NORMAL)));

        ItemFilterBlockEntity highFilter = (ItemFilterBlockEntity) helper.getBlockEntity(highFilterPos);
        highFilter.getInventory().setStackInSlot(0, new ItemStack(Items.COBBLESTONE));
        while (highFilter.getPriority() != FilterStockLogic.PRIORITY_HIGH) {
            highFilter.cyclePriority();
        }
        while (highFilter.getStockLimit() != 4) {
            highFilter.cycleStockLimit();
        }

        ItemFilterBlockEntity lowFilter = (ItemFilterBlockEntity) helper.getBlockEntity(lowFilterPos);
        lowFilter.getInventory().setStackInSlot(0, new ItemStack(Items.COBBLESTONE));
        while (lowFilter.getPriority() != FilterStockLogic.PRIORITY_LOW) {
            lowFilter.cyclePriority();
        }

        ChestBlockEntity src = (ChestBlockEntity) helper.getBlockEntity(srcPos);
        src.setItem(0, new ItemStack(Items.COBBLESTONE, 8));

        helper.runAfterDelay(80, () -> {
            ChestBlockEntity highChest = (ChestBlockEntity) helper.getBlockEntity(highChestPos);
            ChestBlockEntity lowChest = (ChestBlockEntity) helper.getBlockEntity(lowChestPos);
            int highCount = countItem(highChest, Items.COBBLESTONE);
            int lowCount = countItem(lowChest, Items.COBBLESTONE);
            helper.assertTrue(highCount == 4 && lowCount == 4,
                    "Expected high=4 (stock limit) and low=4 (overflow), got high="
                            + highCount + " low=" + lowCount);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 250)
    public static void steamSawStonecuttingTargetSelectsRequestedOutput(GameTestHelper helper) {
        BlockPos sawPos = new BlockPos(3, 2, 3);
        helper.setBlock(sawPos, ModBlocks.STEAM_SAW.get().defaultBlockState()
                .setValue(SteamSawBlock.FACING, Direction.NORTH));
        SteamSawBlockEntity saw = (SteamSawBlockEntity) helper.getBlockEntity(sawPos);
        saw.getSteamTank().fill(new MoltaFluidStack(ModFluids.STEAM.get(), 4000),
                MoltaFluidHandler.FluidAction.EXECUTE);
        saw.getStonecuttingTarget().setStackInSlot(0, new ItemStack(Items.STONE_STAIRS));
        saw.getInventory().setStackInSlot(0, new ItemStack(Items.STONE, 2));

        helper.runAfterDelay(100, () -> {
            ItemStack out = saw.getInventory().getStackInSlot(1);
            helper.assertTrue(out.is(Items.STONE_STAIRS) && out.getCount() >= 2,
                    "Expected STONE_STAIRS output >= 2, got " + out);
            // Mismatched target must stall rather than cutting the wrong shape.
            saw.getInventory().setStackInSlot(1, ItemStack.EMPTY);
            saw.getStonecuttingTarget().setStackInSlot(0, new ItemStack(Items.OAK_PLANKS));
            saw.getInventory().setStackInSlot(0, new ItemStack(Items.STONE, 1));
            helper.runAfterDelay(60, () -> {
                ItemStack wrongOut = saw.getInventory().getStackInSlot(1);
                ItemStack stillInput = saw.getInventory().getStackInSlot(0);
                helper.assertTrue(wrongOut.isEmpty() && stillInput.is(Items.STONE),
                        "Expected mismatched stonecutting target to stall, got out=" + wrongOut + " in=" + stillInput);
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 250)
    public static void greatForgePressExecutesSmithingAndConsumesTemplate(GameTestHelper helper) {
        BlockPos pressPos = new BlockPos(3, 2, 3);
        helper.setBlock(pressPos, ModBlocks.GREAT_FORGE_PRESS.get().defaultBlockState());
        GreatForgePressBlockEntity press = (GreatForgePressBlockEntity) helper.getBlockEntity(pressPos);
        press.getSteamTank().fill(new MoltaFluidStack(ModFluids.SUPERHEATED_STEAM.get(), 8000),
                MoltaFluidHandler.FluidAction.EXECUTE);
        press.getInventory().setStackInSlot(0, new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE, 1));
        press.getInventory().setStackInSlot(1, new ItemStack(Items.DIAMOND_CHESTPLATE, 1));
        press.getInventory().setStackInSlot(2, new ItemStack(Items.NETHERITE_INGOT, 1));

        helper.runAfterDelay(120, () -> {
            ItemStack out = press.getInventory().getStackInSlot(8);
            helper.assertTrue(out.is(Items.NETHERITE_CHESTPLATE),
                    "Expected NETHERITE_CHESTPLATE output, got " + out);
            helper.assertTrue(press.getInventory().getStackInSlot(0).isEmpty()
                            && press.getInventory().getStackInSlot(1).isEmpty()
                            && press.getInventory().getStackInSlot(2).isEmpty(),
                    "Expected all 3 smithing inputs (including template) to be consumed");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void steamPlacerPlacesBlockAndRespectsRedstone(GameTestHelper helper) {
        BlockPos placerPos = new BlockPos(3, 2, 3);
        BlockPos frontPos = new BlockPos(4, 2, 3);
        BlockPos rsPos = new BlockPos(3, 2, 4);

        helper.setBlock(placerPos, ModBlocks.STEAM_PLACER.get().defaultBlockState()
                .setValue(SteamPlacerBlock.FACING, Direction.EAST));
        SteamPlacerBlockEntity placer = (SteamPlacerBlockEntity) helper.getBlockEntity(placerPos);
        placer.getSteamTank().fill(new MoltaFluidStack(ModFluids.STEAM.get(), 1000),
                MoltaFluidHandler.FluidAction.EXECUTE);
        placer.getInventory().setStackInSlot(0, new ItemStack(Items.COBBLESTONE, 2));

        helper.runAfterDelay(25, () -> {
            helper.assertBlockPresent(Blocks.COBBLESTONE, frontPos);
            helper.assertTrue(placer.getInventory().getStackInSlot(0).getCount() == 1,
                    "Expected 1 cobblestone remaining after placement");
            helper.assertTrue(placer.getSteamTank().getFluidAmount() == 1000 - SteamPlacerBlockEntity.STEAM_COST_MB,
                    "Expected 25 mB steam consumed");

            // Power with redstone and clear front block: must stay air while powered.
            helper.setBlock(rsPos, Blocks.REDSTONE_BLOCK.defaultBlockState());
            helper.setBlock(frontPos, Blocks.AIR.defaultBlockState());
            helper.runAfterDelay(30, () -> {
                helper.assertBlockPresent(Blocks.AIR, frontPos);
                helper.assertTrue(placer.getInventory().getStackInSlot(0).getCount() == 1,
                        "Expected redstone-powered placer to pause");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void slagDrainRequiresArmedAndProtectsContainers(GameTestHelper helper) {
        BlockPos drainPos = new BlockPos(3, 2, 3);
        helper.setBlock(drainPos, ModBlocks.SLAG_DRAIN.get().defaultBlockState());
        SlagDrainBlockEntity drain = (SlagDrainBlockEntity) helper.getBlockEntity(drainPos);

        // Disarmed by default: rejects items and fluids.
        ItemStack rejected = drain.externalItemHandler().insertItem(0, new ItemStack(Items.COBBLESTONE, 4), false);
        int rejectedFluid = drain.externalFluidHandler().fill(
                new MoltaFluidStack(Fluids.WATER, 1000), MoltaFluidHandler.FluidAction.EXECUTE);
        helper.assertTrue(rejected.getCount() == 4 && rejectedFluid == 0,
                "Expected disarmed SlagDrain to reject all items and fluids");

        // Armed: disposes plain items and fluids, but still protects container-bearing items.
        helper.setBlock(drainPos, ModBlocks.SLAG_DRAIN.get().defaultBlockState()
                .setValue(SlagDrainBlock.ARMED, true));
        SlagDrainBlockEntity armedDrain = (SlagDrainBlockEntity) helper.getBlockEntity(drainPos);
        ItemStack disposed = armedDrain.externalItemHandler().insertItem(0, new ItemStack(Items.COBBLESTONE, 4), false);
        int disposedFluid = armedDrain.externalFluidHandler().fill(
                new MoltaFluidStack(Fluids.WATER, 1000), MoltaFluidHandler.FluidAction.EXECUTE);
        helper.assertTrue(disposed.isEmpty() && disposedFluid == 1000,
                "Expected armed SlagDrain to dispose plain items and fluids");

        ItemStack shulker = new ItemStack(Items.SHULKER_BOX);
        shulker.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIAMOND))));
        ItemStack shulkerResult = armedDrain.externalItemHandler().insertItem(0, shulker, false);
        helper.assertTrue(shulkerResult.is(Items.SHULKER_BOX) && shulkerResult.getCount() == 1,
                "Expected armed SlagDrain to refuse container-bearing shulker box");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void harvesterDockHarvestsTopSugarCaneLeavingBase(GameTestHelper helper) {
        BlockPos dockPos = new BlockPos(3, 2, 3);
        BlockPos waterPos = new BlockPos(5, 1, 2);
        BlockPos dirtPos = new BlockPos(5, 1, 3);
        BlockPos caneBasePos = new BlockPos(5, 2, 3);
        BlockPos caneTopPos = new BlockPos(5, 3, 3);

        helper.setBlock(dockPos, ModBlocks.STEAM_HARVESTER_DOCK.get().defaultBlockState());
        helper.setBlock(waterPos, Blocks.WATER.defaultBlockState());
        helper.setBlock(dirtPos, Blocks.SAND.defaultBlockState());
        helper.setBlock(caneBasePos, Blocks.SUGAR_CANE.defaultBlockState());
        helper.setBlock(caneTopPos, Blocks.SUGAR_CANE.defaultBlockState());

        SteamHarvesterDockBlockEntity dock = (SteamHarvesterDockBlockEntity) helper.getBlockEntity(dockPos);
        dock.getSteamTank().fill(new MoltaFluidStack(ModFluids.STEAM.get(), 1000),
                MoltaFluidHandler.FluidAction.EXECUTE);

        BlockPos absBase = helper.absolutePos(caneBasePos);
        BlockPos absTop = helper.absolutePos(caneTopPos);
        helper.assertFalse(dock.isHarvestable(helper.getLevel(), absBase),
                "Base sugar cane must not be harvested");
        helper.assertTrue(dock.isHarvestable(helper.getLevel(), absTop),
                "Upper sugar cane must be harvestable");

        List<ItemStack> drops = dock.harvestAt(helper.getLevel(), absTop);
        helper.assertTrue(drops != null && !drops.isEmpty(), "Expected sugar cane drops from upper stalk");
        helper.assertBlockPresent(Blocks.AIR, caneTopPos);
        helper.assertBlockPresent(Blocks.SUGAR_CANE, caneBasePos);
        helper.assertTrue(dock.getSteamTank().getFluidAmount() == 1000 - SteamHarvesterDockBlockEntity.HARVEST_STEAM_MB,
                "Expected 20 mB steam spent on harvest");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void itemFilterPreservesBufferWhenTwoPipesTouchSameNearlyFullChest(GameTestHelper helper) {
        BlockPos filterPos = new BlockPos(1, 2, 2);
        BlockPos pipe1Pos = new BlockPos(2, 2, 2);
        BlockPos pipe2Pos = new BlockPos(3, 2, 2);
        BlockPos pipe3Pos = new BlockPos(3, 2, 3);
        BlockPos chestPos = new BlockPos(2, 2, 3);

        helper.setBlock(filterPos, ModBlocks.ITEM_FILTER.get().defaultBlockState()
                .setValue(ItemFilterBlock.FACING, Direction.EAST));
        helper.setBlock(pipe1Pos, ModBlocks.CAST_IRON_ITEM_PIPE.get().defaultBlockState()
                .setValue(AbstractPipeBlock.WEST, PipeConnection.NORMAL)
                .setValue(AbstractPipeBlock.EAST, PipeConnection.NORMAL)
                .setValue(AbstractPipeBlock.SOUTH, PipeConnection.NORMAL));
        helper.setBlock(pipe2Pos, ModBlocks.CAST_IRON_ITEM_PIPE.get().defaultBlockState()
                .setValue(AbstractPipeBlock.WEST, PipeConnection.NORMAL)
                .setValue(AbstractPipeBlock.SOUTH, PipeConnection.NORMAL));
        helper.setBlock(pipe3Pos, ModBlocks.CAST_IRON_ITEM_PIPE.get().defaultBlockState()
                .setValue(AbstractPipeBlock.NORTH, PipeConnection.NORMAL)
                .setValue(AbstractPipeBlock.WEST, PipeConnection.NORMAL));
        helper.setBlock(chestPos, Blocks.CHEST.defaultBlockState());

        // Fill chest except for 1 cobblestone slot remaining.
        ChestBlockEntity chest = (ChestBlockEntity) helper.getBlockEntity(chestPos);
        for (int i = 0; i < chest.getContainerSize() - 1; i++) {
            chest.setItem(i, new ItemStack(Items.STONE, 64));
        }
        chest.setItem(chest.getContainerSize() - 1, new ItemStack(Items.COBBLESTONE, 63));

        ItemFilterBlockEntity filter = (ItemFilterBlockEntity) helper.getBlockEntity(filterPos);
        filter.getInventory().setStackInSlot(ItemFilterBlockEntity.BUFFER_SLOT, new ItemStack(Items.COBBLESTONE, 64));

        helper.runAfterDelay(25, () -> {
            int inChest = chest.getItem(chest.getContainerSize() - 1).getCount();
            int inBuffer = filter.getInventory().getStackInSlot(ItemFilterBlockEntity.BUFFER_SLOT).getCount();
            helper.assertTrue(inChest == 64 && inBuffer == 63,
                    "Expected 1 delivered and 63 preserved in buffer (no wipe), got chest="
                            + inChest + " buffer=" + inBuffer);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void slagDrainYieldsToNormalChestAndProtectsFilledBundle(GameTestHelper helper) {
        BlockPos srcPos = new BlockPos(1, 2, 2);
        BlockPos pipe1Pos = new BlockPos(2, 2, 2);
        BlockPos pipe2Pos = new BlockPos(3, 2, 2);
        BlockPos drainPos = new BlockPos(2, 2, 3);
        BlockPos chestPos = new BlockPos(3, 2, 3);

        helper.setBlock(srcPos, Blocks.CHEST.defaultBlockState());
        helper.setBlock(pipe1Pos, ModBlocks.CAST_IRON_ITEM_PIPE.get().defaultBlockState()
                .setValue(AbstractPipeBlock.WEST, PipeConnection.EXTRACT)
                .setValue(AbstractPipeBlock.EAST, PipeConnection.NORMAL)
                .setValue(AbstractPipeBlock.SOUTH, PipeConnection.NORMAL));
        helper.setBlock(pipe2Pos, ModBlocks.CAST_IRON_ITEM_PIPE.get().defaultBlockState()
                .setValue(AbstractPipeBlock.WEST, PipeConnection.NORMAL)
                .setValue(AbstractPipeBlock.SOUTH, PipeConnection.NORMAL));
        helper.setBlock(drainPos, ModBlocks.SLAG_DRAIN.get().defaultBlockState()
                .setValue(SlagDrainBlock.ARMED, true));
        helper.setBlock(chestPos, Blocks.CHEST.defaultBlockState());

        // Armed SlagDrain is closer than the chest, yet normal chest must win!
        ((ChestBlockEntity) helper.getBlockEntity(srcPos)).setItem(0, new ItemStack(Items.IRON_INGOT, 8));

        // Also check filled bundle is rejected directly by armed SlagDrain.
        SlagDrainBlockEntity drain = (SlagDrainBlockEntity) helper.getBlockEntity(drainPos);
        ItemStack filledBundle = new ItemStack(Items.BUNDLE);
        filledBundle.set(DataComponents.BUNDLE_CONTENTS,
                new net.minecraft.world.item.component.BundleContents(List.of(new ItemStack(Items.DIAMOND))));
        ItemStack bundleResult = drain.externalItemHandler().insertItem(0, filledBundle, false);
        helper.assertTrue(bundleResult.is(Items.BUNDLE) && bundleResult.getCount() == 1,
                "Expected armed SlagDrain to refuse filled bundle");

        helper.runAfterDelay(25, () -> {
            int chestCount = countItem((ChestBlockEntity) helper.getBlockEntity(chestPos), Items.IRON_INGOT);
            helper.assertTrue(chestCount == 8,
                    "Expected all 8 iron ingots routed to chest instead of closer armed SlagDrain, got " + chestCount);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void steamPlacerOrientsBlocksAndRejectsSolidBucket(GameTestHelper helper) {
        BlockPos eastPlacerPos = new BlockPos(1, 2, 2);
        BlockPos eastTargetPos = new BlockPos(2, 2, 2);
        BlockPos westPlacerPos = new BlockPos(5, 2, 2);
        BlockPos westTargetPos = new BlockPos(4, 2, 2);

        helper.setBlock(eastPlacerPos, ModBlocks.STEAM_PLACER.get().defaultBlockState()
                .setValue(SteamPlacerBlock.FACING, Direction.EAST));
        helper.setBlock(westPlacerPos, ModBlocks.STEAM_PLACER.get().defaultBlockState()
                .setValue(SteamPlacerBlock.FACING, Direction.WEST));

        SteamPlacerBlockEntity eastPlacer = (SteamPlacerBlockEntity) helper.getBlockEntity(eastPlacerPos);
        SteamPlacerBlockEntity westPlacer = (SteamPlacerBlockEntity) helper.getBlockEntity(westPlacerPos);
        // Powder snow bucket must be rejected so iron buckets are never lost.
        ItemStack rejectedBucket = eastPlacer.externalItemHandler()
                .insertItem(0, new ItemStack(Items.POWDER_SNOW_BUCKET), false);
        helper.assertTrue(rejectedBucket.is(Items.POWDER_SNOW_BUCKET),
                "Expected SteamPlacer to reject SolidBucketItem");

        eastPlacer.getSteamTank().fill(new MoltaFluidStack(ModFluids.STEAM.get(), 1000),
                MoltaFluidHandler.FluidAction.EXECUTE);
        westPlacer.getSteamTank().fill(new MoltaFluidStack(ModFluids.STEAM.get(), 1000),
                MoltaFluidHandler.FluidAction.EXECUTE);
        eastPlacer.externalItemHandler().insertItem(0, new ItemStack(Items.FURNACE, 1), false);
        westPlacer.externalItemHandler().insertItem(0, new ItemStack(Items.FURNACE, 1), false);

        helper.runAfterDelay(25, () -> {
            var eastState = helper.getBlockState(eastTargetPos);
            var westState = helper.getBlockState(westTargetPos);
            helper.assertTrue(eastState.is(Blocks.FURNACE) && westState.is(Blocks.FURNACE),
                    "Expected both SteamPlacers to place furnaces");
            Direction eastFacing = eastState.getValue(net.minecraft.world.level.block.FurnaceBlock.FACING);
            Direction westFacing = westState.getValue(net.minecraft.world.level.block.FurnaceBlock.FACING);
            helper.assertTrue(eastFacing != westFacing,
                    "Expected EAST and WEST SteamPlacers to place opposite furnace facings, got "
                            + eastFacing + " and " + westFacing);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void harvesterDockLeavesStemAndTorchflowerUntouchedAndConsumesWart(GameTestHelper helper) {
        BlockPos dockPos = new BlockPos(3, 2, 3);
        BlockPos stemPos = new BlockPos(4, 2, 3);
        BlockPos torchPos = new BlockPos(5, 2, 3);
        BlockPos wartPos = new BlockPos(6, 2, 3);

        helper.setBlock(dockPos, ModBlocks.STEAM_HARVESTER_DOCK.get().defaultBlockState());
        helper.setBlock(stemPos.below(), Blocks.FARMLAND.defaultBlockState());
        helper.setBlock(stemPos, Blocks.PUMPKIN_STEM.defaultBlockState()
                .setValue(net.minecraft.world.level.block.StemBlock.AGE, 7));
        helper.setBlock(torchPos.below(), Blocks.FARMLAND.defaultBlockState());
        helper.setBlock(torchPos, Blocks.TORCHFLOWER_CROP.defaultBlockState()
                .setValue(net.minecraft.world.level.block.TorchflowerCropBlock.AGE, 1));
        helper.setBlock(wartPos.below(), Blocks.SOUL_SAND.defaultBlockState());
        helper.setBlock(wartPos, Blocks.NETHER_WART.defaultBlockState()
                .setValue(net.minecraft.world.level.block.NetherWartBlock.AGE, 3));

        SteamHarvesterDockBlockEntity dock = (SteamHarvesterDockBlockEntity) helper.getBlockEntity(dockPos);
        dock.getSteamTank().fill(new MoltaFluidStack(ModFluids.STEAM.get(), 1000),
                MoltaFluidHandler.FluidAction.EXECUTE);

        helper.assertFalse(dock.isHarvestable(helper.getLevel(), helper.absolutePos(stemPos)),
                "Pumpkin stem at age 7 must NOT be harvested");
        helper.assertFalse(dock.isHarvestable(helper.getLevel(), helper.absolutePos(torchPos)),
                "Torchflower crop at age 1 must NOT be harvested before blooming");
        helper.assertTrue(dock.isHarvestable(helper.getLevel(), helper.absolutePos(wartPos)),
                "Mature nether wart must be harvestable");
        List<ItemStack> wartDrops = dock.harvestAt(helper.getLevel(), helper.absolutePos(wartPos));
        int wartTotal = wartDrops == null ? 0 : wartDrops.stream().mapToInt(ItemStack::getCount).sum();
        // Vanilla mature nether wart drops 2..4; consuming 1 for replant yields 1..3 (never 4).
        helper.assertTrue(wartDrops != null && wartTotal >= 1 && wartTotal <= 3,
                "Expected 1..3 net nether wart drops after 1 replant seed consumed, got " + wartTotal);
        helper.assertTrue(helper.getBlockState(wartPos).getValue(net.minecraft.world.level.block.NetherWartBlock.AGE) == 0,
                "Expected nether wart reset to age 0");
        helper.succeed();
    }
}
