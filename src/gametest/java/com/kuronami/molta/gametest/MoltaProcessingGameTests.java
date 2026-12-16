package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.block.SteamCrusherBlock;
import com.kuronami.molta.registry.block.SteamFurnaceBlock;
import com.kuronami.molta.registry.blockentity.CoolingJacketBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamCrusherBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamFurnaceBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaProcessingGameTests {

    private static void placeCrusher(GameTestHelper helper, BlockPos pos) {
        Direction facing = Direction.EAST;
        helper.setBlock(pos, ModBlocks.STEAM_CRUSHER.get().defaultBlockState()
                .setValue(SteamCrusherBlock.FACING, facing));
        for (Vec3i offset : SteamCrusherBlock.FOOTPRINT.worldOffsets(facing)) {
            helper.setBlock(pos.offset(offset),
                    MachineFootprint.withOffset(ModBlocks.MACHINE_PART.get(), offset));
        }
    }

    private static void placeFurnace(GameTestHelper helper, BlockPos pos) {
        Direction facing = Direction.EAST;
        helper.setBlock(pos, ModBlocks.STEAM_FURNACE.get().defaultBlockState()
                .setValue(SteamFurnaceBlock.FACING, facing));
        for (Vec3i offset : SteamFurnaceBlock.FOOTPRINT.worldOffsets(facing)) {
            helper.setBlock(pos.offset(offset),
                    MachineFootprint.withOffset(ModBlocks.MACHINE_PART.get(), offset));
        }
    }

    private static boolean outputHas(SteamCrusherBlockEntity crusher, net.minecraft.world.item.Item item) {
        return crusher.getInventory().getStackInSlot(1).is(item)
                || crusher.getInventory().getStackInSlot(2).is(item);
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 300)
    public static void steamCrusherCrushesRawIron(GameTestHelper helper) {
        BlockPos crusherPos = new BlockPos(2, 2, 2);
        placeCrusher(helper, crusherPos);
        SteamCrusherBlockEntity crusher = helper.getBlockEntity(crusherPos);
        crusher.getSteamTank().fill(new FluidStack(ModFluids.STEAM.get(), 4000), IFluidHandler.FluidAction.EXECUTE);
        crusher.getInventory().setStackInSlot(0, new ItemStack(Items.RAW_IRON, 1));
        helper.succeedWhen(() -> helper.assertBlockEntityData(crusherPos,
                (SteamCrusherBlockEntity be) -> outputHas(be, ModItems.IRON_DUST.get()),
                () -> "steam crusher produced no iron dust from raw iron"));
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 300)
    public static void steamFurnaceSmeltsCastIronAndAutoEjects(GameTestHelper helper) {
        BlockPos furnacePos = new BlockPos(3, 2, 2);
        BlockPos chestPos = new BlockPos(2, 2, 2);
        placeFurnace(helper, furnacePos);
        helper.setBlock(chestPos, Blocks.CHEST);
        SteamFurnaceBlockEntity furnace = helper.getBlockEntity(furnacePos);
        furnace.getSteamTank().fill(new FluidStack(ModFluids.STEAM.get(), 4000), IFluidHandler.FluidAction.EXECUTE);
        furnace.getInventory().setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 2));
        furnace.getInventory().setStackInSlot(1, new ItemStack(Items.COAL, 1));
        furnace.getInventory().setStackInSlot(3, new ItemStack(ModItems.AUTO_EJECT_GEAR.get(), 1));
        helper.succeedWhen(() -> helper.assertBlockEntityData(chestPos,
                (ChestBlockEntity be) -> {
                    for (int i = 0; i < be.getContainerSize(); i++) {
                        if (be.getItem(i).is(ModItems.CAST_IRON_INGOT.get())) {
                            return true;
                        }
                    }
                    return false;
                },
                () -> "auto-eject did not move cast iron into the chest"));
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 400)
    public static void coolingJacketCutsSteamOnRunningMachine(GameTestHelper helper) {
        BlockPos plainPos = new BlockPos(1, 2, 4);
        BlockPos cooledPos = new BlockPos(5, 2, 4);
        BlockPos jacketPos = cooledPos.relative(Direction.NORTH);
        placeCrusher(helper, plainPos);
        placeCrusher(helper, cooledPos);
        helper.setBlock(jacketPos, ModBlocks.COOLING_JACKET.get().defaultBlockState()
                .setValue(com.kuronami.molta.registry.block.CoolingJacketBlock.FACING, Direction.SOUTH));

        SteamCrusherBlockEntity plain = helper.getBlockEntity(plainPos);
        SteamCrusherBlockEntity cooled = helper.getBlockEntity(cooledPos);
        CoolingJacketBlockEntity jacket = helper.getBlockEntity(jacketPos);
        jacket.getCoolantTank().fill(new FluidStack(ModFluids.COOLANT_FLUID.get(), 4000),
                IFluidHandler.FluidAction.EXECUTE);
        plain.getSteamTank().fill(new FluidStack(ModFluids.STEAM.get(), 2000), IFluidHandler.FluidAction.EXECUTE);
        cooled.getSteamTank().fill(new FluidStack(ModFluids.STEAM.get(), 2000), IFluidHandler.FluidAction.EXECUTE);
        plain.getInventory().setStackInSlot(0, new ItemStack(Items.RAW_IRON, 1));
        cooled.getInventory().setStackInSlot(0, new ItemStack(Items.RAW_IRON, 1));

        helper.succeedWhen(() -> {
            helper.assertTrue(outputHas(plain, ModItems.IRON_DUST.get()),
                    "plain crusher produced no iron dust");
            helper.assertTrue(outputHas(cooled, ModItems.IRON_DUST.get()),
                    "cooled crusher produced no iron dust");
            helper.assertTrue(jacket.getCoolantAmount() < 4000,
                    "cooling jacket never consumed coolant");
            double plainUsed = 2000 - plain.getSteamAmount();
            double cooledUsed = 2000 - cooled.getSteamAmount();
            helper.assertTrue(plainUsed > 0, "plain crusher consumed no steam");
            double ratio = cooledUsed / plainUsed;
            helper.assertTrue(ratio >= 0.78 && ratio <= 0.92,
                    "cooling ratio out of range: " + ratio
                            + " (plain=" + plainUsed + ", cooled=" + cooledUsed + ")");
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 400)
    public static void steamSaverValveReducesSteamConsumption(GameTestHelper helper) {
        BlockPos plainPos = new BlockPos(1, 2, 2);
        BlockPos saverPos = new BlockPos(4, 2, 2);
        placeCrusher(helper, plainPos);
        placeCrusher(helper, saverPos);

        SteamCrusherBlockEntity plain = helper.getBlockEntity(plainPos);
        SteamCrusherBlockEntity saver = helper.getBlockEntity(saverPos);
        plain.getSteamTank().fill(new FluidStack(ModFluids.STEAM.get(), 2000), IFluidHandler.FluidAction.EXECUTE);
        saver.getSteamTank().fill(new FluidStack(ModFluids.STEAM.get(), 2000), IFluidHandler.FluidAction.EXECUTE);
        plain.getInventory().setStackInSlot(0, new ItemStack(Items.RAW_IRON, 1));
        saver.getInventory().setStackInSlot(0, new ItemStack(Items.RAW_IRON, 1));
        saver.getInventory().setStackInSlot(3, new ItemStack(ModItems.STEAM_SAVER_VALVE.get(), 1));

        helper.succeedWhen(() -> {
            helper.assertTrue(outputHas(plain, ModItems.IRON_DUST.get()),
                    "plain crusher produced no iron dust");
            helper.assertTrue(outputHas(saver, ModItems.IRON_DUST.get()),
                    "saver crusher produced no iron dust");
            double plainUsed = 2000 - plain.getSteamAmount();
            double saverUsed = 2000 - saver.getSteamAmount();
            helper.assertTrue(plainUsed > 0, "plain crusher consumed no steam");
            double ratio = saverUsed / plainUsed;
            helper.assertTrue(ratio >= 0.75 && ratio <= 0.85,
                    "steam saver ratio out of range: " + ratio + " (plain=" + plainUsed + ", saver=" + saverUsed + ")");
        });
    }
}
