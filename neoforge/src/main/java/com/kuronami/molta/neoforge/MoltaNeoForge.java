package com.kuronami.molta.neoforge;

import com.kuronami.molta.Molta;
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
import com.kuronami.molta.data.ModCompatJsonRecipeProvider;
import com.kuronami.molta.data.ModRecipeProvider;
import com.kuronami.molta.neoforge.adapter.NeoMoltaClientPlatform;
import com.kuronami.molta.neoforge.adapter.NeoMoltaNetwork;
import com.kuronami.molta.neoforge.adapter.NeoMoltaPlatform;
import com.kuronami.molta.neoforge.adapter.NeoMoltaTransfer;
import com.kuronami.molta.neoforge.adapter.NeoRegistryBridge;
import com.kuronami.molta.platform.MoltaClientPlatform;
import com.kuronami.molta.platform.MoltaPlatform;
import com.kuronami.molta.transfer.MoltaTransfer;
import net.minecraft.data.loot.LootTableProvider;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.data.DatapackBuiltinEntriesProvider;
import net.neoforged.neoforge.data.event.GatherDataEvent;

import java.util.List;
import java.util.Set;

@Mod(Molta.MODID)
public final class MoltaNeoForge {

    static {
        MoltaTransfer.init(NeoMoltaTransfer.INSTANCE);
        MoltaPlatform.init(NeoMoltaPlatform.INSTANCE);
    }

    public MoltaNeoForge(IEventBus modEventBus, ModContainer modContainer) {
        MoltaTransfer.init(NeoMoltaTransfer.INSTANCE);
        MoltaPlatform.init(NeoMoltaPlatform.INSTANCE);
        if (FMLEnvironment.dist.isClient()) {
            MoltaClientPlatform.init(NeoMoltaClientPlatform.INSTANCE);
        }
        MoltaConfig.load(net.neoforged.fml.loading.FMLPaths.CONFIGDIR.get());
        NeoRegistryBridge.bootstrap(modEventBus);
        modEventBus.addListener(NeoMoltaNetwork::registerPayloads);
        modEventBus.addListener(this::gatherData);
        Molta.LOGGER.info("Molta initialized (NeoForge)");
    }

    private void gatherData(GatherDataEvent event) {
        var generator = event.getGenerator();
        var output = generator.getPackOutput();
        var existingFileHelper = event.getExistingFileHelper();
        var lookup = event.getLookupProvider();

        generator.addProvider(event.includeServer(),
                new DatapackBuiltinEntriesProvider(output, lookup,
                        com.kuronami.molta.data.MoltaBootstrap.builder(), Set.of(Molta.MODID)));

        var blockTags = new ModBlockTagsProvider(output, lookup, Molta.MODID, existingFileHelper);
        generator.addProvider(event.includeServer(), blockTags);
        generator.addProvider(event.includeServer(),
                new ModFluidTagsProvider(output, lookup, Molta.MODID, existingFileHelper));
        generator.addProvider(event.includeServer(),
                new ModItemTagsProvider(output, lookup, blockTags.contentsGetter()));
        generator.addProvider(event.includeServer(),
                new ModBiomeTagsProvider(output, lookup, Molta.MODID, existingFileHelper));

        generator.addProvider(event.includeServer(), new ModRecipeProvider(output, lookup));
        generator.addProvider(event.includeServer(), new ModCompatJsonRecipeProvider(output));
        generator.addProvider(event.includeServer(), new ModDataMapProvider(output, lookup));
        generator.addProvider(event.includeServer(), new ModAdvancementProvider(output, lookup));
        generator.addProvider(event.includeServer(), new LootTableProvider(output, Set.<ResourceKey<LootTable>>of(),
                List.of(new LootTableProvider.SubProviderEntry(ModLootTableProvider::new,
                                LootContextParamSets.BLOCK),
                        new LootTableProvider.SubProviderEntry(ModChestLootTableProvider::new,
                                LootContextParamSets.CHEST)), lookup));

        generator.addProvider(event.includeClient(),
                new ModBlockStateProvider(output, Molta.MODID, existingFileHelper));
        generator.addProvider(event.includeClient(),
                new ModItemModelProvider(output, Molta.MODID, existingFileHelper));
        generator.addProvider(event.includeClient(), new ModLanguageProviderEn(output, Molta.MODID, "en_us"));
        generator.addProvider(event.includeClient(), new ModLanguageProviderJa(output, Molta.MODID, "ja_jp"));
    }
}
