package com.kuronami.molta.worldgen;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.bridge.MoltaReg;
import com.kuronami.molta.registry.bridge.MoltaRegistrar;
import com.kuronami.molta.registry.bridge.MoltaRegistry;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;

/**
 * Worldgen types owned by Molta. Datapacks invoke the placement modifier as
 * {@code "type": "molta:config_ore_toggle"} inside a placed feature.
 */
public final class ModWorldgen {

    public static final MoltaRegistry<PlacementModifierType<?>> PLACEMENT_MODIFIER_TYPES =
            MoltaRegistry.create(Molta.MODID);

    public static final MoltaReg<PlacementModifierType<ConfigOreTogglePlacementModifier>> CONFIG_ORE_TOGGLE =
            PLACEMENT_MODIFIER_TYPES.register("config_ore_toggle",
                    () -> () -> ConfigOreTogglePlacementModifier.CODEC);

    private ModWorldgen() {
    }

    public static void registerAll(MoltaRegistrar<PlacementModifierType<?>> registrar) {
        PLACEMENT_MODIFIER_TYPES.registerAll(registrar);
    }
}
