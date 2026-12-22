package com.kuronami.molta.registry.bridge;

import com.kuronami.molta.Molta;
import com.kuronami.molta.transfer.MoltaSimpleFluidContent;
import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.codec.ByteBufCodecs;

import java.util.function.UnaryOperator;

/**
 * Loader-neutral single source of truth for Molta's 7 item {@link DataComponentType}s.
 */
public final class MoltaComponents {

    public static final MoltaRegistry<DataComponentType<?>> DATA_COMPONENTS =
            MoltaRegistry.create(Molta.MODID);

    /** Fluid saved on a dropped tank block's item (the broken block's share). */
    public static final MoltaReg<DataComponentType<MoltaSimpleFluidContent>> TANK_FLUID =
            registerComponentType("tank_fluid",
                    builder -> builder.persistent(MoltaSimpleFluidContent.CODEC)
                            .networkSynchronized(MoltaSimpleFluidContent.STREAM_CODEC));

    /** Steam charge (mB) held by a steam backtank or buggy item. */
    public static final MoltaReg<DataComponentType<Integer>> STEAM_MB =
            registerComponentType("steam_mb",
                    builder -> builder.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));

    /** Supercharged state carried by a picked-up steam buggy item. */
    public static final MoltaReg<DataComponentType<Boolean>> BUGGY_SUPERCHARGED =
            registerComponentType("buggy_supercharged",
                    builder -> builder.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));

    /** Night-vision toggle state stored on the dwarven goggles. */
    public static final MoltaReg<DataComponentType<Boolean>> GOGGLES_NIGHT_VISION =
            registerComponentType("goggles_night_vision",
                    builder -> builder.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));

    /** Subterranean relay link memorised on the smithing hammer ("dimension@x,y,z"). */
    public static final MoltaReg<DataComponentType<String>> RELAY_STORED =
            registerComponentType("relay_stored",
                    builder -> builder.persistent(Codec.STRING)
                            .networkSynchronized(ByteBufCodecs.STRING_UTF8));

    /** Fluid charge held by the handheld nozzle's built-in tank (type + amount). */
    public static final MoltaReg<DataComponentType<MoltaSimpleFluidContent>> NOZZLE_FLUID =
            registerComponentType("nozzle_fluid",
                    builder -> builder.persistent(MoltaSimpleFluidContent.CODEC)
                            .networkSynchronized(MoltaSimpleFluidContent.STREAM_CODEC));

    /** Permanent dwarven forge-tempered flag carried by a quenched tool, weapon or armour piece. */
    public static final MoltaReg<DataComponentType<Boolean>> FORGE_TEMPERED =
            registerComponentType("forge_tempered",
                    builder -> builder.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));

    private MoltaComponents() {
    }

    private static <D> MoltaReg<DataComponentType<D>> registerComponentType(
            String name, UnaryOperator<DataComponentType.Builder<D>> builder) {
        return DATA_COMPONENTS.register(name, () -> builder.apply(DataComponentType.builder()).build());
    }

    public static void registerAll(MoltaRegistrar<DataComponentType<?>> registrar) {
        DATA_COMPONENTS.registerAll(registrar);
    }
}
