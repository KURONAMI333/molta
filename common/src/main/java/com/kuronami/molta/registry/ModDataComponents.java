package com.kuronami.molta.registry;

import com.kuronami.molta.registry.bridge.MoltaComponents;
import com.kuronami.molta.registry.bridge.MoltaReg;
import com.kuronami.molta.registry.bridge.MoltaRegistrar;
import com.kuronami.molta.transfer.MoltaSimpleFluidContent;
import net.minecraft.core.component.DataComponentType;

/**
 * Compatibility facade delegating to {@link MoltaComponents}.
 * New code should access item components through {@link com.kuronami.molta.registry.bridge.MoltaItemData}.
 */
public final class ModDataComponents {

    public static final MoltaReg<DataComponentType<MoltaSimpleFluidContent>> TANK_FLUID =
            MoltaComponents.TANK_FLUID;

    public static final MoltaReg<DataComponentType<Integer>> STEAM_MB =
            MoltaComponents.STEAM_MB;

    public static final MoltaReg<DataComponentType<Boolean>> BUGGY_SUPERCHARGED =
            MoltaComponents.BUGGY_SUPERCHARGED;

    public static final MoltaReg<DataComponentType<Boolean>> GOGGLES_NIGHT_VISION =
            MoltaComponents.GOGGLES_NIGHT_VISION;

    public static final MoltaReg<DataComponentType<String>> RELAY_STORED =
            MoltaComponents.RELAY_STORED;

    public static final MoltaReg<DataComponentType<MoltaSimpleFluidContent>> NOZZLE_FLUID =
            MoltaComponents.NOZZLE_FLUID;

    public static final MoltaReg<DataComponentType<Boolean>> FORGE_TEMPERED =
            MoltaComponents.FORGE_TEMPERED;

    private ModDataComponents() {
    }

    public static void registerAll(MoltaRegistrar<DataComponentType<?>> registrar) {
        MoltaComponents.registerAll(registrar);
    }
}
