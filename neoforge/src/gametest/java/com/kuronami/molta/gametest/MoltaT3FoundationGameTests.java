package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.recipe.DistillingRecipe;
import com.kuronami.molta.recipe.DistillingRecipeInput;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.ModRecipeTypes;
import com.kuronami.molta.registry.block.DistillationAlembicBlock;
import com.kuronami.molta.registry.block.QuenchingBathBlock;
import com.kuronami.molta.registry.blockentity.DistillationAlembicBlockEntity;
import com.kuronami.molta.registry.blockentity.HighPressureBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.QuenchingBathBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaT3FoundationGameTests {

    private static void placeAlembic(GameTestHelper helper, BlockPos pos) {
        Direction facing = Direction.EAST;
        helper.setBlock(pos, ModBlocks.DISTILLATION_ALEMBIC.get().defaultBlockState()
                .setValue(DistillationAlembicBlock.FACING, facing));
        for (Vec3i offset : DistillationAlembicBlock.FOOTPRINT.worldOffsets(facing)) {
            helper.setBlock(pos.offset(offset),
                    MachineFootprint.withOffset(ModBlocks.MACHINE_PART.get(), offset));
        }
    }

    private static void placeQuench(GameTestHelper helper, BlockPos pos) {
        Direction facing = Direction.EAST;
        helper.setBlock(pos, ModBlocks.QUENCHING_BATH.get().defaultBlockState()
                .setValue(QuenchingBathBlock.FACING, facing));
        for (Vec3i offset : QuenchingBathBlock.FOOTPRINT.worldOffsets(facing)) {
            helper.setBlock(pos.offset(offset),
                    MachineFootprint.withOffset(ModBlocks.MACHINE_PART.get(), offset));
        }
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 600)
    public static void highPressureBoilerProducesSuperheatedSteamAndNormalMode(GameTestHelper helper) {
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
        boiler.getWaterTank().fill(new MoltaFluidStack(Fluids.WATER, 8000), MoltaFluidHandler.FluidAction.EXECUTE);
        boiler.getInventory().setStackInSlot(0, new ItemStack(Items.COAL, 2));

        AtomicBoolean normalMeasured = new AtomicBoolean(false);
        AtomicLong normalStartTime = new AtomicLong(0);
        AtomicLong normalStartAmount = new AtomicLong(0);
        helper.succeedWhen(() -> {
            if (!normalMeasured.get()) {
                long now = helper.getLevel().getGameTime();
                MoltaFluidStack steam = boiler.getSteamTank().getFluid();
                if (normalStartTime.get() == 0 && steam.is(ModFluids.STEAM.get()) && steam.getAmount() > 0) {
                    normalStartTime.set(now);
                    normalStartAmount.set(steam.getAmount());
                }
                if (normalStartTime.get() > 0 && now - normalStartTime.get() >= 20) {
                    long produced = steam.getAmount() - normalStartAmount.get();
                    helper.assertTrue(steam.is(ModFluids.STEAM.get()), "normal mode did not produce steam");
                    helper.assertTrue(produced >= 4000, "normal mode produced " + produced + " mB in 20 ticks, expected >=4000");
                    normalMeasured.set(true);
                    boiler.getSteamTank().drain(Integer.MAX_VALUE, MoltaFluidHandler.FluidAction.EXECUTE);
                    boiler.toggleSuperheated();
                    helper.assertTrue(boiler.isSuperheated(), "superheated mode not enabled");
                    helper.assertTrue(boiler.getSteamTank().isEmpty(), "steam tank not empty after toggle drain");
                    normalStartTime.set(0);
                    normalStartAmount.set(0);
                    helper.assertTrue(false, "normal measured; waiting superheated");
                }
                helper.assertTrue(false, "waiting normal steam");
            }
            long now = helper.getLevel().getGameTime();
            MoltaFluidStack steam = boiler.getSteamTank().getFluid();
            if (normalStartTime.get() == 0 && steam.is(ModFluids.SUPERHEATED_STEAM.get()) && steam.getAmount() > 0) {
                normalStartTime.set(now);
                normalStartAmount.set(steam.getAmount());
            }
            if (normalStartTime.get() > 0 && now - normalStartTime.get() >= 20) {
                long produced = steam.getAmount() - normalStartAmount.get();
                helper.assertTrue(steam.is(ModFluids.SUPERHEATED_STEAM.get()), "superheated mode did not produce superheated steam");
                helper.assertTrue(produced >= 1800, "superheated produced " + produced + " mB in 20 ticks, expected >=1800");
                return;
            }
            helper.assertTrue(false, "waiting superheated steam");
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 1200)
    public static void distillationAlembicProducesCatalystOilAndBlazeFuel(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        placeAlembic(helper, pos);
        DistillationAlembicBlockEntity alembic = helper.getBlockEntity(pos);
        alembic.getSteamTank().fill(new MoltaFluidStack(ModFluids.SUPERHEATED_STEAM.get(), 4000),
                MoltaFluidHandler.FluidAction.EXECUTE);
        alembic.getInventory().setStackInSlot(0, new ItemStack(Items.COAL, 2));
        alembic.getInventory().setStackInSlot(1, new ItemStack(Items.WHEAT_SEEDS, 4));
        alembic.getInputFluidTank().fill(new MoltaFluidStack(Fluids.WATER, 500), MoltaFluidHandler.FluidAction.EXECUTE);

        AtomicBoolean catalystDone = new AtomicBoolean(false);
        AtomicBoolean fuelLoaded = new AtomicBoolean(false);
        helper.succeedWhen(() -> {
            alembic.getSteamTank().fill(new MoltaFluidStack(ModFluids.SUPERHEATED_STEAM.get(), 4000),
                    MoltaFluidHandler.FluidAction.EXECUTE);
            if (!catalystDone.get()) {
                MoltaFluidStack out = alembic.getOutputTank().getFluid();
                if (out.is(ModFluids.sourceForDistilled("catalyst_oil").get()) && out.getAmount() >= 500) {
                    catalystDone.set(true);
                    alembic.getOutputTank().drain(Integer.MAX_VALUE, MoltaFluidHandler.FluidAction.EXECUTE);
                    alembic.getInventory().setStackInSlot(0, new ItemStack(ModItems.COAL_DUST.get(), 2));
                    alembic.getInventory().setStackInSlot(1, new ItemStack(Items.MAGMA_BLOCK, 1));
                    alembic.getInputFluidTank().fill(new MoltaFluidStack(ModFluids.sourceForDistilled("catalyst_oil").get(), 250),
                            MoltaFluidHandler.FluidAction.EXECUTE);
                    fuelLoaded.set(true);
                    helper.assertTrue(false, "catalyst oil done; waiting geothermal fuel");
                }
                helper.assertTrue(false, "waiting catalyst oil");
            }
            MoltaFluidStack out = alembic.getOutputTank().getFluid();
            helper.assertTrue(out.is(ModFluids.sourceForDistilled("geothermal_fuel").get()) && out.getAmount() >= 500,
                    "geothermal fuel not produced");
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void distillingRecipesWithoutSecondInputMatchAnyPlantOrFood(GameTestHelper helper) {
        DistillingRecipe growth = null;
        DistillingRecipe healing = null;
        for (var holder : helper.getLevel().getRecipeManager()
                .getAllRecipesFor(ModRecipeTypes.DISTILLING.get())) {
            String path = holder.id().getPath();
            if (path.equals("distilling/growth_mist")) {
                growth = holder.value();
            } else if (path.equals("distilling/healing_mist")) {
                healing = holder.value();
            }
        }
        helper.assertTrue(growth != null, "growth_mist distilling recipe missing");
        helper.assertTrue(healing != null, "healing_mist distilling recipe missing");
        MoltaFluidStack water500 = new MoltaFluidStack(Fluids.WATER, 500);
        helper.assertTrue(growth.getInputBCount() == 0 && growth.getInputB().isEmpty(),
                "growth_mist recipe must not require a second input item");
        for (Item plant : java.util.List.of(Items.OAK_SAPLING, Items.POPPY)) {
            helper.assertTrue(growth.matches(new DistillingRecipeInput(
                            new ItemStack(plant, 2), ItemStack.EMPTY, water500), helper.getLevel()),
                    "growth_mist did not match 2x " + plant + " with an empty second slot");
        }
        helper.assertTrue(!growth.matches(new DistillingRecipeInput(
                        new ItemStack(Items.OAK_SAPLING, 1), ItemStack.EMPTY, water500), helper.getLevel()),
                "growth_mist matched with only one plant");
        helper.assertTrue(healing.getInputBCount() == 0 && healing.getInputB().isEmpty(),
                "healing_mist recipe must not require a second input item");
        for (Item food : java.util.List.of(Items.BREAD, Items.APPLE)) {
            helper.assertTrue(healing.matches(new DistillingRecipeInput(
                            new ItemStack(food, 1), ItemStack.EMPTY, water500), helper.getLevel()),
                    "healing_mist did not match " + food + " with an empty second slot");
        }
        helper.assertTrue(!healing.matches(new DistillingRecipeInput(
                        new ItemStack(Items.OAK_SAPLING, 1), ItemStack.EMPTY, water500), helper.getLevel()),
                "healing_mist matched a sapling");
        helper.assertTrue(growth.getOutputFluid().is(ModFluids.GROWTH_MIST.get())
                        && growth.getOutputFluid().getAmount() == 1000,
                "growth_mist output mismatch");
        helper.assertTrue(healing.getOutputFluid().is(ModFluids.HEALING_MIST.get())
                        && healing.getOutputFluid().getAmount() == 1000,
                "healing_mist output mismatch");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 400)
    public static void quenchingBathHardensTantalumPlate(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        placeQuench(helper, pos);
        QuenchingBathBlockEntity bath = helper.getBlockEntity(pos);
        int normalAccepted = bath.getSteamTank().fill(new MoltaFluidStack(ModFluids.STEAM.get(), 1000),
                MoltaFluidHandler.FluidAction.EXECUTE);
        helper.assertTrue(normalAccepted == 0, "quenching bath accepted normal steam");
        bath.getSteamTank().fill(new MoltaFluidStack(ModFluids.SUPERHEATED_STEAM.get(), 4000),
                MoltaFluidHandler.FluidAction.EXECUTE);
        bath.getInventory().setStackInSlot(0, new ItemStack(ModItems.TANTALUM_INGOT.get(), 1));
        bath.getQuenchFluidTank().fill(new MoltaFluidStack(ModFluids.sourceForDistilled("catalyst_oil").get(), 1000),
                MoltaFluidHandler.FluidAction.EXECUTE);
        helper.succeedWhen(() -> {
            // Keep the bath supplied: hardening a plate outlasts one tankful.
            bath.getSteamTank().fill(new MoltaFluidStack(ModFluids.SUPERHEATED_STEAM.get(), 4000),
                    MoltaFluidHandler.FluidAction.EXECUTE);
            helper.assertBlockEntityData(pos,
                    (QuenchingBathBlockEntity be) -> be.getInventory().getStackInSlot(1).is(ModItems.TANTALUM_PLATE.get()),
                    () -> "quenching bath did not harden tantalum ingot into plate");
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 400)
    public static void quenchingBathBatchRespectsAvailableQuenchFluid(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        placeQuench(helper, pos);
        QuenchingBathBlockEntity bath = helper.getBlockEntity(pos);
        bath.getSteamTank().fill(new MoltaFluidStack(ModFluids.SUPERHEATED_STEAM.get(), 4000),
                MoltaFluidHandler.FluidAction.EXECUTE);
        ItemStack rejected = bath.getInventory().insertItem(2,
                new ItemStack(ModItems.PARALLEL_CHAMBER.get(), 3), false);
        helper.assertTrue(rejected.isEmpty(),
                "quenching bath rejected parallel chambers: " + rejected);
        bath.getInventory().setStackInSlot(0, new ItemStack(ModItems.TANTALUM_INGOT.get(), 4));
        bath.getQuenchFluidTank().fill(new MoltaFluidStack(ModFluids.sourceForDistilled("catalyst_oil").get(), 100),
                MoltaFluidHandler.FluidAction.EXECUTE);
        helper.succeedWhen(() -> {
            // Parallel steam draw exceeds one tankful; keep the bath supplied.
            bath.getSteamTank().fill(new MoltaFluidStack(ModFluids.SUPERHEATED_STEAM.get(), 4000),
                    MoltaFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(bath.getInventory().getStackInSlot(1).is(ModItems.TANTALUM_PLATE.get())
                            && bath.getInventory().getStackInSlot(1).getCount() == 1,
                    "expected exactly one tantalum plate: output="
                            + bath.getInventory().getStackInSlot(1));
            helper.assertTrue(bath.getInventory().getStackInSlot(0).getCount() == 3,
                    "expected three tantalum ingots remaining: input="
                            + bath.getInventory().getStackInSlot(0));
            helper.assertTrue(bath.getQuenchFluidTank().getFluidAmount() == 0,
                    "quench fluid not fully consumed: " + bath.getQuenchFluidTank().getFluidAmount());
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void distilledFluidsDoNotFormInfiniteSource(GameTestHelper helper) {
        for (String name : ModFluids.DISTILLED) {
            Fluid source = ModFluids.sourceForDistilled(name).get();
            helper.assertTrue(!source.getFluidType().canConvertToSource(
                            com.kuronami.molta.neoforge.adapter.NeoFluidConverters.toNeo(new MoltaFluidStack(source, 1))),
                    "distilled " + name + " can convert to source");
            BlockPos pos = new BlockPos(2, 2, 2);
            helper.setBlock(pos, ModBlocks.distilledBlock(name).get().defaultBlockState());
            helper.assertTrue(helper.getBlockState(pos).is(ModBlocks.distilledBlock(name).get()),
                    "distilled block for " + name + " not placed");
            helper.setBlock(pos, Blocks.AIR.defaultBlockState());
        }
        Block superBlock = ModBlocks.distilledBlock("catalyst_oil").get();
        helper.assertTrue(superBlock != null, "distilled block registry missing");
        helper.succeed();
    }
}
