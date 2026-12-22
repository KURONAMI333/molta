package com.kuronami.molta.platform;

import java.util.Objects;
import java.util.ServiceLoader;

/**
 * Service locator for {@link MoltaPlatform} and {@link MoltaClientPlatform}.
 *
 * <p>Supports explicit initialization at loader startup ({@link #initPlatform}
 * / {@link #initClientPlatform}) as well as {@link ServiceLoader} fallback for
 * multi-loader modules.</p>
 */
public final class MoltaServices {

    private static volatile MoltaPlatform platform;
    private static volatile MoltaClientPlatform clientPlatform;

    private MoltaServices() {
    }

    public static void initPlatform(MoltaPlatform impl) {
        platform = Objects.requireNonNull(impl, "MoltaPlatform implementation must not be null");
    }

    public static void initClientPlatform(MoltaClientPlatform impl) {
        clientPlatform = Objects.requireNonNull(impl, "MoltaClientPlatform implementation must not be null");
    }

    public static MoltaPlatform platform() {
        MoltaPlatform current = platform;
        if (current != null) {
            return current;
        }
        synchronized (MoltaServices.class) {
            if (platform == null) {
                platform = load(MoltaPlatform.class);
            }
            return platform;
        }
    }

    public static MoltaClientPlatform clientPlatform() {
        MoltaClientPlatform current = clientPlatform;
        if (current != null) {
            return current;
        }
        synchronized (MoltaServices.class) {
            if (clientPlatform == null) {
                clientPlatform = load(MoltaClientPlatform.class);
            }
            return clientPlatform;
        }
    }

    public static <T> T load(Class<T> clazz) {
        return ServiceLoader.load(clazz, clazz.getClassLoader())
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "Failed to load service implementation for " + clazz.getName()));
    }
}
