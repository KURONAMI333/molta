package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.logic.SteamPressureNetworkLogic;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.network.steam.SteamNetworkManager;
import com.kuronami.molta.network.steam.SteamSegment;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.block.AbstractPipeBlock;
import com.kuronami.molta.registry.block.CopperBellowsBlock;
import com.kuronami.molta.registry.block.PipeConnection;
import com.kuronami.molta.registry.block.SteamBoilerBlock;
import com.kuronami.molta.registry.blockentity.FluidPipeBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamBoilerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Map;

@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaOverpressureDramaGameTests {

    private static BlockState pipeState(Block block, Map<Direction, PipeConnection> connections) {
        BlockState state = block.defaultBlockState();
        for (Direction dir : Direction.values()) {
            state = state.setValue(AbstractPipeBlock.property(dir),
                    connections.getOrDefault(dir, PipeConnection.NONE));
        }
        return AbstractPipeBlock.withComputedShape(state);
    }

    private static BlockPos linePos(int x) {
        return new BlockPos(x, 2, 2);
    }

    private static void placePipeLine(GameTestHelper helper, int fromX, int toX) {
        for (int x = fromX; x <= toX; x++) {
            PipeConnection west = x == fromX ? PipeConnection.NONE : PipeConnection.NORMAL;
            PipeConnection east = x == toX ? PipeConnection.NONE : PipeConnection.NORMAL;
            helper.setBlock(linePos(x), pipeState(ModBlocks.CAST_IRON_FLUID_PIPE.get(),
                    Map.of(Direction.WEST, west, Direction.EAST, east)));
        }
    }

    private static SteamSegment segmentAt(GameTestHelper helper, BlockPos pos) {
        return SteamNetworkManager.get((ServerLevel) helper.getLevel())
                .getSegment((ServerLevel) helper.getLevel(), helper.absolutePos(pos));
    }

    /** Fills through the pipe handler in rate-sized chunks; returns mB accepted. */
    private static int fillViaPipe(GameTestHelper helper, BlockPos pos, int targetMb) {
        FluidPipeBlockEntity pipe = helper.getBlockEntity(pos);
        MoltaFluidHandler handler = pipe.handler(null);
        int total = 0;
        int guard = 0;
        while (total < targetMb && guard++ < 1000) {
            int want = Math.min(FluidPipeBlockEntity.MAX_FLOW_MB_PER_TICK, targetMb - total);
            int accepted = handler.fill(new MoltaFluidStack(ModFluids.STEAM.get(), want),
                    MoltaFluidHandler.FluidAction.EXECUTE);
            if (accepted <= 0) {
                break;
            }
            total += accepted;
        }
        return total;
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 300)
    public static void normalBoilerWithTwoBellowsStaysQuietAtCap(GameTestHelper helper) {
        BlockPos boilerPos = new BlockPos(3, 2, 2);
        helper.setBlock(boilerPos, ModBlocks.STEAM_BOILER.get().defaultBlockState()
                .setValue(SteamBoilerBlock.FACING, Direction.EAST));
        helper.setBlock(new BlockPos(3, 3, 2),
                MachineFootprint.withOffset(ModBlocks.MACHINE_PART.get(), new Vec3i(0, 1, 0)));
        helper.setBlock(new BlockPos(2, 2, 2), ModBlocks.COPPER_BELLOWS.get().defaultBlockState()
                .setValue(CopperBellowsBlock.FACING, Direction.EAST));
        helper.setBlock(new BlockPos(3, 2, 1), ModBlocks.COPPER_BELLOWS.get().defaultBlockState()
                .setValue(CopperBellowsBlock.FACING, Direction.SOUTH));
        helper.setBlock(new BlockPos(4, 2, 2), pipeState(ModBlocks.CAST_IRON_FLUID_PIPE.get(),
                Map.of(Direction.WEST, PipeConnection.NORMAL, Direction.EAST, PipeConnection.NORMAL)));
        helper.setBlock(new BlockPos(5, 2, 2), pipeState(ModBlocks.CAST_IRON_FLUID_PIPE.get(),
                Map.of(Direction.WEST, PipeConnection.NORMAL)));

        SteamBoilerBlockEntity boiler = helper.getBlockEntity(boilerPos);
        boiler.setOverdriveBypass(false);
        boiler.getWaterTank().fill(new MoltaFluidStack(Fluids.WATER, 8000), MoltaFluidHandler.FluidAction.EXECUTE);
        boiler.getInventory().setStackInSlot(0, new ItemStack(Items.LAVA_BUCKET, 1));

        helper.runAfterDelay(80, () -> {
            helper.assertTrue(boiler.getBellowsCount() == 2,
                    "boiler did not see both bellows (count=" + boiler.getBellowsCount() + ")");
            helper.assertTrue(!boiler.isOverdriveBypass(), "overdrive bypass must stay off");
            helper.assertValueEqual(SteamPressureNetworkLogic.boilerPressureCapMbar(
                    SteamPressureNetworkLogic.BoilerKind.STEAM_BOILER, 2, 0, false, false, false),
                    7000, "normal two-bellows rated pressure");
            SteamSegment segment = segmentAt(helper, new BlockPos(5, 2, 2));
            helper.assertTrue(segment != null, "downstream pipe has no pool segment");
            helper.assertTrue(segment.amountMb() > 2000,
                    "downstream pool never pressurised, amount=" + segment.amountMb());
            helper.assertTrue(segment.pressureMbar() <= 8500,
                    "quiet boiler pool crossed the 8.5 BAR vent threshold: " + segment.pressureMbar());
            helper.assertTrue(!segment.isOverpressured(),
                    "quiet boiler pool entered overpressure at " + segment.pressureMbar() + " mBAR");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 300)
    public static void overpressureHysteresisBleedsAndExits(GameTestHelper helper) {
        placePipeLine(helper, 0, 7);
        helper.runAfterDelay(5, () -> {
            SteamSegment segment = segmentAt(helper, linePos(0));
            helper.assertTrue(segment != null, "pipe line has no pool segment");
            helper.assertValueEqual(segment.ratedVolumeMb(), 8000L, "rated volume of 8 pipes");

            // The bypass raises the boiler supply rating into the vent band; without it the rating stays at 7.0 BAR.
            helper.assertValueEqual(SteamPressureNetworkLogic.boilerPressureCapMbar(
                    SteamPressureNetworkLogic.BoilerKind.STEAM_BOILER, 2, 0, false, true, false),
                    9000, "overdrive bypass cap");

            int filled = fillViaPipe(helper, linePos(0), 12000);
            helper.assertValueEqual(filled, 12000, "steam injected into the line");
            segment.reportSupplyPressure(9000);
            segment.recordSupplyFlow(filled);
            helper.assertValueEqual(segment.pressureMbar(), 9000, "injected pressure in mBAR");
            helper.assertTrue(segment.isOverpressured(), "9.0 BAR pool did not enter overpressure");

            segment.tickOverpressure((ServerLevel) helper.getLevel());
            helper.assertValueEqual(segment.amountMb(), 12000L - SteamPressureNetworkLogic.VENT_BLEED_MB_PER_TICK,
                    "one vent tick must bleed exactly 40 mB");

            helper.runAfterDelay(46, () -> {
                helper.assertTrue(segment.pressureMbar() > 8000 && segment.pressureMbar() <= 8500,
                        "expected the hysteresis band at +46 ticks, pressure=" + segment.pressureMbar());
                helper.assertTrue(segment.isOverpressured(),
                        "pool left overpressure inside the hysteresis band at " + segment.pressureMbar());
                helper.runAfterDelay(10, () -> {
                    helper.assertTrue(segment.pressureMbar() <= 8000,
                            "pool did not fall to the 8.0 BAR exit, pressure=" + segment.pressureMbar());
                    helper.assertTrue(!segment.isOverpressured(),
                            "pool still venting at " + segment.pressureMbar() + " mBAR");
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 300)
    public static void overpressureKnockbackPushesWithoutDamage(GameTestHelper helper) {
        for (int x = 0; x <= 7; x++) {
            for (int z = 1; z <= 3; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
        placePipeLine(helper, 0, 7);
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(3, 3, 2));
        BlockPos pipePos = new BlockPos(3, 2, 2);

        helper.runAfterDelay(5, () -> {
            int filled = fillViaPipe(helper, linePos(0), 12000);
            helper.assertValueEqual(filled, 12000, "steam injected into the line");
            SteamSegment segment = segmentAt(helper, linePos(0));
            helper.assertTrue(segment != null, "segment missing for knockback");
            segment.reportSupplyPressure(9000);
            segment.recordSupplyFlow(filled);
            helper.assertTrue(segment.isOverpressured(),
                    "pool did not enter overpressure for the knockback");
            Vec3 startPos = pig.position();
            float startHealth = pig.getHealth();
            helper.succeedWhen(() -> {
                boolean moved = pig.position().distanceToSqr(startPos) > 0.16
                        || pig.getDeltaMovement().length() > 0.15;
                helper.assertTrue(moved,
                        "vent knockback never moved the pig: pos=" + pig.position()
                                + " delta=" + pig.getDeltaMovement());
                helper.assertTrue(pig.getHealth() == startHealth,
                        "knockback damaged the pig: health=" + pig.getHealth() + " from " + startHealth);
                helper.assertTrue(helper.getBlockState(pipePos).is(ModBlocks.CAST_IRON_FLUID_PIPE.get()),
                        "knockback broke the pipe block: " + helper.getBlockState(pipePos));
            });
        });
    }
}
