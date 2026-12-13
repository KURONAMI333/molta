package com.kuronami.molta.registry;

import com.kuronami.molta.Molta;
import com.kuronami.molta.entity.LiftCabinEntity;
import com.kuronami.molta.entity.SteamAutomatonEntity;
import com.kuronami.molta.entity.SteamBuggyEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, Molta.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<SteamBuggyEntity>> STEAM_BUGGY =
            ENTITY_TYPES.register("steam_buggy", () -> EntityType.Builder
                    .<SteamBuggyEntity>of(SteamBuggyEntity::new, MobCategory.MISC)
                    .sized(1.5F, 1.1F)
                    .clientTrackingRange(10)
                    .build("steam_buggy"));

    public static final DeferredHolder<EntityType<?>, EntityType<SteamAutomatonEntity>> STEAM_AUTOMATON =
            ENTITY_TYPES.register("steam_automaton", () -> EntityType.Builder
                    .<SteamAutomatonEntity>of(SteamAutomatonEntity::new, MobCategory.MISC)
                    .sized(0.95F, 1.55F)
                    .clientTrackingRange(10)
                    .build("steam_automaton"));

    public static final DeferredHolder<EntityType<?>, EntityType<LiftCabinEntity>> LIFT_CABIN =
            ENTITY_TYPES.register("steam_lift_cabin", () -> EntityType.Builder
                    .<LiftCabinEntity>of(LiftCabinEntity::new, MobCategory.MISC)
                    .sized(1.8F, 0.35F)
                    .clientTrackingRange(10)
                    .build("steam_lift_cabin"));

    private ModEntities() {
    }

    public static void register(IEventBus modEventBus) {
        ENTITY_TYPES.register(modEventBus);
    }
}
