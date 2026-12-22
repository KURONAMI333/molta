package com.kuronami.molta.neoforge.adapter;

import com.kuronami.molta.registry.bridge.MoltaFluidDef;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.neoforged.neoforge.client.event.RegisterFluidModelsEvent;
import net.neoforged.neoforge.client.fluid.FluidTintSources;

/**
 * Client-only fluid model registration for Molta fluids. Kept apart from
 * {@link NeoFluidRegistrar} so the dedicated server never loads client classes.
 */
public final class NeoFluidClientModels {

    private NeoFluidClientModels() {
    }

    public static void registerFluidModels(RegisterFluidModelsEvent event) {
        for (MoltaFluidDef def : NeoFluidRegistrar.registeredDefs()) {
            FluidModel.Unbaked model = new FluidModel.Unbaked(
                    new Material(def.stillTex()),
                    new Material(def.flowTex()),
                    null,
                    FluidTintSources.constant(def.tintArgb()));
            event.register(def.source(), model);
            event.register(def.flowing(), model);
        }
    }
}
