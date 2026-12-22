package com.kuronami.molta.registry;

import com.kuronami.molta.Molta;
import com.kuronami.molta.entity.HarvesterBotEntity;
import com.kuronami.molta.entity.ScavengerBotEntity;
import com.kuronami.molta.entity.SteamAutomatonEntity;
import com.kuronami.molta.entity.SteamBuggyEntity;
import com.kuronami.molta.entity.SteamDroneEntity;
import com.kuronami.molta.registry.bridge.MoltaReg;
import com.kuronami.molta.registry.bridge.MoltaRegistrar;
import com.kuronami.molta.registry.bridge.MoltaRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public final class ModEntities {
    public static final MoltaRegistry<EntityType<?>> ENTITY_TYPES =
            MoltaRegistry.create(Molta.MODID);

    public static final MoltaReg<EntityType<SteamBuggyEntity>> STEAM_BUGGY =
            ENTITY_TYPES.register("steam_buggy", () -> EntityType.Builder
                    .<SteamBuggyEntity>of(SteamBuggyEntity::new, MobCategory.MISC)
                    .sized(1.5F, 1.1F)
                    .clientTrackingRange(10)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(Molta.MODID, "steam_buggy"))));

    public static final MoltaReg<EntityType<SteamAutomatonEntity>> STEAM_AUTOMATON =
            ENTITY_TYPES.register("steam_automaton", () -> EntityType.Builder
                    .<SteamAutomatonEntity>of(SteamAutomatonEntity::new, MobCategory.MISC)
                    .sized(0.95F, 1.55F)
                    .clientTrackingRange(10)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(Molta.MODID, "steam_automaton"))));

    public static final MoltaReg<EntityType<ScavengerBotEntity>> SCAVENGER_BOT =
            ENTITY_TYPES.register("scavenger_bot", () -> EntityType.Builder
                    .<ScavengerBotEntity>of(ScavengerBotEntity::new, MobCategory.CREATURE)
                    .sized(0.48F, 0.45F)
                    .clientTrackingRange(10)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(Molta.MODID, "scavenger_bot"))));

    public static final MoltaReg<EntityType<HarvesterBotEntity>> HARVESTER_BOT =
            ENTITY_TYPES.register("harvester_bot", () -> EntityType.Builder
                    .<HarvesterBotEntity>of(HarvesterBotEntity::new, MobCategory.CREATURE)
                    .sized(0.48F, 0.55F)
                    .clientTrackingRange(10)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(Molta.MODID, "harvester_bot"))));

    public static final MoltaReg<EntityType<SteamDroneEntity>> STEAM_DRONE =
            ENTITY_TYPES.register("steam_drone", () -> EntityType.Builder
                    .<SteamDroneEntity>of(SteamDroneEntity::new, MobCategory.MISC)
                    .sized(0.85F, 0.65F)
                    .clientTrackingRange(10)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(Molta.MODID, "steam_drone"))));

    private ModEntities() {
    }

    public static void registerAll(MoltaRegistrar<EntityType<?>> registrar) {
        ENTITY_TYPES.registerAll(registrar);
    }
}
