package com.kuronami.molta.network;

import com.kuronami.molta.Molta;
import com.kuronami.molta.logic.SteamDiagnosticsLogic;
import com.kuronami.molta.platform.MoltaPlatform;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Loader-neutral packet payload records and high-level dispatch helpers.
 * Loader-specific channel registration and packet sending live behind
 * {@link MoltaNetwork} ({@code NeoMoltaNetwork} on NeoForge).
 */
public final class ModNetworking {

    private ModNetworking() {
    }

    /** Ore positions (nearest first, max 256) to outline for a few seconds. */
    public record SonarHighlightPayload(List<BlockPos> positions, int durationTicks)
            implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<SonarHighlightPayload> TYPE =
                new CustomPacketPayload.Type<>(
                        ResourceLocation.fromNamespaceAndPath(Molta.MODID, "sonar_highlight"));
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
                            int count = Math.max(0, Math.min(256, buf.readVarInt()));
                            List<BlockPos> positions = new ArrayList<>(count);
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
                        ResourceLocation.fromNamespaceAndPath(Molta.MODID, "toggle_goggles"));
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
                        ResourceLocation.fromNamespaceAndPath(Molta.MODID, "steam_dash"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SteamDashPayload> STREAM_CODEC =
                StreamCodec.unit(new SteamDashPayload());

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Client mirror of the vanilla jump/sneak keys while flying the overpressure chestplate. */
    public record HoverInputPayload(boolean jumping, boolean sneaking) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<HoverInputPayload> TYPE =
                new CustomPacketPayload.Type<>(
                        ResourceLocation.fromNamespaceAndPath(Molta.MODID, "hover_input"));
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

    /**
     * Goggles HUD telemetry (server to client): pressure snapshot for one block.
     * {@code valveFlags}: bits 0..2 = effective stage 0..4, bit 3 (0x08) = one-way,
     * bit 4 (0x10) = copper valve, bits 5..6 = {@link Direction#get2DDataValue()}.
     */
    public record GogglesTelemetryPayload(BlockPos pos, BlockPos requestedPos, float bar, float capBar,
            int bandOrdinal, int profileOrdinal, int steamMb, int capacityMb, boolean superheated,
            int drillLevel, boolean bedrockBand, int temperatureK, int scramTicks,
            int fuelMb, int coolantMb, int waterMb,
            byte flowDirOrdinal, byte diagnosticOrdinal, float diagnosticParam,
            byte valveFlags) implements CustomPacketPayload {

        public static final byte VALVE_FLAG_ONE_WAY = 0x08;
        public static final byte VALVE_FLAG_IS_VALVE = 0x10;

        /** Plain machine snapshot without core-thermal extras. */
        public GogglesTelemetryPayload(BlockPos pos, BlockPos requestedPos, float bar, float capBar,
                int bandOrdinal, int profileOrdinal, int steamMb, int capacityMb, boolean superheated,
                int drillLevel, boolean bedrockBand) {
            this(pos, requestedPos, bar, capBar, bandOrdinal, profileOrdinal, steamMb, capacityMb,
                    superheated, drillLevel, bedrockBand, 0, 0, 0, 0, 0,
                    (byte) -1, (byte) 0, 0.0F, (byte) 0);
        }

        /** Snapshot with core-thermal extras and no flow/diagnostic/valve data. */
        public GogglesTelemetryPayload(BlockPos pos, BlockPos requestedPos, float bar, float capBar,
                int bandOrdinal, int profileOrdinal, int steamMb, int capacityMb, boolean superheated,
                int drillLevel, boolean bedrockBand, int temperatureK, int scramTicks,
                int fuelMb, int coolantMb, int waterMb) {
            this(pos, requestedPos, bar, capBar, bandOrdinal, profileOrdinal, steamMb, capacityMb,
                    superheated, drillLevel, bedrockBand, temperatureK, scramTicks, fuelMb,
                    coolantMb, waterMb, (byte) -1, (byte) 0, 0.0F, (byte) 0);
        }

        public boolean isValve() {
            return (valveFlags & VALVE_FLAG_IS_VALVE) != 0;
        }

        public int valveStage() {
            return valveFlags & 0x07;
        }

        public boolean valveOneWay() {
            return (valveFlags & VALVE_FLAG_ONE_WAY) != 0;
        }

        public Direction valveFacing() {
            return Direction.from2DDataValue((valveFlags >> 5) & 0x03);
        }

        public SteamDiagnosticsLogic.DiagnosticCode diagnosticCode() {
            return SteamDiagnosticsLogic.DiagnosticCode.byOrdinal(diagnosticOrdinal);
        }

        /** Builds the valve flag byte for a copper valve snapshot. */
        public static byte valveFlags(int effectiveStage, boolean oneWay, Direction facing) {
            int flags = (Math.max(0, Math.min(4, effectiveStage)) & 0x07)
                    | (oneWay ? VALVE_FLAG_ONE_WAY : 0)
                    | VALVE_FLAG_IS_VALVE
                    | ((facing.get2DDataValue() & 0x03) << 5);
            return (byte) flags;
        }

        public static final CustomPacketPayload.Type<GogglesTelemetryPayload> TYPE =
                new CustomPacketPayload.Type<>(
                        ResourceLocation.fromNamespaceAndPath(Molta.MODID, "goggles_telemetry"));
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
                            buf.writeByte(payload.flowDirOrdinal());
                            buf.writeByte(payload.diagnosticOrdinal());
                            buf.writeFloat(payload.diagnosticParam());
                            buf.writeByte(payload.valveFlags());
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
                                buf.readVarInt(),
                                buf.readByte(),
                                buf.readByte(),
                                buf.readFloat(),
                                buf.readByte()));

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Client request for goggles telemetry of the targeted block. */
    public record RequestGogglesTelemetryPayload(BlockPos pos) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<RequestGogglesTelemetryPayload> TYPE =
                new CustomPacketPayload.Type<>(
                        ResourceLocation.fromNamespaceAndPath(Molta.MODID, "request_goggles_telemetry"));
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
                        ResourceLocation.fromNamespaceAndPath(Molta.MODID, "buggy_horn"));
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
                        ResourceLocation.fromNamespaceAndPath(Molta.MODID, "buggy_boost_input"));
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
                        ResourceLocation.fromNamespaceAndPath(Molta.MODID, "buggy_toggle_drill"));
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
            ResourceLocation itemId) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<TubeTransitPayload> TYPE =
                new CustomPacketPayload.Type<>(
                        ResourceLocation.fromNamespaceAndPath(Molta.MODID, "tube_transit"));
        public static final StreamCodec<RegistryFriendlyByteBuf, TubeTransitPayload> STREAM_CODEC =
                StreamCodec.of(
                        (buf, payload) -> {
                            BlockPos.STREAM_CODEC.encode(buf, payload.startPos());
                            byte[] steps = payload.dirSteps() == null ? new byte[0] : payload.dirSteps();
                            int count = Math.min(64, steps.length);
                            buf.writeVarInt(count);
                            buf.writeBytes(Arrays.copyOf(steps, count));
                            ResourceLocation.STREAM_CODEC.encode(buf, payload.itemId());
                        },
                        buf -> {
                            BlockPos start = BlockPos.STREAM_CODEC.decode(buf);
                            int count = Math.max(0, Math.min(64, buf.readVarInt()));
                            byte[] steps = new byte[count];
                            buf.readBytes(steps);
                            return new TubeTransitPayload(start, steps,
                                    ResourceLocation.STREAM_CODEC.decode(buf));
                        });

        public TubeTransitPayload {
            startPos = startPos == null ? BlockPos.ZERO : startPos.immutable();
            dirSteps = dirSteps == null ? new byte[0]
                    : Arrays.copyOf(dirSteps, Math.min(64, dirSteps.length));
            if (itemId == null) {
                itemId = ResourceLocation.withDefaultNamespace("air");
            }
        }

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Sends an active grapple chain render cue to players within 48 blocks of the shooter. */
    public static void sendGrappleLine(ServerLevel level, Player shooter, Vec3 start, Vec3 target,
            boolean highPressure, int durationTicks) {
        if (level == null || shooter == null || start == null || target == null) {
            return;
        }
        MoltaPlatform.get().network().sendToPlayersNear(level, start.x, start.y, start.z, 48.0D,
                new GrappleLinePayload(shooter.getId(),
                        start.x, start.y, start.z,
                        target.x, target.y, target.z,
                        highPressure, durationTicks));
    }

    /** Sends one tube transit to players within 48 blocks of {@code startPos}. */
    public static void sendTubeTransit(ServerLevel level, BlockPos startPos, byte[] dirSteps,
            ResourceLocation itemId) {
        if (level == null || startPos == null || itemId == null) {
            return;
        }
        double x = startPos.getX() + 0.5D;
        double y = startPos.getY() + 0.5D;
        double z = startPos.getZ() + 0.5D;
        MoltaPlatform.get().network().sendToPlayersNear(level, x, y, z, 48.0D,
                new TubeTransitPayload(startPos, dirSteps, itemId));
    }

    /** Sends a sonar highlight to one player. */
    public static void sendSonarHighlight(ServerPlayer player, List<BlockPos> positions, int durationTicks) {
        MoltaPlatform.get().network().sendToPlayer(player,
                new SonarHighlightPayload(List.copyOf(positions), durationTicks));
    }

    /** Builds the telemetry snapshot for {@code requested}, or {@code null} when out of range / unsupported. */
    @Nullable
    static GogglesTelemetryPayload buildTelemetry(ServerPlayer player, BlockPos requested) {
        return MoltaPacketHandlers.buildTelemetry(player, requested);
    }
}
