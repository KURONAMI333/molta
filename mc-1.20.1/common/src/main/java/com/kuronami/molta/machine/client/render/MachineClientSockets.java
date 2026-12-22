package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.client.sound.MachineSoundPool;
import com.kuronami.molta.machine.client.sound.MachineLoopSounds;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.world.phys.Vec3;

/**
 * Loader-neutral client runtime for machine sockets, placement preview and
 * loop-sound cleanup on logout.
 */
public final class MachineClientSockets {

    public static final MachineSocketStore SOCKETS = new MachineSocketStore();

    private static final MachineSocketReloadListener SOCKET_LISTENER =
            new MachineSocketReloadListener("molta", SOCKETS);

    private MachineClientSockets() {
    }

    /** The socket store the machine renderers draw from. */
    public static MachineSocketStore socketStore() {
        return SOCKETS;
    }

    /** Client resource reload listener that populates {@link #SOCKETS}. */
    public static PreparableReloadListener reloadListener() {
        return SOCKET_LISTENER;
    }

    /** Clears active loop sounds when leaving a world. */
    public static void onLoggingOut() {
        MachineLoopSounds.clear();
        MachineSoundPool.clear();
    }

    /** Draws the translucent multiblock placement preview after translucent blocks. */
    public static void renderPlacementPreview(PoseStack poseStack, MultiBufferSource.BufferSource buffers,
            Vec3 cameraPos) {
        MachinePlacementPreviewRenderer.render(poseStack, buffers, cameraPos);
    }
}
