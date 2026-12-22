package com.kuronami.molta.registry;

import com.kuronami.molta.Molta;
import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.bus.api.IEventBus;
import com.kuronami.molta.transfer.MoltaSimpleFluidContent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModDataComponents {
    public static final DeferredRegister.DataComponents DATA_COMPONENTS =
            DeferredRegister.createDataComponents(Molta.MODID);

    /** Fluid saved on a dropped tank block's item (the broken block's share). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<MoltaSimpleFluidContent>> TANK_FLUID =
            DATA_COMPONENTS.registerComponentType("tank_fluid",
                    builder -> builder.persistent(MoltaSimpleFluidContent.CODEC)
                            .networkSynchronized(MoltaSimpleFluidContent.STREAM_CODEC));

    /** Steam charge (mB) held by a steam backtank. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> STEAM_MB =
            DATA_COMPONENTS.registerComponentType("steam_mb",
                    builder -> builder.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));

    /** Supercharged state carried by a picked-up steam buggy item. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> BUGGY_SUPERCHARGED =
            DATA_COMPONENTS.registerComponentType("buggy_supercharged",
                    builder -> builder.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));

    /** Night-vision toggle state stored on the dwarven goggles. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> GOGGLES_NIGHT_VISION =
            DATA_COMPONENTS.registerComponentType("goggles_night_vision",
                    builder -> builder.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));

    /** Subterranean relay link memorised on the smithing hammer ("dimension@x,y,z"). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> RELAY_STORED =
            DATA_COMPONENTS.registerComponentType("relay_stored",
                    builder -> builder.persistent(Codec.STRING)
                            .networkSynchronized(ByteBufCodecs.STRING_UTF8));

    /** Fluid charge held by the handheld nozzle's built-in tank (type + amount). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<MoltaSimpleFluidContent>> NOZZLE_FLUID =
            DATA_COMPONENTS.registerComponentType("nozzle_fluid",
                    builder -> builder.persistent(MoltaSimpleFluidContent.CODEC)
                            .networkSynchronized(MoltaSimpleFluidContent.STREAM_CODEC));

    /** Permanent dwarven forge-tempered flag carried by a quenched tool, weapon or armour piece. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> FORGE_TEMPERED =
            DATA_COMPONENTS.registerComponentType("forge_tempered",
                    builder -> builder.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));

    private ModDataComponents() {
    }

    public static void register(IEventBus modEventBus) {
        DATA_COMPONENTS.register(modEventBus);
    }
}
