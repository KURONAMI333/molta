package com.kuronami.molta.client;

import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.bridge.MoltaReg;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

public final class TankClient {

    private TankClient() {
    }

    public static void registerRenderers(MachineClient.BlockEntityRendererRegistrar registrar) {
        registerRendererRegs(new MachineClient.BlockEntityRendererRegRegistrar() {
            @Override
            public <T extends BlockEntity, S extends BlockEntityRenderState> void register(
                    MoltaReg<BlockEntityType<T>> type, BlockEntityRendererProvider<T, S> provider) {
                registrar.register(type.get(), provider);
            }
        });
    }

    public static void registerRendererRegs(MachineClient.BlockEntityRendererRegRegistrar registrar) {
        registrar.register(ModBlockEntities.CAST_IRON_TANK, TankRenderer::new);
    }
}
