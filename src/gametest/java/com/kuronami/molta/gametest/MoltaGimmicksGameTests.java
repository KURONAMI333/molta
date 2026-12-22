package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.logic.WhistleLogic;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.blockentity.SteamChargingStandBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamWhistleBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;


@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaGimmicksGameTests {

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void steamWhistleTriggersOnFullWith40TickCooldown(GameTestHelper helper) {
        helper.setBlock(new BlockPos(2, 2, 3), ModBlocks.STEAM_CHARGING_STAND.get());
        SteamChargingStandBlockEntity stand = helper.getBlockEntity(new BlockPos(2, 2, 3));
        stand.getSteamTank().fill(new MoltaFluidStack(ModFluids.STEAM.get(),
                SteamChargingStandBlockEntity.STEAM_CAPACITY_MB), MoltaFluidHandler.FluidAction.EXECUTE);
        helper.setBlock(new BlockPos(2, 2, 2), ModBlocks.STEAM_WHISTLE.get());
        SteamWhistleBlockEntity whistle = helper.getBlockEntity(new BlockPos(2, 2, 2));
        whistle.setMode(WhistleLogic.Mode.FULL);

        helper.runAfterDelay(10, () -> {
            helper.assertTrue(whistle.getBlastCount() == 1,
                    "whistle blast count is not 1: " + whistle.getBlastCount());
            helper.assertTrue(whistle.getCooldownTicks() > 0
                            && whistle.getCooldownTicks() <= WhistleLogic.COOLDOWN_TICKS,
                    "cooldown out of range: " + whistle.getCooldownTicks());
            helper.runAfterDelay(20, () -> {
                helper.assertTrue(whistle.getBlastCount() == 1,
                        "whistle refired during cooldown: " + whistle.getBlastCount());
                helper.succeed();
            });
        });
    }
}
