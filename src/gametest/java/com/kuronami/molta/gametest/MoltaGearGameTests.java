package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.item.SeismicSonarHammerItem;
import com.kuronami.molta.item.SteamBacktankItem;
import com.kuronami.molta.item.SteamGearServer;
import com.kuronami.molta.item.SteamGrappleItem;
import com.kuronami.molta.entity.SteamBuggyEntity;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModEntities;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.block.MachinePartBlock;
import com.kuronami.molta.registry.block.SteamChargingStandBlock;
import com.kuronami.molta.registry.blockentity.SteamChargingStandBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaGearGameTests {

    private static ItemStack wornTank(Player player, int steamMb) {
        ItemStack tank = new ItemStack(ModItems.STEAM_BACKTANK.get());
        SteamBacktankItem.setSteam(tank, steamMb);
        player.setItemSlot(EquipmentSlot.CHEST, tank);
        return tank;
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void chargingStandFillsBacktankAt200MbPerTick(GameTestHelper helper) {
        BlockPos standPos = new BlockPos(2, 2, 2);
        helper.setBlock(standPos, ModBlocks.STEAM_CHARGING_STAND.get());
        SteamChargingStandBlockEntity stand = helper.getBlockEntity(standPos);
        stand.getSteamTank().fill(new MoltaFluidStack(ModFluids.STEAM.get(), 4000), MoltaFluidHandler.FluidAction.EXECUTE);
        ItemStack docked = new ItemStack(ModItems.STEAM_BACKTANK.get());
        stand.setDocked(docked);
        helper.runAfterDelay(10, () -> {
            int steam = SteamBacktankItem.getSteam(stand.getDocked());
            helper.assertValueEqual(steam, 2000,
                    "docked backtank after 10 ticks at 200 mB/tick (expected 2000 mB)");
            helper.assertTrue(steam <= 24_000, "backtank exceeded its 24,000 mB capacity");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void chargingStandPlacesAsTallMachineAndBreaksBothCells(GameTestHelper helper) {
        BlockPos standPos = new BlockPos(2, 1, 2);
        SteamChargingStandBlock stand = ModBlocks.STEAM_CHARGING_STAND.get();
        helper.setBlock(standPos, stand);
        stand.setPlacedBy(helper.getLevel(), helper.absolutePos(standPos),
                helper.getBlockState(standPos), null, ItemStack.EMPTY);
        helper.assertBlockPresent(ModBlocks.MACHINE_PART.get(), standPos.above());
        helper.destroyBlock(standPos);
        helper.assertBlockNotPresent(ModBlocks.MACHINE_PART.get(), standPos.above());
        helper.assertBlockNotPresent(ModBlocks.STEAM_CHARGING_STAND.get(), standPos);
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void chargingStandUpperCellDocksAndReturnsBacktank(GameTestHelper helper) {
        BlockPos standPos = new BlockPos(2, 1, 2);
        SteamChargingStandBlock stand = ModBlocks.STEAM_CHARGING_STAND.get();
        helper.setBlock(standPos, stand);
        stand.setPlacedBy(helper.getLevel(), helper.absolutePos(standPos),
                helper.getBlockState(standPos), null, ItemStack.EMPTY);
        BlockPos partPos = standPos.above();
        BlockPos absPart = helper.absolutePos(partPos);
        BlockState partState = helper.getBlockState(partPos);
        MachinePartBlock part = ModBlocks.MACHINE_PART.get();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(absPart), Direction.UP, absPart, false);

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.STEAM_BACKTANK.get()));
        ItemInteractionResult docked = part.useItemOn(player.getItemInHand(InteractionHand.MAIN_HAND),
                partState, helper.getLevel(), absPart, player, InteractionHand.MAIN_HAND, hit);
        SteamChargingStandBlockEntity standEntity = helper.getBlockEntity(standPos);
        helper.assertTrue(standEntity.hasDocked(), "upper cell did not dock the backtank");
        helper.assertTrue(player.getItemInHand(InteractionHand.MAIN_HAND).isEmpty(),
                "backtank was not consumed from the hand");

        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        part.useWithoutItem(partState, helper.getLevel(), absPart, player, hit);
        helper.assertTrue(!standEntity.hasDocked(), "upper cell did not return the docked backtank");
        helper.assertTrue(player.getInventory().contains(new ItemStack(ModItems.STEAM_BACKTANK.get())),
                "returned backtank did not reach the player inventory");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void chargingStandRefuelsNearbyBuggy(GameTestHelper helper) {
        BlockPos standPos = new BlockPos(2, 1, 2);
        helper.setBlock(standPos, ModBlocks.STEAM_CHARGING_STAND.get());
        SteamChargingStandBlockEntity stand = helper.getBlockEntity(standPos);
        stand.getSteamTank().fill(new MoltaFluidStack(ModFluids.STEAM.get(), 4000), MoltaFluidHandler.FluidAction.EXECUTE);

        SteamBuggyEntity buggy = ModEntities.STEAM_BUGGY.get().create(helper.getLevel());
        BlockPos abs = helper.absolutePos(new BlockPos(3, 1, 2));
        buggy.moveTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5);
        buggy.setSteamMb(0);
        helper.getLevel().addFreshEntity(buggy);

        helper.runAfterDelay(5, () -> {
            helper.assertTrue(buggy.getSteamMb() > 0,
                    "nearby buggy was not refuelled: " + buggy.getSteamMb());
            helper.assertTrue(stand.getSteamTank().getFluidAmount() < 4000,
                    "stand tank did not feed the buggy");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void sonarHammerConsumes400MbAndEnforces15sCooldown(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack tank = wornTank(player, 1000);
        ItemStack hammer = new ItemStack(ModItems.SEISMIC_SONAR_HAMMER.get());
        player.getInventory().setItem(0, hammer);

        InteractionResult first = ((SeismicSonarHammerItem) hammer.getItem())
                .use(helper.getLevel(), player, InteractionHand.MAIN_HAND).getResult();
        helper.assertTrue(first == InteractionResult.SUCCESS, "first sonar ping did not succeed");
        helper.assertValueEqual(SteamBacktankItem.getSteam(tank), 600,
                "backtank steam after one sonar ping (expected 1000 - 400 = 600 mB)");
        helper.assertTrue(player.getCooldowns().isOnCooldown(hammer.getItem()),
                "sonar hammer is not on cooldown after a ping");

        InteractionResult second = ((SeismicSonarHammerItem) hammer.getItem())
                .use(helper.getLevel(), player, InteractionHand.MAIN_HAND).getResult();
        helper.assertTrue(second == InteractionResult.FAIL, "immediate sonar reuse did not fail");
        helper.assertValueEqual(SteamBacktankItem.getSteam(tank), 600,
                "backtank steam changed while the sonar hammer was on cooldown");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200, rotationSteps = 0)
    public static void steamGrappleConsumes200MbAndSetsCooldown(GameTestHelper helper) {
        helper.setBlock(new BlockPos(6, 2, 2), Blocks.STONE);
        helper.setBlock(new BlockPos(6, 3, 2), Blocks.STONE);
        helper.setBlock(new BlockPos(6, 4, 2), Blocks.STONE);

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        Vec3 origin = helper.absoluteVec(new Vec3(1.5, 2.0, 2.5));
        player.setPos(origin.x, origin.y, origin.z);
        player.setYRot(-90.0F);
        player.setYHeadRot(-90.0F);
        player.setXRot(0.0F);

        ItemStack tank = wornTank(player, 1000);
        ItemStack grapple = new ItemStack(ModItems.STEAM_GRAPPLE.get());
        player.getInventory().setItem(0, grapple);

        InteractionResult result = ((SteamGrappleItem) grapple.getItem())
                .use(helper.getLevel(), player, InteractionHand.MAIN_HAND).getResult();
        helper.assertTrue(result == InteractionResult.SUCCESS, "grapple shot at the wall did not succeed");
        helper.assertValueEqual(SteamBacktankItem.getSteam(tank), 800,
                "backtank steam after one grapple shot (expected 1000 - 200 = 800 mB)");
        helper.assertTrue(player.getCooldowns().isOnCooldown(grapple.getItem()),
                "grapple is not on cooldown after a shot");
        Vec3 velocity = player.getDeltaMovement();
        helper.assertTrue(velocity.x > 0.5,
                "grapple did not pull the player toward the east wall (velocity=" + velocity + ")");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void dwarvenBootsLandingDamperCutsFallDamageBy35Percent(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack tank = wornTank(player, 1000);
        player.setItemSlot(EquipmentSlot.FEET, new ItemStack(ModItems.DWARVEN_BOOTS.get()));

        LivingFallEvent event = new LivingFallEvent(player, 8.0F, 1.0F);
        SteamGearServer.onLivingFall(event);

        helper.assertTrue(Math.abs(event.getDamageMultiplier() - 0.65F) < 1.0E-6,
                "fall damage multiplier is not 0.65: " + event.getDamageMultiplier());
        helper.assertValueEqual(SteamBacktankItem.getSteam(tank), 920,
                "backtank steam after landing damper (expected 1000 - 80 = 920 mB)");
        helper.succeed();
    }
}
