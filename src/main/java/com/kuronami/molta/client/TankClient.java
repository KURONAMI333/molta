package com.kuronami.molta.client;

import com.kuronami.molta.registry.ModBlockEntities;

public final class TankClient {

    private TankClient() {
    }

    public static void registerRenderers(MachineClient.BlockEntityRendererRegistrar registrar) {
        registrar.register(ModBlockEntities.CAST_IRON_TANK.get(), TankRenderer::new);
    }
}
