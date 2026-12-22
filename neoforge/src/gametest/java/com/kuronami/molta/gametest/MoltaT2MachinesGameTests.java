package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.block.OreWasherBlock;
import com.kuronami.molta.registry.block.SteamPumpBlock;
import com.kuronami.molta.registry.block.SteamSawBlock;
import com.kuronami.molta.registry.blockentity.OreWasherBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamPumpBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamSawBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaT2MachinesGameTests {

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 550)
    public static void oreWasherProducesDustAndDoesNotLoop(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        Direction facing = Direction.EAST;
        helper.setBlock(pos, ModBlocks.ORE_WASHER.get().defaultBlockState()
                .setValue(OreWasherBlock.FACING, facing));
        for (Vec3i offset : OreWasherBlock.FOOTPRINT.worldOffsets(facing)) {
            helper.setBlock(pos.offset(offset),
                    MachineFootprint.withOffset(ModBlocks.MACHINE_PART.get(), offset));
        }
        OreWasherBlockEntity washer = helper.getBlockEntity(pos);
        washer.getSteamTank().fill(new MoltaFluidStack(ModFluids.STEAM.get(), 4000), MoltaFluidHandler.FluidAction.EXECUTE);
        washer.getWaterTank().fill(new MoltaFluidStack(Fluids.WATER, 4000),
                MoltaFluidHandler.FluidAction.EXECUTE);
        washer.getInventory().setStackInSlot(0, new ItemStack(Items.RAW_IRON, 1));

        AtomicLong stageStart = new AtomicLong(0);
        AtomicBoolean completed = new AtomicBoolean(false);
        AtomicBoolean dustWindow = new AtomicBoolean(false);
        helper.succeedWhen(() -> {
            if (!completed.get()) {
                helper.assertTrue(washer.getInventory().getStackInSlot(1).is(ModItems.IRON_DUST.get()),
                        "ore washer did not produce iron dust from raw iron");
                for (int slot = 1; slot <= 3; slot++) {
                    washer.getInventory().setStackInSlot(slot, ItemStack.EMPTY);
                }
                washer.getInventory().setStackInSlot(0, new ItemStack(ModItems.IRON_DUST.get(), 1));
                stageStart.set(helper.getLevel().getGameTime());
                completed.set(true);
                helper.assertTrue(false, "waiting for dust rejection window");
            }
            if (!dustWindow.get()) {
                long elapsed = helper.getLevel().getGameTime() - stageStart.get();
                helper.assertTrue(elapsed >= 150, "no-loop window not elapsed yet");
                helper.assertTrue(washer.getInventory().getStackInSlot(0).is(ModItems.IRON_DUST.get()),
                        "ore washer consumed iron dust (dust must not be washable)");
                helper.assertTrue(washer.getInventory().getStackInSlot(1).isEmpty(),
                        "ore washer processed iron dust (dust must not be washable)");
                dustWindow.set(true);
            }
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 300)
    public static void steamSawCutsLogToSixPlanks(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        Direction facing = Direction.EAST;
        helper.setBlock(pos, ModBlocks.STEAM_SAW.get().defaultBlockState()
                .setValue(SteamSawBlock.FACING, facing));
        for (Vec3i offset : SteamSawBlock.FOOTPRINT.worldOffsets(facing)) {
            helper.setBlock(pos.offset(offset),
                    MachineFootprint.withOffset(ModBlocks.MACHINE_PART.get(), offset));
        }
        SteamSawBlockEntity saw = helper.getBlockEntity(pos);
        saw.getSteamTank().fill(new MoltaFluidStack(ModFluids.STEAM.get(), 4000), MoltaFluidHandler.FluidAction.EXECUTE);
        saw.getInventory().setStackInSlot(0, new ItemStack(Items.OAK_LOG, 1));
        helper.succeedWhen(() -> helper.assertBlockEntityData(pos,
                (SteamSawBlockEntity be) -> be.getInventory().getStackInSlot(1).is(Items.OAK_PLANKS)
                        && be.getInventory().getStackInSlot(1).getCount() >= 6,
                () -> "steam saw did not cut oak log into six oak planks"));
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 400)
    public static void steamPumpKeepsInfiniteWaterAndReplacesLavaWithCobblestone(GameTestHelper helper) {
        BlockPos waterPumpPos = new BlockPos(2, 3, 2);
        BlockPos waterSource = new BlockPos(2, 2, 2);
        Direction facing = Direction.EAST;
        helper.setBlock(waterPumpPos, ModBlocks.STEAM_PUMP.get().defaultBlockState()
                .setValue(SteamPumpBlock.FACING, facing));
        for (Vec3i offset : SteamPumpBlock.FOOTPRINT.worldOffsets(facing)) {
            helper.setBlock(waterPumpPos.offset(offset),
                    MachineFootprint.withOffset(ModBlocks.MACHINE_PART.get(), offset));
        }
        helper.setBlock(waterSource, Blocks.WATER);
        helper.setBlock(waterSource.east(), Blocks.WATER);
        helper.setBlock(waterSource.west(), Blocks.WATER);
        helper.setBlock(waterSource.south(), Blocks.WATER);
        helper.setBlock(waterSource.north(), Blocks.WATER);

        BlockPos lavaPumpPos = new BlockPos(6, 3, 6);
        BlockPos lavaSource = new BlockPos(6, 2, 6);
        helper.setBlock(lavaPumpPos, ModBlocks.STEAM_PUMP.get().defaultBlockState()
                .setValue(SteamPumpBlock.FACING, facing));
        for (Vec3i offset : SteamPumpBlock.FOOTPRINT.worldOffsets(facing)) {
            helper.setBlock(lavaPumpPos.offset(offset),
                    MachineFootprint.withOffset(ModBlocks.MACHINE_PART.get(), offset));
        }
        helper.setBlock(lavaSource, Blocks.LAVA);

        SteamPumpBlockEntity waterPump = helper.getBlockEntity(waterPumpPos);
        waterPump.getSteamTank().fill(new MoltaFluidStack(ModFluids.STEAM.get(), 4000), MoltaFluidHandler.FluidAction.EXECUTE);
        SteamPumpBlockEntity lavaPump = helper.getBlockEntity(lavaPumpPos);
        lavaPump.getSteamTank().fill(new MoltaFluidStack(ModFluids.STEAM.get(), 4000), MoltaFluidHandler.FluidAction.EXECUTE);

        helper.succeedWhen(() -> {
            helper.assertTrue(waterPump.getOutputAmount() >= 1000,
                    "steam pump did not pump 1000 mB water");
            helper.assertTrue(helper.getBlockState(waterSource).is(Blocks.WATER),
                    "steam pump destroyed infinite water source");
            helper.assertTrue(lavaPump.getOutputAmount() >= 1000,
                    "steam pump did not pump 1000 mB lava");
            helper.assertTrue(helper.getBlockState(lavaSource).is(Blocks.COBBLESTONE),
                    "steam pump did not replace lava source with cobblestone");
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 400)
    public static void oreWasherWaitsWithoutDroppingBonusWhenOutputsFull(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        Direction facing = Direction.EAST;
        helper.setBlock(pos, ModBlocks.ORE_WASHER.get().defaultBlockState()
                .setValue(OreWasherBlock.FACING, facing));
        for (Vec3i offset : OreWasherBlock.FOOTPRINT.worldOffsets(facing)) {
            helper.setBlock(pos.offset(offset),
                    MachineFootprint.withOffset(ModBlocks.MACHINE_PART.get(), offset));
        }
        OreWasherBlockEntity washer = helper.getBlockEntity(pos);
        washer.getSteamTank().fill(new MoltaFluidStack(ModFluids.STEAM.get(), 4000), MoltaFluidHandler.FluidAction.EXECUTE);
        washer.getWaterTank().fill(new MoltaFluidStack(Fluids.WATER, 4000), MoltaFluidHandler.FluidAction.EXECUTE);
        washer.getInventory().setStackInSlot(0, new ItemStack(Items.RAW_IRON, 1));
        // Primary slot has room for 1 iron dust, but slots 2 and 3 are full so bonus nuggets cannot fit.
        washer.getInventory().setStackInSlot(1, new ItemStack(ModItems.IRON_DUST.get(), 63));
        washer.getInventory().setStackInSlot(2, new ItemStack(Items.COBBLESTONE, 64));
        washer.getInventory().setStackInSlot(3, new ItemStack(Items.COBBLESTONE, 64));

        BlockPos abs = helper.absolutePos(pos);
        helper.runAfterDelay(120, () -> {
            helper.assertValueEqual(washer.getProgress(), 0,
                    "ore washer progressed despite lacking room for bonus outputs");
            helper.assertTrue(washer.getInventory().getStackInSlot(0).is(Items.RAW_IRON),
                    "ore washer consumed raw iron when bonus outputs could not fit");
            int dropped = helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                    new AABB(abs).inflate(3.0)).size();
            helper.assertValueEqual(dropped, 0, "ore washer dropped items on the ground");

            // Free output slots 2 & 3 -> washing completes cleanly without dropping anything.
            washer.getInventory().setStackInSlot(2, ItemStack.EMPTY);
            washer.getInventory().setStackInSlot(3, ItemStack.EMPTY);
            helper.succeedWhen(() -> {
                helper.assertValueEqual(washer.getInventory().getStackInSlot(1).getCount(), 64,
                        "ore washer did not resume once output slot opened");
                int droppedAfter = helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                        new AABB(abs).inflate(3.0)).size();
                helper.assertValueEqual(droppedAfter, 0, "ore washer dropped bonus items on the ground");
            });
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 40)
    public static void legacyWashedDustAliasesResolveToNormalDust(GameTestHelper helper) {
        helper.assertTrue(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(Molta.MODID, "washed_iron_dust")) == ModItems.IRON_DUST.get(), "washed_iron_dust alias failed");
        helper.assertTrue(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(Molta.MODID, "washed_copper_dust")) == ModItems.COPPER_DUST.get(), "washed_copper_dust alias failed");
        helper.assertTrue(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(Molta.MODID, "washed_gold_dust")) == ModItems.GOLD_DUST.get(), "washed_gold_dust alias failed");
        helper.assertTrue(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(Molta.MODID, "washed_tin_dust")) == ModItems.TIN_DUST.get(), "washed_tin_dust alias failed");
        helper.assertTrue(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(Molta.MODID, "washed_lead_dust")) == ModItems.LEAD_DUST.get(), "washed_lead_dust alias failed");
        helper.succeed();
    }
}
