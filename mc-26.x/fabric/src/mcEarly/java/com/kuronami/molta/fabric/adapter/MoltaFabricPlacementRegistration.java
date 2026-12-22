package com.kuronami.molta.fabric.adapter;

import com.kuronami.molta.registry.bridge.MoltaReg;
import com.kuronami.molta.registry.bridge.MoltaRegistrar;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;

import java.util.function.Supplier;

/**
 * 26.1.2/26.2 shape: the placement-modifier registry holds
 * {@link PlacementModifierType} objects that wrap each codec.
 */
public final class MoltaFabricPlacementRegistration {

    private MoltaFabricPlacementRegistration() {
    }

    public static MoltaRegistrar<MapCodec<? extends PlacementModifier>> registrar() {
        return new MoltaRegistrar<>() {
            @Override
            @SuppressWarnings("unchecked")
            public <T extends MapCodec<? extends PlacementModifier>> void register(
                    Identifier id, Supplier<T> factory, MoltaReg<T> target) {
                PlacementModifierType<PlacementModifier> type = new PlacementModifierType<>() {
                    @Override
                    public MapCodec<PlacementModifier> codec() {
                        return (MapCodec<PlacementModifier>) factory.get();
                    }
                };
                Holder.Reference<PlacementModifierType<?>> holder =
                        Registry.registerForHolder(BuiltInRegistries.PLACEMENT_MODIFIER_TYPE, id, type);
                target.bindHolder(holder, factory);
            }
        };
    }
}
