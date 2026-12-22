package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.entity.SteamBuggyEntity;
import com.kuronami.molta.item.SteamBacktankItem;
import com.kuronami.molta.item.SteamGearServer;
import com.kuronami.molta.logic.EndgameGearLogic;
import com.kuronami.molta.registry.ModEntities;
import com.kuronami.molta.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Overpressure chestplate factory flight: vanilla jump/sneak inputs drive the
 * vertical boost and the hover, steam pays per tick, and an empty reservoir
 * stops the flight. The boost only arms after five airborne ticks of one hold
 * (or a fresh mid-air press), and swimming, riding and other movement states
 * turn the chestplate off without burning steam. The mock player has no
 * server connection, so the allow-flight kick-counter reset itself is covered
 * by code inspection and the pure logic tests.
 */
@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaOverpressureFlightGameTests {

    private static ItemStack wearChargedChest(Player player, int steam) {
        ItemStack chest = new ItemStack(ModItems.OVERPRESSURE_CHESTPLATE.get());
        player.setItemSlot(EquipmentSlot.CHEST, chest);
        SteamBacktankItem.setSteam(chest, steam);
        return chest;
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void chestplateBoostsHoversAndStopsWithoutSteam(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack chest = wearChargedChest(player, 1000);
        player.setOnGround(false);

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

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void heldJumpFromTheGroundWaitsFiveAirborneTicks(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack chest = wearChargedChest(player, 1000);

        player.setOnGround(true);
        SteamGearServer.setHoverInput(player.getUUID(), true, false);
        helper.assertFalse(SteamGearServer.applyHoverTick(player), "boost fired on the ground");

        player.setOnGround(false);
        int steamAtTakeoff = SteamBacktankItem.getSteam(chest);
        helper.assertFalse(SteamGearServer.applyHoverTick(player), "boost fired on the first airborne tick");
        helper.assertTrue(SteamBacktankItem.getSteam(chest) == steamAtTakeoff, "unarmed jump burned steam");

        for (int tick = 1; tick < EndgameGearLogic.BOOST_ARM_TICKS; tick++) {
            SteamGearServer.applyHoverTick(player);
        }
        helper.assertTrue(SteamBacktankItem.getSteam(chest) < steamAtTakeoff,
                "held jump never boosted after " + EndgameGearLogic.BOOST_ARM_TICKS + " ticks");

        SteamGearServer.clearHoverInput(player.getUUID());
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void chestplateStaysOffInWater(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack chest = wearChargedChest(player, 1000);

        // Stand in the loaded test area: the mock player starts at the world origin,
        // whose chunks the gametest server never loads.
        BlockPos feet = helper.absolutePos(new BlockPos(1, 1, 1));
        player.setPos(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5);
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.WATER);
        helper.setBlock(new BlockPos(1, 2, 1), Blocks.WATER);
        // A mock player does not tick, so run one base tick to set the water flag.
        player.baseTick();
        helper.assertTrue(player.isInWater(), "mock player is not in water at " + feet);

        SteamGearServer.setHoverInput(player.getUUID(), true, false);
        player.setDeltaMovement(0.0, 0.0, 0.0);
        helper.assertFalse(SteamGearServer.applyHoverTick(player), "chestplate flew while swimming");
        helper.assertTrue(SteamBacktankItem.getSteam(chest) == 1000, "swimming burned steam");
        helper.assertTrue(player.getDeltaMovement().y == 0.0, "swimming changed motion");

        SteamGearServer.clearHoverInput(player.getUUID());
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void chestplateStaysOffWhileRiding(GameTestHelper helper) {
        SteamBuggyEntity buggy = ModEntities.STEAM_BUGGY.get().create(helper.getLevel());
        BlockPos abs = helper.absolutePos(new BlockPos(2, 1, 2));
        buggy.moveTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5);
        helper.getLevel().addFreshEntity(buggy);

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack chest = wearChargedChest(player, 1000);
        helper.assertTrue(player.startRiding(buggy), "player could not ride the buggy");

        SteamGearServer.setHoverInput(player.getUUID(), true, false);
        helper.assertFalse(SteamGearServer.applyHoverTick(player), "chestplate flew while riding");
        helper.assertTrue(SteamBacktankItem.getSteam(chest) == 1000, "riding burned steam");

        SteamGearServer.clearHoverInput(player.getUUID());
        helper.succeed();
    }
}
