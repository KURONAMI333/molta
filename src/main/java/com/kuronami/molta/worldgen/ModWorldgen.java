package com.kuronami.molta.worldgen;

import com.kuronami.molta.Molta;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

/**
 * Worldgen types owned by Molta. Datapacks invoke the placement modifier as
 * {@code "type": "molta:config_ore_toggle"} inside a placed feature.
 */
public final class ModWorldgen {

    public static final DeferredRegister<PlacementModifierType<?>> PLACEMENT_MODIFIER_TYPES =
            DeferredRegister.create(Registries.PLACEMENT_MODIFIER_TYPE, Molta.MODID);

    public static final Supplier<PlacementModifierType<ConfigOreTogglePlacementModifier>> CONFIG_ORE_TOGGLE =
            PLACEMENT_MODIFIER_TYPES.register("config_ore_toggle",
                    () -> () -> ConfigOreTogglePlacementModifier.CODEC);

    private ModWorldgen() {
    }

    public static void register(IEventBus modBus) {
        PLACEMENT_MODIFIER_TYPES.register(modBus);
    }
}
