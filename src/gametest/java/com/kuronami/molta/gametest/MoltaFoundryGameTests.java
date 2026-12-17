package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.block.AlloyMixerBlock;
import com.kuronami.molta.registry.block.CastingStamperBlock;
import com.kuronami.molta.registry.block.CrucibleMelterBlock;
import com.kuronami.molta.registry.blockentity.AlloyMixerBlockEntity;
import com.kuronami.molta.registry.blockentity.CastingStamperBlockEntity;
import com.kuronami.molta.registry.blockentity.CrucibleMelterBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.concurrent.atomic.AtomicBoolean;

@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaFoundryGameTests {

    private static void placeMelter(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, ModBlocks.CRUCIBLE_MELTER.get().defaultBlockState()
                .setValue(CrucibleMelterBlock.FACING, Direction.EAST));
        helper.setBlock(pos.above(), MachineFootprint.withOffset(ModBlocks.MACHINE_PART.get(), new Vec3i(0, 1, 0)));
    }

    private static void placeMixer(GameTestHelper helper, BlockPos pos) {
        Direction facing = Direction.EAST;
        helper.setBlock(pos, ModBlocks.ALLOY_MIXER.get().defaultBlockState()
                .setValue(AlloyMixerBlock.FACING, facing));
        for (Vec3i offset : AlloyMixerBlock.FOOTPRINT.worldOffsets(facing)) {
            helper.setBlock(pos.offset(offset),
                    MachineFootprint.withOffset(ModBlocks.MACHINE_PART.get(), offset));
        }
    }

    private static void placeStamper(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, ModBlocks.CASTING_STAMPER.get().defaultBlockState()
                .setValue(CastingStamperBlock.FACING, Direction.EAST));
        helper.setBlock(pos.above(), MachineFootprint.withOffset(ModBlocks.MACHINE_PART.get(), new Vec3i(0, 1, 0)));
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void moltenFluidCannotConvertToSource(GameTestHelper helper) {
        for (String metal : ModBlocks.METALS) {
            Fluid source = ModFluids.sourceFor(metal).get();
            helper.assertTrue(!source.getFluidType().canConvertToSource(new FluidStack(source, 1)),
                    "molten " + metal + " can convert to source");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 800)
    public static void crucibleMelterMeltsIngotAndRawOre(GameTestHelper helper) {
        BlockPos melterPos = new BlockPos(2, 2, 2);
        placeMelter(helper, melterPos);
        CrucibleMelterBlockEntity melter = helper.getBlockEntity(melterPos);
        melter.getSteamTank().fill(new FluidStack(ModFluids.STEAM.get(), 4000), IFluidHandler.FluidAction.EXECUTE);
        melter.getInventory().setStackInSlot(0, new ItemStack(Items.IRON_INGOT));
        AtomicBoolean rawLoaded = new AtomicBoolean();
        helper.succeedWhen(() -> {
            if (melter.getSteamAmount() < 2000) {
                melter.getSteamTank().fill(new FluidStack(ModFluids.STEAM.get(), 4000),
                        IFluidHandler.FluidAction.EXECUTE);
            }
            if (!rawLoaded.get()) {
                helper.assertTrue(melter.getOutputAmount() >= 144, "ingot melt incomplete");
                helper.assertTrue(melter.getInventory().getStackInSlot(0).isEmpty(), "ingot not consumed");
                melter.getInventory().setStackInSlot(0, new ItemStack(Items.RAW_IRON));
                rawLoaded.set(true);
            }
            helper.assertTrue(melter.getOutputAmount() >= 288, "melter output below 288 mB");
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 300)
    public static void alloyMixerProducesBronze(GameTestHelper helper) {
        BlockPos mixerPos = new BlockPos(2, 2, 2);
        placeMixer(helper, mixerPos);
        AlloyMixerBlockEntity mixer = helper.getBlockEntity(mixerPos);
        mixer.getSteamTank().fill(new FluidStack(ModFluids.STEAM.get(), 4000), IFluidHandler.FluidAction.EXECUTE);
        mixer.getInputA().fill(new FluidStack(ModFluids.sourceFor("copper").get(), 108),
                IFluidHandler.FluidAction.EXECUTE);
        mixer.getInputB().fill(new FluidStack(ModFluids.sourceFor("tin").get(), 36),
                IFluidHandler.FluidAction.EXECUTE);
        helper.succeedWhen(() -> helper.assertBlockEntityData(mixerPos,
                (AlloyMixerBlockEntity be) -> be.getOutputAmount() >= 144
                        && be.getOutputTank().getFluid().is(ModFluids.sourceFor("bronze").get()),
                () -> "mixer produced no bronze"));
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 300)
    public static void castingStamperCastsBronzeWithoutConsumingCast(GameTestHelper helper) {
        BlockPos stamperPos = new BlockPos(2, 2, 2);
        placeStamper(helper, stamperPos);
        CastingStamperBlockEntity stamper = helper.getBlockEntity(stamperPos);
        stamper.getSteamTank().fill(new FluidStack(ModFluids.STEAM.get(), 4000), IFluidHandler.FluidAction.EXECUTE);
        stamper.getMoltenTank().fill(new FluidStack(ModFluids.sourceFor("bronze").get(), 144),
                IFluidHandler.FluidAction.EXECUTE);
        stamper.getInventory().setStackInSlot(0, new ItemStack(ModItems.INGOT_CAST.get()));
        helper.succeedWhen(() -> {
            helper.assertTrue(stamper.getInventory().getStackInSlot(1).is(ModItems.BRONZE_INGOT.get()),
                    "stamper produced no bronze ingot");
            helper.assertTrue(stamper.getInventory().getStackInSlot(0).is(ModItems.INGOT_CAST.get()),
                    "stamper consumed the cast");
        });
    }
}
