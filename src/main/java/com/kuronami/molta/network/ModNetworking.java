package com.kuronami.molta.network;

import com.kuronami.molta.Molta;
import com.kuronami.molta.entity.SteamBuggyEntity;
import com.kuronami.molta.item.DwarvenGogglesItem;
import com.kuronami.molta.logic.SteamPressureLogic;
import com.kuronami.molta.network.steam.SteamNetworkManager;
import com.kuronami.molta.network.steam.SteamSegment;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.block.MachinePartBlock;
import com.kuronami.molta.registry.blockentity.AbstractSteamProcessingBlockEntity;
import com.kuronami.molta.registry.blockentity.CastIronTankBlockEntity;
import com.kuronami.molta.registry.blockentity.FluidPipeBlockEntity;
import com.kuronami.molta.registry.blockentity.HighPressureBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.HighPressureBoilerVentBlockEntity;
import com.kuronami.molta.registry.blockentity.MagmaBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.MagmaCoreBlockEntity;
import com.kuronami.molta.registry.blockentity.PressureDrumBlockEntity;
import com.kuronami.molta.registry.blockentity.PressureGaugeBlockEntity;
import com.kuronami.molta.registry.blockentity.PressureRegulatorBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.SubterraneanBoreBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamChargingStandBlockEntity;
import com.kuronami.molta.registry.blockentity.WasteHeatBoilerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Gear payloads: the sonar highlight (server to client) and the goggles
 * toggle / greaves dash requests (client to server).
 */
@EventBusSubscriber(modid = Molta.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class ModNetworking {

    private ModNetworking() {
    }

    /** Ore positions (nearest first, max 256) to outline for a few seconds. */
    public record SonarHighlightPayload(List<BlockPos> positions, int durationTicks)
            implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<SonarHighlightPayload> TYPE =
                new CustomPacketPayload.Type<>(
                        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Molta.MODID, "sonar_highlight"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SonarHighlightPayload> STREAM_CODEC =
                StreamCodec.of(
                        (buf, payload) -> {
                            int count = Math.min(256, payload.positions().size());
                            buf.writeVarInt(count);
                            for (int i = 0; i < count; i++) {
                                BlockPos.STREAM_CODEC.encode(buf, payload.positions().get(i));
                            }
                            buf.writeVarInt(payload.durationTicks());
                        },
                        buf -> {
                            int count = Math.min(256, buf.readVarInt());
                            java.util.List<BlockPos> positions = new java.util.ArrayList<>(count);
                            for (int i = 0; i < count; i++) {
                                positions.add(BlockPos.STREAM_CODEC.decode(buf));
                            }
                            return new SonarHighlightPayload(List.copyOf(positions), buf.readVarInt());
                        });

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Client request to flip the goggles' night-vision toggle. */
    public record ToggleGogglesPayload() implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<ToggleGogglesPayload> TYPE =
                new CustomPacketPayload.Type<>(
                        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Molta.MODID, "toggle_goggles"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ToggleGogglesPayload> STREAM_CODEC =
                StreamCodec.unit(new ToggleGogglesPayload());

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Client request to dash horizontally (dwarven greaves). */
    public record SteamDashPayload() implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<SteamDashPayload> TYPE =
                new CustomPacketPayload.Type<>(
                        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Molta.MODID, "steam_dash"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SteamDashPayload> STREAM_CODEC =
                StreamCodec.unit(new SteamDashPayload());

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Per-player telemetry request ticks (weak keys released on logout); server-thread only. */
    private static final Map<ServerPlayer, Long> LAST_TELEMETRY_REQUEST_TICK = new WeakHashMap<>();

    /** Goggles HUD telemetry (server to client): pressure snapshot for one block. */
    /** Client mirror of the vanilla jump/sneak keys while flying the overpressure chestplate. */
    public record HoverInputPayload(boolean jumping, boolean sneaking) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<HoverInputPayload> TYPE =
                new CustomPacketPayload.Type<>(
                        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Molta.MODID, "hover_input"));
        public static final StreamCodec<RegistryFriendlyByteBuf, HoverInputPayload> STREAM_CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.BOOL, HoverInputPayload::jumping,
                        ByteBufCodecs.BOOL, HoverInputPayload::sneaking,
                        HoverInputPayload::new);

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record GogglesTelemetryPayload(BlockPos pos, BlockPos requestedPos, float bar, float capBar,
            int bandOrdinal, int profileOrdinal, int steamMb, int capacityMb, boolean superheated,
            int drillLevel, boolean bedrockBand, int temperatureK, int scramTicks,
            int fuelMb, int coolantMb, int waterMb) implements CustomPacketPayload {

        /** Plain machine snapshot without core-thermal extras. */
        public GogglesTelemetryPayload(BlockPos pos, BlockPos requestedPos, float bar, float capBar,
                int bandOrdinal, int profileOrdinal, int steamMb, int capacityMb, boolean superheated,
                int drillLevel, boolean bedrockBand) {
            this(pos, requestedPos, bar, capBar, bandOrdinal, profileOrdinal, steamMb, capacityMb,
                    superheated, drillLevel, bedrockBand, 0, 0, 0, 0, 0);
        }
        public static final CustomPacketPayload.Type<GogglesTelemetryPayload> TYPE =
                new CustomPacketPayload.Type<>(
                        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Molta.MODID, "goggles_telemetry"));
        public static final StreamCodec<RegistryFriendlyByteBuf, GogglesTelemetryPayload> STREAM_CODEC =
                StreamCodec.of(
                        (buf, payload) -> {
                            BlockPos.STREAM_CODEC.encode(buf, payload.pos());
                            BlockPos.STREAM_CODEC.encode(buf, payload.requestedPos());
                            buf.writeFloat(payload.bar());
                            buf.writeFloat(payload.capBar());
                            buf.writeVarInt(payload.bandOrdinal());
                            buf.writeVarInt(payload.profileOrdinal());
                            buf.writeVarInt(payload.steamMb());
                            buf.writeVarInt(payload.capacityMb());
                            buf.writeBoolean(payload.superheated());
                            buf.writeVarInt(payload.drillLevel());
                            buf.writeBoolean(payload.bedrockBand());
                            buf.writeVarInt(payload.temperatureK());
                            buf.writeVarInt(payload.scramTicks());
                            buf.writeVarInt(payload.fuelMb());
                            buf.writeVarInt(payload.coolantMb());
                            buf.writeVarInt(payload.waterMb());
                        },
                        buf -> new GogglesTelemetryPayload(
                                BlockPos.STREAM_CODEC.decode(buf),
                                BlockPos.STREAM_CODEC.decode(buf),
                                buf.readFloat(),
                                buf.readFloat(),
                                buf.readVarInt(),
                                buf.readVarInt(),
                                buf.readVarInt(),
                                buf.readVarInt(),
                                buf.readBoolean(),
                                buf.readVarInt(),
                                buf.readBoolean(),
                                buf.readVarInt(),
                                buf.readVarInt(),
                                buf.readVarInt(),
                                buf.readVarInt(),
                                buf.readVarInt()));

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Client request for goggles telemetry of the targeted block. */
    public record RequestGogglesTelemetryPayload(BlockPos pos) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<RequestGogglesTelemetryPayload> TYPE =
                new CustomPacketPayload.Type<>(
                        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Molta.MODID, "request_goggles_telemetry"));
        public static final StreamCodec<RegistryFriendlyByteBuf, RequestGogglesTelemetryPayload> STREAM_CODEC =
                StreamCodec.of(
                        (buf, payload) -> BlockPos.STREAM_CODEC.encode(buf, payload.pos()),
                        buf -> new RequestGogglesTelemetryPayload(BlockPos.STREAM_CODEC.decode(buf)));

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Client request to sound the steam buggy horn. */
    public record BuggyHornPayload() implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<BuggyHornPayload> TYPE =
                new CustomPacketPayload.Type<>(
                        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Molta.MODID, "buggy_horn"));
        public static final StreamCodec<RegistryFriendlyByteBuf, BuggyHornPayload> STREAM_CODEC =
                StreamCodec.unit(new BuggyHornPayload());

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Driver's boost key state for the steam buggy. */
    public record BuggyBoostInputPayload(boolean boosting) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<BuggyBoostInputPayload> TYPE =
                new CustomPacketPayload.Type<>(
                        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Molta.MODID, "buggy_boost_input"));
        public static final StreamCodec<RegistryFriendlyByteBuf, BuggyBoostInputPayload> STREAM_CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.BOOL, BuggyBoostInputPayload::boosting,
                        BuggyBoostInputPayload::new);

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Driver request to toggle the steam buggy tunnel drill. */
    public record BuggyToggleDrillPayload() implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<BuggyToggleDrillPayload> TYPE =
                new CustomPacketPayload.Type<>(
                        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Molta.MODID, "buggy_toggle_drill"));
        public static final StreamCodec<RegistryFriendlyByteBuf, BuggyToggleDrillPayload> STREAM_CODEC =
                StreamCodec.unit(new BuggyToggleDrillPayload());

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * One pneumatic-tube transit (server to client): the origin pipe, the
     * direction steps to the destination pipe (at most 64), and the item id
     * only (no stack components ever cross the wire).
     */
    public record TubeTransitPayload(BlockPos startPos, byte[] dirSteps,
            net.minecraft.resources.ResourceLocation itemId) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<TubeTransitPayload> TYPE =
                new CustomPacketPayload.Type<>(
                        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Molta.MODID, "tube_transit"));
        public static final StreamCodec<RegistryFriendlyByteBuf, TubeTransitPayload> STREAM_CODEC =
                StreamCodec.of(
                        (buf, payload) -> {
                            BlockPos.STREAM_CODEC.encode(buf, payload.startPos());
                            byte[] steps = payload.dirSteps() == null ? new byte[0] : payload.dirSteps();
                            int count = Math.min(64, steps.length);
                            buf.writeVarInt(count);
                            buf.writeBytes(java.util.Arrays.copyOf(steps, count));
                            net.minecraft.resources.ResourceLocation.STREAM_CODEC.encode(buf, payload.itemId());
                        },
                        buf -> {
                            BlockPos start = BlockPos.STREAM_CODEC.decode(buf);
                            int count = Math.max(0, Math.min(64, buf.readVarInt()));
                            byte[] steps = new byte[count];
                            buf.readBytes(steps);
                            return new TubeTransitPayload(start, steps,
                                    net.minecraft.resources.ResourceLocation.STREAM_CODEC.decode(buf));
                        });

        public TubeTransitPayload {
            startPos = startPos == null ? BlockPos.ZERO : startPos.immutable();
            dirSteps = dirSteps == null ? new byte[0]
                    : java.util.Arrays.copyOf(dirSteps, Math.min(64, dirSteps.length));
            if (itemId == null) {
                itemId = net.minecraft.resources.ResourceLocation.withDefaultNamespace("air");
            }
        }

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    @SubscribeEvent
    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar(Molta.MODID);
        registrar.playToClient(SonarHighlightPayload.TYPE, SonarHighlightPayload.STREAM_CODEC,
                ModNetworking::handleSonarHighlight);
        registrar.playToServer(ToggleGogglesPayload.TYPE, ToggleGogglesPayload.STREAM_CODEC,
                ModNetworking::handleToggleGoggles);
        registrar.playToServer(SteamDashPayload.TYPE, SteamDashPayload.STREAM_CODEC,
                ModNetworking::handleSteamDash);
        registrar.playToServer(HoverInputPayload.TYPE, HoverInputPayload.STREAM_CODEC,
                ModNetworking::handleHoverInput);
        registrar.playToClient(GogglesTelemetryPayload.TYPE, GogglesTelemetryPayload.STREAM_CODEC,
                ModNetworking::handleGogglesTelemetry);
        registrar.playToServer(RequestGogglesTelemetryPayload.TYPE, RequestGogglesTelemetryPayload.STREAM_CODEC,
                ModNetworking::handleRequestGogglesTelemetry);
        registrar.playToServer(BuggyHornPayload.TYPE, BuggyHornPayload.STREAM_CODEC,
                ModNetworking::handleBuggyHorn);
        registrar.playToServer(BuggyBoostInputPayload.TYPE, BuggyBoostInputPayload.STREAM_CODEC,
                ModNetworking::handleBuggyBoostInput);
        registrar.playToServer(BuggyToggleDrillPayload.TYPE, BuggyToggleDrillPayload.STREAM_CODEC,
                ModNetworking::handleBuggyToggleDrill);
        registrar.playToClient(TubeTransitPayload.TYPE, TubeTransitPayload.STREAM_CODEC,
                ModNetworking::handleTubeTransit);
        registrar.playToClient(GrappleLinePayload.TYPE, GrappleLinePayload.STREAM_CODEC,
                ModNetworking::handleGrappleLine);
        registrar.playToClient(CameraShakePayload.TYPE, CameraShakePayload.STREAM_CODEC,
                ModNetworking::handleCameraShake);
    }

    private static void handleGrappleLine(GrappleLinePayload payload, IPayloadContext context) {
        if (!net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
            return;
        }
        context.enqueueWork(() -> com.kuronami.molta.client.GrappleChainClientRenderer.accept(
                payload.playerEntityId(),
                payload.startX(), payload.startY(), payload.startZ(),
                payload.targetX(), payload.targetY(), payload.targetZ(),
                payload.highPressure(), payload.durationTicks()));
    }

    private static void handleCameraShake(CameraShakePayload payload, IPayloadContext context) {
        if (!net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
            return;
        }
        context.enqueueWork(() -> com.kuronami.molta.client.MoltaCameraShakeClient.accept(
                payload.strength(), payload.durationTicks()));
    }

    /** Sends an active grapple chain render cue to players within 48 blocks of the shooter. */
    public static void sendGrappleLine(ServerLevel level, Player shooter, Vec3 start, Vec3 target,
            boolean highPressure, int durationTicks) {
        if (level == null || shooter == null || start == null || target == null) {
            return;
        }
        PacketDistributor.sendToPlayersNear(level, null, start.x, start.y, start.z, 48.0D,
                new GrappleLinePayload(shooter.getId(),
                        start.x, start.y, start.z,
                        target.x, target.y, target.z,
                        highPressure, durationTicks));
    }

    private static void handleTubeTransit(TubeTransitPayload payload, IPayloadContext context) {
        if (!net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
            return;
        }
        context.enqueueWork(() -> com.kuronami.molta.client.PneumaticTubeClientTracker.accept(
                payload.startPos(), payload.dirSteps(), payload.itemId()));
    }

    /** Sends one tube transit to players within 48 blocks of {@code startPos}. */
    public static void sendTubeTransit(ServerLevel level, BlockPos startPos, byte[] dirSteps,
            net.minecraft.resources.ResourceLocation itemId) {
        if (level == null || startPos == null || itemId == null) {
            return;
        }
        double x = startPos.getX() + 0.5D;
        double y = startPos.getY() + 0.5D;
        double z = startPos.getZ() + 0.5D;
        PacketDistributor.sendToPlayersNear(level, null, x, y, z, 48.0D,
                new TubeTransitPayload(startPos, dirSteps, itemId));
    }

    private static void handleSonarHighlight(SonarHighlightPayload payload, IPayloadContext context) {
        if (!net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
            return;
        }
        com.kuronami.molta.client.SonarHighlightClient.accept(
                payload.positions(), payload.durationTicks());
    }

    private static void handleToggleGoggles(ToggleGogglesPayload payload, IPayloadContext context) {
        net.minecraft.server.level.ServerPlayer player = context.player() instanceof ServerPlayer serverPlayer
                ? serverPlayer : null;
        if (player == null) {
            return;
        }
        com.kuronami.molta.item.SteamGearServer.toggleGoggles(player);
    }

    private static void handleSteamDash(SteamDashPayload payload, IPayloadContext context) {
        net.minecraft.server.level.ServerPlayer player = context.player() instanceof ServerPlayer serverPlayer
                ? serverPlayer : null;
        if (player == null) {
            return;
        }
        com.kuronami.molta.item.SteamGearServer.steamDash(player);
    }

    private static void handleHoverInput(HoverInputPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            context.enqueueWork(() -> com.kuronami.molta.item.SteamGearServer.setHoverInput(
                    player.getUUID(), payload.jumping(), payload.sneaking()));
        }
    }

    private static void handleGogglesTelemetry(GogglesTelemetryPayload payload, IPayloadContext context) {
        if (!net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
            return;
        }
        context.enqueueWork(() -> com.kuronami.molta.client.DwarvenGogglesHud.accept(payload));
    }

    private static void handleRequestGogglesTelemetry(RequestGogglesTelemetryPayload payload,
            IPayloadContext context) {
        ServerPlayer player = context.player() instanceof ServerPlayer serverPlayer ? serverPlayer : null;
        if (player == null) {
            return;
        }
        context.enqueueWork(() -> {
            if (!wearingGoggles(player)) {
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
                PacketDistributor.sendToPlayer(player, telemetry);
            }
        });
    }

    private static boolean wearingGoggles(ServerPlayer player) {
        ItemStack head = player.getItemBySlot(EquipmentSlot.HEAD);
        return head != null && head.getItem() instanceof DwarvenGogglesItem;
    }

    private static void handleBuggyHorn(BuggyHornPayload payload, IPayloadContext context) {
        ServerPlayer player = context.player() instanceof ServerPlayer serverPlayer ? serverPlayer : null;
        if (player == null) {
            return;
        }
        context.enqueueWork(() -> {
            if (player.getVehicle() instanceof SteamBuggyEntity buggy
                    && buggy.getControllingPassenger() == player) {
                buggy.soundHorn();
            }
        });
    }

    private static void handleBuggyBoostInput(BuggyBoostInputPayload payload, IPayloadContext context) {
        ServerPlayer player = context.player() instanceof ServerPlayer serverPlayer ? serverPlayer : null;
        if (player == null) {
            return;
        }
        context.enqueueWork(() -> {
            if (player.getVehicle() instanceof SteamBuggyEntity buggy
                    && buggy.getControllingPassenger() == player) {
                buggy.setBoostInput(payload.boosting());
            }
        });
    }

    private static void handleBuggyToggleDrill(BuggyToggleDrillPayload payload, IPayloadContext context) {
        ServerPlayer player = context.player() instanceof ServerPlayer serverPlayer ? serverPlayer : null;
        if (player == null) {
            return;
        }
        context.enqueueWork(() -> {
            if (player.getVehicle() instanceof SteamBuggyEntity buggy
                    && buggy.getControllingPassenger() == player) {
                buggy.toggleDrill(player);
            }
        });
    }

    /** Builds the telemetry snapshot for {@code requested}, or {@code null} when out of range / unsupported. */
    @Nullable
    static GogglesTelemetryPayload buildTelemetry(ServerPlayer player, BlockPos requested) {
        if (!(player.level() instanceof ServerLevel level) || requested == null) {
            return null;
        }
        if (!level.isLoaded(requested)) {
            return null;
        }
        double distSqr = net.minecraft.world.phys.Vec3.atCenterOf(requested)
                .distanceToSqr(player.position());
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
            if (segment != null) {
                double bar = segment.pressureBar();
                boolean superheated = segment.isSuperheated();
                return new GogglesTelemetryPayload(pos, requestedPos, (float) bar,
                        (float) machine.resolveRegulatorCapBar(),
                        SteamPressureLogic.classify(bar, machine.pressureProfile(), superheated).ordinal(),
                        profile,
                        (int) Math.min(segment.amountMb(), Integer.MAX_VALUE),
                        (int) Math.min(segment.ratedVolumeMb(), Integer.MAX_VALUE),
                        superheated, drillLevel, bedrockBand);
            }
            double bar = machine.currentPressureBar();
            boolean superheated = machine.isSuperheatedSteam();
            return new GogglesTelemetryPayload(pos, requestedPos, (float) bar,
                    (float) machine.resolveRegulatorCapBar(),
                    machine.currentPressureBand().ordinal(), profile,
                    machine.getSteamAmount(), machine.getSteamCapacityMb(),
                    superheated, drillLevel, bedrockBand);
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
            boolean superheated = !pipe.getTank().getFluid().isEmpty()
                    && pipe.getTank().getFluid().getFluid() == ModFluids.SUPERHEATED_STEAM.get();
            return simple(pos, requestedPos, pipe.getFluidAmount(), FluidPipeBlockEntity.CAPACITY_MB, superheated);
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
            return new GogglesTelemetryPayload(pos, requestedPos, (float) bar, (float) regulator.getTargetBar(),
                    SteamPressureLogic.classify(bar, SteamPressureLogic.Profile.HEAVY, false).ordinal(),
                    0, 0, 0, false, 0, false);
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
            FluidStack saved = drum.getSavedPoolShare();
            boolean superheated = !saved.isEmpty()
                    && saved.getFluid() == ModFluids.SUPERHEATED_STEAM.get();
            return simple(pos, requestedPos, saved.getAmount(),
                    com.kuronami.molta.logic.SteamPressureNetworkLogic.PRESSURE_DRUM_VOLUME_MB
                            > Integer.MAX_VALUE ? Integer.MAX_VALUE
                            : (int) com.kuronami.molta.logic.SteamPressureNetworkLogic.PRESSURE_DRUM_VOLUME_MB,
                    superheated);
        }
        // Generic fluid blocks (e.g. water intake): report tank 0; only steam gets a BAR value.
        IFluidHandler handler = fluidHandlerAt(level, pos);
        if (handler != null && handler.getTanks() > 0) {
            FluidStack fluid = handler.getFluidInTank(0);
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

    @Nullable
    private static IFluidHandler fluidHandlerAt(ServerLevel level, BlockPos pos) {
        try {
            IFluidHandler handler = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, null);
            if (handler != null) {
                return handler;
            }
        } catch (RuntimeException ignored) {
            // Fall through to sided lookups.
        }
        for (Direction dir : Direction.values()) {
            try {
                IFluidHandler handler = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, dir);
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

    /** Sends a sonar highlight to one player. */
    public static void sendSonarHighlight(ServerPlayer player, List<BlockPos> positions, int durationTicks) {
        PacketDistributor.sendToPlayer(player, new SonarHighlightPayload(List.copyOf(positions), durationTicks));
    }
}
