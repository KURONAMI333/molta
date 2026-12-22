package com.kuronami.molta.network;

import com.kuronami.molta.Molta;
import com.kuronami.molta.platform.MoltaPlatform;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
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
 * {@link MoltaNetwork}.
 */
public final class ModNetworking {

    private ModNetworking() {
    }

    /** Ore positions (nearest first, max 256) to outline for a few seconds. */
    public record SonarHighlightPayload(List<BlockPos> positions, int durationTicks)
            implements MoltaPacket {
        public static final MoltaPacket.Type TYPE =
                new MoltaPacket.Type(new ResourceLocation(Molta.MODID, "sonar_highlight"));

        @Override
        public ResourceLocation packetId() {
            return TYPE.id();
        }

        @Override
        public void encode(FriendlyByteBuf buf) {
            int count = Math.min(256, positions.size());
            buf.writeVarInt(count);
            for (int i = 0; i < count; i++) {
                buf.writeBlockPos(positions.get(i));
            }
            buf.writeVarInt(durationTicks);
        }

        public static SonarHighlightPayload decode(FriendlyByteBuf buf) {
            int count = Math.max(0, Math.min(256, buf.readVarInt()));
            List<BlockPos> positions = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                positions.add(buf.readBlockPos());
            }
            return new SonarHighlightPayload(List.copyOf(positions), buf.readVarInt());
        }
    }

    /** Client request to flip the goggles' night-vision toggle. */
    public record ToggleGogglesPayload() implements MoltaPacket {
        public static final MoltaPacket.Type TYPE =
                new MoltaPacket.Type(new ResourceLocation(Molta.MODID, "toggle_goggles"));

        @Override
        public ResourceLocation packetId() {
            return TYPE.id();
        }

        @Override
        public void encode(FriendlyByteBuf buf) {
        }

        public static ToggleGogglesPayload decode(FriendlyByteBuf buf) {
            return new ToggleGogglesPayload();
        }
    }

    /** Client request to dash horizontally (dwarven greaves). */
    public record SteamDashPayload() implements MoltaPacket {
        public static final MoltaPacket.Type TYPE =
                new MoltaPacket.Type(new ResourceLocation(Molta.MODID, "steam_dash"));

        @Override
        public ResourceLocation packetId() {
            return TYPE.id();
        }

        @Override
        public void encode(FriendlyByteBuf buf) {
        }

        public static SteamDashPayload decode(FriendlyByteBuf buf) {
            return new SteamDashPayload();
        }
    }

    /** Client mirror of the vanilla jump/sneak keys while flying the overpressure chestplate. */
    public record HoverInputPayload(boolean jumping, boolean sneaking) implements MoltaPacket {
        public static final MoltaPacket.Type TYPE =
                new MoltaPacket.Type(new ResourceLocation(Molta.MODID, "hover_input"));

        @Override
        public ResourceLocation packetId() {
            return TYPE.id();
        }

        @Override
        public void encode(FriendlyByteBuf buf) {
            buf.writeBoolean(jumping);
            buf.writeBoolean(sneaking);
        }

        public static HoverInputPayload decode(FriendlyByteBuf buf) {
            return new HoverInputPayload(buf.readBoolean(), buf.readBoolean());
        }
    }

    /** Goggles HUD telemetry (server to client): pressure snapshot for one block. */
    public record GogglesTelemetryPayload(BlockPos pos, BlockPos requestedPos, float bar, float capBar,
            int bandOrdinal, int profileOrdinal, int steamMb, int capacityMb, boolean superheated,
            int drillLevel, boolean bedrockBand, int temperatureK, int scramTicks,
            int fuelMb, int coolantMb, int waterMb) implements MoltaPacket {

        /** Plain machine snapshot without core-thermal extras. */
        public GogglesTelemetryPayload(BlockPos pos, BlockPos requestedPos, float bar, float capBar,
                int bandOrdinal, int profileOrdinal, int steamMb, int capacityMb, boolean superheated,
                int drillLevel, boolean bedrockBand) {
            this(pos, requestedPos, bar, capBar, bandOrdinal, profileOrdinal, steamMb, capacityMb,
                    superheated, drillLevel, bedrockBand, 0, 0, 0, 0, 0);
        }

        public static final MoltaPacket.Type TYPE =
                new MoltaPacket.Type(new ResourceLocation(Molta.MODID, "goggles_telemetry"));

        @Override
        public ResourceLocation packetId() {
            return TYPE.id();
        }

        @Override
        public void encode(FriendlyByteBuf buf) {
            buf.writeBlockPos(pos);
            buf.writeBlockPos(requestedPos);
            buf.writeFloat(bar);
            buf.writeFloat(capBar);
            buf.writeVarInt(bandOrdinal);
            buf.writeVarInt(profileOrdinal);
            buf.writeVarInt(steamMb);
            buf.writeVarInt(capacityMb);
            buf.writeBoolean(superheated);
            buf.writeVarInt(drillLevel);
            buf.writeBoolean(bedrockBand);
            buf.writeVarInt(temperatureK);
            buf.writeVarInt(scramTicks);
            buf.writeVarInt(fuelMb);
            buf.writeVarInt(coolantMb);
            buf.writeVarInt(waterMb);
        }

        public static GogglesTelemetryPayload decode(FriendlyByteBuf buf) {
            return new GogglesTelemetryPayload(
                    buf.readBlockPos(),
                    buf.readBlockPos(),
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
                    buf.readVarInt());
        }
    }

    /** Client request for goggles telemetry of the targeted block. */
    public record RequestGogglesTelemetryPayload(BlockPos pos) implements MoltaPacket {
        public static final MoltaPacket.Type TYPE =
                new MoltaPacket.Type(new ResourceLocation(Molta.MODID, "request_goggles_telemetry"));

        @Override
        public ResourceLocation packetId() {
            return TYPE.id();
        }

        @Override
        public void encode(FriendlyByteBuf buf) {
            buf.writeBlockPos(pos);
        }

        public static RequestGogglesTelemetryPayload decode(FriendlyByteBuf buf) {
            return new RequestGogglesTelemetryPayload(buf.readBlockPos());
        }
    }

    /** Client request to sound the steam buggy horn. */
    public record BuggyHornPayload() implements MoltaPacket {
        public static final MoltaPacket.Type TYPE =
                new MoltaPacket.Type(new ResourceLocation(Molta.MODID, "buggy_horn"));

        @Override
        public ResourceLocation packetId() {
            return TYPE.id();
        }

        @Override
        public void encode(FriendlyByteBuf buf) {
        }

        public static BuggyHornPayload decode(FriendlyByteBuf buf) {
            return new BuggyHornPayload();
        }
    }

    /** Driver's boost key state for the steam buggy. */
    public record BuggyBoostInputPayload(boolean boosting) implements MoltaPacket {
        public static final MoltaPacket.Type TYPE =
                new MoltaPacket.Type(new ResourceLocation(Molta.MODID, "buggy_boost_input"));

        @Override
        public ResourceLocation packetId() {
            return TYPE.id();
        }

        @Override
        public void encode(FriendlyByteBuf buf) {
            buf.writeBoolean(boosting);
        }

        public static BuggyBoostInputPayload decode(FriendlyByteBuf buf) {
            return new BuggyBoostInputPayload(buf.readBoolean());
        }
    }

    /** Driver request to toggle the steam buggy tunnel drill. */
    public record BuggyToggleDrillPayload() implements MoltaPacket {
        public static final MoltaPacket.Type TYPE =
                new MoltaPacket.Type(new ResourceLocation(Molta.MODID, "buggy_toggle_drill"));

        @Override
        public ResourceLocation packetId() {
            return TYPE.id();
        }

        @Override
        public void encode(FriendlyByteBuf buf) {
        }

        public static BuggyToggleDrillPayload decode(FriendlyByteBuf buf) {
            return new BuggyToggleDrillPayload();
        }
    }

    /**
     * One pneumatic-tube transit (server to client): the origin pipe, the
     * direction steps to the destination pipe (at most 64), and the item id
     * only (no stack components ever cross the wire).
     */
    public record TubeTransitPayload(BlockPos startPos, byte[] dirSteps,
            ResourceLocation itemId) implements MoltaPacket {
        public static final MoltaPacket.Type TYPE =
                new MoltaPacket.Type(new ResourceLocation(Molta.MODID, "tube_transit"));

        public TubeTransitPayload {
            startPos = startPos == null ? BlockPos.ZERO : startPos.immutable();
            dirSteps = dirSteps == null ? new byte[0]
                    : Arrays.copyOf(dirSteps, Math.min(64, dirSteps.length));
            if (itemId == null) {
                itemId = new ResourceLocation("air");
            }
        }

        @Override
        public ResourceLocation packetId() {
            return TYPE.id();
        }

        @Override
        public void encode(FriendlyByteBuf buf) {
            buf.writeBlockPos(startPos);
            byte[] steps = dirSteps == null ? new byte[0] : dirSteps;
            int count = Math.min(64, steps.length);
            buf.writeVarInt(count);
            buf.writeBytes(Arrays.copyOf(steps, count));
            buf.writeResourceLocation(itemId);
        }

        public static TubeTransitPayload decode(FriendlyByteBuf buf) {
            BlockPos start = buf.readBlockPos();
            int count = Math.max(0, Math.min(64, buf.readVarInt()));
            byte[] steps = new byte[count];
            buf.readBytes(steps);
            return new TubeTransitPayload(start, steps, buf.readResourceLocation());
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
