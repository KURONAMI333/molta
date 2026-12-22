package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.machine.client.render.MachineSocketData.MachineSockets;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.slf4j.Logger;

/**
 * The loaded {@code machine_sockets/*.json} files of one mod, keyed by machine id.
 *
 * <p>One store instance belongs to one {@link MachineSocketReloadListener}: the loader
 * registration creates the store, hands it to the listener, and the mod's machine renderers pass
 * the same instance to {@link MachineSocketRenderer#render}. The listener writes it on every
 * client resource reload (including the first load); renderers read it each frame. A machine
 * without a file simply draws no sockets.
 */
public final class MachineSocketStore {

    /** Resource folder holding one JSON per machine. */
    public static final String RESOURCE_FOLDER = "machine_sockets";

    private static final Logger LOGGER = LogUtils.getLogger();

    private volatile Map<String, MachineSockets> byMachine = Map.of();

    /** Replaces all loaded socket data. Called on the client thread by the reload listener. */
    public void replace(Map<String, MachineSockets> sockets) {
        byMachine = sockets == null ? Map.of() : Map.copyOf(sockets);
    }

    /** The socket depths of one machine, or empty when it has no socket data. */
    public Optional<MachineSockets> find(String machineId) {
        return Optional.ofNullable(byMachine.get(machineId));
    }

    /**
     * Reads every {@code machine_sockets/<machine>.json} of {@code modId} from the resource
     * manager. Files of other namespaces are ignored.
     */
    public Map<String, MachineSockets> loadAll(ResourceManager resourceManager, String modId) {
        Map<String, MachineSockets> loaded = new HashMap<>();
        Map<net.minecraft.resources.ResourceLocation, Resource> resources =
                resourceManager.listResources(RESOURCE_FOLDER,
                        path -> path.getPath().endsWith(".json"));
        for (var entry : resources.entrySet()) {
            var location = entry.getKey();
            if (!modId.equals(location.getNamespace())) {
                continue;
            }
            try (var reader = new InputStreamReader(entry.getValue().open(), StandardCharsets.UTF_8)) {
                var element = JsonParser.parseReader(reader);
                if (!element.isJsonObject()) {
                    LOGGER.warn("Machine socket file {} is not a JSON object", location);
                    continue;
                }
                MachineSockets sockets = MachineSocketData.parse(element.getAsJsonObject());
                String machine = sockets.machine().isBlank()
                        ? fileStem(location.getPath())
                        : sockets.machine();
                loaded.put(machine, new MachineSockets(machine, sockets.socketHalfPx(), sockets.cells()));
            } catch (Exception exception) {
                LOGGER.warn("Could not read machine sockets from {}", location, exception);
            }
        }
        return loaded;
    }

    private static String fileStem(String path) {
        int slash = path.lastIndexOf('/');
        String name = slash >= 0 ? path.substring(slash + 1) : path;
        return name.endsWith(".json") ? name.substring(0, name.length() - ".json".length()) : name;
    }
}
