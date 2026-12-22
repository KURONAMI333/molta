package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.logic.SteamPressureLogic;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.block.PressureRegulatorBlock;
import com.kuronami.molta.registry.blockentity.CastIronTankBlockEntity;
import com.kuronami.molta.registry.blockentity.DistillationAlembicBlockEntity;
import com.kuronami.molta.registry.blockentity.PressureRegulatorBlockEntity;
import com.kuronami.molta.registry.blockentity.CastingStamperBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaSteamPressureGameTests {

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void pressureRegulatorCyclesDetentsAndCapsDownstream(GameTestHelper helper) {
        BlockPos regulatorPos = new BlockPos(1, 1, 1);
        BlockPos machinePos = new BlockPos(2, 1, 1);
        helper.setBlock(regulatorPos, ModBlocks.PRESSURE_REGULATOR.get().defaultBlockState()
                .setValue(PressureRegulatorBlock.FACING, Direction.EAST));
        helper.setBlock(machinePos, ModBlocks.CASTING_STAMPER.get());
        helper.runAfterDelay(5, () -> {
            PressureRegulatorBlockEntity regulator = helper.getBlockEntity(regulatorPos);
            CastingStamperBlockEntity machine = helper.getBlockEntity(machinePos);
            regulator.setDetentIndex(1);
            int filled = machine.getSteamTank().fill(
                    new MoltaFluidStack(ModFluids.STEAM.get(), 4000), MoltaFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(filled == 4000, "casting stamper fill accepted " + filled);
            double bar = machine.currentPressureBar();
            helper.assertTrue(Math.abs(bar - 3.5) < 1.0E-6, "capped pressure is " + bar);
            helper.assertTrue(machine.currentPressureBand() == SteamPressureLogic.Band.OPTIMAL,
                    "band is " + machine.currentPressureBand());
            helper.assertTrue(!machine.hasPrecisionBonus(),
                    "the removed precision bonus is still reported");
            helper.assertTrue(Math.abs(SteamPressureLogic.steamEfficiencyMultiplier(
                    bar, machine.pressureProfile(), machine.isSuperheatedSteam()) - 1.0) < 1.0E-6,
                    "efficiency multiplier mismatch");
            helper.assertTrue(Math.abs(SteamPressureLogic.speedMultiplier(
                    bar, machine.pressureProfile(), machine.isSuperheatedSteam()) - 1.0) < 1.0E-6,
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
    public static void overpressureVentsSafelyWithoutExplosion(GameTestHelper helper) {
        BlockPos alembicPos = new BlockPos(1, 1, 1);
        helper.setBlock(alembicPos, ModBlocks.DISTILLATION_ALEMBIC.get());
        helper.runAfterDelay(5, () -> {
            DistillationAlembicBlockEntity alembic = helper.getBlockEntity(alembicPos);
            int filled = alembic.getSteamTank().fill(
                    new MoltaFluidStack(ModFluids.SUPERHEATED_STEAM.get(), 4000),
                    MoltaFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(filled == 4000, "alembic fill accepted " + filled);
            // A full superheated tank reads 10.0 BAR: the red overpressure
            // band, so the safety vent releases a little steam every 30 ticks
            // and the block must survive.
            helper.assertTrue(alembic.currentPressureBand() == SteamPressureLogic.Band.OVERPRESSURE,
                    "band is " + alembic.currentPressureBand());
            helper.runAfterDelay(35, () -> {
                helper.assertTrue(helper.getBlockState(alembicPos)
                        .is(ModBlocks.DISTILLATION_ALEMBIC.get()), "alembic block is gone");
                helper.assertTrue(alembic.getSteamAmount() < 4000 && alembic.getSteamAmount() > 0,
                        "safety vent did not release steam: " + alembic.getSteamAmount());
                helper.succeed();
            });
        });
    }
}
