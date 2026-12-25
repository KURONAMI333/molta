package com.kuronami.molta.transfer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.kuronami.molta.item.SteamBucketHandler;
import com.kuronami.molta.network.steam.SteamSegment;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.blockentity.AbstractSteamProcessingBlockEntity;
import com.kuronami.molta.registry.blockentity.BoilerFuelHelper;
import com.kuronami.molta.registry.blockentity.SteamCrafterBlockEntity;
import com.kuronami.molta.registry.blockentity.AlloyMixerBlockEntity;
import com.kuronami.molta.registry.blockentity.AnchorCoreBlockEntity;
import com.kuronami.molta.registry.blockentity.CastIronTankBlockEntity;
import com.kuronami.molta.registry.blockentity.CastingStamperBlockEntity;
import com.kuronami.molta.registry.blockentity.CoolingJacketBlockEntity;
import com.kuronami.molta.registry.blockentity.CopperPipeNozzleBlockEntity;
import com.kuronami.molta.registry.blockentity.CopperValveBlockEntity;
import com.kuronami.molta.registry.blockentity.CrucibleMelterBlockEntity;
import com.kuronami.molta.registry.blockentity.DistillationAlembicBlockEntity;
import com.kuronami.molta.registry.blockentity.FluidBottlerBlockEntity;
import com.kuronami.molta.registry.blockentity.FluidFilterBlockEntity;
import com.kuronami.molta.registry.blockentity.FluidPipeBlockEntity;
import com.kuronami.molta.registry.blockentity.HighPressureBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.ItemFilterBlockEntity;
import com.kuronami.molta.registry.blockentity.HighPressureBoilerVentBlockEntity;
import com.kuronami.molta.registry.blockentity.MagmaBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.MagmaCoreBlockEntity;
import com.kuronami.molta.registry.blockentity.MoltenSpoutBlockEntity;
import com.kuronami.molta.registry.blockentity.MoltenTroughBlockEntity;
import com.kuronami.molta.registry.blockentity.OreWasherBlockEntity;
import com.kuronami.molta.registry.blockentity.PressureDrumBlockEntity;
import com.kuronami.molta.registry.blockentity.PressureRegulatorBlockEntity;
import com.kuronami.molta.registry.blockentity.QuenchingBathBlockEntity;
import com.kuronami.molta.registry.blockentity.SidePortBlockEntity;
import com.kuronami.molta.registry.blockentity.SlagDrainBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamBreakerBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamChargingStandBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamDigesterBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamDronePortBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamHarvesterDockBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamPlacerBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamPumpBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamScavengerDockBlockEntity;
import com.kuronami.molta.registry.blockentity.SubterraneanRelayBlockEntity;
import com.kuronami.molta.registry.blockentity.WasteHeatBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.WaterIntakeBlockEntity;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.Fluids;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Transaction rollback contract tests (DESIGN_PLAN §2.1(d), P0-4) for
 * {@link MoltaFluidHandler} implementations across Molta:
 * <ul>
 *   <li>Every mutable custom {@link MoltaFluidHandler} overrides
 *       {@code captureSnapshot()} and {@code restoreSnapshot(Object)}.</li>
 *   <li>Fill/drain followed by {@code restoreSnapshot} restores tanks, shared
 *       {@link SteamSegment} pools, flow counters and container stacks with
 *       zero {@code onContentsChanged}/{@code setChanged} notifications.</li>
 *   <li>Committing via {@code onFinalCommit()} flushes deferred notifications
 *       once when mutated and zero times when unchanged.</li>
 * </ul>
 */
class MoltaHandlerRollbackContractTest {

    private static final List<Class<?>> ALL_35_HANDLER_OWNER_CLASSES = List.of(
            SteamBucketHandler.class,
            AbstractSteamProcessingBlockEntity.class,
            AlloyMixerBlockEntity.class,
            AnchorCoreBlockEntity.class,
            CastIronTankBlockEntity.class,
            CastingStamperBlockEntity.class,
            CoolingJacketBlockEntity.class,
            CopperPipeNozzleBlockEntity.class,
            CopperValveBlockEntity.class,
            CrucibleMelterBlockEntity.class,
            DistillationAlembicBlockEntity.class,
            FluidBottlerBlockEntity.class,
            FluidFilterBlockEntity.class,
            FluidPipeBlockEntity.class,
            HighPressureBoilerBlockEntity.class,
            HighPressureBoilerVentBlockEntity.class,
            MagmaBoilerBlockEntity.class,
            MagmaCoreBlockEntity.class,
            MoltenSpoutBlockEntity.class,
            MoltenTroughBlockEntity.class,
            OreWasherBlockEntity.class,
            PressureDrumBlockEntity.class,
            PressureRegulatorBlockEntity.class,
            QuenchingBathBlockEntity.class,
            SidePortBlockEntity.class,
            SlagDrainBlockEntity.class,
            SteamBoilerBlockEntity.class,
            SteamBreakerBlockEntity.class,
            SteamChargingStandBlockEntity.class,
            SteamDigesterBlockEntity.class,
            SteamDronePortBlockEntity.class,
            SteamHarvesterDockBlockEntity.class,
            SteamPlacerBlockEntity.class,
            SteamPumpBlockEntity.class,
            SteamScavengerDockBlockEntity.class,
            SubterraneanRelayBlockEntity.class,
            WasteHeatBoilerBlockEntity.class,
            WaterIntakeBlockEntity.class);

    private static final Set<String> IMMUTABLE_EMPTY_HANDLERS = Set.of(
            "EmptyFluid");

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        MoltaTransfer stubTransfer = (MoltaTransfer) java.lang.reflect.Proxy.newProxyInstance(
                MoltaTransfer.class.getClassLoader(),
                new Class<?>[] {MoltaTransfer.class},
                (proxy, method, args) -> {
                    if ("getFluidTemperature".equals(method.getName()) && args != null && args.length == 1
                            && args[0] instanceof MoltaFluidStack fs) {
                        return fs.getFluid() == Fluids.LAVA ? 1300 : 300;
                    }
                    return null;
                });
        MoltaTransfer.init(stubTransfer);
        bindIfUnbound(ModFluids.STEAM, Fluids.WATER);
        bindIfUnbound(ModFluids.STEAM_FLOWING, Fluids.FLOWING_WATER);
        bindIfUnbound(ModFluids.SUPERHEATED_STEAM, Fluids.LAVA);
        bindIfUnbound(ModFluids.SUPERHEATED_STEAM_FLOWING, Fluids.FLOWING_LAVA);
        bindBeIfUnbound(ModBlockEntities.CAST_IRON_TANK);
        bindBeIfUnbound(ModBlockEntities.WATER_INTAKE);
        bindBeIfUnbound(ModBlockEntities.STEAM_BOILER);
        bindBeIfUnbound(ModBlockEntities.STEAM_BREAKER);
        bindBeIfUnbound(ModBlockEntities.PRESSURE_DRUM);
        bindBeIfUnbound(ModBlockEntities.FLUID_PIPE);
        bindBeIfUnbound(ModBlockEntities.COPPER_VALVE);
        bindBeIfUnbound(ModBlockEntities.PRESSURE_REGULATOR);
        bindBeIfUnbound(ModBlockEntities.MOLTEN_SPOUT);
        bindBeIfUnbound(ModBlockEntities.MOLTEN_TROUGH);
        bindBeIfUnbound(ModBlockEntities.STEAM_DIGESTER);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void bindBeIfUnbound(com.kuronami.molta.registry.bridge.MoltaReg reg) {
        if (!reg.isBound()) {
            reg.bind(Holder.direct(BlockEntityType.FURNACE));
        }
    }

    private static <T> void bindIfUnbound(com.kuronami.molta.registry.bridge.MoltaReg<T> reg, T value) {
        if (!reg.isBound()) {
            reg.bind(Holder.direct(value));
        }
    }

    // ------------------------------------------------------------------
    // 1. Structural completeness across all 35 custom handler owners
    // ------------------------------------------------------------------

    @Test
    void all35CustomHandlerOwnersImplementSnapshotContract() throws Exception {
        assertEquals(38, ALL_35_HANDLER_OWNER_CLASSES.size(), "expected 38 custom handler owner files");
        List<String> missing = new ArrayList<>();
        int verifiedHandlers = 0;

        for (Class<?> owner : ALL_35_HANDLER_OWNER_CLASSES) {
            List<Class<?>> handlerClasses = new ArrayList<>();
            if (MoltaFluidHandler.class.isAssignableFrom(owner)) {
                handlerClasses.add(owner);
            }
            for (Class<?> nested : owner.getDeclaredClasses()) {
                if (MoltaFluidHandler.class.isAssignableFrom(nested)
                        && !IMMUTABLE_EMPTY_HANDLERS.contains(nested.getSimpleName())) {
                    handlerClasses.add(nested);
                }
            }
            // Anonymous MoltaFluidHandler classes (MoltenSpoutBlockEntity, MoltenTroughBlockEntity)
            if (handlerClasses.isEmpty()) {
                for (int idx = 1; idx <= 8; idx++) {
                    try {
                        Class<?> anon = Class.forName(owner.getName() + "$" + idx);
                        if (MoltaFluidHandler.class.isAssignableFrom(anon)) {
                            handlerClasses.add(anon);
                        }
                    } catch (ClassNotFoundException ignored) {
                        break;
                    }
                }
            }
            assertFalse(handlerClasses.isEmpty(), "No MoltaFluidHandler found in " + owner.getSimpleName());
            for (Class<?> handlerClass : handlerClasses) {
                Method capture = handlerClass.getMethod("captureSnapshot");
                Method restore = handlerClass.getMethod("restoreSnapshot", Object.class);
                if (capture.getDeclaringClass() == MoltaFluidHandler.class
                        || restore.getDeclaringClass() == MoltaFluidHandler.class) {
                    missing.add(handlerClass.getName());
                } else {
                    verifiedHandlers++;
                }
            }
        }
        assertTrue(missing.isEmpty(),
                "Custom MoltaFluidHandler classes missing captureSnapshot/restoreSnapshot override: " + missing);
        assertTrue(verifiedHandlers >= 36, "Expected at least 36 verified custom handlers, got " + verifiedHandlers);
    }

    // ------------------------------------------------------------------
    // 1b. The 9 external MoltaItemHandler wrappers must override the
    // snapshot contract (P0-1).
    // ------------------------------------------------------------------

    private static final List<Class<?>> ITEM_WRAPPER_OWNER_CLASSES = List.of(
            AbstractSteamProcessingBlockEntity.class,
            BoilerFuelHelper.class,
            FluidBottlerBlockEntity.class,
            ItemFilterBlockEntity.class,
            SidePortBlockEntity.class,
            SlagDrainBlockEntity.class,
            SteamBreakerBlockEntity.class,
            SteamCrafterBlockEntity.class,
            SteamHarvesterDockBlockEntity.class,
            SteamPlacerBlockEntity.class,
            SteamScavengerDockBlockEntity.class);

    @Test
    void allNineItemWrapperHandlersImplementSnapshotContract() throws Exception {
        assertEquals(11, ITEM_WRAPPER_OWNER_CLASSES.size(), "expected 11 item wrapper owner classes");
        for (Class<?> owner : ITEM_WRAPPER_OWNER_CLASSES) {
            List<Class<?>> handlerClasses = new ArrayList<>();
            for (Class<?> nested : owner.getDeclaredClasses()) {
                if (MoltaItemHandler.class.isAssignableFrom(nested)) {
                    handlerClasses.add(nested);
                }
            }
            assertFalse(handlerClasses.isEmpty(),
                    "No MoltaItemHandler nested class in " + owner.getSimpleName());
            for (Class<?> handlerClass : handlerClasses) {
                Method capture = handlerClass.getMethod("captureSnapshot");
                Method restore = handlerClass.getMethod("restoreSnapshot", Object.class);
                Method commit = handlerClass.getMethod("onFinalCommit");
                assertFalse(capture.getDeclaringClass() == MoltaItemHandler.class,
                        handlerClass.getName() + " must override captureSnapshot");
                assertFalse(restore.getDeclaringClass() == MoltaItemHandler.class,
                        handlerClass.getName() + " must override restoreSnapshot");
                assertFalse(commit.getDeclaringClass() == MoltaItemHandler.class,
                        handlerClass.getName() + " must override onFinalCommit");
            }
        }
    }

    @Test
    void itemSnapshotsHelperRestoreAndNestedAbortRestoreInventories() {
        MoltaItemInventory invA = new MoltaItemInventory(2);
        MoltaItemInventory invB = new MoltaItemInventory(2);

        // Abort: capture both, mutate both, restore.
        Object snap = MoltaItemSnapshots.capture(invA, invB);
        invA.setStackInSlot(0, new ItemStack(Items.STONE, 5));
        invB.setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 3));
        MoltaItemSnapshots.restore(snap, invA, invB);
        assertTrue(invA.getStackInSlot(0).isEmpty(), "invA must roll back on abort");
        assertTrue(invB.getStackInSlot(0).isEmpty(), "invB must roll back on abort");

        // Nested: outer capture, mutate, inner capture, mutate, inner abort.
        Object outer = MoltaItemSnapshots.capture(invA, invB);
        invA.setStackInSlot(0, new ItemStack(Items.STONE, 5));
        Object inner = MoltaItemSnapshots.capture(invA, invB);
        invA.setStackInSlot(1, new ItemStack(Items.GOLD_INGOT, 2));
        MoltaItemSnapshots.restore(inner, invA, invB);
        assertEquals(5, invA.getStackInSlot(0).getCount(), "outer mutation must survive inner abort");
        assertEquals(0, invA.getStackInSlot(1).getCount(), "inner-only mutation must roll back");
        MoltaItemSnapshots.restore(outer, invA, invB);
        assertTrue(invA.getStackInSlot(0).isEmpty(), "outer abort must roll back everything");
    }

    // ------------------------------------------------------------------
    // 2. MoltaFluidTank & nested transaction contract
    // ------------------------------------------------------------------

    private static final class CountingTank extends MoltaFluidTank {
        int notifications;

        CountingTank(int capacity) {
            super(capacity);
        }

        @Override
        protected void onContentsChanged() {
            notifications++;
        }
    }

    @Test
    void fluidTankNestedAbortRestoresStateWithZeroNotifications() {
        CountingTank tank = new CountingTank(4000);
        tank.fill(new MoltaFluidStack(Fluids.WATER, 1000), MoltaFluidHandler.FluidAction.EXECUTE);
        assertEquals(1, tank.notifications);

        Object outer = tank.captureSnapshot();
        assertEquals(500, tank.fill(new MoltaFluidStack(Fluids.WATER, 500), MoltaFluidHandler.FluidAction.EXECUTE));
        assertEquals(1500, tank.getFluidAmount());
        assertEquals(1, tank.notifications, "must suppress notification while outer tx is open");

        Object inner = tank.captureSnapshot();
        assertEquals(300, tank.drain(300, MoltaFluidHandler.FluidAction.EXECUTE).getAmount());
        assertEquals(1200, tank.getFluidAmount());
        assertEquals(1, tank.notifications, "must suppress notification while inner tx is open");

        // Inner abort restores to 1500 without notifying.
        tank.restoreSnapshot(inner);
        assertEquals(1500, tank.getFluidAmount());
        assertEquals(1, tank.notifications);

        // Outer abort restores to 1000 without notifying.
        tank.restoreSnapshot(outer);
        assertEquals(1000, tank.getFluidAmount());
        assertEquals(1, tank.notifications);

        // Next commit fires exactly once.
        Object committed = tank.captureSnapshot();
        tank.fill(new MoltaFluidStack(Fluids.WATER, 200), MoltaFluidHandler.FluidAction.EXECUTE);
        tank.fill(new MoltaFluidStack(Fluids.WATER, 300), MoltaFluidHandler.FluidAction.EXECUTE);
        assertEquals(1, tank.notifications, "multiple mutations inside tx must defer notifications");
        tank.onFinalCommit();
        assertEquals(1500, tank.getFluidAmount());
        assertEquals(2, tank.notifications, "onFinalCommit must flush exactly one notification");
        assertNotEquals(null, committed);
    }

    @Test
    void compositeFillOnlyAndMultiTankSnapshotsRestoreAllTanksSilently() {
        CountingTank steam = new CountingTank(4000);
        CountingTank inA = new CountingTank(4000);
        CountingTank inB = new CountingTank(4000);
        CountingTank out = new CountingTank(4000);
        out.fill(new MoltaFluidStack(Fluids.LAVA, 600), MoltaFluidHandler.FluidAction.EXECUTE);
        out.notifications = 0;

        MoltaFluidHandler composite = new MoltaFluidHandler() {
            @Override public int getTanks() { return 4; }
            @Override public MoltaFluidStack getFluidInTank(int t) {
                return switch (t) {
                    case 0 -> steam.getFluid();
                    case 1 -> inA.getFluid();
                    case 2 -> inB.getFluid();
                    default -> out.getFluid();
                };
            }
            @Override public int getTankCapacity(int t) { return 4000; }
            @Override public boolean isFluidValid(int t, MoltaFluidStack s) { return t < 3; }
            @Override public int fill(MoltaFluidStack r, FluidAction a) { return steam.fill(r, a); }
            @Override public MoltaFluidStack drain(MoltaFluidStack r, FluidAction a) { return out.drain(r, a); }
            @Override public MoltaFluidStack drain(int m, FluidAction a) { return out.drain(m, a); }
            @Override public Object captureSnapshot() { return MoltaFluidSnapshots.capture(steam, inA, inB, out); }
            @Override public void restoreSnapshot(Object s) { MoltaFluidSnapshots.restore(s, steam, inA, inB, out); }
            @Override public void onFinalCommit() { MoltaFluidSnapshots.commit(steam, inA, inB, out); }
        };

        // Abort rolls back both fill-only tank and drain-only tank with 0 notifications.
        Object snap = composite.captureSnapshot();
        assertEquals(500, composite.fill(new MoltaFluidStack(Fluids.WATER, 500), MoltaFluidHandler.FluidAction.EXECUTE));
        assertEquals(250, composite.drain(250, MoltaFluidHandler.FluidAction.EXECUTE).getAmount());
        assertEquals(500, steam.getFluidAmount());
        assertEquals(350, out.getFluidAmount());
        assertEquals(0, steam.notifications);
        assertEquals(0, out.notifications);

        composite.restoreSnapshot(snap);
        assertEquals(0, steam.getFluidAmount());
        assertEquals(600, out.getFluidAmount());
        assertEquals(0, steam.notifications);
        assertEquals(0, inA.notifications);
        assertEquals(0, inB.notifications);
        assertEquals(0, out.notifications);

        // Commit notifies only mutated tanks, once each.
        composite.captureSnapshot();
        composite.fill(new MoltaFluidStack(Fluids.WATER, 400), MoltaFluidHandler.FluidAction.EXECUTE);
        composite.onFinalCommit();
        assertEquals(400, steam.getFluidAmount());
        assertEquals(1, steam.notifications);
        assertEquals(0, out.notifications);
    }

    // ------------------------------------------------------------------
    // 3. Shared SteamSegment pool & flow counters
    // ------------------------------------------------------------------

    @Test
    void steamSegmentSnapshotRestoresPoolFluidLockFlowCountersAndDirtyFlag() {
        SteamSegment segment = new SteamSegment();
        segment.addMember(new BlockPos(0, 64, 0), 1000);
        segment.addMember(new BlockPos(1, 64, 0), 1000);
        segment.clearDirty();

        // Case A: fill empty pool -> abort restores empty/unlocked/clean pool.
        SteamSegment.Snapshot emptySnap = segment.captureSnapshot();
        int filled = segment.fill(new MoltaFluidStack(Fluids.WATER, 600), MoltaFluidHandler.FluidAction.EXECUTE, 800);
        assertEquals(600, filled);
        assertTrue(segment.isDirty());
        assertTrue(segment.isCompressibleSteam());
        assertEquals(600L, segment.amountMb());

        segment.restoreSnapshot(emptySnap);
        assertEquals(0L, segment.amountMb());
        assertTrue(segment.getFluidTemplate().isEmpty());
        assertFalse(segment.isCompressibleSteam());
        assertFalse(segment.isSuperheated());
        assertFalse(segment.isDirty());

        // Case B: drain + demand flow counter -> abort restores exact amount, tickDemandMb & dirty=false.
        segment.fill(new MoltaFluidStack(Fluids.WATER, 1000), MoltaFluidHandler.FluidAction.EXECUTE, 1000);
        segment.clearDirty();
        SteamSegment.Snapshot fullSnap = segment.captureSnapshot();

        MoltaFluidStack drained = segment.drain(1000, MoltaFluidHandler.FluidAction.EXECUTE, 1000);
        assertEquals(1000, drained.getAmount());
        segment.recordDemandFlow(drained.getAmount());
        assertEquals(0L, segment.amountMb());
        assertTrue(segment.getFluidTemplate().isEmpty(), "draining to 0 clears fluid lock");
        assertEquals(1000L, segment.tickDemandMb());
        assertTrue(segment.isDirty());

        segment.restoreSnapshot(fullSnap);
        assertEquals(1000L, segment.amountMb());
        assertEquals(Fluids.WATER, segment.getFluidTemplate().getFluid());
        assertTrue(segment.isCompressibleSteam());
        assertEquals(0L, segment.tickDemandMb());
        assertFalse(segment.isDirty());
    }

    // ------------------------------------------------------------------
    // 4. SteamBucketHandler item container rollback
    // ------------------------------------------------------------------

    @Test
    void steamBucketHandlerRollbackRestoresContainerAndFluid() {
        ItemStack initial = new ItemStack(Items.WATER_BUCKET);
        SteamBucketHandler handler = new SteamBucketHandler(initial, () -> Fluids.WATER, Items.WATER_BUCKET);
        assertEquals(1000, handler.getFluidInTank(0).getAmount());

        Object snap = handler.captureSnapshot();
        MoltaFluidStack drained = handler.drain(1000, MoltaFluidHandler.FluidAction.EXECUTE);
        assertEquals(1000, drained.getAmount());
        assertTrue(handler.getContainer().is(Items.BUCKET));
        assertTrue(handler.getFluidInTank(0).isEmpty());

        handler.restoreSnapshot(snap);
        assertTrue(handler.getContainer().is(Items.WATER_BUCKET), "bucket container must be restored on abort");
        assertEquals(1000, handler.getFluidInTank(0).getAmount(), "bucket fluid must be restored on abort");
    }

    // ------------------------------------------------------------------
    // 5. Real BlockEntity handlers: rollback + zero-setChanged on abort
    // ------------------------------------------------------------------

    @Test
    void castIronTankHandlerRollbackRestoresMainAndOverflowSilently() throws Exception {
        AtomicInteger changedCalls = new AtomicInteger();
        CastIronTankBlockEntity be = new CastIronTankBlockEntity(BlockPos.ZERO, Blocks.FURNACE.defaultBlockState()) {
            @Override
            public void setChanged() {
                changedCalls.incrementAndGet();
            }
        };
        MoltaFluidHandler handler = be.getFluidHandler();

        // Seed main + overflow directly so both paths are exercised.
        Field fluidField = CastIronTankBlockEntity.class.getDeclaredField("fluid");
        Field overflowField = CastIronTankBlockEntity.class.getDeclaredField("overflow");
        fluidField.setAccessible(true);
        overflowField.setAccessible(true);
        fluidField.set(be, new MoltaFluidStack(Fluids.WATER, 2000));
        overflowField.set(be, new MoltaFluidStack(Fluids.WATER, 500));

        // Abort after fill + drain across overflow & main.
        Object snap = handler.captureSnapshot();
        assertEquals(500, handler.fill(new MoltaFluidStack(Fluids.WATER, 500), MoltaFluidHandler.FluidAction.EXECUTE));
        assertEquals(800, handler.drain(800, MoltaFluidHandler.FluidAction.EXECUTE).getAmount());
        assertEquals(0, changedCalls.get(), "no setChanged during open transaction");

        handler.restoreSnapshot(snap);
        assertEquals(2000, ((MoltaFluidStack) fluidField.get(be)).getAmount());
        assertEquals(500, ((MoltaFluidStack) overflowField.get(be)).getAmount());
        assertEquals(0, changedCalls.get(), "no setChanged on abort");

        // Commit flushes exactly once.
        handler.captureSnapshot();
        assertEquals(400, handler.fill(new MoltaFluidStack(Fluids.WATER, 400), MoltaFluidHandler.FluidAction.EXECUTE));
        assertEquals(0, changedCalls.get());
        handler.onFinalCommit();
        assertEquals(2400, ((MoltaFluidStack) fluidField.get(be)).getAmount());
        assertEquals(1, changedCalls.get(), "commit must flush setChanged once");
    }

    @Test
    void steamBreakerFillOnlyHandlerRollbackRestoresTankWithZeroNotifications() {
        AtomicInteger changedCalls = new AtomicInteger();
        SteamBreakerBlockEntity be = new SteamBreakerBlockEntity(BlockPos.ZERO, Blocks.FURNACE.defaultBlockState()) {
            @Override
            public void setChanged() {
                changedCalls.incrementAndGet();
            }
        };
        MoltaFluidHandler handler = be.externalFluidHandler();

        Object snap = handler.captureSnapshot();
        int filled = handler.fill(new MoltaFluidStack(Fluids.WATER, 600), MoltaFluidHandler.FluidAction.EXECUTE);
        assertEquals(600, filled);
        assertTrue(handler.drain(600, MoltaFluidHandler.FluidAction.EXECUTE).isEmpty(), "handler must stay fill-only");
        assertEquals(600, handler.getFluidInTank(0).getAmount());
        assertEquals(0, changedCalls.get(), "fill inside tx must defer setChanged");

        handler.restoreSnapshot(snap);
        assertEquals(0, handler.getFluidInTank(0).getAmount(), "fill-only handler must roll back cleanly");
        assertEquals(0, changedCalls.get(), "abort must fire 0 notifications");

        handler.captureSnapshot();
        handler.fill(new MoltaFluidStack(Fluids.WATER, 300), MoltaFluidHandler.FluidAction.EXECUTE);
        handler.onFinalCommit();
        assertEquals(300, handler.getFluidInTank(0).getAmount());
        assertEquals(1, changedCalls.get(), "commit must flush setChanged once");
    }

    @Test
    void steamBoilerCombinedHandlerRollbackRestoresBothTanksSilently() {
        AtomicInteger changedCalls = new AtomicInteger();
        SteamBoilerBlockEntity be = new SteamBoilerBlockEntity(BlockPos.ZERO, Blocks.FURNACE.defaultBlockState()) {
            @Override
            public void setChanged() {
                changedCalls.incrementAndGet();
            }
        };
        be.getSteamTank().fill(new MoltaFluidStack(Fluids.WATER, 800), MoltaFluidHandler.FluidAction.EXECUTE);
        changedCalls.set(0);
        MoltaFluidHandler handler = be.externalHandler();

        Object snap = handler.captureSnapshot();
        assertEquals(500, handler.fill(new MoltaFluidStack(Fluids.WATER, 500), MoltaFluidHandler.FluidAction.EXECUTE));
        assertEquals(300, handler.drain(300, MoltaFluidHandler.FluidAction.EXECUTE).getAmount());
        assertEquals(0, changedCalls.get());

        handler.restoreSnapshot(snap);
        assertEquals(0, be.getWaterTank().getFluidAmount());
        assertEquals(800, be.getSteamTank().getFluidAmount());
        assertEquals(0, changedCalls.get());

        handler.captureSnapshot();
        assertEquals(200, handler.fill(new MoltaFluidStack(Fluids.WATER, 200), MoltaFluidHandler.FluidAction.EXECUTE));
        handler.onFinalCommit();
        assertEquals(200, be.getWaterTank().getFluidAmount());
        assertEquals(800, be.getSteamTank().getFluidAmount());
    }

    @Test
    void pressureDrumHandlerRollbackRestoresTankAndSuppressesNotifications() {
        AtomicInteger changedCalls = new AtomicInteger();
        PressureDrumBlockEntity be = new PressureDrumBlockEntity(BlockPos.ZERO, Blocks.FURNACE.defaultBlockState()) {
            @Override
            public void setChanged() {
                changedCalls.incrementAndGet();
            }
        };
        MoltaFluidHandler handler = be.handler(null);

        Object snap = handler.captureSnapshot();
        int filled = handler.fill(new MoltaFluidStack(Fluids.WATER, 400), MoltaFluidHandler.FluidAction.EXECUTE);
        assertEquals(400, filled);
        assertEquals(400, handler.getFluidInTank(0).getAmount());
        assertEquals(0, changedCalls.get());

        handler.restoreSnapshot(snap);
        assertEquals(0, handler.getFluidInTank(0).getAmount());
        assertEquals(0, changedCalls.get());

        handler.captureSnapshot();
        handler.fill(new MoltaFluidStack(Fluids.WATER, 250), MoltaFluidHandler.FluidAction.EXECUTE);
        handler.onFinalCommit();
        assertEquals(250, handler.getFluidInTank(0).getAmount());
        assertTrue(changedCalls.get() >= 1);
    }

    @Test
    void fluidPipeHandlerRollbackRestoresTankAndVisualFlowSilently() throws Exception {
        AtomicInteger changedCalls = new AtomicInteger();
        FluidPipeBlockEntity be = new FluidPipeBlockEntity(BlockPos.ZERO, Blocks.FURNACE.defaultBlockState()) {
            @Override
            public void setChanged() {
                changedCalls.incrementAndGet();
            }
        };
        MoltaFluidHandler handler = be.handler(null);
        Field visualTicksField = FluidPipeBlockEntity.class.getDeclaredField("visualFlowTicks");
        visualTicksField.setAccessible(true);

        Object snap = handler.captureSnapshot();
        int filled = handler.fill(new MoltaFluidStack(Fluids.WATER, 200), MoltaFluidHandler.FluidAction.EXECUTE);
        assertEquals(200, filled);
        assertTrue((int) visualTicksField.get(be) > 0, "fill records visual flow ticks");
        assertEquals(0, changedCalls.get());

        handler.restoreSnapshot(snap);
        assertEquals(0, handler.getFluidInTank(0).getAmount());
        assertEquals(0, (int) visualTicksField.get(be), "visual flow ticks must roll back on abort");
        assertEquals(0, changedCalls.get());
    }

    @Test
    void waterIntakeDrainOnlyHandlerRollbackRestoresTankSilently() {
        AtomicInteger changedCalls = new AtomicInteger();
        WaterIntakeBlockEntity be = new WaterIntakeBlockEntity(BlockPos.ZERO, Blocks.FURNACE.defaultBlockState()) {
            @Override
            public void setChanged() {
                changedCalls.incrementAndGet();
            }
        };
        be.getTank().fill(new MoltaFluidStack(Fluids.WATER, 1000), MoltaFluidHandler.FluidAction.EXECUTE);
        changedCalls.set(0);
        MoltaFluidHandler handler = be.externalHandler();

        Object snap = handler.captureSnapshot();
        assertEquals(400, handler.drain(400, MoltaFluidHandler.FluidAction.EXECUTE).getAmount());
        assertEquals(600, be.getTank().getFluidAmount());
        assertEquals(0, changedCalls.get());

        handler.restoreSnapshot(snap);
        assertEquals(1000, be.getTank().getFluidAmount());
        assertEquals(0, changedCalls.get());
    }

    @Test
    void moltenSpoutAndTroughHandlersRollbackSilently() {
        AtomicInteger spoutChanged = new AtomicInteger();
        MoltenSpoutBlockEntity spout = new MoltenSpoutBlockEntity(BlockPos.ZERO, Blocks.FURNACE.defaultBlockState()) {
            @Override
            public void setChanged() {
                spoutChanged.incrementAndGet();
            }
        };
        MoltaFluidHandler spoutHandler = spout.externalHandler(Direction.UP);
        Object spoutSnap = spoutHandler.captureSnapshot();
        assertEquals(250, spoutHandler.fill(new MoltaFluidStack(Fluids.LAVA, 250), MoltaFluidHandler.FluidAction.EXECUTE));
        assertEquals(0, spoutChanged.get());
        spoutHandler.restoreSnapshot(spoutSnap);
        assertEquals(0, spoutHandler.getFluidInTank(0).getAmount());
        assertEquals(0, spoutChanged.get());

        AtomicInteger troughChanged = new AtomicInteger();
        MoltenTroughBlockEntity trough = new MoltenTroughBlockEntity(BlockPos.ZERO, Blocks.FURNACE.defaultBlockState()) {
            @Override
            public void setChanged() {
                troughChanged.incrementAndGet();
            }
        };
        MoltaFluidHandler troughHandler = trough.externalHandler(Direction.UP);
        Object troughSnap = troughHandler.captureSnapshot();
        assertEquals(250, troughHandler.fill(new MoltaFluidStack(Fluids.LAVA, 250), MoltaFluidHandler.FluidAction.EXECUTE));
        assertEquals(0, troughChanged.get());
        troughHandler.restoreSnapshot(troughSnap);
        assertEquals(0, troughHandler.getFluidInTank(0).getAmount());
        assertEquals(0, troughChanged.get());
    }

    @Test
    void pressureRegulatorHandlerRestoresRemainingTickBudgetOnAbort() throws Exception {
        PressureRegulatorBlockEntity be = new PressureRegulatorBlockEntity(BlockPos.ZERO, Blocks.FURNACE.defaultBlockState());
        Field budgetField = PressureRegulatorBlockEntity.class.getDeclaredField("remainingTickBudget");
        budgetField.setAccessible(true);
        budgetField.setInt(be, 500);

        MoltaFluidHandler handler = be.handler(null);
        Object snap = handler.captureSnapshot();
        budgetField.setInt(be, 100);
        handler.restoreSnapshot(snap);
        assertEquals(500, budgetField.getInt(be), "remainingTickBudget must be restored on abort");
    }

    @Test
    void steamDigesterCombinedHandlerRollbackRestoresAllThreeTanksSilently() {
        AtomicInteger changedCalls = new AtomicInteger();
        SteamDigesterBlockEntity be = new SteamDigesterBlockEntity(BlockPos.ZERO, Blocks.FURNACE.defaultBlockState()) {
            @Override
            public void setChanged() {
                changedCalls.incrementAndGet();
            }

            @Override
            protected boolean isSteamTankFluid(MoltaFluidStack stack) {
                return !stack.isEmpty() && stack.getFluid() == Fluids.LAVA;
            }
        };
        be.getOutputTank().fill(new MoltaFluidStack(Fluids.WATER, 400), MoltaFluidHandler.FluidAction.EXECUTE);
        changedCalls.set(0);
        MoltaFluidHandler handler = be.externalFluidHandler();
        assertEquals(3, handler.getTanks());

        Object snap = handler.captureSnapshot();
        assertEquals(300, handler.fill(new MoltaFluidStack(Fluids.LAVA, 300),
                MoltaFluidHandler.FluidAction.EXECUTE));
        assertEquals(200, handler.fill(new MoltaFluidStack(Fluids.WATER, 200),
                MoltaFluidHandler.FluidAction.EXECUTE));
        assertEquals(150, handler.drain(150, MoltaFluidHandler.FluidAction.EXECUTE).getAmount());
        assertEquals(0, changedCalls.get(), "mutations inside open tx must defer setChanged");

        handler.restoreSnapshot(snap);
        assertEquals(0, be.getSteamTank().getFluidAmount());
        assertEquals(0, be.getInputFluidTank().getFluidAmount());
        assertEquals(400, be.getOutputTank().getFluidAmount());
        assertEquals(0, changedCalls.get(), "abort must fire 0 setChanged notifications");

        handler.captureSnapshot();
        assertEquals(250, handler.fill(new MoltaFluidStack(Fluids.WATER, 250),
                MoltaFluidHandler.FluidAction.EXECUTE));
        assertEquals(0, changedCalls.get(), "commit must defer setChanged until onFinalCommit");
        handler.onFinalCommit();
        assertEquals(250, be.getInputFluidTank().getFluidAmount());
        assertTrue(changedCalls.get() >= 1, "onFinalCommit must flush deferred notifications");
    }
}
