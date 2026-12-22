package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.block.AlloyMixerBlock;
import com.kuronami.molta.registry.block.CastingStamperBlock;
import com.kuronami.molta.registry.block.CrucibleMelterBlock;
import com.kuronami.molta.registry.block.AbstractPipeBlock;
import com.kuronami.molta.registry.block.PipeConnection;
import com.kuronami.molta.registry.blockentity.AlloyMixerBlockEntity;
import com.kuronami.molta.registry.blockentity.CastingStamperBlockEntity;
import com.kuronami.molta.registry.blockentity.CrucibleMelterBlockEntity;
import com.kuronami.molta.registry.blockentity.FluidPipeBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Map;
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

    private static BlockState fluidPipeState(Block block, Map<Direction, PipeConnection> connections) {
        BlockState state = block.defaultBlockState();
        for (Direction dir : Direction.values()) {
            state = state.setValue(AbstractPipeBlock.property(dir),
                    connections.getOrDefault(dir, PipeConnection.NONE));
        }
        return state;
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void moltenFluidCannotConvertToSource(GameTestHelper helper) {
        for (String metal : ModBlocks.METALS) {
            Fluid source = ModFluids.sourceFor(metal).get();
            helper.assertTrue(!source.getFluidType().canConvertToSource(
                            com.kuronami.molta.neoforge.adapter.NeoFluidConverters.toNeo(new MoltaFluidStack(source, 1))),
                    "molten " + metal + " can convert to source");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 800)
    public static void crucibleMelterMeltsIngotAndRawOre(GameTestHelper helper) {
        BlockPos melterPos = new BlockPos(2, 2, 2);
        placeMelter(helper, melterPos);
        CrucibleMelterBlockEntity melter = helper.getBlockEntity(melterPos);
        melter.getSteamTank().fill(new MoltaFluidStack(ModFluids.STEAM.get(), 4000), MoltaFluidHandler.FluidAction.EXECUTE);
        melter.getInventory().setStackInSlot(0, new ItemStack(Items.IRON_INGOT));
        AtomicBoolean rawLoaded = new AtomicBoolean();
        helper.succeedWhen(() -> {
            if (melter.getSteamAmount() < 2000) {
                melter.getSteamTank().fill(new MoltaFluidStack(ModFluids.STEAM.get(), 4000),
                        MoltaFluidHandler.FluidAction.EXECUTE);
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
        mixer.getSteamTank().fill(new MoltaFluidStack(ModFluids.STEAM.get(), 4000), MoltaFluidHandler.FluidAction.EXECUTE);
        mixer.getInputA().fill(new MoltaFluidStack(ModFluids.sourceFor("copper").get(), 108),
                MoltaFluidHandler.FluidAction.EXECUTE);
        mixer.getInputB().fill(new MoltaFluidStack(ModFluids.sourceFor("tin").get(), 36),
                MoltaFluidHandler.FluidAction.EXECUTE);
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
        stamper.getSteamTank().fill(new MoltaFluidStack(ModFluids.STEAM.get(), 4000), MoltaFluidHandler.FluidAction.EXECUTE);
        stamper.getMoltenTank().fill(new MoltaFluidStack(ModFluids.sourceFor("bronze").get(), 144),
                MoltaFluidHandler.FluidAction.EXECUTE);
        stamper.getInventory().setStackInSlot(0, new ItemStack(ModItems.INGOT_CAST.get()));
        helper.succeedWhen(() -> {
            helper.assertTrue(stamper.getInventory().getStackInSlot(1).is(ModItems.BRONZE_INGOT.get()),
                    "stamper produced no bronze ingot");
            helper.assertTrue(stamper.getInventory().getStackInSlot(0).is(ModItems.INGOT_CAST.get()),
                    "stamper consumed the cast");
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void melterAutoPushesHotOutputIntoAdjacentPipe(GameTestHelper helper) {
        BlockPos melterPos = new BlockPos(2, 2, 2);
        BlockPos pipePos = new BlockPos(3, 2, 2);
        placeMelter(helper, melterPos);
        helper.setBlock(pipePos, fluidPipeState(ModBlocks.CINDER_GOLD_FLUID_PIPE.get(), Map.of(
                Direction.WEST, PipeConnection.NORMAL)));
        CrucibleMelterBlockEntity melter = helper.getBlockEntity(melterPos);
        melter.getOutputTank().fill(new MoltaFluidStack(ModFluids.sourceFor("copper").get(), 144),
                MoltaFluidHandler.FluidAction.EXECUTE);

        helper.succeedWhen(() -> {
            helper.assertBlockEntityData(pipePos,
                    (FluidPipeBlockEntity be) -> be.getPoolFluid().is(ModFluids.sourceFor("copper").get())
                            && be.getFluidAmount() > 0,
                    () -> "melter did not push molten output into NORMAL cinder-gold pipe");
            helper.assertTrue(melter.getOutputAmount() == 0,
                    "melter tank still held output after pushing into pipe");
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void melterSkipsCastIronPipeForHotOutput(GameTestHelper helper) {
        BlockPos melterPos = new BlockPos(2, 2, 2);
        BlockPos pipePos = new BlockPos(3, 2, 2);
        placeMelter(helper, melterPos);
        helper.setBlock(pipePos, fluidPipeState(ModBlocks.CAST_IRON_FLUID_PIPE.get(), Map.of(
                Direction.WEST, PipeConnection.NORMAL)));
        CrucibleMelterBlockEntity melter = helper.getBlockEntity(melterPos);
        melter.getOutputTank().fill(new MoltaFluidStack(ModFluids.sourceFor("copper").get(), 144),
                MoltaFluidHandler.FluidAction.EXECUTE);

        helper.runAfterDelay(30, () -> {
            FluidPipeBlockEntity pipe = helper.getBlockEntity(pipePos);
            helper.assertTrue(pipe.getFluidAmount() == 0,
                    "cast-iron pipe accepted hot molten output");
            helper.assertTrue(melter.getOutputAmount() == 144,
                    "melter output changed with only a cast-iron pipe adjacent");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void melterSkipsFluidMismatchPipe(GameTestHelper helper) {
        BlockPos melterPos = new BlockPos(2, 2, 2);
        BlockPos pipePos = new BlockPos(3, 2, 2);
        placeMelter(helper, melterPos);
        helper.setBlock(pipePos, fluidPipeState(ModBlocks.CINDER_GOLD_FLUID_PIPE.get(), Map.of(
                Direction.WEST, PipeConnection.NORMAL)));
        FluidPipeBlockEntity pipe = helper.getBlockEntity(pipePos);
        int accepted = pipe.handler(null).fill(new MoltaFluidStack(Fluids.WATER, 500),
                MoltaFluidHandler.FluidAction.EXECUTE);
        helper.assertTrue(accepted > 0, "pipe refused water in test setup");
        CrucibleMelterBlockEntity melter = helper.getBlockEntity(melterPos);
        melter.getOutputTank().fill(new MoltaFluidStack(ModFluids.sourceFor("copper").get(), 144),
                MoltaFluidHandler.FluidAction.EXECUTE);

        helper.runAfterDelay(30, () -> {
            helper.assertTrue(pipe.getPoolFluid().getFluid() == Fluids.WATER,
                    "pipe fluid changed from water to molten copper");
            helper.assertTrue(pipe.getFluidAmount() == accepted,
                    "water-filled pipe amount changed: " + pipe.getFluidAmount());
            helper.assertTrue(melter.getOutputAmount() == 144,
                    "melter pushed molten output into a water-filled pipe");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void melterIgnoresPipeFaceTurnedNone(GameTestHelper helper) {
        BlockPos melterPos = new BlockPos(2, 2, 2);
        BlockPos pipePos = new BlockPos(3, 2, 2);
        placeMelter(helper, melterPos);
        helper.setBlock(pipePos, fluidPipeState(ModBlocks.CINDER_GOLD_FLUID_PIPE.get(), Map.of(
                Direction.EAST, PipeConnection.NORMAL)));
        CrucibleMelterBlockEntity melter = helper.getBlockEntity(melterPos);
        melter.getOutputTank().fill(new MoltaFluidStack(ModFluids.sourceFor("copper").get(), 144),
                MoltaFluidHandler.FluidAction.EXECUTE);

        helper.runAfterDelay(30, () -> {
            FluidPipeBlockEntity pipe = helper.getBlockEntity(pipePos);
            helper.assertTrue(pipe.getFluidAmount() == 0,
                    "melter pushed output into a pipe whose face toward it is NONE");
            helper.assertTrue(melter.getOutputAmount() == 144,
                    "melter output dropped with a NONE pipe face");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void alloyMixerAutoPushesOutputIntoAdjacentProxyPipe(GameTestHelper helper) {
        BlockPos mixerPos = new BlockPos(2, 2, 2);
        BlockPos pipePos = new BlockPos(3, 3, 2);
        placeMixer(helper, mixerPos);
        helper.setBlock(pipePos, fluidPipeState(ModBlocks.CINDER_GOLD_FLUID_PIPE.get(), Map.of(
                Direction.WEST, PipeConnection.NORMAL)));
        AlloyMixerBlockEntity mixer = helper.getBlockEntity(mixerPos);
        mixer.getInputA().fill(new MoltaFluidStack(ModFluids.sourceFor("copper").get(), 36),
                MoltaFluidHandler.FluidAction.EXECUTE);
        mixer.getInputB().fill(new MoltaFluidStack(ModFluids.sourceFor("tin").get(), 36),
                MoltaFluidHandler.FluidAction.EXECUTE);
        mixer.getOutputTank().fill(new MoltaFluidStack(ModFluids.sourceFor("bronze").get(), 144),
                MoltaFluidHandler.FluidAction.EXECUTE);

        helper.succeedWhen(() -> helper.assertBlockEntityData(pipePos,
                (FluidPipeBlockEntity be) -> be.getPoolFluid().is(ModFluids.sourceFor("bronze").get())
                        && be.getFluidAmount() > 0,
                () -> "mixer did not push output into NORMAL pipe beside a proxy cell"));
    }
}
