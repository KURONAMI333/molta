package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.entity.LiftCabinEntity;
import com.kuronami.molta.logic.WhistleLogic;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.block.CamoPistonPanelBlock;
import com.kuronami.molta.registry.blockentity.CamoPistonPanelBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamLiftControllerBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamWhistleBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaGimmicksGameTests {

    private static SteamLiftControllerBlockEntity placeLift(GameTestHelper helper) {
        helper.setBlock(new BlockPos(2, 1, 2), ModBlocks.STEAM_LIFT_CONTROLLER.get());
        helper.setBlock(new BlockPos(2, 2, 2), ModBlocks.STEAM_LIFT_RAIL.get());
        helper.setBlock(new BlockPos(2, 3, 2), ModBlocks.STEAM_LIFT_RAIL.get());
        helper.setBlock(new BlockPos(2, 4, 2), ModBlocks.STEAM_LIFT_RAIL.get());
        SteamLiftControllerBlockEntity be = helper.getBlockEntity(new BlockPos(2, 1, 2));
        be.getSteamTank().fill(new FluidStack(ModFluids.STEAM.get(),
                SteamLiftControllerBlockEntity.STEAM_CAPACITY_MB), IFluidHandler.FluidAction.EXECUTE);
        return be;
    }

    private static LiftCabinEntity findCabin(GameTestHelper helper) {
        BlockPos abs = helper.absolutePos(new BlockPos(2, 1, 2));
        AABB box = new AABB(abs.getX() - 1, abs.getY() - 2, abs.getZ() - 1,
                abs.getX() + 2, abs.getY() + 8, abs.getZ() + 2);
        List<LiftCabinEntity> cabins = helper.getLevel().getEntitiesOfClass(LiftCabinEntity.class, box);
        return cabins.isEmpty() ? null : cabins.get(0);
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void steamLiftMovesPassengerAndResetsFall(GameTestHelper helper) {
        SteamLiftControllerBlockEntity lift = placeLift(helper);
        helper.runAfterDelay(10, () -> {
            LiftCabinEntity cabin = findCabin(helper);
            helper.assertTrue(cabin != null, "lift cabin did not spawn");
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            helper.assertTrue(player.startRiding(cabin), "player could not ride the cabin");
            player.fallDistance = 5.0F;
            double startY = cabin.getY();
            lift.requestFloor(startY + 2.0);
            helper.runAfterDelay(20, () -> {
                helper.assertTrue(cabin.getY() > startY + 0.5,
                        "cabin did not move up: " + cabin.getY() + " from " + startY);
                helper.assertTrue(player.fallDistance == 0.0F,
                        "passenger fall distance was not reset: " + player.fallDistance);
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void breakingLiftControllerRemovesCabin(GameTestHelper helper) {
        placeLift(helper);
        helper.runAfterDelay(10, () -> {
            LiftCabinEntity cabin = findCabin(helper);
            helper.assertTrue(cabin != null, "lift cabin did not spawn");
            helper.getLevel().destroyBlock(helper.absolutePos(new BlockPos(2, 1, 2)), false);
            helper.assertTrue(cabin.isRemoved() || findCabin(helper) == null,
                    "lift cabin orphaned after controller break");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void camoPanelRejectsBlockEntityAndRetractsBfs(GameTestHelper helper) {
        for (int x = 1; x <= 4; x++) {
            helper.setBlock(new BlockPos(x, 1, 2), ModBlocks.CAMO_PISTON_PANEL.get());
        }
        CamoPistonPanelBlockEntity panel = helper.getBlockEntity(new BlockPos(2, 1, 2));
        helper.assertTrue(!panel.tryCopy(Blocks.CHEST), "block-entity block was copied");
        helper.assertTrue(panel.tryCopy(Blocks.STONE_BRICKS), "stone bricks were rejected");

        helper.setBlock(new BlockPos(0, 1, 2), Blocks.REDSTONE_BLOCK);
        helper.runAfterDelay(5, () -> {
            for (int x = 1; x <= 4; x++) {
                BlockPos rel = new BlockPos(x, 1, 2);
                var state = helper.getBlockState(rel);
                helper.assertTrue(state.getValue(CamoPistonPanelBlock.RETRACTED),
                        "panel at x=" + x + " did not retract via BFS");
                helper.assertTrue(state.getCollisionShape(helper.getLevel(),
                        helper.absolutePos(rel), CollisionContext.empty()).isEmpty(),
                        "retracted panel at x=" + x + " still collides");
            }
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void steamWhistleTriggersOnFullWith40TickCooldown(GameTestHelper helper) {
        helper.setBlock(new BlockPos(2, 2, 3), ModBlocks.STEAM_LIFT_CONTROLLER.get());
        SteamLiftControllerBlockEntity lift = helper.getBlockEntity(new BlockPos(2, 2, 3));
        lift.getSteamTank().fill(new FluidStack(ModFluids.STEAM.get(),
                SteamLiftControllerBlockEntity.STEAM_CAPACITY_MB), IFluidHandler.FluidAction.EXECUTE);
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
