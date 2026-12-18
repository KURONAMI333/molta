package com.kuronami.molta.registry;

import com.kuronami.molta.Molta;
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

    public static final DeferredHolder<EntityType<?>, EntityType<com.kuronami.molta.entity.ScavengerBotEntity>> SCAVENGER_BOT =
            ENTITY_TYPES.register("scavenger_bot", () -> EntityType.Builder
                    .<com.kuronami.molta.entity.ScavengerBotEntity>of(
                            com.kuronami.molta.entity.ScavengerBotEntity::new, MobCategory.CREATURE)
                    .sized(0.48F, 0.45F)
                    .clientTrackingRange(10)
                    .build("scavenger_bot"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.kuronami.molta.entity.HarvesterBotEntity>> HARVESTER_BOT =
            ENTITY_TYPES.register("harvester_bot", () -> EntityType.Builder
                    .<com.kuronami.molta.entity.HarvesterBotEntity>of(
                            com.kuronami.molta.entity.HarvesterBotEntity::new, MobCategory.CREATURE)
                    .sized(0.48F, 0.55F)
                    .clientTrackingRange(10)
                    .build("harvester_bot"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.kuronami.molta.entity.SteamDroneEntity>> STEAM_DRONE =
            ENTITY_TYPES.register("steam_drone", () -> EntityType.Builder
                    .<com.kuronami.molta.entity.SteamDroneEntity>of(
                            com.kuronami.molta.entity.SteamDroneEntity::new, MobCategory.MISC)
                    .sized(0.85F, 0.65F)
                    .clientTrackingRange(10)
                    .build("steam_drone"));

    private ModEntities() {
    }

    public static void register(IEventBus modEventBus) {
        ENTITY_TYPES.register(modEventBus);
    }
}
