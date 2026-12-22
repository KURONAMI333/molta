package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.machine.client.render.MachineSocketData.MachineSockets;
import java.util.Map;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * Reloads {@code machine_sockets/*.json} into a {@link MachineSocketStore} whenever the client
 * reloads its resources, so edited socket depths apply without restarting the game. Each loader
 * registers one instance during client setup (see the loader files in this template) and keeps
 * the store to hand to {@link MachineSocketRenderer#render}.
 */
public class MachineSocketReloadListener extends SimplePreparableReloadListener<Map<String, MachineSockets>> {

    private final String modId;
    private final MachineSocketStore store;

    /** A listener with its own store. Its {@link #store()} is the instance renderers should use. */
    public MachineSocketReloadListener(String modId) {
        this(modId, new MachineSocketStore());
    }

    /** A listener writing into a caller-owned store (for example a static one in the client init). */
    public MachineSocketReloadListener(String modId, MachineSocketStore store) {
        this.modId = modId;
        this.store = store;
    }

    /** The mod namespace whose {@code machine_sockets/*.json} this listener loads. */
    public String modId() {
        return modId;
    }

    /** The store this listener fills on every reload. */
    public MachineSocketStore store() {
        return store;
    }

    @Override
    protected Map<String, MachineSockets> prepare(ResourceManager resourceManager, ProfilerFiller profiler) {
        return store.loadAll(resourceManager, modId);
    }

    @Override
    protected void apply(Map<String, MachineSockets> sockets, ResourceManager resourceManager,
            ProfilerFiller profiler) {
        store.replace(sockets);
    }
}
