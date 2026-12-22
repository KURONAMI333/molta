package com.kuronami.molta.neoforge.adapter;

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
import com.kuronami.molta.sound.MoltaSoundCues;
import com.kuronami.molta.sound.SoundKit;
import com.kuronami.molta.worldgen.OreWorldgenScanner;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.furnace.FurnaceFuelBurnTimeEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Central NeoForge event wiring for common/server gameplay handlers.
 */
@EventBusSubscriber(modid = Molta.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class MoltaNeoForgeEvents {

    private MoltaNeoForgeEvents() {
    }

    @SubscribeEvent
    public static void onFurnaceFuel(FurnaceFuelBurnTimeEvent event) {
        if (event.getItemStack().is(ModItems.SAWDUST.get())) {
            event.setBurnTime(100);
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ManualStarterEvents.onPlayerJoin(player);
        }
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        OreWorldgenScanner.onServerStarted(event.getServer());
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        SoundKit.clearDelayed();
        MoltaSoundCues.clearCooldowns();
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        OreWorldgenScanner.onServerStopped();
        SteamNetworkManager.onServerStopped();
        SteamGearServer.onServerStopped();
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        SoundKit.tickDelayed(event.getServer());
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel serverLevel) {
            SteamNetworkManager.onLevelTick(serverLevel);
        }
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel serverLevel) {
            SteamNetworkManager.onLevelUnload(serverLevel);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        SteamGearServer.onPlayerTick(event.getEntity());
        ForgeTemperEvents.migrateTemperedInventory(event.getEntity());
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        SteamGearServer.onPlayerLoggedOut(event.getEntity());
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        SteamGearServer.onPlayerChangedDimension(event.getEntity());
    }

    @SubscribeEvent
    public static void onLivingFall(LivingFallEvent event) {
        float multiplier = SteamGearServer.onLivingFall(event.getEntity(), event.getDistance());
        if (multiplier != 1.0F) {
            event.setDamageMultiplier(event.getDamageMultiplier() * multiplier);
        }
    }

    @SubscribeEvent
    public static void onAttackEntity(AttackEntityEvent event) {
        ForgeTemperEvents.onAttackEntity(event.getEntity(), event.getTarget());
    }

    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event) {
        ForgeTemperEvents.onTooltip(event.getItemStack(), event.getToolTip());
    }

    @EventBusSubscriber(modid = Molta.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModBus {
        private ModBus() {
        }

        @SubscribeEvent
        public static void registerTicketControllers(RegisterTicketControllersEvent event) {
            event.register(NeoMoltaPlatform.ANCHOR_CORE_TICKETS);
        }

        @SubscribeEvent
        public static void registerEntityAttributes(EntityAttributeCreationEvent event) {
            event.put(ModEntities.STEAM_AUTOMATON.get(), SteamAutomatonEntity.createAttributes().build());
            event.put(ModEntities.SCAVENGER_BOT.get(), ScavengerBotEntity.createAttributes().build());
            event.put(ModEntities.HARVESTER_BOT.get(), HarvesterBotEntity.createAttributes().build());
        }
    }
}
