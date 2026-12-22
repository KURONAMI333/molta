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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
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
        BlockPos troughA = new BlockPos(2, 3, 2);
        BlockPos troughB = new BlockPos(3, 3, 2);
        BlockPos spoutPos = new BlockPos(3, 3, 3);
        BlockPos lowerTrough = new BlockPos(3, 1, 3);
        placeTrough(helper, troughA);
        placeTrough(helper, troughB);
        placeSpout(helper, spoutPos, Direction.SOUTH);
        placeTrough(helper, lowerTrough);

        MoltenTroughBlockEntity source = helper.getBlockEntity(troughA);
        MoltenTroughBlockEntity lower = helper.getBlockEntity(lowerTrough);
        AtomicBoolean filled = new AtomicBoolean();
        helper.succeedWhen(() -> {
            if (!filled.get()) {
                int accepted = source.getTank().fill(
                        new MoltaFluidStack(Fluids.LAVA, 3000), MoltaFluidHandler.FluidAction.EXECUTE);
                helper.assertTrue(accepted > 0, "trough refused lava");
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
                        new MoltaFluidStack(Fluids.LAVA, 200), MoltaFluidHandler.FluidAction.EXECUTE);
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
        melter.getSteamTank().fill(new MoltaFluidStack(ModFluids.STEAM.get(), 4000),
                MoltaFluidHandler.FluidAction.EXECUTE);
        melter.getOutputTank().fill(
                new MoltaFluidStack(ModFluids.sourceFor("copper").get(), 1200),
                MoltaFluidHandler.FluidAction.EXECUTE);
        stamper.getSteamTank().fill(new MoltaFluidStack(ModFluids.STEAM.get(), 4000),
                MoltaFluidHandler.FluidAction.EXECUTE);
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
                new MoltaFluidStack(ModFluids.sourceFor("tantalum").get(), 1000),
                MoltaFluidHandler.FluidAction.EXECUTE);
        helper.assertTrue(filled == 1000, "trough refused molten tantalum: " + filled);
        stamper.getSteamTank().fill(new MoltaFluidStack(ModFluids.STEAM.get(), 4000),
                MoltaFluidHandler.FluidAction.EXECUTE);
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
                            new MoltaFluidStack(Fluids.WATER, 1000), MoltaFluidHandler.FluidAction.SIMULATE);
                    helper.assertTrue(accepted == 0, "trough accepted cold water");
                    int filled = a.getTank().fill(new MoltaFluidStack(
                            ModFluids.sourceFor("copper").get(), 200), MoltaFluidHandler.FluidAction.EXECUTE);
                    helper.assertTrue(filled == 200, "trough refused molten copper");
                    int refused = a.getTank().fill(new MoltaFluidStack(Fluids.LAVA, 100),
                            MoltaFluidHandler.FluidAction.SIMULATE);
                    helper.assertTrue(refused == 0, "trough mixed a second hot fluid");
                    stage.set(1);
                }
                case 1 -> {
                    if (b.getAmount() > 0) {
                        b.getTank().drain(1000, MoltaFluidHandler.FluidAction.EXECUTE);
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
                        new MoltaFluidStack(Fluids.LAVA, 1000), MoltaFluidHandler.FluidAction.EXECUTE);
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
    public static void troughPushesMoltenMetalIntoAdjacentTrough(GameTestHelper helper) {
        BlockPos troughPos = new BlockPos(1, 2, 1);
        BlockPos acceptorPos = new BlockPos(2, 2, 1);
        placeTrough(helper, troughPos);
        placeTrough(helper, acceptorPos);
        MoltenTroughBlockEntity trough = helper.getBlockEntity(troughPos);
        MoltenTroughBlockEntity acceptor = helper.getBlockEntity(acceptorPos);
        int filled = trough.getTank().fill(
                new MoltaFluidStack(ModFluids.sourceFor("copper").get(), 500),
                MoltaFluidHandler.FluidAction.EXECUTE);
        helper.assertTrue(filled == 500, "trough refused molten copper: " + filled);
        helper.succeedWhen(() -> helper.assertTrue(acceptor.getAmount() > 0,
                "trough never pushed molten metal into the adjacent trough: " + acceptor.getAmount()));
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
            MoltaFluidStack molten = new MoltaFluidStack(ModFluids.sourceFor("copper").get(), 200);
            int iron = helper.<FluidPipeBlockEntity>getBlockEntity(ironPos)
                    .handler(null).fill(molten, MoltaFluidHandler.FluidAction.EXECUTE);
            helper.assertValueEqual(0, iron, "cast iron pipe accepted molten metal");
            int bronze = helper.<FluidPipeBlockEntity>getBlockEntity(bronzePos)
                    .handler(null).fill(molten, MoltaFluidHandler.FluidAction.EXECUTE);
            helper.assertValueEqual(0, bronze, "bronze pipe accepted molten metal");
            int cinder = helper.<FluidPipeBlockEntity>getBlockEntity(cinderPos)
                    .handler(null).fill(molten, MoltaFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(cinder > 0, "cinder gold pipe refused molten metal: " + cinder);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 400)
    public static void spoutPlacedOnTroughEastFaceFacesEastOpensImmediatelyAndCastsIngot(GameTestHelper helper) {
        BlockPos troughPos = new BlockPos(1, 3, 2);
        BlockPos spoutPos = troughPos.east();
        BlockPos stamperPos = new BlockPos(2, 1, 2);
        placeTrough(helper, troughPos);
        placeStamper(helper, stamperPos);

        var fakePlayer = FakePlayerFactory.getMinecraft(helper.getLevel());
        float prevYRot = fakePlayer.getYRot();
        BlockState placedState;
        try {
            // Player looking WEST at the trough's EAST face: old code would place FACING=WEST (backward).
            fakePlayer.setYRot(90.0F);
            BlockPos absTrough = helper.absolutePos(troughPos);
            BlockHitResult hit = new BlockHitResult(
                    Vec3.atCenterOf(absTrough).add(0.5, 0.0, 0.0),
                    Direction.EAST, absTrough, false);
            BlockPlaceContext ctx = new BlockPlaceContext(helper.getLevel(), fakePlayer,
                    InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.MOLTEN_SPOUT.get()), hit);
            helper.assertValueEqual(helper.absolutePos(spoutPos), ctx.getClickedPos(),
                    "east-face click did not target trough.east()");
            placedState = ModBlocks.MOLTEN_SPOUT.get().getStateForPlacement(ctx);
        } finally {
            fakePlayer.setYRot(prevYRot);
        }

        helper.assertTrue(placedState != null
                        && placedState.getValue(MoltenSpoutBlock.FACING) == Direction.EAST,
                "spout placed on trough east face did not face EAST: " + placedState);
        helper.setBlock(spoutPos, placedState);

        // Same-tick immediate check: no 1-tick or 20-tick wait required.
        helper.assertValueEqual(MoltenTroughBlock.TroughSide.OPEN,
                helper.getBlockState(troughPos).getValue(MoltenTroughBlock.EAST),
                "trough EAST side did not immediately open when spout was placed");

        MoltenTroughBlockEntity trough = helper.getBlockEntity(troughPos);
        CastingStamperBlockEntity stamper = helper.getBlockEntity(stamperPos);
        int filled = trough.getTank().fill(
                new MoltaFluidStack(ModFluids.sourceFor("copper").get(), 1000),
                MoltaFluidHandler.FluidAction.EXECUTE);
        helper.assertTrue(filled == 1000, "trough refused molten copper: " + filled);
        stamper.getSteamTank().fill(new MoltaFluidStack(ModFluids.STEAM.get(), 4000),
                MoltaFluidHandler.FluidAction.EXECUTE);
        stamper.getInventory().setStackInSlot(0, new ItemStack(ModItems.INGOT_CAST.get()));

        helper.succeedWhen(() -> helper.assertTrue(
                stamper.getInventory().getStackInSlot(1).is(Items.COPPER_INGOT),
                "stamper produced no copper ingot via side-clicked spout: "
                        + stamper.getInventory().getStackInSlot(1)));
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void spoutFloorPlacementAndImmediateTroughSyncOnRotateBreakAndGate(GameTestHelper helper) {
        BlockPos troughPos = new BlockPos(2, 2, 2);
        BlockPos spoutPos = troughPos.east();
        BlockPos floorPos = spoutPos.below();
        placeTrough(helper, troughPos);
        helper.setBlock(floorPos, Blocks.STONE);

        // 1) Vertical click (UP) next to a trough prefers facing outward from the trough regardless of player yaw.
        var fakePlayer = FakePlayerFactory.getMinecraft(helper.getLevel());
        float prevYRot = fakePlayer.getYRot();
        try {
            fakePlayer.setYRot(0.0F); // Player facing SOUTH (unrelated to EAST).
            BlockPos absFloor = helper.absolutePos(floorPos);
            BlockHitResult upHit = new BlockHitResult(
                    Vec3.atCenterOf(absFloor).add(0.0, 0.5, 0.0),
                    Direction.UP, absFloor, false);
            BlockPlaceContext ctx = new BlockPlaceContext(helper.getLevel(), fakePlayer,
                    InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.MOLTEN_SPOUT.get()), upHit);
            BlockState floorPlaced = ModBlocks.MOLTEN_SPOUT.get().getStateForPlacement(ctx);
            helper.assertTrue(floorPlaced != null
                            && floorPlaced.getValue(MoltenSpoutBlock.FACING) == Direction.EAST,
                    "floor-placed spout next to trough did not face outward (EAST): " + floorPlaced);

            // 2) Vertical click (UP) next to a fluid handler (Cast Iron Tank) faces outward from the tank.
            BlockPos tankPos = new BlockPos(6, 2, 2);
            BlockPos tankSpoutFloor = tankPos.south().below();
            helper.setBlock(tankPos, ModBlocks.CAST_IRON_TANK.get());
            helper.setBlock(tankSpoutFloor, Blocks.STONE);
            fakePlayer.setYRot(90.0F); // Player facing WEST.
            BlockPos absTankFloor = helper.absolutePos(tankSpoutFloor);
            BlockHitResult tankUpHit = new BlockHitResult(
                    Vec3.atCenterOf(absTankFloor).add(0.0, 0.5, 0.0),
                    Direction.UP, absTankFloor, false);
            BlockPlaceContext tankCtx = new BlockPlaceContext(helper.getLevel(), fakePlayer,
                    InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.MOLTEN_SPOUT.get()), tankUpHit);
            BlockState tankSpoutPlaced = ModBlocks.MOLTEN_SPOUT.get().getStateForPlacement(tankCtx);
            helper.assertTrue(tankSpoutPlaced != null
                            && tankSpoutPlaced.getValue(MoltenSpoutBlock.FACING) == Direction.SOUTH,
                    "floor-placed spout next to fluid tank did not face outward (SOUTH): " + tankSpoutPlaced);
        } finally {
            fakePlayer.setYRot(prevYRot);
        }

        // 3) Place -> immediately OPEN (0 tick).
        placeSpout(helper, spoutPos, Direction.EAST);
        helper.assertValueEqual(MoltenTroughBlock.TroughSide.OPEN,
                helper.getBlockState(troughPos).getValue(MoltenTroughBlock.EAST),
                "trough EAST not OPEN immediately after spout place");

        // 4) Hammer rotate away -> immediately WALL (0 tick); rotate back -> immediately OPEN (0 tick).
        BlockPos absSpout = helper.absolutePos(spoutPos);
        UseOnContext hammerCtx = new UseOnContext(helper.getLevel(), fakePlayer,
                InteractionHand.MAIN_HAND, new ItemStack(ModItems.SMITHING_HAMMER.get()),
                new BlockHitResult(Vec3.atCenterOf(absSpout), Direction.UP, absSpout, false));
        helper.assertValueEqual(InteractionResult.SUCCESS,
                ModBlocks.MOLTEN_SPOUT.get().onHammerUse(hammerCtx),
                "hammer rotate on spout did not succeed");
        helper.assertValueEqual(Direction.SOUTH,
                helper.getBlockState(spoutPos).getValue(MoltenSpoutBlock.FACING),
                "spout did not rotate EAST -> SOUTH");
        helper.assertValueEqual(MoltenTroughBlock.TroughSide.WALL,
                helper.getBlockState(troughPos).getValue(MoltenTroughBlock.EAST),
                "trough EAST did not immediately return to WALL on spout rotate away");

        for (int i = 0; i < 3; i++) {
            ModBlocks.MOLTEN_SPOUT.get().onHammerUse(hammerCtx);
        }
        helper.assertValueEqual(Direction.EAST,
                helper.getBlockState(spoutPos).getValue(MoltenSpoutBlock.FACING),
                "spout did not rotate back to EAST");
        helper.assertValueEqual(MoltenTroughBlock.TroughSide.OPEN,
                helper.getBlockState(troughPos).getValue(MoltenTroughBlock.EAST),
                "trough EAST did not immediately reopen when spout rotated back");

        // 5) Break spout -> immediately WALL (0 tick).
        helper.setBlock(spoutPos, Blocks.AIR.defaultBlockState());
        helper.assertValueEqual(MoltenTroughBlock.TroughSide.WALL,
                helper.getBlockState(troughPos).getValue(MoltenTroughBlock.EAST),
                "trough EAST did not immediately return to WALL on spout break");

        // 6) Existing GATE must not be broken when spout is rotated or removed.
        placeSpout(helper, spoutPos, Direction.EAST);
        MoltenTroughBlockEntity trough = helper.getBlockEntity(troughPos);
        helper.assertTrue(trough.toggleGate(Direction.EAST), "failed to close trough EAST gate");
        helper.assertValueEqual(MoltenTroughBlock.TroughSide.GATE,
                helper.getBlockState(troughPos).getValue(MoltenTroughBlock.EAST),
                "trough EAST did not enter GATE state");
        ModBlocks.MOLTEN_SPOUT.get().onHammerUse(hammerCtx);
        helper.assertValueEqual(MoltenTroughBlock.TroughSide.GATE,
                helper.getBlockState(troughPos).getValue(MoltenTroughBlock.EAST),
                "spout rotation overwrote existing GATE state");
        helper.setBlock(spoutPos, Blocks.AIR.defaultBlockState());
        helper.assertValueEqual(MoltenTroughBlock.TroughSide.GATE,
                helper.getBlockState(troughPos).getValue(MoltenTroughBlock.EAST),
                "spout removal overwrote existing GATE state");

        helper.succeed();
    }
}
