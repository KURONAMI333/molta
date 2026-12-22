package com.kuronami.molta.neoforge.adapter;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.bridge.MoltaRegistrar;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

/**
 * 26.3+ shape: the placement-modifier registry holds the codecs directly.
 */
public final class MoltaPlacementModifierRegistration {

    private static final DeferredRegister<MapCodec<? extends PlacementModifier>> REGISTER =
            DeferredRegister.create(Registries.PLACEMENT_MODIFIER_TYPE, Molta.MODID);

    private MoltaPlacementModifierRegistration() {
    }

    public static void register(IEventBus modEventBus) {
        REGISTER.register(modEventBus);
    }

    public static MoltaRegistrar<MapCodec<? extends PlacementModifier>> registrar() {
        return new MoltaRegistrar<>() {
            @Override
            public <T extends MapCodec<? extends PlacementModifier>> void register(
                    Identifier id, Supplier<T> factory,
                    com.kuronami.molta.registry.bridge.MoltaReg<T> target) {
                DeferredHolder<MapCodec<? extends PlacementModifier>, T> holder =
                        REGISTER.register(id.getPath(), factory);
                target.bindHolder(holder, holder);
            }
        };
    }
}
