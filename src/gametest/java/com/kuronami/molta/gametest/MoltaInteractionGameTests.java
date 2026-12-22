package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.block.SteamBoilerBlock;
import com.kuronami.molta.registry.blockentity.CastingStamperBlockEntity;
import com.kuronami.molta.registry.blockentity.CrucibleMelterBlockEntity;
import com.kuronami.molta.registry.blockentity.QuenchingBathBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamBoilerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaInteractionGameTests {

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void boilerDirectWaterBucketFill(GameTestHelper helper) {
        BlockPos boilerPos = new BlockPos(3, 2, 2);
        BlockPos partPos = new BlockPos(3, 3, 2);
        helper.setBlock(boilerPos, ModBlocks.STEAM_BOILER.get().defaultBlockState()
                .setValue(SteamBoilerBlock.FACING, Direction.EAST));
        helper.setBlock(partPos,
                MachineFootprint.withOffset(ModBlocks.MACHINE_PART.get(), new Vec3i(0, 1, 0)));
        SteamBoilerBlockEntity boiler = helper.getBlockEntity(boilerPos);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.getInventory().setItem(0, new ItemStack(Items.WATER_BUCKET));

        helper.useBlock(boilerPos, player);
        helper.assertValueEqual(boiler.getWaterAmount(), 1000,
                "boiler water tank was not filled by the first bucket");
        helper.assertTrue(player.getInventory().getItem(0).is(Items.BUCKET),
                "first bucket was not returned empty");

        player.getInventory().setItem(0, new ItemStack(Items.WATER_BUCKET));
        helper.useBlock(partPos, player);
        helper.assertValueEqual(boiler.getWaterAmount(), 2000,
                "boiler water tank was not filled through the part cell");
        helper.assertTrue(player.getInventory().getItem(0).is(Items.BUCKET),
                "second bucket was not returned empty");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void melterDirectEmptyBucketDrain(GameTestHelper helper) {
        BlockPos melterPos = new BlockPos(3, 2, 2);
        helper.setBlock(melterPos, ModBlocks.CRUCIBLE_MELTER.get().defaultBlockState());
        CrucibleMelterBlockEntity melter = helper.getBlockEntity(melterPos);
        melter.getOutputTank().fill(new MoltaFluidStack(ModFluids.MOLTEN_GOLD.get(), 1000),
                MoltaFluidHandler.FluidAction.EXECUTE);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.getInventory().setItem(0, new ItemStack(Items.BUCKET));

        helper.useBlock(melterPos, player);
        helper.assertValueEqual(melter.getOutputAmount(), 0, "melter output tank was not drained");
        helper.assertTrue(player.getInventory().getItem(0).is(ModItems.moltenBucket("gold").get()),
                "hand did not receive a molten gold bucket");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void stamperDirectMoltenBucketFill(GameTestHelper helper) {
        BlockPos stamperPos = new BlockPos(3, 2, 2);
        helper.setBlock(stamperPos, ModBlocks.CASTING_STAMPER.get().defaultBlockState());
        CastingStamperBlockEntity stamper = helper.getBlockEntity(stamperPos);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND,
                new ItemStack(ModItems.moltenBucket("bronze").get()));

        helper.useBlock(stamperPos, player);
        helper.assertValueEqual(stamper.getMoltenTank().getFluidAmount(), 1000,
                "stamper molten tank was not filled");
        helper.assertTrue(player.getItemInHand(InteractionHand.MAIN_HAND).is(Items.BUCKET),
                "hand did not receive an empty bucket");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void quenchingBathDirectCoolantBucketFill(GameTestHelper helper) {
        BlockPos bathPos = new BlockPos(2, 2, 2);
        helper.setBlock(bathPos, ModBlocks.QUENCHING_BATH.get().defaultBlockState());
        QuenchingBathBlockEntity bath = helper.getBlockEntity(bathPos);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND,
                new ItemStack(ModItems.distilledBucket("coolant_fluid").get()));

        helper.useBlock(bathPos, player);
        helper.assertValueEqual(bath.getQuenchFluidTank().getFluidAmount(), 1000,
                "quench fluid tank was not filled");
        helper.assertTrue(player.getItemInHand(InteractionHand.MAIN_HAND).is(Items.BUCKET),
                "hand did not receive an empty bucket");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void nonFluidItemRefusedByFluidInteraction(GameTestHelper helper) {
        BlockPos boilerPos = new BlockPos(2, 2, 2);
        helper.setBlock(boilerPos, ModBlocks.STEAM_BOILER.get().defaultBlockState());
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack hammer = new ItemStack(ModItems.SMITHING_HAMMER.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, hammer);

        boolean handled = com.kuronami.molta.machine.MachineFluidInteraction.tryInteract(
                hammer, helper.getLevel(), helper.absolutePos(boilerPos), player,
                InteractionHand.MAIN_HAND, net.minecraft.core.Direction.NORTH);
        helper.assertFalse(handled, "non-fluid smithing hammer must fall through to normal interaction");
        helper.succeed();
    }
}
