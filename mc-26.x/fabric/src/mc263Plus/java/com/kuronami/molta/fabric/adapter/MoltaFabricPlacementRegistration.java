package com.kuronami.molta.fabric.adapter;

import com.kuronami.molta.registry.bridge.MoltaReg;
import com.kuronami.molta.registry.bridge.MoltaRegistrar;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;

import java.util.function.Supplier;

/** 26.3+ shape: the placement-modifier registry holds the codecs directly. */
public final class MoltaFabricPlacementRegistration {

    private MoltaFabricPlacementRegistration() {
    }

    public static MoltaRegistrar<MapCodec<? extends PlacementModifier>> registrar() {
        return new MoltaRegistrar<>() {
            @Override
            public <T extends MapCodec<? extends PlacementModifier>> void register(
                    Identifier id, Supplier<T> factory, MoltaReg<T> target) {
                T value = factory.get();
                Holder.Reference<MapCodec<? extends PlacementModifier>> holder =
                        Registry.registerForHolder(BuiltInRegistries.PLACEMENT_MODIFIER_TYPE, id, value);
                target.bindHolder(holder, () -> value);
            }
        };
    }
}
