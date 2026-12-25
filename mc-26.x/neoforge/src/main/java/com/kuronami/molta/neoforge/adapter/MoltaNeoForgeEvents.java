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
import com.kuronami.molta.registry.ModRecipeTypes;
import com.kuronami.molta.sound.MoltaSoundCues;
import com.kuronami.molta.sound.SoundKit;
import com.kuronami.molta.worldgen.OreWorldgenScanner;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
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
@EventBusSubscriber(modid = Molta.MODID)
public final class MoltaNeoForgeEvents {

    private MoltaNeoForgeEvents() {
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ManualStarterEvents.onPlayerJoin(player);
        }
    }

    /**
     * Requests Molta's own recipe types, plus vanilla crafting so the client
     * can resolve dynamic sawing recipes (log to planks), so the client
     * receives them and can rebuild {@code MoltaClientRecipeCache} in
     * RecipesReceivedEvent. The client level no longer exposes a RecipeManager
     * in 26.x.
     */
    @SubscribeEvent
    public static void onDatapackSync(OnDatapackSyncEvent event) {
        event.sendRecipes(
                RecipeType.CRAFTING,
                ModRecipeTypes.CRUSHING.get(),
                ModRecipeTypes.STEAM_SMELTING.get(),
                ModRecipeTypes.ROLLING.get(),
                ModRecipeTypes.MELTING.get(),
                ModRecipeTypes.ALLOYING.get(),
                ModRecipeTypes.CASTING.get(),
                ModRecipeTypes.WASHING.get(),
                ModRecipeTypes.SAWING.get(),
                ModRecipeTypes.DISTILLING.get(),
                ModRecipeTypes.DIGESTING.get(),
                ModRecipeTypes.QUENCHING.get(),
                ModRecipeTypes.CORE_FORGING.get());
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
        float multiplier = SteamGearServer.onLivingFall(event.getEntity(), (float) event.getDistance());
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

    @EventBusSubscriber(modid = Molta.MODID)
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
