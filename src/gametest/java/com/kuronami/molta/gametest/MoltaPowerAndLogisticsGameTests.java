package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.block.AbstractPipeBlock;
import com.kuronami.molta.registry.block.AuxiliaryBurnerBlock;
import com.kuronami.molta.registry.block.FluidFilterBlock;
import com.kuronami.molta.registry.block.ItemFilterBlock;
import com.kuronami.molta.registry.block.MagmaBoilerBlock;
import com.kuronami.molta.registry.block.PipeConnection;
import com.kuronami.molta.registry.block.SidePortBlock;
import com.kuronami.molta.registry.block.SteamBoilerBlock;
import com.kuronami.molta.registry.block.SteamCrusherBlock;
import com.kuronami.molta.registry.block.WasteHeatBoilerBlock;
import com.kuronami.molta.registry.blockentity.AuxiliaryBurnerBlockEntity;
import com.kuronami.molta.registry.blockentity.FluidFilterBlockEntity;
import com.kuronami.molta.registry.blockentity.ItemFilterBlockEntity;
import com.kuronami.molta.registry.blockentity.MagmaBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.SidePortBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamCrusherBlockEntity;
import com.kuronami.molta.registry.blockentity.WasteHeatBoilerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaPowerAndLogisticsGameTests {

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 1200)
    public static void magmaBoilerBurnsCoalAndLavaBucket(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        helper.setBlock(pos, ModBlocks.MAGMA_BOILER.get().defaultBlockState()
                .setValue(MagmaBoilerBlock.FACING, Direction.NORTH));
        for (Vec3i offset : MagmaBoilerBlock.FOOTPRINT.worldOffsets(Direction.NORTH)) {
            if (offset.getX() == 0 && offset.getY() == 0 && offset.getZ() == 0) {
                continue;
            }
            helper.setBlock(pos.offset(offset.getX(), offset.getY(), offset.getZ()),
                    MachineFootprint.withOffset(ModBlocks.MACHINE_PART.get(), offset));
        }
        MagmaBoilerBlockEntity boiler = helper.getBlockEntity(pos);
        boiler.getWaterTank().fill(new FluidStack(Fluids.WATER, 4000), IFluidHandler.FluidAction.EXECUTE);
        boiler.getInventory().setStackInSlot(0, new ItemStack(Items.COAL, 1));
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(boiler.getSteamAmount() >= 1000,
                    "magma boiler produced too little steam after 10 ticks: " + boiler.getSteamAmount());
            helper.assertValueEqual(boiler.getBurnDuration(), 533,
                    "coal burn duration (expected 64000 / 120)");
            boiler.getInventory().setStackInSlot(0, new ItemStack(Items.LAVA_BUCKET, 1));
            // The coal keeps burning for ~523 more ticks; keep water topped up and steam
            // drained so the boiler is never stalled, then wait for the lava ignition.
            helper.succeedWhen(() -> {
                boiler.getWaterTank().fill(new FluidStack(Fluids.WATER, 1000),
                        IFluidHandler.FluidAction.EXECUTE);
                boiler.getSteamTank().drain(1000, IFluidHandler.FluidAction.EXECUTE);
                helper.assertTrue(boiler.getContainerOutput().getStackInSlot(0).is(Items.BUCKET),
                        "lava bucket should return an empty bucket to the container output, got "
                                + boiler.getContainerOutput().getStackInSlot(0));
            });
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 300)
    public static void wasteHeatBoilerRecoversFromCrusher(GameTestHelper helper) {
        BlockPos crusherPos = new BlockPos(3, 2, 2);
        helper.setBlock(crusherPos, ModBlocks.STEAM_CRUSHER.get().defaultBlockState()
                .setValue(SteamCrusherBlock.FACING, Direction.NORTH));
        for (Vec3i offset : SteamCrusherBlock.FOOTPRINT.worldOffsets(Direction.NORTH)) {
            helper.setBlock(crusherPos.offset(offset),
                    MachineFootprint.withOffset(ModBlocks.MACHINE_PART.get(), offset));
        }
        BlockPos wasteHeatPos = new BlockPos(2, 2, 2);
        helper.setBlock(wasteHeatPos, ModBlocks.WASTE_HEAT_BOILER.get().defaultBlockState()
                .setValue(WasteHeatBoilerBlock.FACING, Direction.WEST));
        BlockPos auxPos = new BlockPos(3, 2, 1);
        helper.setBlock(auxPos, ModBlocks.AUXILIARY_BURNER.get().defaultBlockState()
                .setValue(AuxiliaryBurnerBlock.FACING, Direction.NORTH));

        SteamCrusherBlockEntity crusher = helper.getBlockEntity(crusherPos);
        crusher.getSteamTank().fill(new FluidStack(ModFluids.STEAM.get(), 4000),
                IFluidHandler.FluidAction.EXECUTE);
        crusher.getInventory().setStackInSlot(0, new ItemStack(Items.COBBLESTONE, 4));
        WasteHeatBoilerBlockEntity wasteHeat = helper.getBlockEntity(wasteHeatPos);
        wasteHeat.getWaterTank().fill(new FluidStack(Fluids.WATER, 4000), IFluidHandler.FluidAction.EXECUTE);
        AuxiliaryBurnerBlockEntity aux = helper.getBlockEntity(auxPos);
        aux.getInventory().setStackInSlot(0, new ItemStack(Items.COAL, 1));

        helper.succeedWhen(() -> {
            helper.assertTrue(crusher.isActive(), "crusher never became active steam="
                    + crusher.getSteamAmount() + " progress=" + crusher.getProgress()
                    + " slot0=" + crusher.getInventory().getStackInSlot(0)
                    + " out1=" + crusher.getInventory().getStackInSlot(1));
            helper.assertTrue(aux.isLit(), "auxiliary burner never lit");
            helper.assertTrue(crusher.isAuxBurnerLit(), "crusher did not see the lit auxiliary burner");
            helper.assertBlockEntityData(wasteHeatPos,
                    (WasteHeatBoilerBlockEntity be) -> be.getLastRecoveredPerTick() > 0,
                    () -> "waste heat boiler recovered no steam from the active crusher");
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void sidePortProxiesBoilerFluidHandler(GameTestHelper helper) {
        BlockPos boilerPos = new BlockPos(3, 2, 2);
        helper.setBlock(boilerPos, ModBlocks.STEAM_BOILER.get().defaultBlockState()
                .setValue(SteamBoilerBlock.FACING, Direction.EAST));
        helper.setBlock(boilerPos.above(),
                MachineFootprint.withOffset(ModBlocks.MACHINE_PART.get(), new Vec3i(0, 1, 0)));
        BlockPos portPos = new BlockPos(2, 2, 2);
        helper.setBlock(portPos, ModBlocks.SIDE_PORT.get().defaultBlockState()
                .setValue(SidePortBlock.FACING, Direction.EAST));
        SteamBoilerBlockEntity boiler = helper.getBlockEntity(boilerPos);
        SidePortBlockEntity port = helper.getBlockEntity(portPos);
        IFluidHandler proxied = port.fluidHandler(Direction.WEST);
        int filled = proxied.fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
        helper.assertValueEqual(filled, 1000, "side port should fill the boiler water tank");
        helper.assertValueEqual(boiler.getWaterAmount(), 1000, "boiler water after side port fill");
        helper.assertValueEqual(SidePortBlockEntity.countAttachedTo(helper.getLevel(),
                helper.absolutePos(boilerPos)), 1,
                "expected exactly one side port attached to the boiler");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 300)
    public static void itemFilterRelaysWhitelistedItemsOnly(GameTestHelper helper) {
        BlockPos sourcePos = new BlockPos(1, 2, 2);
        BlockPos filterPos = new BlockPos(2, 2, 2);
        BlockPos destPos = new BlockPos(3, 2, 2);
        helper.setBlock(sourcePos, Blocks.CHEST);
        helper.setBlock(filterPos, ModBlocks.ITEM_FILTER.get().defaultBlockState()
                .setValue(ItemFilterBlock.FACING, Direction.EAST));
        helper.setBlock(destPos, Blocks.CHEST);
        ChestBlockEntity source = helper.getBlockEntity(sourcePos);
        source.setItem(0, new ItemStack(Items.COBBLESTONE, 8));
        source.setItem(1, new ItemStack(Items.DIRT, 8));
        ItemFilterBlockEntity filter = helper.getBlockEntity(filterPos);
        filter.getInventory().setStackInSlot(0, new ItemStack(Items.COBBLESTONE, 1));
        helper.succeedWhen(() -> helper.assertBlockEntityData(destPos,
                (ChestBlockEntity be) -> {
                    boolean hasCobble = false;
                    boolean hasDirt = false;
                    for (int i = 0; i < be.getContainerSize(); i++) {
                        if (be.getItem(i).is(Items.COBBLESTONE)) {
                            hasCobble = true;
                        }
                        if (be.getItem(i).is(Items.DIRT)) {
                            hasDirt = true;
                        }
                    }
                    return hasCobble && !hasDirt;
                },
                () -> "item filter did not relay only the whitelisted cobblestone"));
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void fluidFilterBlocksNonWhitelistedFluid(GameTestHelper helper) {
        BlockPos sourceTankPos = new BlockPos(1, 2, 2);
        BlockPos filterPos = new BlockPos(2, 2, 2);
        BlockPos destTankPos = new BlockPos(3, 2, 2);
        helper.setBlock(sourceTankPos, ModBlocks.CAST_IRON_TANK.get());
        helper.setBlock(filterPos, ModBlocks.FLUID_FILTER.get().defaultBlockState()
                .setValue(FluidFilterBlock.FACING, Direction.EAST));
        helper.setBlock(destTankPos, ModBlocks.CAST_IRON_TANK.get());
        FluidFilterBlockEntity filter = helper.getBlockEntity(filterPos);
        filter.getInventory().setStackInSlot(0, new ItemStack(Items.WATER_BUCKET, 1));
        IFluidHandler handler = filter.handler(Direction.WEST);
        int waterPassed = handler.fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
        helper.assertTrue(waterPassed > 0, "fluid filter blocked whitelisted water");
        filter.getInventory().setStackInSlot(0, new ItemStack(Items.LAVA_BUCKET, 1));
        int waterBlocked = handler.fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
        helper.assertValueEqual(waterBlocked, 0,
                "fluid filter passed water after its template changed to lava");
        helper.succeed();
    }

    private static boolean hasDroppedItem(GameTestHelper helper, BlockPos relPos, Item item) {
        BlockPos abs = helper.absolutePos(relPos);
        AABB box = new AABB(abs.getX() - 1.5, abs.getY() - 1.5, abs.getZ() - 1.5,
                abs.getX() + 2.5, abs.getY() + 2.5, abs.getZ() + 2.5);
        for (ItemEntity entity : helper.getLevel().getEntitiesOfClass(ItemEntity.class, box)) {
            if (entity.getItem().is(item)) {
                return true;
            }
        }
        return false;
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void filterAndBurnerDropContentsOnBreak(GameTestHelper helper) {
        BlockPos itemFilterPos = new BlockPos(1, 2, 2);
        BlockPos fluidFilterPos = new BlockPos(2, 2, 2);
        BlockPos burnerPos = new BlockPos(3, 2, 2);
        helper.setBlock(itemFilterPos, ModBlocks.ITEM_FILTER.get().defaultBlockState()
                .setValue(ItemFilterBlock.FACING, Direction.EAST));
        helper.setBlock(fluidFilterPos, ModBlocks.FLUID_FILTER.get().defaultBlockState()
                .setValue(FluidFilterBlock.FACING, Direction.EAST));
        helper.setBlock(burnerPos, ModBlocks.AUXILIARY_BURNER.get().defaultBlockState()
                .setValue(AuxiliaryBurnerBlock.FACING, Direction.NORTH));
        ItemFilterBlockEntity itemFilter = helper.getBlockEntity(itemFilterPos);
        itemFilter.getInventory().setStackInSlot(0, new ItemStack(Items.COBBLESTONE, 3));
        FluidFilterBlockEntity fluidFilter = helper.getBlockEntity(fluidFilterPos);
        fluidFilter.getInventory().setStackInSlot(0, new ItemStack(Items.WATER_BUCKET, 1));
        AuxiliaryBurnerBlockEntity burner = helper.getBlockEntity(burnerPos);
        burner.getInventory().setStackInSlot(0, new ItemStack(Items.COAL, 2));

        helper.getLevel().destroyBlock(helper.absolutePos(itemFilterPos), false);
        helper.getLevel().destroyBlock(helper.absolutePos(fluidFilterPos), false);
        helper.getLevel().destroyBlock(helper.absolutePos(burnerPos), false);

        helper.assertTrue(hasDroppedItem(helper, itemFilterPos, Items.COBBLESTONE),
                "item filter contents vanished on break");
        helper.assertTrue(hasDroppedItem(helper, fluidFilterPos, Items.WATER_BUCKET),
                "fluid filter contents vanished on break");
        helper.assertTrue(hasDroppedItem(helper, burnerPos, Items.COAL),
                "auxiliary burner contents vanished on break");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 300)
    public static void itemFilterPushesThroughBronzePipeToChest(GameTestHelper helper) {
        BlockPos sourcePos = new BlockPos(1, 2, 2);
        BlockPos filterPos = new BlockPos(2, 2, 2);
        BlockPos pipePos = new BlockPos(3, 2, 2);
        BlockPos destPos = new BlockPos(4, 2, 2);
        helper.setBlock(destPos, Blocks.CHEST);
        helper.setBlock(pipePos, ModBlocks.BRONZE_ITEM_PIPE.get().defaultBlockState()
                .setValue(AbstractPipeBlock.WEST, PipeConnection.NORMAL)
                .setValue(AbstractPipeBlock.EAST, PipeConnection.NORMAL));
        helper.setBlock(filterPos, ModBlocks.ITEM_FILTER.get().defaultBlockState()
                .setValue(ItemFilterBlock.FACING, Direction.EAST));
        helper.setBlock(sourcePos, Blocks.CHEST);
        ChestBlockEntity source = helper.getBlockEntity(sourcePos);
        source.setItem(0, new ItemStack(Items.IRON_INGOT, 4));
        ItemFilterBlockEntity filter = helper.getBlockEntity(filterPos);
        filter.getInventory().setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 1));
        helper.succeedWhen(() -> helper.assertBlockEntityData(destPos,
                (ChestBlockEntity be) -> {
                    for (int i = 0; i < be.getContainerSize(); i++) {
                        if (be.getItem(i).is(Items.IRON_INGOT)) {
                            return true;
                        }
                    }
                    return false;
                },
                () -> "item filter did not push iron_ingot through bronze pipe to chest"));
    }
}
