package com.kuronami.molta.forge.adapter;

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
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraftforge.event.ItemAttributeModifierEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.furnace.FurnaceFuelBurnTimeEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;

/**
 * Central Forge 1.20.1 event wiring for common/server gameplay handlers.
 */
@Mod.EventBusSubscriber(modid = Molta.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class MoltaForgeEvents {

    private MoltaForgeEvents() {
    }

    @SubscribeEvent
    public static void onFurnaceFuel(FurnaceFuelBurnTimeEvent event) {
        if (event.getItemStack().is(ModItems.SAWDUST.get())) {
            event.setBurnTime(100);
        } else if (event.getItemStack().is(ModItems.SAWDUST_BRIQUETTE.get())) {
            event.setBurnTime(1600);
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
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        SoundKit.tickDelayed(event.getServer());
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        if (event.level instanceof ServerLevel serverLevel) {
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
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        SteamGearServer.onPlayerTick(event.player);
        ForgeTemperEvents.migrateTemperedInventory(event.player);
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
    public static void onItemAttributeModifiers(ItemAttributeModifierEvent event) {
        ForgeTemperEvents.computeTemperBonusAttributes(event.getItemStack(), event.getSlotType())
                .forEach(event::addModifier);
    }

    @SubscribeEvent
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        float mult = ForgeTemperEvents.breakSpeedMultiplier(event.getEntity().getMainHandItem());
        if (mult != 1.0F) {
            event.setNewSpeed(event.getNewSpeed() * mult);
        }
    }

    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event) {
        ForgeTemperEvents.onTooltip(event.getItemStack(), event.getToolTip());
    }

    @Mod.EventBusSubscriber(modid = Molta.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class ModBus {
        private ModBus() {
        }

        @SubscribeEvent
        public static void onCommonSetup(FMLCommonSetupEvent event) {
            event.enqueueWork(() -> {
                ForgeMoltaPlatform.registerChunkLoadingCallback();
                ComposterBlock.COMPOSTABLES.put(ModItems.SAWDUST.get(), 0.5F);
            });
        }

        @SubscribeEvent
        public static void registerEntityAttributes(EntityAttributeCreationEvent event) {
            event.put(ModEntities.STEAM_AUTOMATON.get(), SteamAutomatonEntity.createAttributes().build());
            event.put(ModEntities.SCAVENGER_BOT.get(), ScavengerBotEntity.createAttributes().build());
            event.put(ModEntities.HARVESTER_BOT.get(), HarvesterBotEntity.createAttributes().build());
        }
    }
}
