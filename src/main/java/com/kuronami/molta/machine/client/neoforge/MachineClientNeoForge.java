package com.kuronami.molta.machine.client.neoforge;

import com.kuronami.molta.client.sound.MachineSoundPool;
import com.kuronami.molta.machine.client.render.MachinePlacementPreviewRenderer;
import com.kuronami.molta.machine.client.render.MachineSocketReloadListener;
import com.kuronami.molta.machine.client.render.MachineSocketStore;
import com.kuronami.molta.machine.client.sound.MachineLoopSounds;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * NeoForge client wiring for the machine template: socket reloads, the placement preview, and
 * loop-sound cleanup on logout. Discovered automatically through {@link EventBusSubscriber};
 * there is nothing to call from the mod entry point.
 *
 * <p>Machine code uses {@link #socketStore()} when calling
 * {@code MachineSocketRenderer.render(...)} from a block-entity renderer.
 */
@EventBusSubscriber(modid = "molta", bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class MachineClientNeoForge {

    /** Socket data filled by {@link #SOCKET_LISTENER} on every client resource reload. */
    public static final MachineSocketStore SOCKETS = new MachineSocketStore();

    private static final MachineSocketReloadListener SOCKET_LISTENER =
            new MachineSocketReloadListener("molta", SOCKETS);

    private MachineClientNeoForge() {
    }

    /** The socket store the machine renderers should draw from. */
    public static MachineSocketStore socketStore() {
        return SOCKETS;
    }

    @SubscribeEvent
    public static void registerReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(SOCKET_LISTENER);
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class,
                    logoutEvent -> {
                        MachineLoopSounds.clear();
                        MachineSoundPool.clear();
                    });
            NeoForge.EVENT_BUS.addListener(RenderLevelStageEvent.class, renderEvent -> {
                if (renderEvent.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
                    return;
                }
                MachinePlacementPreviewRenderer.render(renderEvent.getPoseStack(),
                        Minecraft.getInstance().renderBuffers().bufferSource(),
                        renderEvent.getCamera().getPosition());
            });
        });
    }
}
