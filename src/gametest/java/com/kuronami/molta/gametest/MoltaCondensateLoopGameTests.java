package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.logic.CondensateLoopLogic;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.block.SteamBoilerBlock;
import com.kuronami.molta.registry.block.SteamCrusherBlock;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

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
}
