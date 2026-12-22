package com.kuronami.molta.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

/**
 * Loader-neutral packet payload contract for Minecraft 1.20.1.
 * Each payload declares a stable {@link #packetId()} and writes itself to a
 * {@link FriendlyByteBuf}; payload records expose a static decode method.
 */
public interface MoltaPacket {

    ResourceLocation packetId();

    void encode(FriendlyByteBuf buf);

    /**
     * Channel identifier wrapper kept compatible with the 1.21.1 payload
     * {@code TYPE.id()} usage in bridges and tests.
     */
    record Type(ResourceLocation id) {
    }
}
