package com.kuronami.molta.neoforge.adapter;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.bridge.MoltaReg;
import com.kuronami.molta.registry.bridge.MoltaRegistrar;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

/**
 * 26.1.2/26.2 shape: the placement-modifier registry holds
 * {@link PlacementModifierType} objects that wrap each codec.
 */
public final class MoltaPlacementModifierRegistration {

    private static final DeferredRegister<PlacementModifierType<?>> REGISTER =
            DeferredRegister.create(Registries.PLACEMENT_MODIFIER_TYPE, Molta.MODID);

    private MoltaPlacementModifierRegistration() {
    }

    public static void register(IEventBus modEventBus) {
        REGISTER.register(modEventBus);
    }

    public static MoltaRegistrar<MapCodec<? extends PlacementModifier>> registrar() {
        return new MoltaRegistrar<>() {
            @Override
            @SuppressWarnings("unchecked")
            public <T extends MapCodec<? extends PlacementModifier>> void register(
                    Identifier id, Supplier<T> factory, MoltaReg<T> target) {
                DeferredHolder<PlacementModifierType<?>, PlacementModifierType<?>> holder =
                        REGISTER.register(id.getPath(), () -> new PlacementModifierType<>() {
                            @Override
                            public MapCodec<PlacementModifier> codec() {
                                return (MapCodec<PlacementModifier>) factory.get();
                            }
                        });
                target.bindHolder(holder, factory);
            }
        };
    }
}
