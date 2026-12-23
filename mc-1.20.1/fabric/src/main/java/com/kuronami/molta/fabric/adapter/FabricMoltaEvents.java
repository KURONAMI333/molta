package com.kuronami.molta.fabric.adapter;

import com.kuronami.molta.Molta;
import com.kuronami.molta.entity.HarvesterBotEntity;
import com.kuronami.molta.entity.ScavengerBotEntity;
import com.kuronami.molta.entity.SteamAutomatonEntity;
import com.kuronami.molta.event.ForgeTemperEvents;
import com.kuronami.molta.item.ManualStarterEvents;
import com.kuronami.molta.item.SteamGearServer;
import com.kuronami.molta.network.steam.SteamNetworkManager;
import com.kuronami.molta.registry.ModEntities;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.blockentity.AbstractSteamProcessingBlockEntity;
import com.kuronami.molta.registry.blockentity.AnchorCoreBlockEntity;
import com.kuronami.molta.registry.blockentity.CoolingJacketBlockEntity;
import com.kuronami.molta.registry.blockentity.CopperValveBlockEntity;
import com.kuronami.molta.registry.blockentity.FluidPipeBlockEntity;
import com.kuronami.molta.registry.blockentity.LargeBronzeTankBlockEntity;
import com.kuronami.molta.registry.blockentity.LargeBronzeVaultBlockEntity;
import com.kuronami.molta.registry.blockentity.MagmaBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.MagmaCoreBlockEntity;
import com.kuronami.molta.registry.blockentity.PressureDrumBlockEntity;
import com.kuronami.molta.registry.blockentity.SafetyReliefValveBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamBreakerBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamPlacerBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamChargingStandBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamDronePortBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamHarvesterDockBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamScavengerDockBlockEntity;
import com.kuronami.molta.registry.blockentity.SubterraneanRelayBlockEntity;
import com.kuronami.molta.registry.blockentity.WasteHeatBoilerBlockEntity;
import com.kuronami.molta.sound.MoltaSoundCues;
import com.kuronami.molta.sound.SoundKit;
import com.kuronami.molta.worldgen.OreWorldgenScanner;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerBlockEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerWorldEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.item.v1.ModifyItemAttributeModifiersCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.registry.CompostingChanceRegistry;
import net.fabricmc.fabric.api.registry.FuelRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Central Fabric event, entity attribute, worldgen biome modification, fuel
 * and compost registration for common/server gameplay.
 */
public final class FabricMoltaEvents {

    private static final ResourceKey<PlacedFeature> TIN_ORE_PLACED = ResourceKey.create(
            Registries.PLACED_FEATURE, new ResourceLocation(Molta.MODID, "tin_ore"));
    private static final ResourceKey<PlacedFeature> LEAD_ORE_PLACED = ResourceKey.create(
            Registries.PLACED_FEATURE, new ResourceLocation(Molta.MODID, "lead_ore"));

    /**
     * Pending {@code onLoad()} callbacks queued from {@link ServerBlockEntityEvents#BLOCK_ENTITY_LOAD}.
     * Fabric fires {@code BLOCK_ENTITY_LOAD} synchronously inside {@code LevelChunk#setBlockEntity}
     * while a chunk is still mid-load, so deferring dispatch to {@link ServerTickEvents#START_WORLD_TICK}
     * mirrors NeoForge's {@code pendingFreshBlockEntities} and prevents chunk-load deadlocks when
     * {@code SteamNetworkManager} inspects neighbours.
     */
    private static final Map<ServerLevel, List<BlockEntity>> PENDING_BE_LOADS = new IdentityHashMap<>();

    private FabricMoltaEvents() {
    }

    public static void registerAll() {
        registerEntityAttributes();
        registerFuelAndCompost();
        registerBiomeModifications();
        registerBlockEntityLifecycle();
        registerServerAndWorldEvents();
        registerPlayerAndCombatEvents();
    }

    private static void registerEntityAttributes() {
        FabricDefaultAttributeRegistry.register(
                ModEntities.STEAM_AUTOMATON.get(), SteamAutomatonEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(
                ModEntities.SCAVENGER_BOT.get(), ScavengerBotEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(
                ModEntities.HARVESTER_BOT.get(), HarvesterBotEntity.createAttributes());
    }

    private static void registerFuelAndCompost() {
        FuelRegistry.INSTANCE.add(ModItems.SAWDUST.get(), 100);
        FuelRegistry.INSTANCE.add(ModItems.SAWDUST_BRIQUETTE.get(), 1600);
        CompostingChanceRegistry.INSTANCE.add(ModItems.SAWDUST.get(), 0.5F);
    }

    private static void registerBiomeModifications() {
        BiomeModifications.addFeature(
                BiomeSelectors.foundInOverworld(),
                GenerationStep.Decoration.UNDERGROUND_ORES,
                TIN_ORE_PLACED);
        BiomeModifications.addFeature(
                BiomeSelectors.foundInOverworld(),
                GenerationStep.Decoration.UNDERGROUND_ORES,
                LEAD_ORE_PLACED);
    }

    private static void registerBlockEntityLifecycle() {
        ServerBlockEntityEvents.BLOCK_ENTITY_LOAD.register((be, world) -> {
            if (needsOnLoad(be)) {
                PENDING_BE_LOADS.computeIfAbsent(world, k -> new ArrayList<>()).add(be);
            }
        });
        ServerBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register((be, world) -> dispatchBlockEntityUnload(be));
        ServerTickEvents.START_WORLD_TICK.register(FabricMoltaEvents::flushPendingBlockEntityLoads);
    }

    private static boolean needsOnLoad(BlockEntity be) {
        return be instanceof AbstractSteamProcessingBlockEntity
                || be instanceof AnchorCoreBlockEntity
                || be instanceof CoolingJacketBlockEntity
                || be instanceof CopperValveBlockEntity
                || be instanceof FluidPipeBlockEntity
                || be instanceof LargeBronzeTankBlockEntity
                || be instanceof LargeBronzeVaultBlockEntity
                || be instanceof MagmaBoilerBlockEntity
                || be instanceof MagmaCoreBlockEntity
                || be instanceof PressureDrumBlockEntity
                || be instanceof SafetyReliefValveBlockEntity
                || be instanceof SteamBoilerBlockEntity
                || be instanceof SteamBreakerBlockEntity
                || be instanceof SteamPlacerBlockEntity
                || be instanceof SteamChargingStandBlockEntity
                || be instanceof SteamDronePortBlockEntity
                || be instanceof SteamHarvesterDockBlockEntity
                || be instanceof SteamScavengerDockBlockEntity
                || be instanceof SubterraneanRelayBlockEntity
                || be instanceof WasteHeatBoilerBlockEntity;
    }

    private static void flushPendingBlockEntityLoads(ServerLevel world) {
        List<BlockEntity> pending = PENDING_BE_LOADS.remove(world);
        if (pending == null || pending.isEmpty()) {
            return;
        }
        for (BlockEntity be : pending) {
            if (!be.isRemoved() && be.getLevel() == world && world.isLoaded(be.getBlockPos())) {
                dispatchBlockEntityLoad(be);
            }
        }
    }

    private static void dispatchBlockEntityLoad(BlockEntity be) {
        if (be instanceof AbstractSteamProcessingBlockEntity machine) {
            machine.onLoad();
        } else if (be instanceof AnchorCoreBlockEntity anchor) {
            anchor.onLoad();
        } else if (be instanceof CoolingJacketBlockEntity jacket) {
            jacket.onLoad();
        } else if (be instanceof CopperValveBlockEntity valve) {
            valve.onLoad();
        } else if (be instanceof FluidPipeBlockEntity pipe) {
            pipe.onLoad();
        } else if (be instanceof LargeBronzeTankBlockEntity tank) {
            tank.onLoad();
        } else if (be instanceof LargeBronzeVaultBlockEntity vault) {
            vault.onLoad();
        } else if (be instanceof MagmaBoilerBlockEntity magmaBoiler) {
            magmaBoiler.onLoad();
        } else if (be instanceof MagmaCoreBlockEntity magmaCore) {
            magmaCore.onLoad();
        } else if (be instanceof PressureDrumBlockEntity drum) {
            drum.onLoad();
        } else if (be instanceof SafetyReliefValveBlockEntity relief) {
            relief.onLoad();
        } else if (be instanceof SteamBoilerBlockEntity boiler) {
            boiler.onLoad();
        } else if (be instanceof SteamBreakerBlockEntity breaker) {
            breaker.onLoad();
        } else if (be instanceof SteamPlacerBlockEntity placer) {
            placer.onLoad();
        } else if (be instanceof SteamChargingStandBlockEntity stand) {
            stand.onLoad();
        } else if (be instanceof SteamDronePortBlockEntity dronePort) {
            dronePort.onLoad();
        } else if (be instanceof SteamHarvesterDockBlockEntity harvesterDock) {
            harvesterDock.onLoad();
        } else if (be instanceof SteamScavengerDockBlockEntity scavengerDock) {
            scavengerDock.onLoad();
        } else if (be instanceof SubterraneanRelayBlockEntity relay) {
            relay.onLoad();
        } else if (be instanceof WasteHeatBoilerBlockEntity wasteHeat) {
            wasteHeat.onLoad();
        }
    }

    private static void dispatchBlockEntityUnload(BlockEntity be) {
        if (be instanceof CopperValveBlockEntity valve) {
            valve.onChunkUnloaded();
        } else if (be instanceof FluidPipeBlockEntity pipe) {
            pipe.onChunkUnloaded();
        } else if (be instanceof PressureDrumBlockEntity drum) {
            drum.onChunkUnloaded();
        }
    }

    private static void registerServerAndWorldEvents() {
        ServerTickEvents.END_WORLD_TICK.register(SteamNetworkManager::onLevelTick);
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            SoundKit.tickDelayed(server);
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                SteamGearServer.onPlayerTick(player);
            }
        });

        ServerWorldEvents.LOAD.register((server, world) -> AnchorCoreChunkSavedData.reapplyTickets(world));
        ServerWorldEvents.UNLOAD.register((server, world) -> {
            PENDING_BE_LOADS.remove(world);
            SteamNetworkManager.onLevelUnload(world);
        });

        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            OreWorldgenScanner.onServerStarted(server);
            for (ServerLevel level : server.getAllLevels()) {
                AnchorCoreChunkSavedData.reapplyTickets(level);
            }
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            SoundKit.clearDelayed();
            MoltaSoundCues.clearCooldowns();
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            PENDING_BE_LOADS.clear();
            OreWorldgenScanner.onServerStopped();
            SteamNetworkManager.onServerStopped();
            SteamGearServer.onServerStopped();
        });
    }

    private static void registerPlayerAndCombatEvents() {
        ServerPlayConnectionEvents.JOIN.register(
                (handler, sender, server) -> ManualStarterEvents.onPlayerJoin(handler.getPlayer()));
        ServerPlayConnectionEvents.DISCONNECT.register(
                (handler, server) -> SteamGearServer.onPlayerLoggedOut(handler.getPlayer()));
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register(
                (player, origin, destination) -> SteamGearServer.onPlayerChangedDimension(player));
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (!world.isClientSide() && !player.isSpectator()) {
                ForgeTemperEvents.onAttackEntity(player, entity);
            }
            return InteractionResult.PASS;
        });
        ModifyItemAttributeModifiersCallback.EVENT.register((stack, slot, modifiers) ->
                modifiers.putAll(ForgeTemperEvents.computeTemperBonusAttributes(stack, slot)));
    }
}
