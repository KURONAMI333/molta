package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.item.SteamBucketHandler;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.block.AbstractPipeBlock;
import com.kuronami.molta.registry.block.CopperBellowsBlock;
import com.kuronami.molta.registry.block.GaugeDialBlock;
import com.kuronami.molta.registry.block.PipeConnection;
import com.kuronami.molta.registry.block.MagmaBoilerBlock;
import com.kuronami.molta.registry.block.SteamBoilerBlock;
import com.kuronami.molta.registry.blockentity.AuxiliaryBurnerBlockEntity;
import com.kuronami.molta.registry.blockentity.FluidPipeBlockEntity;
import com.kuronami.molta.registry.blockentity.GaugeDialBlockEntity;
import com.kuronami.molta.registry.blockentity.HighPressureBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.MagmaBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamBoilerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Map;

@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaBoilerGameTests {
    private static final BlockPos WATER_WEST = new BlockPos(0, 2, 2);
    private static final BlockPos WATER_BELOW = new BlockPos(1, 1, 2);
    private static final BlockPos INTAKE = new BlockPos(1, 2, 2);
    private static final BlockPos PIPE_UPSTREAM = new BlockPos(2, 2, 2);
    private static final BlockPos BOILER = new BlockPos(3, 2, 2);
    private static final BlockPos BOILER_PART = new BlockPos(3, 3, 2);
    private static final BlockPos PIPE_DOWNSTREAM = new BlockPos(4, 2, 2);

    private static BlockState pipeState(Map<Direction, PipeConnection> connections) {
        BlockState state = ModBlocks.CAST_IRON_FLUID_PIPE.get().defaultBlockState();
        for (Direction dir : Direction.values()) {
            state = state.setValue(AbstractPipeBlock.property(dir),
                    connections.getOrDefault(dir, PipeConnection.NONE));
        }
        return state;
    }

    private static void placeBoiler(GameTestHelper helper) {
        helper.setBlock(BOILER, ModBlocks.STEAM_BOILER.get().defaultBlockState()
                .setValue(SteamBoilerBlock.FACING, Direction.EAST));
        helper.setBlock(BOILER_PART, MachineFootprint.withOffset(ModBlocks.MACHINE_PART.get(), new Vec3i(0, 1, 0)));
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void waterIntakeFeedsBoilerAndOutputsSteam(GameTestHelper helper) {
        helper.setBlock(WATER_WEST, Blocks.WATER);
        helper.setBlock(WATER_BELOW, Blocks.WATER);
        helper.setBlock(INTAKE, ModBlocks.WATER_INTAKE.get());
        helper.setBlock(PIPE_UPSTREAM, pipeState(Map.of(
                Direction.WEST, PipeConnection.NORMAL,
                Direction.EAST, PipeConnection.NORMAL)));
        placeBoiler(helper);
        helper.setBlock(PIPE_DOWNSTREAM, pipeState(Map.of(
                Direction.WEST, PipeConnection.NORMAL)));
        SteamBoilerBlockEntity boiler = helper.getBlockEntity(BOILER);
        boiler.getInventory().setStackInSlot(0, new ItemStack(Items.COAL, 1));
        helper.succeedWhen(() -> helper.assertBlockEntityData(PIPE_DOWNSTREAM,
                (FluidPipeBlockEntity be) -> be.getTank().getFluid().getFluid() == ModFluids.STEAM.get()
                        && be.getTank().getFluidAmount() > 0,
                () -> "downstream pipe received no steam from the boiler"));
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void boilerInputWaterCannotBeDrainedOut(GameTestHelper helper) {
        placeBoiler(helper);
        SteamBoilerBlockEntity boiler = helper.getBlockEntity(BOILER);
        boiler.getWaterTank().fill(new FluidStack(Fluids.WATER, 4000), IFluidHandler.FluidAction.EXECUTE);
        helper.runAfterDelay(10, () -> {
            int before = boiler.getWaterAmount();
            helper.assertValueEqual(before, 4000, "boiler water tank was not filled");
            FluidStack drainedAmount = boiler.externalHandler().drain(1000, IFluidHandler.FluidAction.EXECUTE);
            FluidStack drainedWater = boiler.externalHandler().drain(
                    new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(drainedAmount.isEmpty() || drainedAmount.getFluid() == ModFluids.STEAM.get(),
                    "external drain pulled non-steam from the boiler");
            helper.assertTrue(drainedWater.isEmpty(),
                    "external drain pulled water out of the boiler input tank");
            helper.assertValueEqual(boiler.getWaterAmount(), before,
                    "boiler water decreased after external drain attempts");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 300)
    public static void bellowsBoostsBoilerAndGaugeDialOutputsSignal(GameTestHelper helper) {
        placeBoiler(helper);
        // Bellows west of the boiler, facing east into the boiler controller cell.
        helper.setBlock(PIPE_UPSTREAM, ModBlocks.COPPER_BELLOWS.get().defaultBlockState()
                .setValue(CopperBellowsBlock.FACING, Direction.EAST));
        // Gauge south of the boiler, facing south so it measures the boiler behind it.
        BlockPos gaugePos = new BlockPos(3, 2, 3);
        helper.setBlock(gaugePos, ModBlocks.GAUGE_DIAL.get().defaultBlockState()
                .setValue(GaugeDialBlock.FACING, Direction.SOUTH));
        SteamBoilerBlockEntity boiler = helper.getBlockEntity(BOILER);
        boiler.getWaterTank().fill(new FluidStack(Fluids.WATER, 4000), IFluidHandler.FluidAction.EXECUTE);
        boiler.getInventory().setStackInSlot(0, new ItemStack(Items.COAL, 1));
        helper.runAfterDelay(10, () -> {
            int steamStart = boiler.getSteamAmount();
            helper.assertTrue(boiler.getBellowsCount() == 1,
                    "boiler did not see the facing bellows (count=" + boiler.getBellowsCount() + ")");
            helper.runAfterDelay(20, () -> {
                int delta = boiler.getSteamAmount() - steamStart;
                helper.assertValueEqual(delta, 1120,
                        "boosted boiler output over 20 ticks (expected 20 x 56 mB)");
                helper.assertBlockEntityData(gaugePos,
                        (GaugeDialBlockEntity be) -> be.getAnalogSignal() > 0,
                        () -> "gauge dial behind the boiler output no comparator signal");
                helper.succeed();
            });
        });
    }
    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void lavaBucketBurnsFor3000TicksAndReturnsBucket(GameTestHelper helper) {
        placeBoiler(helper);
        SteamBoilerBlockEntity boiler = helper.getBlockEntity(BOILER);
        boiler.getWaterTank().fill(new FluidStack(Fluids.WATER, 4000), IFluidHandler.FluidAction.EXECUTE);
        boiler.getInventory().setStackInSlot(0, new ItemStack(Items.LAVA_BUCKET, 1));
        helper.runAfterDelay(5, () -> {
            helper.assertValueEqual(boiler.getBurnDuration(), 3000,
                    "lava bucket burn duration (expected 120000 mB / 40 mB per tick)");
            helper.assertTrue(boiler.getInventory().getStackInSlot(0).isEmpty(),
                    "slot 0 should be empty after the lava bucket burned, got "
                            + boiler.getInventory().getStackInSlot(0));
            helper.assertTrue(boiler.getContainerOutput().getStackInSlot(0).is(Items.BUCKET),
                    "empty bucket should be in the container output slot, got "
                            + boiler.getContainerOutput().getStackInSlot(0));
            helper.assertTrue(boiler.externalItemHandler().getStackInSlot(1).is(Items.BUCKET),
                    "external item handler slot 1 should expose the empty bucket, got "
                            + boiler.externalItemHandler().getStackInSlot(1));
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void steamBucketDrainsOnce(GameTestHelper helper) {
        SteamBucketHandler handler = new SteamBucketHandler(new ItemStack(ModItems.STEAM_BUCKET.get()));
        helper.assertValueEqual(handler.getFluidInTank(0).getAmount(), 1000,
                "fresh steam bucket should report 1000 mB");
        FluidStack drained = handler.drain(1000, IFluidHandler.FluidAction.EXECUTE);
        helper.assertValueEqual(drained.getAmount(), 1000, "first drain should yield the whole bucket");
        helper.assertTrue(handler.getContainer().is(Items.BUCKET),
                "container should become an empty bucket after draining, got " + handler.getContainer());
        helper.assertTrue(handler.drain(1000, IFluidHandler.FluidAction.EXECUTE).isEmpty(),
                "second drain from a consumed steam bucket must be empty");
        helper.assertTrue(handler.getFluidInTank(0).isEmpty(),
                "consumed steam bucket must report no fluid");
        helper.succeed();
    }

    private static IItemHandler itemHandlerAt(GameTestHelper helper, BlockPos pos) {
        return helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(pos), Direction.UP);
    }

    private static void assertBoilerItemHandlerRules(GameTestHelper helper, IItemHandler handler, String label) {
        helper.assertTrue(handler != null, label + ": no external item handler");
        helper.assertValueEqual(handler.getSlots(), 2, label + ": external handler should have 2 slots");
        ItemStack leftover = handler.insertItem(0, new ItemStack(Items.COAL, 4), false);
        helper.assertTrue(leftover.isEmpty(), label + ": fuel insert into slot 0 left " + leftover);
        helper.assertTrue(handler.getStackInSlot(0).is(Items.COAL),
                label + ": slot 0 should hold the inserted coal, got " + handler.getStackInSlot(0));
        ItemStack rejected = handler.insertItem(0, new ItemStack(Items.DIRT, 2), false);
        helper.assertValueEqual(rejected.getCount(), 2, label + ": non-fuel must be rejected from slot 0");
        helper.assertTrue(handler.extractItem(0, 4, false).isEmpty(),
                label + ": slot 0 must never be extractable");
        ItemStack outRejected = handler.insertItem(1, new ItemStack(Items.BUCKET, 1), false);
        helper.assertTrue(outRejected.is(Items.BUCKET), label + ": container output slot must reject inserts");
    }

    private static void placeMagmaBoiler(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, ModBlocks.MAGMA_BOILER.get().defaultBlockState()
                .setValue(MagmaBoilerBlock.FACING, Direction.NORTH));
        for (Vec3i offset : MagmaBoilerBlock.FOOTPRINT.worldOffsets(Direction.NORTH)) {
            if (offset.getX() == 0 && offset.getY() == 0 && offset.getZ() == 0) {
                continue;
            }
            helper.setBlock(pos.offset(offset.getX(), offset.getY(), offset.getZ()),
                    MachineFootprint.withOffset(ModBlocks.MACHINE_PART.get(), offset));
        }
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void steamBoilerItemHandlerAcceptsFuelOnly(GameTestHelper helper) {
        placeBoiler(helper);
        assertBoilerItemHandlerRules(helper, itemHandlerAt(helper, BOILER), "steam boiler");
        IItemHandler partHandler = itemHandlerAt(helper, BOILER_PART);
        helper.assertTrue(partHandler != null, "steam boiler part: no item handler above the controller");
        helper.assertTrue(partHandler.getStackInSlot(0).is(Items.COAL),
                "fuel inserted at the controller should be visible through the upper part cell");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void magmaBoilerItemHandlerAcceptsFuelOnly(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        placeMagmaBoiler(helper, pos);
        assertBoilerItemHandlerRules(helper, itemHandlerAt(helper, pos), "magma boiler");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void highPressureBoilerControllerItemHandlerAcceptsFuelOnly(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        helper.setBlock(pos, ModBlocks.HIGH_PRESSURE_BOILER_CONTROLLER.get());
        assertBoilerItemHandlerRules(helper, itemHandlerAt(helper, pos), "high-pressure boiler controller");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void auxiliaryBurnerItemHandlerAcceptsFuelOnly(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        helper.setBlock(pos, ModBlocks.AUXILIARY_BURNER.get());
        assertBoilerItemHandlerRules(helper, itemHandlerAt(helper, pos), "auxiliary burner");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 300)
    public static void magmaBoilerLavaBucketReturnsBucketToOutput(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        placeMagmaBoiler(helper, pos);
        MagmaBoilerBlockEntity boiler = helper.getBlockEntity(pos);
        boiler.getWaterTank().fill(new FluidStack(Fluids.WATER, 4000), IFluidHandler.FluidAction.EXECUTE);
        boiler.getInventory().setStackInSlot(0, new ItemStack(Items.LAVA_BUCKET, 1));
        helper.succeedWhen(() -> {
            helper.assertTrue(boiler.getInventory().getStackInSlot(0).isEmpty(),
                    "magma boiler slot 0 should be empty after the lava bucket burned, got "
                            + boiler.getInventory().getStackInSlot(0));
            helper.assertTrue(boiler.getContainerOutput().getStackInSlot(0).is(Items.BUCKET),
                    "magma boiler empty bucket should be in the container output, got "
                            + boiler.getContainerOutput().getStackInSlot(0));
            IItemHandler handler = itemHandlerAt(helper, pos);
            helper.assertTrue(handler != null && handler.extractItem(1, 1, false).is(Items.BUCKET),
                    "magma boiler container output should be extractable via the item handler");
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 300)
    public static void highPressureBoilerLavaBucketReturnsBucketToOutput(GameTestHelper helper) {
        BlockPos origin = new BlockPos(2, 1, 2);
        BlockPos controllerPos = new BlockPos(3, 1, 3);
        BlockPos interiorPos = new BlockPos(3, 2, 3);
        BlockPos ventPos = new BlockPos(3, 3, 3);
        for (int x = 0; x < 3; x++) {
            for (int z = 0; z < 3; z++) {
                for (int y = 0; y < 3; y++) {
                    BlockPos p = origin.offset(x, y, z);
                    if (p.equals(controllerPos) || p.equals(ventPos)) {
                        continue;
                    }
                    if (p.equals(interiorPos)) {
                        helper.setBlock(p, Blocks.AIR.defaultBlockState());
                        continue;
                    }
                    helper.setBlock(p, ModBlocks.BRONZE_CASING.get().defaultBlockState());
                }
            }
        }
        helper.setBlock(controllerPos, ModBlocks.HIGH_PRESSURE_BOILER_CONTROLLER.get().defaultBlockState());
        helper.setBlock(ventPos, ModBlocks.HIGH_PRESSURE_BOILER_VENT.get().defaultBlockState());
        HighPressureBoilerBlockEntity boiler = helper.getBlockEntity(controllerPos);
        boiler.getWaterTank().fill(new FluidStack(Fluids.WATER, 8000), IFluidHandler.FluidAction.EXECUTE);
        boiler.getInventory().setStackInSlot(0, new ItemStack(Items.LAVA_BUCKET, 1));
        helper.succeedWhen(() -> {
            helper.assertTrue(boiler.getContainerOutput().getStackInSlot(0).is(Items.BUCKET),
                    "high-pressure boiler empty bucket should be in the container output, got "
                            + boiler.getContainerOutput().getStackInSlot(0));
            helper.assertTrue(boiler.getInventory().getStackInSlot(0).isEmpty(),
                    "high-pressure boiler slot 0 should be empty after the lava bucket burned, got "
                            + boiler.getInventory().getStackInSlot(0));
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void auxiliaryBurnerLavaBucketReturnsBucketToOutput(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        helper.setBlock(pos, ModBlocks.AUXILIARY_BURNER.get());
        AuxiliaryBurnerBlockEntity burner = helper.getBlockEntity(pos);
        burner.getInventory().setStackInSlot(0, new ItemStack(Items.LAVA_BUCKET, 1));
        helper.succeedWhen(() -> {
            helper.assertTrue(burner.getContainerOutput().getStackInSlot(0).is(Items.BUCKET),
                    "auxiliary burner empty bucket should be in the container output, got "
                            + burner.getContainerOutput().getStackInSlot(0));
            helper.assertTrue(burner.getInventory().getStackInSlot(0).isEmpty(),
                    "auxiliary burner slot 0 should be empty after the lava bucket burned, got "
                            + burner.getInventory().getStackInSlot(0));
        });
    }

}
