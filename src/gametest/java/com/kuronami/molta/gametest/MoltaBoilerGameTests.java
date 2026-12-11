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
import com.kuronami.molta.registry.block.SteamBoilerBlock;
import com.kuronami.molta.registry.blockentity.FluidPipeBlockEntity;
import com.kuronami.molta.registry.blockentity.GaugeDialBlockEntity;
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
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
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
            helper.assertTrue(boiler.getInventory().getStackInSlot(0).is(Items.BUCKET),
                    "slot 0 should hold the returned empty bucket, got "
                            + boiler.getInventory().getStackInSlot(0));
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

}
