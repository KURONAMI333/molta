package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.entity.SteamAutomatonEntity;
import com.kuronami.molta.item.PortableSteamBoilerItem;
import com.kuronami.molta.registry.ModEntities;
import com.kuronami.molta.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaPortableBoilerGameTests {

    private static void layFloor(GameTestHelper helper) {
        for (int x = 0; x <= 4; x++) {
            for (int z = 0; z <= 4; z++) {
                helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
            }
        }
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 300)
    public static void portableSteamBoilerGeneratesAndChargesAutomaton(GameTestHelper helper) {
        layFloor(helper);
        BlockPos automatonPos = helper.absolutePos(new BlockPos(2, 1, 2));

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(automatonPos.getX() + 2.5, automatonPos.getY(), automatonPos.getZ() + 0.5);

        SteamAutomatonEntity automaton = ModEntities.STEAM_AUTOMATON.get().create(helper.getLevel());
        helper.assertTrue(automaton != null, "failed to create steam automaton");
        automaton.moveTo(automatonPos.getX() + 0.5, automatonPos.getY(), automatonPos.getZ() + 0.5);
        automaton.setHomePos(automatonPos);
        automaton.setBehaviorMode(SteamAutomatonEntity.BehaviorMode.WAIT);
        automaton.setOwnerUuid(player.getUUID());
        automaton.setSteamMb(0);
        automaton.setDormant(true);
        helper.getLevel().addFreshEntity(automaton);

        ItemStack boiler = new ItemStack(ModItems.PORTABLE_STEAM_BOILER.get());
        PortableSteamBoilerItem.setWaterMb(boiler, PortableSteamBoilerItem.MAX_WATER_MB);
        player.getInventory().add(boiler);
        player.getInventory().add(new ItemStack(Items.COAL, 2));

        ItemStack heldBoiler = findBoiler(player);
        helper.assertTrue(heldBoiler != null, "portable boiler is not in the player inventory");
        helper.assertTrue(PortableSteamBoilerItem.getWaterMb(heldBoiler) == PortableSteamBoilerItem.MAX_WATER_MB,
                "boiler water was not stored: " + PortableSteamBoilerItem.getWaterMb(heldBoiler));

        tickBoiler(helper, player, heldBoiler, automaton, 120);
    }

    private static ItemStack findBoiler(Player player) {
        for (ItemStack stack : player.getInventory().items) {
            if (stack.is(ModItems.PORTABLE_STEAM_BOILER.get())) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    private static void tickBoiler(GameTestHelper helper, Player player, ItemStack boiler,
            SteamAutomatonEntity automaton, int remainingTicks) {
        boiler.getItem().inventoryTick(boiler, helper.getLevel(), player, 0, false);
        if (remainingTicks > 0) {
            helper.runAfterDelay(1, () -> tickBoiler(helper, player, boiler, automaton, remainingTicks - 1));
            return;
        }
        helper.assertTrue(PortableSteamBoilerItem.getWaterMb(boiler) < PortableSteamBoilerItem.MAX_WATER_MB,
                "boiler did not boil water: " + PortableSteamBoilerItem.getWaterMb(boiler));
        helper.assertTrue(PortableSteamBoilerItem.getBurnTicks(boiler) > 0
                        || PortableSteamBoilerItem.getSteamMb(boiler) > 0 || automaton.getSteamMb() > 0,
                "boiler never lit its coal: burnTicks=" + PortableSteamBoilerItem.getBurnTicks(boiler)
                        + " steam=" + PortableSteamBoilerItem.getSteamMb(boiler));
        helper.assertTrue(automaton.getSteamMb() > 0,
                "automaton received no steam: " + automaton.getSteamMb());
        helper.assertTrue(!automaton.isDormant(), "automaton stayed dormant after charging");
        helper.succeed();
    }
}
