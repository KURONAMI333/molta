package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.entity.SteamBuggyEntity;
import com.kuronami.molta.registry.ModEntities;
import com.kuronami.molta.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import com.kuronami.molta.transfer.MoltaTransfer;
/**
 * Game tests for the modular heavy buggy: front 3x3 tunnel drill safety and
 * cargo handling, the 64,000 mB tank module and the steam jump.
 */
@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaBuggyModulesGameTests {

    private static void placeFloor(GameTestHelper helper) {
        for (int x = 0; x <= 4; x++) {
            for (int z = 0; z <= 4; z++) {
                helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
            }
        }
    }

    /** Spawns a buggy at (2,1,2) facing south (+Z), the drill face at z = 3. */
    private static SteamBuggyEntity spawnBuggy(GameTestHelper helper) {
        SteamBuggyEntity buggy = ModEntities.STEAM_BUGGY.get().create(helper.getLevel());
        BlockPos abs = helper.absolutePos(new BlockPos(2, 1, 2));
        buggy.moveTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5, 0.0F, 0.0F);
        helper.getLevel().addFreshEntity(buggy);
        return buggy;
    }

    private static Player driver(GameTestHelper helper, SteamBuggyEntity buggy) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.assertTrue(player.startRiding(buggy), "driver could not ride the buggy");
        return player;
    }

    private static void attach(SteamBuggyEntity buggy, Player player, Item module) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(module));
        buggy.interact(player, InteractionHand.MAIN_HAND);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }

    private static int countCargo(SteamBuggyEntity buggy, Item item) {
        int total = 0;
        for (int slot = 0; slot < buggy.getContainerSize(); slot++) {
            ItemStack stack = buggy.getItem(slot);
            if (stack.is(item)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    private static long countDropped(GameTestHelper helper, SteamBuggyEntity buggy, Item item) {
        return helper.getLevel().getEntities(EntityType.ITEM, buggy.getBoundingBox().inflate(5.0),
                entity -> entity.getItem().is(item)).stream().count();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 400)
    public static void drillBreaks3x3IntoCargoAndRespectsSafety(GameTestHelper helper) {
        placeFloor(helper);
        SteamBuggyEntity buggy = spawnBuggy(helper);
        Player player = driver(helper, buggy);
        attach(buggy, player, ModItems.BUGGY_DRILL_MODULE.get());
        helper.assertTrue(buggy.hasDrill(), "drill module was not attached");
        buggy.setSteamMb(8_000);

        for (int y = 1; y <= 3; y++) {
            for (int x = 1; x <= 3; x++) {
                helper.setBlock(new BlockPos(x, y, 3), Blocks.STONE);
            }
        }
        helper.setBlock(new BlockPos(1, 1, 3), Blocks.OBSIDIAN);
        helper.setBlock(new BlockPos(3, 1, 3), Blocks.CHEST);

        helper.assertTrue(buggy.toggleDrill(player), "drill did not start");
        helper.runAfterDelay(20, () -> {
            helper.assertBlockPresent(Blocks.OBSIDIAN, new BlockPos(1, 1, 3));
            helper.assertBlockPresent(Blocks.CHEST, new BlockPos(3, 1, 3));
            helper.assertValueEqual(countCargo(buggy, Items.COBBLESTONE), 7,
                    "cobblestone stored in the cargo hold from seven drilled stone blocks");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 400)
    public static void drillStopsOnOverheadFluidOrFallingBlock(GameTestHelper helper) {
        placeFloor(helper);
        SteamBuggyEntity buggy = spawnBuggy(helper);
        Player player = driver(helper, buggy);
        attach(buggy, player, ModItems.BUGGY_DRILL_MODULE.get());
        buggy.setSteamMb(8_000);
        // Support column so the sand stays in the headroom row until checked.
        helper.setBlock(new BlockPos(2, 3, 3), Blocks.STONE);
        helper.setBlock(new BlockPos(2, 4, 3), Blocks.SAND);

        helper.assertTrue(buggy.toggleDrill(player), "drill did not start under falling sand");
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(!buggy.isDrillActive(), "drill kept running under falling sand");
            helper.assertBlockPresent(Blocks.STONE, new BlockPos(2, 3, 3));
            helper.setBlock(new BlockPos(2, 4, 3), Blocks.WATER);
            helper.assertTrue(buggy.toggleDrill(player), "drill did not restart before the fluid check");
            helper.runAfterDelay(5, () -> {
                helper.assertTrue(!buggy.isDrillActive(), "drill kept running under fluid");
                helper.assertBlockPresent(Blocks.STONE, new BlockPos(2, 3, 3));
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 400)
    public static void drillStopsWhenCargoFull(GameTestHelper helper) {
        placeFloor(helper);
        SteamBuggyEntity buggy = spawnBuggy(helper);
        Player player = driver(helper, buggy);
        attach(buggy, player, ModItems.BUGGY_DRILL_MODULE.get());
        buggy.setSteamMb(8_000);
        for (int slot = 0; slot < buggy.getContainerSize(); slot++) {
            buggy.setItem(slot, new ItemStack(Items.STONE, 64));
        }
        helper.setBlock(new BlockPos(2, 1, 3), Blocks.STONE);

        helper.assertTrue(!buggy.toggleDrill(player), "drill started with a full cargo hold");
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(!buggy.isDrillActive(), "drill is active with a full cargo hold");
            helper.assertBlockPresent(Blocks.STONE, new BlockPos(2, 1, 3));
            helper.assertValueEqual((int) countDropped(helper, buggy, Items.COBBLESTONE), 0,
                    "cobblestone dropped on the ground instead of staying in the hold");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 400)
    public static void tankModuleStores64000MbAndAcceptsFluidHandler(GameTestHelper helper) {
        placeFloor(helper);
        SteamBuggyEntity buggy = spawnBuggy(helper);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        attach(buggy, player, ModItems.BUGGY_TANK_MODULE.get());
        helper.assertTrue(buggy.hasTank(), "tank module was not attached");

        MoltaFluidHandler handler = MoltaTransfer.get().findEntityFluid(buggy, null);
        helper.assertTrue(handler != null, "tank module did not expose the entity fluid capability");
        int accepted = handler.fill(new MoltaFluidStack(Fluids.WATER, 64_000), MoltaFluidHandler.FluidAction.EXECUTE);
        helper.assertValueEqual(64_000, accepted, "accepted fluid in mB");
        helper.assertValueEqual(64_000, buggy.getTank().getFluidAmount(), "stored fluid in mB");
        helper.assertValueEqual(0, handler.fill(new MoltaFluidStack(Fluids.WATER, 1), MoltaFluidHandler.FluidAction.SIMULATE),
                "fluid accepted past capacity");
        MoltaFluidStack drained = handler.drain(1_000, MoltaFluidHandler.FluidAction.EXECUTE);
        helper.assertValueEqual(1_000, drained.getAmount(), "drained fluid in mB");

        player.setShiftKeyDown(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SMITHING_HAMMER.get()));
        buggy.interact(player, InteractionHand.MAIN_HAND);
        helper.assertValueEqual(1, (int) countDropped(helper, buggy, ModItems.BUGGY_TANK_MODULE.get()),
                "tank module drops on pickup");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 400)
    public static void steamJumpConsumes400MbAndSetsCooldown(GameTestHelper helper) {
        placeFloor(helper);
        SteamBuggyEntity buggy = spawnBuggy(helper);
        buggy.setSteamMb(1_000);
        driver(helper, buggy);
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(buggy.onGround(), "buggy did not settle on the floor");
            buggy.handleStartJump(100);
            helper.assertValueEqual(600, buggy.getSteamMb(), "steam after one jump (1000 - 400)");
            helper.assertValueEqual(60, buggy.getJumpCooldown(), "jump cooldown in ticks");
            helper.assertTrue(buggy.getDeltaMovement().y > 0.3,
                    "jump did not launch upward: vy=" + buggy.getDeltaMovement().y);
            buggy.handleStartJump(100);
            helper.assertValueEqual(600, buggy.getSteamMb(), "steam changed during the jump cooldown");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void tankBuggyStillRefillsBoilerFromSteamBucket(GameTestHelper helper) {
        placeFloor(helper);
        SteamBuggyEntity buggy = spawnBuggy(helper);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        attach(buggy, player, ModItems.BUGGY_TANK_MODULE.get());
        helper.assertTrue(buggy.hasTank(), "tank module was not attached");
        buggy.setSteamMb(0);

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.STEAM_BUCKET.get()));
        buggy.interact(player, InteractionHand.MAIN_HAND);

        helper.assertValueEqual(1_000, buggy.getSteamMb(),
                "steam bucket must fill the boiler, not the 64k tank");
        helper.assertValueEqual(0, buggy.getTank().getFluidAmount(),
                "steam bucket drained into the tank module");
        helper.succeed();
    }
}
