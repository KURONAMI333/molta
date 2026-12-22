package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.block.AbstractPipeBlock;
import com.kuronami.molta.registry.block.FluidBottlerBlock;
import com.kuronami.molta.registry.block.PipeConnection;
import com.kuronami.molta.registry.blockentity.FluidBottlerBlockEntity;
import com.kuronami.molta.registry.blockentity.FluidPipeBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaFluidBottlerGameTests {

    private static void placeBottler(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, ModBlocks.FLUID_BOTTLER.get().defaultBlockState()
                .setValue(FluidBottlerBlock.FACING, Direction.NORTH));
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 300)
    public static void fluidBottlerFillsBucketFromWaterTank(GameTestHelper helper) {
        BlockPos bottlerPos = new BlockPos(2, 2, 2);
        placeBottler(helper, bottlerPos);
        FluidBottlerBlockEntity bottler = helper.getBlockEntity(bottlerPos);
        bottler.getSteamTank().fill(new MoltaFluidStack(ModFluids.STEAM.get(), 4000),
                MoltaFluidHandler.FluidAction.EXECUTE);
        bottler.getFluidTank().fill(new MoltaFluidStack(Fluids.WATER, 1000), MoltaFluidHandler.FluidAction.EXECUTE);
        bottler.getInventory().setStackInSlot(0, new ItemStack(Items.BUCKET, 1));

        helper.succeedWhen(() -> helper.assertBlockEntityData(bottlerPos,
                (FluidBottlerBlockEntity be) -> be.getInventory().getStackInSlot(1).is(Items.WATER_BUCKET)
                        && be.getInventory().getStackInSlot(0).isEmpty()
                        && be.getFluidTank().getFluidAmount() == 0,
                () -> "fluid bottler did not fill an empty bucket from its water tank"));
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 300)
    public static void fluidBottlerDrainsWaterBucketIntoPipe(GameTestHelper helper) {
        BlockPos bottlerPos = new BlockPos(3, 2, 2);
        BlockPos pipePos = bottlerPos.relative(Direction.WEST);
        placeBottler(helper, bottlerPos);
        helper.setBlock(pipePos, AbstractPipeBlock.withComputedShape(
                ModBlocks.CAST_IRON_FLUID_PIPE.get().defaultBlockState()
                        .setValue(AbstractPipeBlock.EAST, PipeConnection.NORMAL)));
        FluidBottlerBlockEntity bottler = helper.getBlockEntity(bottlerPos);
        bottler.toggleDrainMode();
        bottler.getSteamTank().fill(new MoltaFluidStack(ModFluids.STEAM.get(), 4000),
                MoltaFluidHandler.FluidAction.EXECUTE);
        bottler.getInventory().setStackInSlot(0, new ItemStack(Items.WATER_BUCKET, 1));

        helper.succeedWhen(() -> {
            helper.assertBlockEntityData(bottlerPos,
                    (FluidBottlerBlockEntity be) -> be.getInventory().getStackInSlot(1).is(Items.BUCKET)
                            && be.getInventory().getStackInSlot(0).isEmpty(),
                    () -> "fluid bottler did not empty a water bucket in drain mode");
            helper.assertBlockEntityData(pipePos,
                    (FluidPipeBlockEntity pipe) -> {
                        MoltaFluidStack rendered = pipe.getRenderFluid();
                        boolean exported = !rendered.isEmpty() && rendered.getFluid() == Fluids.WATER;
                        int totalWater = bottler.getFluidTank().getFluidAmount() + pipe.getFluidAmount();
                        return exported && totalWater == 1000;
                    },
                    () -> "drained water did not reach the adjacent fluid pipe (tank="
                            + bottler.getFluidTank().getFluidAmount() + ", pipe="
                            + helper.<FluidPipeBlockEntity>getBlockEntity(pipePos).getFluidAmount() + ")");
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void bottlerDrainModeRejectsExternalFluidFill(GameTestHelper helper) {
        BlockPos bottlerPos = new BlockPos(2, 2, 2);
        placeBottler(helper, bottlerPos);
        FluidBottlerBlockEntity bottler = helper.getBlockEntity(bottlerPos);
        bottler.toggleDrainMode();

        MoltaFluidHandler fluids = bottler.externalFluidHandler();
        int waterAccepted = fluids.fill(new MoltaFluidStack(Fluids.WATER, 500), MoltaFluidHandler.FluidAction.EXECUTE);
        helper.assertTrue(waterAccepted == 0,
                "drain-mode bottler accepted external water fill: " + waterAccepted);
        helper.assertTrue(bottler.getFluidTank().getFluidAmount() == 0,
                "drain-mode bottler stored external water");
        int steamAccepted = fluids.fill(new MoltaFluidStack(ModFluids.STEAM.get(), 1000),
                MoltaFluidHandler.FluidAction.EXECUTE);
        helper.assertTrue(steamAccepted > 0, "bottler rejected steam fill in drain mode");
        helper.assertTrue(bottler.getSteamAmount() == steamAccepted,
                "bottler steam tank amount mismatch after fill");

        var items = bottler.externalItemHandler();
        ItemStack rejected = items.insertItem(0, new ItemStack(Items.COBBLESTONE, 16), true);
        helper.assertTrue(rejected.getCount() == 16,
                "bottler accepted external cobblestone");
        helper.assertTrue(!items.isItemValid(0, new ItemStack(Items.COBBLESTONE)),
                "bottler reports cobblestone valid");
        for (ItemStack allowed : new ItemStack[] {
                new ItemStack(Items.BUCKET),
                new ItemStack(Items.WATER_BUCKET),
                new ItemStack(Items.GLASS_BOTTLE),
                new ItemStack(Items.POTION)}) {
            ItemStack remainder = items.insertItem(0, allowed.copy(), true);
            helper.assertTrue(remainder.isEmpty(),
                    "bottler rejected allowed container " + allowed);
            helper.assertTrue(items.isItemValid(0, allowed),
                    "bottler reports allowed container invalid " + allowed);
        }
        helper.succeed();
    }
}
