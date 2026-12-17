package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.block.CastingStamperBlock;
import com.kuronami.molta.registry.block.CrucibleMelterBlock;
import com.kuronami.molta.registry.block.MoltenSpoutBlock;
import com.kuronami.molta.registry.block.MoltenTroughBlock;
import com.kuronami.molta.registry.blockentity.CastIronTankBlockEntity;
import com.kuronami.molta.registry.blockentity.CastingStamperBlockEntity;
import com.kuronami.molta.registry.blockentity.CrucibleMelterBlockEntity;
import com.kuronami.molta.registry.blockentity.MoltenSpoutBlockEntity;
import com.kuronami.molta.registry.blockentity.MoltenTroughBlockEntity;
import com.kuronami.molta.registry.blockentity.FluidPipeBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaMoltenTroughGameTests {

    private static void placeMelter(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, ModBlocks.CRUCIBLE_MELTER.get().defaultBlockState()
                .setValue(CrucibleMelterBlock.FACING, Direction.EAST));
        helper.setBlock(pos.above(), MachineFootprint.withOffset(ModBlocks.MACHINE_PART.get(), new Vec3i(0, 1, 0)));
    }

    private static void placeStamper(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, ModBlocks.CASTING_STAMPER.get().defaultBlockState()
                .setValue(CastingStamperBlock.FACING, Direction.EAST));
        helper.setBlock(pos.above(), MachineFootprint.withOffset(ModBlocks.MACHINE_PART.get(), new Vec3i(0, 1, 0)));
    }

    private static void placeTrough(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, ModBlocks.MOLTEN_TROUGH.get().defaultBlockState());
    }

    private static void placeSpout(GameTestHelper helper, BlockPos pos, Direction facing) {
        helper.setBlock(pos, ModBlocks.MOLTEN_SPOUT.get().defaultBlockState()
                .setValue(MoltenSpoutBlock.FACING, facing));
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 300)
    public static void lavaWaterfallFlowsThroughTroughAndSpout(GameTestHelper helper) {
        BlockPos tankPos = new BlockPos(1, 3, 2);
        BlockPos troughA = new BlockPos(2, 3, 2);
        BlockPos troughB = new BlockPos(3, 3, 2);
        BlockPos spoutPos = new BlockPos(3, 3, 3);
        BlockPos lowerTrough = new BlockPos(3, 1, 3);
        helper.setBlock(tankPos, ModBlocks.CAST_IRON_TANK.get().defaultBlockState());
        placeTrough(helper, troughA);
        placeTrough(helper, troughB);
        placeSpout(helper, spoutPos, Direction.SOUTH);
        placeTrough(helper, lowerTrough);

        CastIronTankBlockEntity tank = helper.getBlockEntity(tankPos);
        MoltenTroughBlockEntity lower = helper.getBlockEntity(lowerTrough);
        AtomicBoolean filled = new AtomicBoolean();
        helper.succeedWhen(() -> {
            if (!filled.get()) {
                int accepted = tank.getFluidHandler().fill(
                        new FluidStack(Fluids.LAVA, 3000), IFluidHandler.FluidAction.EXECUTE);
                helper.assertTrue(accepted > 0, "tank refused lava");
                filled.set(true);
            }
            helper.assertTrue(lower.getAmount() > 0, "lava never reached the lower trough");
            helper.assertTrue(helper.getLevel().getBlockState(helper.absolutePos(troughB))
                    .getValue(MoltenTroughBlock.LIT), "upper trough never lit");
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void spoutStopsWhenBlockedByStone(GameTestHelper helper) {
        BlockPos spoutPos = new BlockPos(2, 3, 2);
        BlockPos lowerTrough = new BlockPos(2, 1, 2);
        placeSpout(helper, spoutPos, Direction.SOUTH);
        helper.setBlock(new BlockPos(2, 2, 2), Blocks.STONE.defaultBlockState());
        placeTrough(helper, lowerTrough);

        MoltenSpoutBlockEntity spout = helper.getBlockEntity(spoutPos);
        MoltenTroughBlockEntity lower = helper.getBlockEntity(lowerTrough);
        AtomicBoolean filled = new AtomicBoolean();
        AtomicInteger polls = new AtomicInteger();
        helper.succeedWhen(() -> {
            if (!filled.get()) {
                int accepted = spout.getTank().fill(
                        new FluidStack(Fluids.LAVA, 200), IFluidHandler.FluidAction.EXECUTE);
                helper.assertTrue(accepted == 200, "spout buffer refused lava");
                filled.set(true);
                return;
            }
            int waited = polls.incrementAndGet();
            helper.assertTrue(waited >= 80, "waiting for spout shutoff");
            helper.assertTrue(lower.getAmount() == 0, "spout poured through stone");
            helper.assertTrue(spout.getBufferAmount() == 200, "spout buffer drained past stone");
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 400)
    public static void crucibleToTroughToSpoutCastsIngot(GameTestHelper helper) {
        BlockPos melterPos = new BlockPos(1, 3, 1);
        BlockPos troughPos = new BlockPos(1, 3, 2);
        BlockPos spoutPos = new BlockPos(1, 3, 3);
        BlockPos stamperPos = new BlockPos(1, 1, 3);
        placeMelter(helper, melterPos);
        placeTrough(helper, troughPos);
        placeSpout(helper, spoutPos, Direction.SOUTH);
        placeStamper(helper, stamperPos);

        CrucibleMelterBlockEntity melter = helper.getBlockEntity(melterPos);
        CastingStamperBlockEntity stamper = helper.getBlockEntity(stamperPos);
        melter.getSteamTank().fill(new FluidStack(ModFluids.STEAM.get(), 4000),
                IFluidHandler.FluidAction.EXECUTE);
        melter.getOutputTank().fill(
                new FluidStack(ModFluids.sourceFor("copper").get(), 1200),
                IFluidHandler.FluidAction.EXECUTE);
        stamper.getSteamTank().fill(new FluidStack(ModFluids.STEAM.get(), 4000),
                IFluidHandler.FluidAction.EXECUTE);
        stamper.getInventory().setStackInSlot(0, new ItemStack(ModItems.INGOT_CAST.get()));

        helper.succeedWhen(() -> helper.assertTrue(
                stamper.getInventory().getStackInSlot(1).is(Items.COPPER_INGOT),
                "stamper produced no copper ingot"));
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 400)
    public static void troughToSpoutCastsTantalumIngot(GameTestHelper helper) {
        BlockPos troughPos = new BlockPos(1, 3, 2);
        BlockPos spoutPos = new BlockPos(1, 3, 3);
        BlockPos stamperPos = new BlockPos(1, 1, 3);
        placeTrough(helper, troughPos);
        placeSpout(helper, spoutPos, Direction.SOUTH);
        placeStamper(helper, stamperPos);

        MoltenTroughBlockEntity trough = helper.getBlockEntity(troughPos);
        CastingStamperBlockEntity stamper = helper.getBlockEntity(stamperPos);
        int filled = trough.getTank().fill(
                new FluidStack(ModFluids.sourceFor("tantalum").get(), 1000),
                IFluidHandler.FluidAction.EXECUTE);
        helper.assertTrue(filled == 1000, "trough refused molten tantalum: " + filled);
        stamper.getSteamTank().fill(new FluidStack(ModFluids.STEAM.get(), 4000),
                IFluidHandler.FluidAction.EXECUTE);
        stamper.getInventory().setStackInSlot(0, new ItemStack(ModItems.INGOT_CAST.get()));

        helper.succeedWhen(() -> helper.assertTrue(
                stamper.getInventory().getStackInSlot(1).is(ModItems.TANTALUM_INGOT.get()),
                "stamper produced no tantalum ingot: " + stamper.getInventory().getStackInSlot(1)));
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 300)
    public static void troughRejectsColdFluidAndGateBlocksFlow(GameTestHelper helper) {
        BlockPos troughA = new BlockPos(1, 2, 1);
        BlockPos troughB = new BlockPos(2, 2, 1);
        placeTrough(helper, troughA);
        placeTrough(helper, troughB);

        MoltenTroughBlockEntity a = helper.getBlockEntity(troughA);
        MoltenTroughBlockEntity b = helper.getBlockEntity(troughB);
        AtomicInteger stage = new AtomicInteger();
        AtomicInteger polls = new AtomicInteger();
        helper.succeedWhen(() -> {
            switch (stage.get()) {
                case 0 -> {
                    int accepted = a.externalHandler(null).fill(
                            new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.SIMULATE);
                    helper.assertTrue(accepted == 0, "trough accepted cold water");
                    int filled = a.getTank().fill(new FluidStack(
                            ModFluids.sourceFor("copper").get(), 200), IFluidHandler.FluidAction.EXECUTE);
                    helper.assertTrue(filled == 200, "trough refused molten copper");
                    int refused = a.getTank().fill(new FluidStack(Fluids.LAVA, 100),
                            IFluidHandler.FluidAction.SIMULATE);
                    helper.assertTrue(refused == 0, "trough mixed a second hot fluid");
                    stage.set(1);
                }
                case 1 -> {
                    if (b.getAmount() > 0) {
                        b.getTank().drain(1000, IFluidHandler.FluidAction.EXECUTE);
                        helper.assertTrue(a.toggleGate(Direction.EAST), "single click did not close paired gate");
                        polls.set(0);
                        stage.set(2);
                    }
                }
                case 2 -> {
                    int waited = polls.incrementAndGet();
                    helper.assertTrue(b.getAmount() == 0, "fluid crossed a closed gate");
                    if (waited >= 40) {
                        helper.assertTrue(b.toggleGate(Direction.WEST),
                                "single click from neighbor side did not reopen paired gate");
                        polls.set(0);
                        stage.set(3);
                    }
                }
                case 3 -> {
                    int waited = polls.incrementAndGet();
                    if (b.getAmount() > 0) {
                        stage.set(4);
                    } else {
                        helper.assertTrue(waited < 120, "flow did not resume after gate reopened");
                    }
                }
                default -> {
                }
            }
            helper.assertTrue(stage.get() >= 4, "gate sequence incomplete");
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void troughAcceptsLavaBucketAndNeverOpensAirWall(GameTestHelper helper) {
        BlockPos troughA = new BlockPos(1, 2, 1);
        BlockPos troughB = new BlockPos(2, 2, 1);
        placeTrough(helper, troughA);
        placeTrough(helper, troughB);

        MoltenTroughBlockEntity a = helper.getBlockEntity(troughA);
        MoltenTroughBlockEntity b = helper.getBlockEntity(troughB);
        AtomicInteger polls = new AtomicInteger();
        AtomicBoolean initialized = new AtomicBoolean();
        helper.succeedWhen(() -> {
            if (!initialized.get()) {
                int filled = a.externalHandler(Direction.UP).fill(
                        new FluidStack(Fluids.LAVA, 1000), IFluidHandler.FluidAction.EXECUTE);
                helper.assertTrue(filled == 1000, "trough must accept a full 1000 mB lava bucket, got " + filled);
                helper.assertTrue(!a.toggleGate(Direction.NORTH), "unconnected air wall must not toggle");
                helper.assertTrue(helper.getLevel().getBlockState(helper.absolutePos(troughA))
                                .getValue(MoltenTroughBlock.NORTH) == MoltenTroughBlock.TroughSide.WALL,
                        "unconnected wall left WALL state");
                helper.assertTrue(a.toggleGate(Direction.EAST), "failed to close shared gate");
                helper.assertTrue(b.toggleGate(Direction.WEST), "failed to reopen shared gate from opposite side");
                initialized.set(true);
                return;
            }
            int waited = polls.incrementAndGet();
            helper.assertTrue(waited >= 45, "waiting past two connection refresh intervals");
            helper.assertTrue(helper.getLevel().getBlockState(helper.absolutePos(troughA))
                            .getValue(MoltenTroughBlock.EAST) == MoltenTroughBlock.TroughSide.OPEN,
                    "reopened shared gate snapped shut on A");
            helper.assertTrue(helper.getLevel().getBlockState(helper.absolutePos(troughB))
                            .getValue(MoltenTroughBlock.WEST) == MoltenTroughBlock.TroughSide.OPEN,
                    "reopened shared gate snapped shut on B");
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 300)
    public static void troughPushesMoltenMetalIntoAdjacentTank(GameTestHelper helper) {
        BlockPos troughPos = new BlockPos(1, 2, 1);
        BlockPos tankPos = new BlockPos(2, 2, 1);
        placeTrough(helper, troughPos);
        helper.setBlock(tankPos, ModBlocks.CAST_IRON_TANK.get());
        MoltenTroughBlockEntity trough = helper.getBlockEntity(troughPos);
        CastIronTankBlockEntity tank = helper.getBlockEntity(tankPos);
        int filled = trough.getTank().fill(
                new FluidStack(ModFluids.sourceFor("copper").get(), 500),
                IFluidHandler.FluidAction.EXECUTE);
        helper.assertTrue(filled == 500, "trough refused molten copper: " + filled);
        helper.succeedWhen(() -> helper.assertTrue(tank.getFluidAmountMb() > 0,
                "trough never pushed molten metal into the adjacent tank: " + tank.getFluidAmountMb()));
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void castIronAndBronzePipesRefuseMoltenMetalButCinderGoldAccepts(GameTestHelper helper) {
        BlockPos ironPos = new BlockPos(1, 1, 1);
        BlockPos bronzePos = new BlockPos(3, 1, 1);
        BlockPos cinderPos = new BlockPos(5, 1, 1);
        helper.setBlock(ironPos, ModBlocks.CAST_IRON_FLUID_PIPE.get());
        helper.setBlock(bronzePos, ModBlocks.BRONZE_FLUID_PIPE.get());
        helper.setBlock(cinderPos, ModBlocks.CINDER_GOLD_FLUID_PIPE.get());
        helper.runAfterDelay(5, () -> {
            FluidStack molten = new FluidStack(ModFluids.sourceFor("copper").get(), 200);
            int iron = helper.<FluidPipeBlockEntity>getBlockEntity(ironPos)
                    .handler(null).fill(molten, IFluidHandler.FluidAction.EXECUTE);
            helper.assertValueEqual(0, iron, "cast iron pipe accepted molten metal");
            int bronze = helper.<FluidPipeBlockEntity>getBlockEntity(bronzePos)
                    .handler(null).fill(molten, IFluidHandler.FluidAction.EXECUTE);
            helper.assertValueEqual(0, bronze, "bronze pipe accepted molten metal");
            int cinder = helper.<FluidPipeBlockEntity>getBlockEntity(cinderPos)
                    .handler(null).fill(molten, IFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(cinder > 0, "cinder gold pipe refused molten metal: " + cinder);
            helper.succeed();
        });
    }
}
