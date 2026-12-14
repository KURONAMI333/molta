package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.entity.SteamBuggyEntity;
import com.kuronami.molta.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.GameType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaBuggyGameTests {

    private static SteamBuggyEntity spawnBuggy(GameTestHelper helper, BlockPos relPos) {
        SteamBuggyEntity buggy = ModEntities.STEAM_BUGGY.get().create(helper.getLevel());
        BlockPos abs = helper.absolutePos(relPos);
        buggy.moveTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5);
        helper.getLevel().addFreshEntity(buggy);
        return buggy;
    }

    private static long countDropped(GameTestHelper helper, SteamBuggyEntity buggy) {
        return helper.getLevel().getEntities(EntityType.ITEM,
                buggy.getBoundingBox().inflate(3.0), e -> true).stream().count();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void buggyFitsTwoBlockTunnelWithoutSuffocatingPassenger(GameTestHelper helper) {
        for (int x = 0; x <= 4; x++) {
            for (int z = 0; z <= 4; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
                helper.setBlock(new BlockPos(x, 4, z), Blocks.STONE);
            }
        }
        SteamBuggyEntity buggy = spawnBuggy(helper, new BlockPos(2, 2, 2));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.assertTrue(player.startRiding(buggy), "player could not ride the buggy");
        double originY = helper.absolutePos(BlockPos.ZERO).getY();
        helper.runAfterDelay(30, () -> {
            double relEye = player.getEyeY() - originY;
            helper.assertTrue(relEye < 4.0, "passenger eye height too high: " + relEye);
            helper.assertTrue(!player.isInWall(), "passenger is inside the tunnel wall");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void buggyRejectsMobPassengerAndAllowsTwoPlayers(GameTestHelper helper) {
        SteamBuggyEntity buggy = spawnBuggy(helper, new BlockPos(2, 1, 2));
        BlockPos abs = helper.absolutePos(new BlockPos(3, 1, 2));
        var pig = EntityType.PIG.create(helper.getLevel());
        pig.moveTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5);
        helper.getLevel().addFreshEntity(pig);
        helper.assertTrue(!buggy.canAddPassenger(pig), "mob was accepted as a passenger");

        Player p1 = helper.makeMockPlayer(GameType.SURVIVAL);
        Player p2 = helper.makeMockPlayer(GameType.SURVIVAL);
        Player p3 = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.assertTrue(p1.startRiding(buggy), "first player could not ride");
        helper.assertTrue(p2.startRiding(buggy), "second player could not ride");
        helper.assertTrue(buggy.getPassengers().size() == 2,
                "passenger count is not 2: " + buggy.getPassengers().size());
        helper.assertTrue(!buggy.canAddPassenger(p3), "third player was accepted");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void buggyCargoDropsOnlyOnDestroyNotOnUnload(GameTestHelper helper) {
        SteamBuggyEntity buggy = spawnBuggy(helper, new BlockPos(2, 1, 2));
        buggy.setItem(0, new ItemStack(Items.IRON_INGOT, 3));
        buggy.remove(net.minecraft.world.entity.Entity.RemovalReason.UNLOADED_TO_CHUNK);
        helper.assertTrue(countDropped(helper, buggy) == 0,
                "cargo dropped on unload: " + countDropped(helper, buggy));

        SteamBuggyEntity buggy2 = spawnBuggy(helper, new BlockPos(2, 1, 2));
        buggy2.setItem(0, new ItemStack(Items.IRON_INGOT, 3));
        buggy2.remove(net.minecraft.world.entity.Entity.RemovalReason.KILLED);
        var drops = helper.getLevel().getEntities(EntityType.ITEM,
                buggy2.getBoundingBox().inflate(3.0), e -> e.getItem().is(Items.IRON_INGOT));
        helper.assertTrue(drops.stream().count() == 1,
                "iron ingot drop count is not 1: " + drops.stream().count());
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void buggyBurnsCoalAndRotatesWheelsOnMove(GameTestHelper helper) {
        SteamBuggyEntity buggy = spawnBuggy(helper, new BlockPos(2, 1, 2));
        buggy.setSteamMb(0);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COAL, 1));
        buggy.interact(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(buggy.getReserveMb() == 16000,
                "reserve is not 16000 after coal: " + buggy.getReserveMb());
        float before = buggy.getWheelDeg();
        helper.runAfterDelay(10, () -> {
            buggy.setPos(buggy.getX() + 1.5, buggy.getY(), buggy.getZ());
            buggy.tick();
            buggy.tick();
            helper.assertTrue(buggy.getWheelDeg() != before,
                    "wheel angle did not change after moving");
            helper.assertTrue(buggy.getSteamMb() > 0,
                    "boiler steam is 0 after burning coal: " + buggy.getSteamMb());
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void buggyHornBlastsAndRespectsCooldown(GameTestHelper helper) {
        SteamBuggyEntity buggy = spawnBuggy(helper, new BlockPos(2, 1, 2));
        buggy.setSteamMb(1000);

        helper.assertTrue(buggy.soundHorn(), "first horn blast did not succeed");
        helper.assertValueEqual(buggy.getSteamMb(), 960,
                "buggy steam after one horn blast (expected 1000 - 40 = 960 mB)");
        helper.assertTrue(!buggy.soundHorn(), "horn blast during cooldown did not fail");
        helper.assertValueEqual(buggy.getSteamMb(), 960,
                "buggy steam changed while the horn was on cooldown");
        helper.succeed();
    }
}
