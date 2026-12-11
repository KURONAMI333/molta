package com.kuronami.molta.network;

import com.kuronami.molta.Molta;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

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

    @SubscribeEvent
    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar(Molta.MODID);
        registrar.playToClient(SonarHighlightPayload.TYPE, SonarHighlightPayload.STREAM_CODEC,
                ModNetworking::handleSonarHighlight);
        registrar.playToServer(ToggleGogglesPayload.TYPE, ToggleGogglesPayload.STREAM_CODEC,
                ModNetworking::handleToggleGoggles);
        registrar.playToServer(SteamDashPayload.TYPE, SteamDashPayload.STREAM_CODEC,
                ModNetworking::handleSteamDash);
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

    /** Sends a sonar highlight to one player. */
    public static void sendSonarHighlight(ServerPlayer player, List<BlockPos> positions, int durationTicks) {
        PacketDistributor.sendToPlayer(player, new SonarHighlightPayload(List.copyOf(positions), durationTicks));
    }
}
