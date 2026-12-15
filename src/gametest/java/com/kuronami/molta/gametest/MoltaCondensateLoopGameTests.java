package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.logic.CondensateLoopLogic;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluidTags;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.block.AbstractPipeBlock;
import com.kuronami.molta.registry.block.PipeConnection;
import com.kuronami.molta.registry.block.SteamBoilerBlock;
import com.kuronami.molta.registry.block.SteamCrusherBlock;
import com.kuronami.molta.registry.blockentity.FluidPipeBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamCondenserBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamCrusherBlockEntity;
import com.kuronami.molta.registry.blockentity.WaterIntakeBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Map;

@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaCondensateLoopGameTests {

    private static final TagKey<Fluid> C_STEAM = TagKey.create(Registries.FLUID,
            ResourceLocation.fromNamespaceAndPath("c", "steam"));

    private static void placeCrusher(GameTestHelper helper, BlockPos pos) {
        Direction facing = Direction.EAST;
        helper.setBlock(pos, ModBlocks.STEAM_CRUSHER.get().defaultBlockState()
                .setValue(SteamCrusherBlock.FACING, facing));
        for (Vec3i offset : SteamCrusherBlock.FOOTPRINT.worldOffsets(facing)) {
            helper.setBlock(pos.offset(offset),
                    MachineFootprint.withOffset(ModBlocks.MACHINE_PART.get(), offset));
        }
    }

    private static void placeBoiler(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, ModBlocks.STEAM_BOILER.get().defaultBlockState()
                .setValue(SteamBoilerBlock.FACING, Direction.EAST));
        helper.setBlock(pos.above(), MachineFootprint.withOffset(ModBlocks.MACHINE_PART.get(),
                new Vec3i(0, 1, 0)));
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void exhaustSteamNotInCSteamTag(GameTestHelper helper) {
        // Sanity: the tag itself resolves, live steam is in it.
        helper.assertTrue(ModFluids.STEAM.get().is(C_STEAM),
                "live steam missing from c:steam (tag not loaded?)");
        helper.assertTrue(!ModFluids.EXHAUST_STEAM.get().is(C_STEAM),
                "exhaust steam must never be in c:steam");
        helper.assertTrue(ModFluids.EXHAUST_STEAM.get()
                        .is(TagKey.create(Registries.FLUID,
                                ResourceLocation.fromNamespaceAndPath("molta", "exhaust_steam"))),
                "exhaust steam missing from molta:exhaust_steam");

        BlockPos crusherPos = new BlockPos(1, 1, 1);
        placeCrusher(helper, crusherPos);
        helper.runAfterDelay(5, () -> {
            SteamCrusherBlockEntity crusher = helper.getBlockEntity(crusherPos);
            int filled = crusher.getSteamTank().fill(
                    new FluidStack(ModFluids.EXHAUST_STEAM.get(), 1000),
                    IFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(filled == 0,
                    "crusher live-steam tank accepted exhaust steam: " + filled);
            int external = crusher.externalFluidHandler().fill(
                    new FluidStack(ModFluids.EXHAUST_STEAM.get(), 1000),
                    IFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(external == 0,
                    "external handler let exhaust steam into the live-steam tank: " + external);
            int exhaustAccepted = crusher.getExhaustTank().fill(
                    new FluidStack(ModFluids.EXHAUST_STEAM.get(), 1000),
                    IFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(exhaustAccepted == 1000,
                    "exhaust tank refused exhaust steam: " + exhaustAccepted);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 400)
    public static void processingMachineEmitsExhaustAndNeverStalls(GameTestHelper helper) {
        BlockPos crusherPos = new BlockPos(1, 1, 1);
        // North of the crusher: the south cell holds its footprint part block.
        BlockPos condenserPos = new BlockPos(1, 1, 0);
        placeCrusher(helper, crusherPos);
        helper.setBlock(condenserPos, ModBlocks.STEAM_CONDENSER.get());
        SteamCrusherBlockEntity crusher = helper.getBlockEntity(crusherPos);
        crusher.getSteamTank().fill(new FluidStack(ModFluids.STEAM.get(), 4000),
                IFluidHandler.FluidAction.EXECUTE);
        crusher.getInventory().setStackInSlot(0, new ItemStack(Items.RAW_IRON, 64));

        helper.runAfterDelay(40, () -> {
            SteamCondenserBlockEntity condenser = helper.getBlockEntity(condenserPos);
            int recovered = condenser.getSteamAmount() + condenser.getWaterAmount();
            helper.assertTrue(recovered > 0,
                    "no exhaust steam reached the condenser after 40 ticks of crushing");
            helper.assertTrue(crusher.getSteamAmount() < 4000,
                    "crusher consumed no steam");
            helper.assertTrue(crusher.isActive(), "crusher stopped working");

            // Saturate every exhaust path: condenser full, crusher exhaust tank
            // full. The crusher must keep consuming steam (venting overflow).
            condenser.getSteamTank().fill(new FluidStack(ModFluids.EXHAUST_STEAM.get(), 4000),
                    IFluidHandler.FluidAction.EXECUTE);
            condenser.getWaterTank().fill(new FluidStack(ModFluids.CONDENSATE_WATER.get(), 4000),
                    IFluidHandler.FluidAction.EXECUTE);
            crusher.getExhaustTank().fill(new FluidStack(ModFluids.EXHAUST_STEAM.get(), 2000),
                    IFluidHandler.FluidAction.EXECUTE);
            int steamBefore = crusher.getSteamAmount();
            helper.runAfterDelay(25, () -> {
                helper.assertTrue(crusher.getSteamAmount() < steamBefore,
                        "crusher stalled once the exhaust path saturated (steam "
                                + steamBefore + " -> " + crusher.getSteamAmount() + ")");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 300)
    public static void condenserTurnsExhaustIntoCondensateAndIceBoosts(GameTestHelper helper) {
        BlockPos indoorPos = new BlockPos(1, 1, 1);
        BlockPos icePos = new BlockPos(3, 1, 1);
        helper.setBlock(indoorPos, ModBlocks.STEAM_CONDENSER.get());
        helper.setBlock(indoorPos.above(), Blocks.STONE); // enclosed roof -> INDOOR
        helper.setBlock(icePos, ModBlocks.STEAM_CONDENSER.get());
        helper.setBlock(new BlockPos(4, 1, 1), Blocks.ICE);

        SteamCondenserBlockEntity indoor = helper.getBlockEntity(indoorPos);
        SteamCondenserBlockEntity iced = helper.getBlockEntity(icePos);
        indoor.getSteamTank().fill(new FluidStack(ModFluids.EXHAUST_STEAM.get(), 4000),
                IFluidHandler.FluidAction.EXECUTE);
        iced.getSteamTank().fill(new FluidStack(ModFluids.EXHAUST_STEAM.get(), 4000),
                IFluidHandler.FluidAction.EXECUTE);
        helper.assertTrue(indoor.coolingTier() == CondensateLoopLogic.CoolingTier.INDOOR,
                "roofed condenser tier is " + indoor.coolingTier());
        helper.assertTrue(iced.coolingTier() == CondensateLoopLogic.CoolingTier.ICE_COOLED,
                "ice-adjacent condenser tier is " + iced.coolingTier());

        helper.runAfterDelay(45, () -> {
            int indoorOut = indoor.getWaterAmount();
            int iceOut = iced.getWaterAmount();
            helper.assertTrue(!indoor.getWaterTank().getFluid().isEmpty()
                            && indoor.getWaterTank().getFluid().getFluid()
                            == ModFluids.CONDENSATE_WATER.get(),
                    "indoor condenser output is not condensate_water");
            helper.assertTrue(iceOut > indoorOut,
                    "ice-cooled condenser recovered no more than indoor (" + iceOut
                            + " vs " + indoorOut + ")");
            // 45 ticks x 80 mB/t indoors = 3,600 mB in, 3,600 x 0.80 / 5 = 576 out.
            helper.assertTrue(Math.abs(indoorOut - 576) <= 2,
                    "indoor condensate " + indoorOut + " != 576");
            // Ice: 4,000 mB exhausted within ~34 ticks, 4,000 x 0.95 / 5 = 760 out.
            helper.assertTrue(Math.abs(iceOut - 760) <= 2,
                    "ice condensate " + iceOut + " != 760");
            helper.assertTrue(iced.getSteamAmount() == 0,
                    "ice condenser left steam behind: " + iced.getSteamAmount());
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 300)
    public static void boilerGetsFuelEfficiencyBonusFromCondensate(GameTestHelper helper) {
        BlockPos plainPos = new BlockPos(1, 1, 1);
        BlockPos condensatePos = new BlockPos(3, 1, 1);
        placeBoiler(helper, plainPos);
        placeBoiler(helper, condensatePos);
        SteamBoilerBlockEntity plain = helper.getBlockEntity(plainPos);
        SteamBoilerBlockEntity condensate = helper.getBlockEntity(condensatePos);
        int plainWater = plain.getWaterTank().fill(new FluidStack(Fluids.WATER, 4000),
                IFluidHandler.FluidAction.EXECUTE);
        int condensateWater = condensate.getWaterTank().fill(
                new FluidStack(ModFluids.CONDENSATE_WATER.get(), 4000),
                IFluidHandler.FluidAction.EXECUTE);
        helper.assertTrue(plainWater > 0, "plain boiler refused water");
        helper.assertTrue(condensateWater > 0, "boiler refused condensate water");
        plain.getInventory().setStackInSlot(0, new ItemStack(Items.COAL, 1));
        condensate.getInventory().setStackInSlot(0, new ItemStack(Items.COAL, 1));

        helper.runAfterDelay(5, () -> {
            int plainStart = plain.getBurnTime();
            int condensateStart = condensate.getBurnTime();
            helper.assertTrue(plainStart > 0 && condensateStart > 0,
                    "boilers did not ignite (" + plainStart + "/" + condensateStart + ")");
            helper.runAfterDelay(120, () -> {
                int plainUsed = plainStart - plain.getBurnTime();
                int condensateUsed = condensateStart - condensate.getBurnTime();
                helper.assertTrue(plainUsed > 0, "plain boiler burned no fuel");
                double ratio = condensateUsed / (double) plainUsed;
                helper.assertTrue(Math.abs(ratio - (1.0 / 1.20)) < 0.03,
                        "condensate fuel use ratio " + ratio + " != 1/1.20"
                                + " (used " + condensateUsed + " vs plain " + plainUsed + ")");
                helper.assertTrue(plain.getSteamAmount() > 0
                                && condensate.getSteamAmount() == plain.getSteamAmount(),
                        "steam over the window differs (plain " + plain.getSteamAmount()
                                + ", condensate " + condensate.getSteamAmount() + ")");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void waterIntakeRateIs16MbPerTick(GameTestHelper helper) {
        helper.assertTrue(WaterIntakeBlockEntity.RATE_MB_PER_TICK == 16,
                "intake rate constant is " + WaterIntakeBlockEntity.RATE_MB_PER_TICK);
        BlockPos intakePos = new BlockPos(2, 2, 2);
        helper.setBlock(new BlockPos(1, 2, 2), Blocks.WATER);
        helper.setBlock(new BlockPos(2, 1, 2), Blocks.WATER);
        helper.setBlock(intakePos, ModBlocks.WATER_INTAKE.get());
        WaterIntakeBlockEntity intake = helper.getBlockEntity(intakePos);
        helper.runAfterDelay(10, () -> {
            int first = intake.getFluidAmount();
            helper.runAfterDelay(10, () -> {
                int delta = intake.getFluidAmount() - first;
                helper.assertTrue(delta == 160,
                        "intake gained " + delta + " mB in 10 ticks, expected 160 (16 mB/t)");
                helper.succeed();
            });
        });
    }

    private static BlockState pipeState(Block block, Map<Direction, PipeConnection> connections) {
        BlockState state = block.defaultBlockState();
        for (Direction dir : Direction.values()) {
            state = state.setValue(AbstractPipeBlock.property(dir),
                    connections.getOrDefault(dir, PipeConnection.NONE));
        }
        return AbstractPipeBlock.withComputedShape(state);
    }

    private static boolean isExhaust(FluidStack stack) {
        return !stack.isEmpty() && (stack.getFluid() == ModFluids.EXHAUST_STEAM.get()
                || stack.getFluid().is(ModFluidTags.EXHAUST_STEAM));
    }

    private static boolean isFeedWater(FluidStack stack) {
        return !stack.isEmpty() && (com.kuronami.molta.machine.BoilerWater.isBoilerWater(stack)
                || stack.getFluid().is(ModFluidTags.BOILER_WATER));
    }

    /**
     * Runs a real piped closed loop and opens both contamination windows:
     * <ol>
     *   <li>the supply pipe sits empty while the crusher still exhausts, so a
     *       blind exhaust push would lock the live-steam line to exhaust;</li>
     *   <li>the exhaust pipe sits empty while the condenser still has
     *       condensate, so a blind condensate push would lock it to water.</li>
     * </ol>
     * Every tick the pools are checked, then the loop must restart and feed
     * condensate back into the boiler.
     */
    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 900)
    public static void pipedClosedLoopNeverContaminatesSteamSupplyOrExhaustPipe(GameTestHelper helper) {
        BlockPos boilerPos = new BlockPos(1, 1, 2);
        BlockPos supplyPos = new BlockPos(2, 1, 2);
        BlockPos crusherPos = new BlockPos(3, 1, 2);
        BlockPos exhaustPos = new BlockPos(4, 1, 2);
        BlockPos condenserPos = new BlockPos(5, 1, 2);
        BlockPos returnEndPos = new BlockPos(6, 1, 2);

        // Boiler facing west keeps its proxy cell off the return line at z=3.
        helper.setBlock(boilerPos, ModBlocks.STEAM_BOILER.get().defaultBlockState()
                .setValue(SteamBoilerBlock.FACING, Direction.WEST));
        helper.setBlock(new BlockPos(1, 1, 1), MachineFootprint.withOffset(
                ModBlocks.MACHINE_PART.get(), new Vec3i(0, 0, -1)));
        helper.setBlock(crusherPos, ModBlocks.STEAM_CRUSHER.get().defaultBlockState()
                .setValue(SteamCrusherBlock.FACING, Direction.WEST));
        for (Vec3i offset : SteamCrusherBlock.FOOTPRINT.worldOffsets(Direction.WEST)) {
            helper.setBlock(crusherPos.offset(offset),
                    MachineFootprint.withOffset(ModBlocks.MACHINE_PART.get(), offset));
        }
        helper.setBlock(condenserPos, ModBlocks.STEAM_CONDENSER.get());

        // Supply: EXTRACT at the boiler, NORMAL into the crusher.
        helper.setBlock(supplyPos, pipeState(ModBlocks.CAST_IRON_FLUID_PIPE.get(),
                Map.of(Direction.WEST, PipeConnection.EXTRACT, Direction.EAST, PipeConnection.NORMAL)));
        // Exhaust: EXTRACT at the crusher, NORMAL into the condenser.
        helper.setBlock(exhaustPos, pipeState(ModBlocks.CAST_IRON_FLUID_PIPE.get(),
                Map.of(Direction.WEST, PipeConnection.EXTRACT, Direction.EAST, PipeConnection.NORMAL)));
        // Condensate: EXTRACT at the condenser, NORMAL toward the return line.
        helper.setBlock(returnEndPos, pipeState(ModBlocks.CAST_IRON_FLUID_PIPE.get(),
                Map.of(Direction.WEST, PipeConnection.EXTRACT, Direction.SOUTH, PipeConnection.NORMAL)));
        // Return line one row further out (z=4) with connectors at both ends:
        // pipes auto-link to every adjacent pipe, so the return line needs a
        // full block of separation from the main row.
        helper.setBlock(new BlockPos(6, 1, 3), pipeState(ModBlocks.CAST_IRON_FLUID_PIPE.get(),
                Map.of(Direction.NORTH, PipeConnection.NORMAL, Direction.SOUTH, PipeConnection.NORMAL)));
        helper.setBlock(new BlockPos(1, 1, 3), pipeState(ModBlocks.CAST_IRON_FLUID_PIPE.get(),
                Map.of(Direction.NORTH, PipeConnection.NORMAL, Direction.SOUTH, PipeConnection.NORMAL)));
        for (int x = 1; x <= 6; x++) {
            Map<Direction, PipeConnection> connections = new java.util.HashMap<>();
            if (x > 1) {
                connections.put(Direction.WEST, PipeConnection.NORMAL);
            }
            if (x < 6) {
                connections.put(Direction.EAST, PipeConnection.NORMAL);
            }
            if (x == 1 || x == 6) {
                connections.put(Direction.NORTH, PipeConnection.NORMAL);
            }
            helper.setBlock(new BlockPos(x, 1, 4),
                    pipeState(ModBlocks.CAST_IRON_FLUID_PIPE.get(), connections));
        }

        SteamBoilerBlockEntity boiler = helper.getBlockEntity(boilerPos);
        SteamCrusherBlockEntity crusher = helper.getBlockEntity(crusherPos);
        SteamCondenserBlockEntity condenser = helper.getBlockEntity(condenserPos);
        FluidPipeBlockEntity supply = helper.getBlockEntity(supplyPos);
        FluidPipeBlockEntity exhaust = helper.getBlockEntity(exhaustPos);
        FluidPipeBlockEntity returnLine = helper.getBlockEntity(returnEndPos);

        boiler.getWaterTank().fill(new FluidStack(Fluids.WATER, 8_000), IFluidHandler.FluidAction.EXECUTE);
        boiler.getInventory().setStackInSlot(0, new ItemStack(Items.STICK, 1));
        crusher.getInventory().setStackInSlot(0, new ItemStack(Items.RAW_IRON, 64));
        // Prime the return line with its own fluid so the boiler's steam push
        // can never lock the empty line to steam (each call is rate-capped).
        for (int i = 0; i < 64; i++) {
            if (returnLine.handler(null).fill(new FluidStack(ModFluids.CONDENSATE_WATER.get(), 1_000),
                    IFluidHandler.FluidAction.EXECUTE) <= 0) {
                break;
            }
        }

        int[] phase = {0};
        int[] phaseTick = {0};
        boolean[] sawBurn = {false};
        boolean[] resumedSteam = {false};
        int[] maxCrusher = {0};
        boolean[] done = {false};

        helper.onEachTick(() -> {
            if (done[0]) {
                return;
            }
            FluidStack supplyFluid = supply.getPoolFluid();
            helper.assertTrue(!isExhaust(supplyFluid),
                    "exhaust steam contaminated the live-steam supply pipe: " + supplyFluid);
            FluidStack exhaustFluid = exhaust.getPoolFluid();
            helper.assertTrue(!isFeedWater(exhaustFluid),
                    "condensate backed up into the exhaust pipe: " + exhaustFluid);
            // Keep the return line fed so it never empties and gets claimed by steam.
            returnLine.handler(null).fill(new FluidStack(ModFluids.CONDENSATE_WATER.get(), 1_000),
                    IFluidHandler.FluidAction.EXECUTE);
            phaseTick[0]++;
            switch (phase[0]) {
                case 0 -> {
                    if (boiler.getBurnTime() > 0) {
                        sawBurn[0] = true;
                    } else if (sawBurn[0]) {
                        // Fuel gone: empty the boiler steam side so the supply pipe empties.
                        boiler.getSteamTank().drain(8_000, IFluidHandler.FluidAction.EXECUTE);
                        supply.handler(null).drain(2_000, IFluidHandler.FluidAction.EXECUTE);
                        phase[0] = 1;
                        phaseTick[0] = 0;
                    }
                }
                case 1 -> {
                    // Window A: the supply pipe is kept at a 1 mB trickle, so the
                    // crusher stays active, drains the pool to empty and then
                    // pushes its exhaust at the now-empty pipe.
                    if (supply.getPoolFluid().isEmpty()) {
                        supply.handler(null).fill(new FluidStack(ModFluids.STEAM.get(), 1),
                                IFluidHandler.FluidAction.EXECUTE);
                    }
                    if (phaseTick[0] >= 80) {
                        crusher.getSteamTank().drain(4_000, IFluidHandler.FluidAction.EXECUTE);
                        helper.assertValueEqual(0, crusher.getSteamAmount(),
                                "crusher steam tank did not drain before the restart");
                        boiler.getInventory().setStackInSlot(0, new ItemStack(Items.COAL, 8));
                        if (boiler.getWaterAmount() < 100) {
                            FluidStack topUp = boiler.getWaterTank().getFluid();
                            boiler.getWaterTank().fill(new FluidStack(topUp.isEmpty()
                                    ? ModFluids.CONDENSATE_WATER.get() : topUp.getFluid(), 4_000),
                                    IFluidHandler.FluidAction.EXECUTE);
                        }
                        phase[0] = 3;
                        phaseTick[0] = 0;
                    }
                }
                case 3 -> {
                    maxCrusher[0] = Math.max(maxCrusher[0], crusher.getSteamAmount());
                    if (crusher.getSteamAmount() > 0) {
                        // The tank was drained above, so any steam is fresh from the supply line.
                        resumedSteam[0] = true;
                    }
                    if (phaseTick[0] >= 100) {
                        // Stop the crusher drawing steam, fill the boiler steam
                        // tank and empty its water tank: production pauses, so
                        // the water tank only shows what the return line brings.
                        crusher.getInventory().setStackInSlot(0, ItemStack.EMPTY);
                        // Fill the supply line too: with no steam space left the
                        // boiler pauses, so its water tank only shows returns.
                        for (int i = 0; i < 10; i++) {
                            if (supply.handler(null).fill(new FluidStack(ModFluids.STEAM.get(), 1_000),
                                    IFluidHandler.FluidAction.EXECUTE) <= 0) {
                                break;
                            }
                        }
                        boiler.getSteamTank().fill(new FluidStack(ModFluids.STEAM.get(), 8_000),
                                IFluidHandler.FluidAction.EXECUTE);
                        boiler.getWaterTank().drain(8_000, IFluidHandler.FluidAction.EXECUTE);
                        phase[0] = 4;
                        phaseTick[0] = 0;
                    }
                }
                default -> {
                    if (phaseTick[0] >= 80) {
                        helper.assertTrue(resumedSteam[0],
                                "steam did not reach the crusher after the loop restarted"
                                        + " (maxCrusher=" + maxCrusher[0]
                                        + " boilerBurn=" + boiler.getBurnTime()
                                        + " boilerWater=" + boiler.getWaterAmount()
                                        + " boilerSteam=" + boiler.getSteamAmount()
                                        + " fuel=" + boiler.getInventory().getStackInSlot(0) + ")");
                        helper.assertTrue(boiler.getWaterAmount() > 0,
                                "condensate did not return to the boiler");
                        helper.assertTrue(boiler.getWaterTank().getFluid().getFluid()
                                        == ModFluids.CONDENSATE_WATER.get(),
                                "returned boiler water is not condensate: "
                                        + boiler.getWaterTank().getFluid());
                        done[0] = true;
                        helper.succeed();
                    }
                }
            }
        });
    }
}
