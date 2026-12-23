package com.kuronami.molta.network;

import com.kuronami.molta.entity.SteamBuggyEntity;
import com.kuronami.molta.item.DwarvenGogglesItem;
import com.kuronami.molta.item.SteamGearServer;
import com.kuronami.molta.logic.SteamDiagnosticsLogic;
import com.kuronami.molta.logic.SteamPressureLogic;
import com.kuronami.molta.logic.SteamPressureNetworkLogic;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.network.ModNetworking.BuggyBoostInputPayload;
import com.kuronami.molta.network.ModNetworking.GogglesTelemetryPayload;
import com.kuronami.molta.network.ModNetworking.HoverInputPayload;
import com.kuronami.molta.network.ModNetworking.RequestGogglesTelemetryPayload;
import com.kuronami.molta.network.ModNetworking.SonarHighlightPayload;
import com.kuronami.molta.network.ModNetworking.TubeTransitPayload;
import com.kuronami.molta.network.steam.SteamNetworkManager;
import com.kuronami.molta.network.steam.SteamSegment;
import com.kuronami.molta.platform.MoltaPlatform;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.block.CopperValveBlock;
import com.kuronami.molta.registry.block.MachinePartBlock;
import com.kuronami.molta.registry.blockentity.AbstractSteamProcessingBlockEntity;
import com.kuronami.molta.registry.blockentity.CastIronTankBlockEntity;
import com.kuronami.molta.registry.blockentity.CopperValveBlockEntity;
import com.kuronami.molta.registry.blockentity.FluidPipeBlockEntity;
import com.kuronami.molta.registry.blockentity.HighPressureBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.HighPressureBoilerVentBlockEntity;
import com.kuronami.molta.registry.blockentity.MagmaBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.MagmaCoreBlockEntity;
import com.kuronami.molta.registry.blockentity.PressureDrumBlockEntity;
import com.kuronami.molta.registry.blockentity.PressureGaugeBlockEntity;
import com.kuronami.molta.registry.blockentity.PressureRegulatorBlockEntity;
import com.kuronami.molta.registry.blockentity.SafetyReliefValveBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamChargingStandBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamCrafterBlockEntity;
import com.kuronami.molta.registry.blockentity.SubterraneanBoreBlockEntity;
import com.kuronami.molta.registry.blockentity.WasteHeatBoilerBlockEntity;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaTransfer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Loader-neutral packet handlers for all 12 Molta network payloads.
 *
 * <p>C2S handlers take vanilla {@link ServerPlayer} instances and assume they
 * are invoked on the server main thread (dispatched by the loader's network
 * adapter). S2C handlers guard with {@link MoltaPlatform#isClientSideEnvironment}
 * and delegate to client-only classes inside an isolated nested holder so
 * dedicated servers never load client classes.</p>
 */
public final class MoltaPacketHandlers {

    /** Per-player telemetry request ticks (weak keys released on logout); server-thread only. */
    private static final Map<ServerPlayer, Long> LAST_TELEMETRY_REQUEST_TICK = new WeakHashMap<>();

    private MoltaPacketHandlers() {
    }

    // ---- C2S (server-thread) handlers ----

    public static void handleToggleGoggles(ServerPlayer player) {
        if (player == null) {
            return;
        }
        SteamGearServer.toggleGoggles(player);
    }

    public static void handleSteamDash(ServerPlayer player) {
        if (player == null) {
            return;
        }
        SteamGearServer.steamDash(player);
    }

    public static void handleHoverInput(HoverInputPayload payload, ServerPlayer player) {
        if (player == null || payload == null) {
            return;
        }
        SteamGearServer.setHoverInput(player.getUUID(), payload.jumping(), payload.sneaking());
    }

    public static void handleRequestGogglesTelemetry(RequestGogglesTelemetryPayload payload, ServerPlayer player) {
        if (player == null || payload == null || !wearingGoggles(player)) {
            return;
        }
        long now = player.level().getGameTime();
        Long last = LAST_TELEMETRY_REQUEST_TICK.get(player);
        if (last != null && now - last < 4L) {
            return;
        }
        LAST_TELEMETRY_REQUEST_TICK.put(player, now);
        GogglesTelemetryPayload telemetry = buildTelemetry(player, payload.pos());
        if (telemetry != null) {
            MoltaPlatform.get().network().sendToPlayer(player, telemetry);
        }
    }

    public static void handleBuggyHorn(ServerPlayer player) {
        if (player == null) {
            return;
        }
        if (player.getVehicle() instanceof SteamBuggyEntity buggy
                && buggy.getControllingPassenger() == player) {
            buggy.soundHorn();
        }
    }

    public static void handleBuggyBoostInput(BuggyBoostInputPayload payload, ServerPlayer player) {
        if (player == null || payload == null) {
            return;
        }
        if (player.getVehicle() instanceof SteamBuggyEntity buggy
                && buggy.getControllingPassenger() == player) {
            buggy.setBoostInput(payload.boosting());
        }
    }

    public static void handleBuggyToggleDrill(ServerPlayer player) {
        if (player == null) {
            return;
        }
        if (player.getVehicle() instanceof SteamBuggyEntity buggy
                && buggy.getControllingPassenger() == player) {
            buggy.toggleDrill(player);
        }
    }

    // ---- S2C (client-thread) handlers ----

    public static void handleSonarHighlight(SonarHighlightPayload payload) {
        if (payload == null || !MoltaPlatform.get().isClientSideEnvironment()) {
            return;
        }
        ClientDispatch.sonarHighlight(payload);
    }

    public static void handleGogglesTelemetry(GogglesTelemetryPayload payload) {
        if (payload == null || !MoltaPlatform.get().isClientSideEnvironment()) {
            return;
        }
        ClientDispatch.gogglesTelemetry(payload);
    }

    public static void handleTubeTransit(TubeTransitPayload payload) {
        if (payload == null || !MoltaPlatform.get().isClientSideEnvironment()) {
            return;
        }
        ClientDispatch.tubeTransit(payload);
    }

    public static void handleGrappleLine(GrappleLinePayload payload) {
        if (payload == null || !MoltaPlatform.get().isClientSideEnvironment()) {
            return;
        }
        ClientDispatch.grappleLine(payload);
    }

    public static void handleCameraShake(CameraShakePayload payload) {
        if (payload == null || !MoltaPlatform.get().isClientSideEnvironment()) {
            return;
        }
        ClientDispatch.cameraShake(payload);
    }

    private static final class ClientDispatch {
        private static void sonarHighlight(SonarHighlightPayload payload) {
            com.kuronami.molta.client.SonarHighlightClient.accept(
                    payload.positions(), payload.durationTicks());
        }

        private static void gogglesTelemetry(GogglesTelemetryPayload payload) {
            com.kuronami.molta.client.DwarvenGogglesHud.accept(payload);
        }

        private static void tubeTransit(TubeTransitPayload payload) {
            com.kuronami.molta.client.PneumaticTubeClientTracker.accept(
                    payload.startPos(), payload.dirSteps(), payload.itemId());
        }

        private static void grappleLine(GrappleLinePayload payload) {
            com.kuronami.molta.client.GrappleChainClientRenderer.accept(
                    payload.playerEntityId(),
                    payload.startX(), payload.startY(), payload.startZ(),
                    payload.targetX(), payload.targetY(), payload.targetZ(),
                    payload.highPressure(), payload.durationTicks());
        }

        private static void cameraShake(CameraShakePayload payload) {
            com.kuronami.molta.client.MoltaCameraShakeClient.accept(
                    payload.strength(), payload.durationTicks());
        }
    }

    // ---- Telemetry snapshot builder ----

    private static boolean wearingGoggles(ServerPlayer player) {
        ItemStack head = player.getItemBySlot(EquipmentSlot.HEAD);
        return head != null && head.getItem() instanceof DwarvenGogglesItem;
    }

    /** Builds the telemetry snapshot for {@code requested}, or {@code null} when out of range / unsupported. */
    @Nullable
    public static GogglesTelemetryPayload buildTelemetry(ServerPlayer player, BlockPos requested) {
        if (!(player.level() instanceof ServerLevel level) || requested == null) {
            return null;
        }
        if (!level.isLoaded(requested)) {
            return null;
        }
        double distSqr = Vec3.atCenterOf(requested).distanceToSqr(player.position());
        if (distSqr > 100.0D) {
            return null;
        }
        BlockPos resolved = requested;
        BlockState state = level.getBlockState(requested);
        if (state.getBlock() instanceof MachinePartBlock) {
            resolved = MachineFootprint.masterPos(requested, state);
            if (!level.isLoaded(resolved)) {
                return null;
            }
        }
        BlockEntity be = level.getBlockEntity(resolved);
        if (be instanceof CastIronTankBlockEntity tank) {
            BlockPos controllerPos = tank.getControllerPos();
            if (!level.isLoaded(controllerPos)) {
                return null;
            }
            resolved = controllerPos;
            be = level.getBlockEntity(resolved);
            if (!(be instanceof CastIronTankBlockEntity)) {
                return null;
            }
        }
        if (be instanceof HighPressureBoilerVentBlockEntity vent) {
            HighPressureBoilerBlockEntity boiler = vent.controller();
            if (boiler == null) {
                boiler = findBoilerNear(level, resolved);
            }
            if (boiler == null) {
                return null;
            }
            resolved = boiler.getBlockPos();
            be = boiler;
        }
        return telemetryOf(level, resolved, requested, be);
    }

    @Nullable
    private static HighPressureBoilerBlockEntity findBoilerNear(ServerLevel level, BlockPos ventPos) {
        HighPressureBoilerBlockEntity best = null;
        int bestDist = Integer.MAX_VALUE;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = -4; dy <= 4; dy++) {
                for (int dz = -2; dz <= 2; dz++) {
                    BlockPos candidate = ventPos.offset(dx, dy, dz);
                    if (level.isLoaded(candidate)
                            && level.getBlockEntity(candidate) instanceof HighPressureBoilerBlockEntity boiler) {
                        int dist = Math.abs(dx) + Math.abs(dy) + Math.abs(dz);
                        if (dist < bestDist) {
                            bestDist = dist;
                            best = boiler;
                        }
                    }
                }
            }
        }
        return best;
    }

    @Nullable
    private static GogglesTelemetryPayload telemetryOf(ServerLevel level, BlockPos pos,
            BlockPos requestedPos, @Nullable BlockEntity be) {
        if (be instanceof AbstractSteamProcessingBlockEntity machine) {
            int profile = switch (machine.pressureProfile()) {
                case HEAVY -> 1;
                case PRECISION -> 2;
            };
            int drillLevel = machine instanceof SubterraneanBoreBlockEntity bore ? bore.getDrillTierLevel() : 0;
            boolean bedrockBand = machine instanceof SubterraneanBoreBlockEntity bore && bore.isBedrockBand();
            SteamSegment segment = machine.adjacentPoolSegment();
            double regulatorCap = machine.resolveRegulatorCapBar();
            if (segment != null) {
                double bar = segment.pressureBar();
                boolean superheated = segment.isSuperheated();
                int amount = (int) Math.min(segment.amountMb(), Integer.MAX_VALUE);
                var diag = SteamDiagnosticsLogic.classifyMachine(amount, bar,
                        SteamPressureLogic.STARVED_BAR, regulatorCap, segment.isOverpressured(),
                        segment.hasReliefValve(level), machine.isOutputFull(), machine.isActive());
                return new GogglesTelemetryPayload(pos, requestedPos, (float) bar,
                        (float) regulatorCap,
                        SteamPressureLogic.classify(bar, machine.pressureProfile(), superheated).ordinal(),
                        profile, amount,
                        (int) Math.min(segment.ratedVolumeMb(), Integer.MAX_VALUE),
                        superheated, drillLevel, bedrockBand, 0, 0, 0, 0, 0,
                        (byte) -1, (byte) diag.code().ordinal(), diag.param(), (byte) 0);
            }
            double bar = machine.currentPressureBar();
            boolean superheated = machine.isSuperheatedSteam();
            boolean overpressured = SteamPressureLogic.classify(bar, machine.pressureProfile(), superheated)
                    == SteamPressureLogic.Band.OVERPRESSURE;
            var diag = SteamDiagnosticsLogic.classifyMachine(machine.getSteamAmount(), bar,
                    SteamPressureLogic.STARVED_BAR, regulatorCap, overpressured, false,
                    machine.isOutputFull(), machine.isActive());
            return new GogglesTelemetryPayload(pos, requestedPos, (float) bar,
                    (float) regulatorCap,
                    machine.currentPressureBand().ordinal(), profile,
                    machine.getSteamAmount(), machine.getSteamCapacityMb(),
                    superheated, drillLevel, bedrockBand, 0, 0, 0, 0, 0,
                    (byte) -1, (byte) diag.code().ordinal(), diag.param(), (byte) 0);
        }
        if (be instanceof SteamBoilerBlockEntity boiler) {
            return simple(pos, requestedPos, boiler.getSteamAmount(), SteamBoilerBlockEntity.STEAM_CAPACITY_MB, false);
        }
        if (be instanceof MagmaBoilerBlockEntity boiler) {
            return simple(pos, requestedPos, boiler.getSteamAmount(), MagmaBoilerBlockEntity.STEAM_CAPACITY_MB, false);
        }
        if (be instanceof WasteHeatBoilerBlockEntity boiler) {
            return simple(pos, requestedPos, boiler.getSteamAmount(), WasteHeatBoilerBlockEntity.STEAM_CAPACITY_MB, false);
        }
        if (be instanceof HighPressureBoilerBlockEntity boiler) {
            return simple(pos, requestedPos, boiler.getSteamAmount(), HighPressureBoilerBlockEntity.STEAM_CAPACITY_MB,
                    boiler.isSuperheated());
        }
        if (be instanceof FluidPipeBlockEntity pipe) {
            SteamSegment segment = SteamNetworkManager.get(level).getSegment(level, pos);
            boolean openEnd = pipe.isVentingOpenEnd();
            byte flowDir = (byte) pipe.getFlowDirOrdinal();
            if (segment != null) {
                double bar = segment.pressureBar();
                boolean superheated = segment.isSuperheated();
                int amount = (int) Math.min(segment.amountMb(), Integer.MAX_VALUE);
                int rated = (int) Math.min(segment.ratedVolumeMb(), Integer.MAX_VALUE);
                boolean isSteam = segment.isCompressibleSteam() || segment.isSteamOrWasSteam()
                        || adjacentSteamNeighbor(level, pos);
                var diag = SteamDiagnosticsLogic.classifyPipe(isSteam,
                        amount, rated, bar, segment.isOverpressured(),
                        segment.hasReliefValve(level),
                        (int) Math.min(segment.effectiveSupplyMb(), Integer.MAX_VALUE),
                        (int) Math.min(segment.effectiveDemandMb(), Integer.MAX_VALUE), openEnd);
                return new GogglesTelemetryPayload(pos, requestedPos, (float) bar, 0.0F,
                        SteamPressureLogic.classify(bar, SteamPressureLogic.Profile.HEAVY, superheated).ordinal(),
                        0, amount, rated, superheated, 0, false, 0, 0, 0, 0, 0,
                        flowDir, (byte) diag.code().ordinal(), diag.param(), (byte) 0);
            }
            MoltaFluidStack fluid = pipe.getTank().getFluid();
            boolean superheated = !fluid.isEmpty()
                    && fluid.getFluid() == ModFluids.SUPERHEATED_STEAM.get();
            boolean steam = (!fluid.isEmpty() && PressureRegulatorBlockEntity.isSteamFluid(fluid))
                    || adjacentSteamNeighbor(level, pos);
            int amount = pipe.getFluidAmount();
            int capacity = FluidPipeBlockEntity.CAPACITY_MB;
            double bar = SteamPressureLogic.computeBar(amount, capacity, superheated, 0, 0.0);
            var diag = SteamDiagnosticsLogic.classifyPipe(steam, amount, capacity, bar,
                    false, false, 0, 0, openEnd);
            return new GogglesTelemetryPayload(pos, requestedPos, (float) bar, 0.0F,
                    SteamPressureLogic.classify(bar, SteamPressureLogic.Profile.HEAVY, superheated).ordinal(),
                    0, amount, capacity, superheated, 0, false, 0, 0, 0, 0, 0,
                    flowDir, (byte) diag.code().ordinal(), diag.param(), (byte) 0);
        }
        if (be instanceof CastIronTankBlockEntity tank) {
            var fluid = tank.getCombinedFluid();
            boolean superheated = !fluid.isEmpty()
                    && fluid.getFluid() == ModFluids.SUPERHEATED_STEAM.get();
            return simple(pos, requestedPos, fluid.getAmount(), tank.getCapacityMb(), superheated);
        }
        if (be instanceof PressureGaugeBlockEntity gauge) {
            double bar = gauge.getPressureBar();
            return new GogglesTelemetryPayload(pos, requestedPos, (float) bar, 0.0F,
                    SteamPressureLogic.classify(bar, SteamPressureLogic.Profile.HEAVY, false).ordinal(),
                    0, 0, 0, false, 0, false);
        }
        if (be instanceof PressureRegulatorBlockEntity regulator) {
            double bar = regulator.getCurrentBar();
            double target = regulator.getTargetBar();
            byte diagOrdinal = 0;
            float diagParam = 0.0F;
            if (target > 0.0 && bar >= target - 0.05) {
                diagOrdinal = (byte) SteamDiagnosticsLogic.DiagnosticCode.REGULATOR_CAPPED.ordinal();
                diagParam = (float) target;
            }
            return new GogglesTelemetryPayload(pos, requestedPos, (float) bar, (float) target,
                    SteamPressureLogic.classify(bar, SteamPressureLogic.Profile.HEAVY, false).ordinal(),
                    0, 0, 0, false, 0, false, 0, 0, 0, 0, 0,
                    (byte) -1, diagOrdinal, diagParam, (byte) 0);
        }
        if (be instanceof SteamChargingStandBlockEntity stand) {
            return simple(pos, requestedPos, stand.getSteamAmount(), SteamChargingStandBlockEntity.STEAM_CAPACITY_MB, false);
        }
        if (be instanceof MagmaCoreBlockEntity core) {
            boolean superheated = !core.getOutputTank().getFluid().isEmpty()
                    && core.getOutputTank().getFluid().getFluid() == ModFluids.SUPERHEATED_STEAM.get();
            double bar = SteamPressureLogic.computeBar(core.getOutputAmount(),
                    MagmaCoreBlockEntity.OUTPUT_CAPACITY_MB, superheated, 0, 0.0);
            return new GogglesTelemetryPayload(pos, requestedPos, (float) bar, 0.0F,
                    SteamPressureLogic.classify(bar, SteamPressureLogic.Profile.HEAVY, superheated).ordinal(),
                    0, core.getOutputAmount(), MagmaCoreBlockEntity.OUTPUT_CAPACITY_MB, superheated,
                    0, false, core.getMaxTempK(), core.getScramCooldownTicks(),
                    core.getFuelAmount(), core.getCoolantAmount(), core.getWaterAmount());
        }
        if (be instanceof PressureDrumBlockEntity drum) {
            SteamSegment segment = drum.poolSegment();
            if (segment != null) {
                double bar = segment.pressureBar();
                boolean superheated = segment.isSuperheated();
                return new GogglesTelemetryPayload(pos, requestedPos, (float) bar, 0.0F,
                        SteamPressureLogic.classify(bar, SteamPressureLogic.Profile.HEAVY, superheated).ordinal(),
                        0,
                        (int) Math.min(segment.amountMb(), Integer.MAX_VALUE),
                        (int) Math.min(segment.ratedVolumeMb(), Integer.MAX_VALUE),
                        superheated, 0, false);
            }
            MoltaFluidStack saved = drum.getSavedPoolShare();
            boolean superheated = !saved.isEmpty()
                    && saved.getFluid() == ModFluids.SUPERHEATED_STEAM.get();
            return simple(pos, requestedPos, saved.getAmount(),
                    SteamPressureNetworkLogic.PRESSURE_DRUM_VOLUME_MB > Integer.MAX_VALUE
                            ? Integer.MAX_VALUE
                            : (int) SteamPressureNetworkLogic.PRESSURE_DRUM_VOLUME_MB,
                    superheated);
        }
        if (be instanceof CopperValveBlockEntity valve) {
            Direction facing = valve.getBlockState().getValue(CopperValveBlock.FACING);
            SteamSegment upstream = CopperValveBlockEntity.exactSegment(level,
                    pos.relative(facing.getOpposite()));
            SteamSegment downstream = CopperValveBlockEntity.exactSegment(level, pos.relative(facing));
            SteamSegment segment = upstream != null ? upstream : downstream;
            double bar = segment != null ? segment.pressureBar() : 0.0;
            boolean superheated = segment != null && segment.isSuperheated();
            int amount = segment != null ? (int) Math.min(segment.amountMb(), Integer.MAX_VALUE) : 0;
            int rated = segment != null ? (int) Math.min(segment.ratedVolumeMb(), Integer.MAX_VALUE) : 0;
            int stage = valve.getEffectiveStage();
            boolean oneWay = valve.isOneWay();
            var diag = SteamDiagnosticsLogic.classifyValve(valve.isOpen(), stage, oneWay,
                    valve.isReverseBlocked());
            byte flags = GogglesTelemetryPayload.valveFlags(stage, oneWay, facing);
            return new GogglesTelemetryPayload(pos, requestedPos, (float) bar, 0.0F,
                    SteamPressureLogic.classify(bar, SteamPressureLogic.Profile.HEAVY, superheated).ordinal(),
                    0, amount, rated, superheated, 0, false, 0, 0, 0, 0, 0,
                    (byte) valve.getLastFlowDirOrdinal(), (byte) diag.code().ordinal(), diag.param(), flags);
        }
        if (be instanceof SafetyReliefValveBlockEntity relief) {
            SteamSegment best = null;
            for (SteamSegment candidate : SteamNetworkManager.get(level).adjacentSegments(level, pos)) {
                if (candidate.amountMb() <= 0) {
                    continue;
                }
                if (best == null || candidate.pressureBar() > best.pressureBar()) {
                    best = candidate;
                }
            }
            double bar = best != null ? best.pressureBar() : 0.0;
            boolean superheated = best != null && best.isSuperheated();
            int amount = best != null ? (int) Math.min(best.amountMb(), Integer.MAX_VALUE) : 0;
            int rated = best != null ? (int) Math.min(best.ratedVolumeMb(), Integer.MAX_VALUE) : 0;
            var diag = SteamDiagnosticsLogic.classifyReliefValve(relief.isBleeding());
            return new GogglesTelemetryPayload(pos, requestedPos, (float) bar, 0.0F,
                    SteamPressureLogic.classify(bar, SteamPressureLogic.Profile.HEAVY, superheated).ordinal(),
                    0, amount, rated, superheated, 0, false, 0, 0, 0, 0, 0,
                    (byte) -1, (byte) diag.code().ordinal(), diag.param(), (byte) 0);
        }
        MoltaFluidHandler handler = fluidHandlerAt(level, pos);
        if (handler != null && handler.getTanks() > 0) {
            MoltaFluidStack fluid = handler.getFluidInTank(0);
            int capacity = handler.getTankCapacity(0);
            if (capacity > 0) {
                boolean steam = PressureRegulatorBlockEntity.isSteamFluid(fluid);
                boolean superheated = steam
                        && fluid.getFluid() == ModFluids.SUPERHEATED_STEAM.get();
                double bar = steam
                        ? SteamPressureLogic.computeBar(fluid.getAmount(), capacity, superheated, 0, 0.0)
                        : 0.0;
                return new GogglesTelemetryPayload(pos, requestedPos, (float) bar, 0.0F,
                        SteamPressureLogic.classify(bar, SteamPressureLogic.Profile.HEAVY, superheated).ordinal(),
                        0, fluid.getAmount(), capacity, superheated, 0, false);
            }
        }
        return null;
    }

    private static boolean adjacentSteamNeighbor(ServerLevel level, BlockPos pos) {
        for (Direction dir : Direction.values()) {
            BlockPos neighbor = pos.relative(dir);
            if (!level.isLoaded(neighbor)) {
                continue;
            }
            BlockState state = level.getBlockState(neighbor);
            if (state.getBlock() instanceof CopperValveBlock) {
                return true;
            }
            BlockPos probe = neighbor;
            if (state.getBlock() instanceof MachinePartBlock) {
                probe = MachineFootprint.masterPos(neighbor, state);
                if (!level.isLoaded(probe)) {
                    continue;
                }
            }
            BlockEntity be = level.getBlockEntity(probe);
            if (be instanceof SteamBoilerBlockEntity || be instanceof MagmaBoilerBlockEntity
                    || be instanceof WasteHeatBoilerBlockEntity || be instanceof HighPressureBoilerBlockEntity
                    || be instanceof HighPressureBoilerVentBlockEntity
                    || be instanceof AbstractSteamProcessingBlockEntity
                    || be instanceof SteamCrafterBlockEntity || be instanceof MagmaCoreBlockEntity) {
                return true;
            }
        }
        return false;
    }

    @Nullable
    private static MoltaFluidHandler fluidHandlerAt(ServerLevel level, BlockPos pos) {
        try {
            MoltaFluidHandler handler = MoltaTransfer.get().findBlockFluid(level, pos, null);
            if (handler != null) {
                return handler;
            }
        } catch (RuntimeException ignored) {
            // Fall through to sided lookups.
        }
        for (Direction dir : Direction.values()) {
            try {
                MoltaFluidHandler handler = MoltaTransfer.get().findBlockFluid(level, pos, dir);
                if (handler != null) {
                    return handler;
                }
            } catch (RuntimeException ignored) {
                // Keep trying the remaining sides.
            }
        }
        return null;
    }

    private static GogglesTelemetryPayload simple(BlockPos pos, BlockPos requestedPos, int steamMb,
            int capacityMb, boolean superheated) {
        double bar = SteamPressureLogic.computeBar(steamMb, capacityMb, superheated, 0, 0.0);
        return new GogglesTelemetryPayload(pos, requestedPos, (float) bar, 0.0F,
                SteamPressureLogic.classify(bar, SteamPressureLogic.Profile.HEAVY, superheated).ordinal(),
                0, steamMb, capacityMb, superheated, 0, false);
    }
}
