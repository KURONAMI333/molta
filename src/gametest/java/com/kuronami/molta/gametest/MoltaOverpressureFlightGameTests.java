package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.item.SteamBacktankItem;
import com.kuronami.molta.item.SteamGearServer;
import com.kuronami.molta.logic.EndgameGearLogic;
import com.kuronami.molta.registry.ModItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Overpressure chestplate factory flight: vanilla jump/sneak inputs drive the
 * vertical boost and the hover, steam pays per tick, and an empty reservoir
 * stops the flight. The mock player has no server connection, so the
 * allow-flight kick-counter reset itself is covered by code inspection and
 * the pure logic tests.
 */
@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaOverpressureFlightGameTests {

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void chestplateBoostsHoversAndStopsWithoutSteam(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack chest = new ItemStack(ModItems.OVERPRESSURE_CHESTPLATE.get());
        player.setItemSlot(EquipmentSlot.CHEST, chest);
        SteamBacktankItem.setSteam(chest, 1000);

        SteamGearServer.setHoverInput(player.getUUID(), true, false);
        player.setDeltaMovement(0.0, 0.0, 0.0);
        helper.assertTrue(SteamGearServer.applyHoverTick(player), "boost did not apply");
        helper.assertTrue(player.getDeltaMovement().y > 0.0, "boost did not climb");
        helper.assertTrue(SteamBacktankItem.getSteam(chest) < 1000, "boost did not burn steam");

        player.setDeltaMovement(0.0, -0.5, 0.0);
        SteamGearServer.setHoverInput(player.getUUID(), true, true);
        helper.assertTrue(SteamGearServer.applyHoverTick(player), "hover did not apply");
        helper.assertTrue(Math.abs(player.getDeltaMovement().y + EndgameGearLogic.HOVER_MAX_FALL_SPEED) < 1.0E-6,
                "hover did not cap the fall: " + player.getDeltaMovement().y);

        SteamBacktankItem.setSteam(chest, 0);
        player.setDeltaMovement(0.0, 0.0, 0.0);
        helper.assertFalse(SteamGearServer.applyHoverTick(player), "empty chestplate still flew");
        helper.assertTrue(player.getDeltaMovement().y == 0.0, "empty chestplate changed motion");

        SteamGearServer.clearHoverInput(player.getUUID());
        helper.succeed();
    }
}
