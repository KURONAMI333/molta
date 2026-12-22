package com.kuronami.molta;

import com.kuronami.molta.config.MoltaConfig;
import com.kuronami.molta.data.ModAdvancementProvider;
import com.kuronami.molta.data.ModBiomeTagsProvider;
import com.kuronami.molta.data.ModBlockStateProvider;
import com.kuronami.molta.data.ModBlockTagsProvider;
import com.kuronami.molta.data.ModChestLootTableProvider;
import com.kuronami.molta.data.ModDataMapProvider;
import com.kuronami.molta.data.ModFluidTagsProvider;
import com.kuronami.molta.data.ModItemModelProvider;
import com.kuronami.molta.data.ModItemTagsProvider;
import com.kuronami.molta.data.ModLanguageProviderEn;
import com.kuronami.molta.data.ModLanguageProviderJa;
import com.kuronami.molta.data.ModLootTableProvider;
import com.kuronami.molta.data.ModRecipeProvider;
import com.kuronami.molta.entity.SteamAutomatonEntity;
import com.kuronami.molta.item.ManualStarterEvents;
import com.kuronami.molta.neoforge.adapter.NeoMoltaClientPlatform;
import com.kuronami.molta.neoforge.adapter.NeoMoltaNetwork;
import com.kuronami.molta.neoforge.adapter.NeoMoltaPlatform;
import com.kuronami.molta.neoforge.adapter.NeoMoltaTransfer;
import com.kuronami.molta.neoforge.adapter.NeoRegistryBridge;
import com.kuronami.molta.network.steam.SteamNetworkManager;
import com.kuronami.molta.platform.MoltaClientPlatform;
import com.kuronami.molta.platform.MoltaPlatform;
import com.kuronami.molta.registry.ModEntities;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.blockentity.AnchorCoreBlockEntity;
import com.kuronami.molta.sound.MoltaSoundCues;
import com.kuronami.molta.sound.SoundKit;
import com.kuronami.molta.transfer.MoltaTransfer;
import com.kuronami.molta.worldgen.OreWorldgenScanner;
import com.mojang.logging.LogUtils;
import net.minecraft.data.loot.LootTableProvider;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.data.DatapackBuiltinEntriesProvider;
import net.neoforged.neoforge.data.event.GatherDataEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.furnace.FurnaceFuelBurnTimeEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

import java.util.List;
import java.util.Set;

@Mod(Molta.MODID)
public final class Molta {
    public static final String MODID = "molta";
    public static final Logger LOGGER = LogUtils.getLogger();

    static {
        MoltaTransfer.init(NeoMoltaTransfer.INSTANCE);
        MoltaPlatform.init(NeoMoltaPlatform.INSTANCE);
    }

    public Molta(IEventBus modEventBus, ModContainer modContainer) {
        MoltaTransfer.init(NeoMoltaTransfer.INSTANCE);
        MoltaPlatform.init(NeoMoltaPlatform.INSTANCE);
        if (FMLEnvironment.dist.isClient()) {
            MoltaClientPlatform.init(NeoMoltaClientPlatform.INSTANCE);
        }
        modContainer.registerConfig(ModConfig.Type.SERVER, MoltaConfig.spec());
        NeoRegistryBridge.bootstrap(modEventBus);
        modEventBus.addListener(NeoMoltaNetwork::registerPayloads);
        modEventBus.addListener(this::gatherData);
        modEventBus.addListener(Molta::registerAutomatonAttributes);
        modEventBus.addListener(AnchorCoreBlockEntity::registerTicketController);
        NeoForge.EVENT_BUS.addListener(Molta::onFurnaceFuel);
        NeoForge.EVENT_BUS.addListener(ManualStarterEvents::onPlayerLoggedIn);
        NeoForge.EVENT_BUS.addListener(OreWorldgenScanner::onServerStarted);
        NeoForge.EVENT_BUS.addListener(OreWorldgenScanner::onServerStopped);
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class,
                event -> SteamNetworkManager.onServerStopped());
        NeoForge.EVENT_BUS.addListener(LevelTickEvent.Post.class, event -> {
            if (event.getLevel() instanceof ServerLevel serverLevel) {
                SteamNetworkManager.onLevelTick(serverLevel);
            }
        });
        NeoForge.EVENT_BUS.addListener(LevelEvent.Unload.class, event -> {
            if (event.getLevel() instanceof ServerLevel serverLevel) {
                SteamNetworkManager.onLevelUnload(serverLevel);
            }
        });
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class,
                event -> SoundKit.tickDelayed(event.getServer()));
        NeoForge.EVENT_BUS.addListener(ServerStoppingEvent.class, event -> {
            SoundKit.clearDelayed();
            MoltaSoundCues.clearCooldowns();
        });
        LOGGER.info("Molta initialized");
    }

    private static void registerAutomatonAttributes(EntityAttributeCreationEvent event) {
        event.put(ModEntities.STEAM_AUTOMATON.get(), SteamAutomatonEntity.createAttributes().build());
        event.put(ModEntities.SCAVENGER_BOT.get(),
                com.kuronami.molta.entity.ScavengerBotEntity.createAttributes().build());
        event.put(ModEntities.HARVESTER_BOT.get(),
                com.kuronami.molta.entity.HarvesterBotEntity.createAttributes().build());
    }

    private static void onFurnaceFuel(FurnaceFuelBurnTimeEvent event) {
        if (event.getItemStack().is(ModItems.SAWDUST.get())) {
            event.setBurnTime(100);
        }
    }

    private void gatherData(GatherDataEvent event) {
        var generator = event.getGenerator();
        var output = generator.getPackOutput();
        var existingFileHelper = event.getExistingFileHelper();
        var lookup = event.getLookupProvider();

        generator.addProvider(event.includeServer(),
                new DatapackBuiltinEntriesProvider(output, lookup,
                        com.kuronami.molta.data.MoltaBootstrap.builder(), Set.of(MODID)));

        var blockTags = new ModBlockTagsProvider(output, lookup, MODID, existingFileHelper);
        generator.addProvider(event.includeServer(), blockTags);
        generator.addProvider(event.includeServer(),
                new ModFluidTagsProvider(output, lookup, MODID, existingFileHelper));
        generator.addProvider(event.includeServer(),
                new ModItemTagsProvider(output, lookup, blockTags.contentsGetter()));
        generator.addProvider(event.includeServer(),
                new ModBiomeTagsProvider(output, lookup, MODID, existingFileHelper));

        generator.addProvider(event.includeServer(), new ModRecipeProvider(output, lookup));
        generator.addProvider(event.includeServer(), new ModDataMapProvider(output, lookup));
        generator.addProvider(event.includeServer(), new ModAdvancementProvider(output, lookup));
        generator.addProvider(event.includeServer(), new LootTableProvider(output, Set.<ResourceKey<LootTable>>of(),
                List.of(new LootTableProvider.SubProviderEntry(ModLootTableProvider::new,
                                LootContextParamSets.BLOCK),
                        new LootTableProvider.SubProviderEntry(ModChestLootTableProvider::new,
                                LootContextParamSets.CHEST)), lookup));

        generator.addProvider(event.includeClient(),
                new ModBlockStateProvider(output, MODID, existingFileHelper));
        generator.addProvider(event.includeClient(),
                new ModItemModelProvider(output, MODID, existingFileHelper));
        generator.addProvider(event.includeClient(), new ModLanguageProviderEn(output, MODID, "en_us"));
        generator.addProvider(event.includeClient(), new ModLanguageProviderJa(output, MODID, "ja_jp"));
    }
}
