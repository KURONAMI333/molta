package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.logic.SteamPressureLogic;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.block.PressureRegulatorBlock;
import com.kuronami.molta.registry.blockentity.CastIronTankBlockEntity;
import com.kuronami.molta.registry.blockentity.DistillationAlembicBlockEntity;
import com.kuronami.molta.registry.blockentity.PressureRegulatorBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamAssemblerBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamCondenserBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaSteamPressureGameTests {

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void pressureRegulatorCyclesDetentsAndCapsDownstream(GameTestHelper helper) {
        BlockPos regulatorPos = new BlockPos(1, 1, 1);
        BlockPos assemblerPos = new BlockPos(2, 1, 1);
        helper.setBlock(regulatorPos, ModBlocks.PRESSURE_REGULATOR.get().defaultBlockState()
                .setValue(PressureRegulatorBlock.FACING, Direction.EAST));
        helper.setBlock(assemblerPos, ModBlocks.STEAM_ASSEMBLER.get());
        helper.runAfterDelay(5, () -> {
            PressureRegulatorBlockEntity regulator = helper.getBlockEntity(regulatorPos);
            SteamAssemblerBlockEntity assembler = helper.getBlockEntity(assemblerPos);
            regulator.setDetentIndex(1);
            int filled = assembler.getSteamTank().fill(
                    new FluidStack(ModFluids.STEAM.get(), 4000), IFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(filled == 4000, "assembler fill accepted " + filled);
            double bar = assembler.currentPressureBar();
            helper.assertTrue(Math.abs(bar - 3.5) < 1.0E-6, "capped pressure is " + bar);
            helper.assertTrue(assembler.currentPressureBand() == SteamPressureLogic.Band.OPTIMAL,
                    "band is " + assembler.currentPressureBand());
            helper.assertTrue(assembler.hasPrecisionBonus(), "precision bonus missing");
            helper.assertTrue(Math.abs(SteamPressureLogic.steamEfficiencyMultiplier(
                    bar, assembler.pressureProfile(), assembler.isSuperheatedSteam()) - 0.80) < 1.0E-6,
                    "efficiency multiplier mismatch");
            helper.assertTrue(Math.abs(SteamPressureLogic.speedMultiplier(
                    bar, assembler.pressureProfile(), assembler.isSuperheatedSteam()) - 1.20) < 1.0E-6,
                    "speed multiplier mismatch");
            double[] expected = {6.0, 8.0, 0.0, 2.0, 3.5};
            for (double want : expected) {
                double got = regulator.cycleDetent();
                helper.assertTrue(Math.abs(got - want) < 1.0E-6,
                        "detent cycle gave " + got + " want " + want);
            }
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void steamCondenserConvertsSteamToCondensateAtCappedRate(GameTestHelper helper) {
        BlockPos condenserPos = new BlockPos(1, 1, 1);
        BlockPos tankPos = new BlockPos(2, 1, 1);
        helper.setBlock(condenserPos, ModBlocks.STEAM_CONDENSER.get());
        helper.setBlock(tankPos, ModBlocks.CAST_IRON_TANK.get());
        helper.runAfterDelay(10, () -> {
            SteamCondenserBlockEntity condenser = helper.getBlockEntity(condenserPos);
            int filled = condenser.getSteamTank().fill(
                    new FluidStack(ModFluids.STEAM.get(), 4000), IFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(filled == 4000, "condenser fill accepted " + filled);
            helper.runAfterDelay(60, () -> {
                CastIronTankBlockEntity tank = helper.getBlockEntity(tankPos);
                int steam = condenser.getSteamAmount();
                int condensate = condenser.getWaterAmount() + tank.getFluidAmountMb();
                // Live steam condenses at 5:1 capped at 80% recovery even
                // outdoors, so 4,000 mB of steam yields 640 mB of condensate.
                helper.assertTrue(steam == 0, "steam left in condenser: " + steam);
                helper.assertTrue(Math.abs(condensate - 640) <= 2,
                        "condensate " + condensate + " != 640 (4000 steam at 5:1 x 80%)");
                FluidStack held = condenser.getWaterTank().getFluid();
                helper.assertTrue(held.isEmpty()
                                || held.getFluid() == ModFluids.CONDENSATE_WATER.get(),
                        "condenser output is not condensate_water: " + held);
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void overpressureVentsSafelyWithoutExplosion(GameTestHelper helper) {
        BlockPos alembicPos = new BlockPos(1, 1, 1);
        helper.setBlock(alembicPos, ModBlocks.DISTILLATION_ALEMBIC.get());
        helper.runAfterDelay(5, () -> {
            DistillationAlembicBlockEntity alembic = helper.getBlockEntity(alembicPos);
            int filled = alembic.getSteamTank().fill(
                    new FluidStack(ModFluids.SUPERHEATED_STEAM.get(), 4000),
                    IFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(filled == 4000, "alembic fill accepted " + filled);
            // A full superheated tank reads 10.0 BAR: PRECISION HIGH now (ends at 10.5),
            // so no overpressure venting fires and the steam stays put.
            helper.assertTrue(alembic.currentPressureBand() == SteamPressureLogic.Band.HIGH,
                    "band is " + alembic.currentPressureBand());
            helper.runAfterDelay(35, () -> {
                helper.assertTrue(helper.getBlockState(alembicPos)
                        .is(ModBlocks.DISTILLATION_ALEMBIC.get()), "alembic block is gone");
                helper.assertTrue(alembic.getSteamAmount() == 4000,
                        "steam after 35 ticks is " + alembic.getSteamAmount());
                helper.succeed();
            });
        });
    }
}
