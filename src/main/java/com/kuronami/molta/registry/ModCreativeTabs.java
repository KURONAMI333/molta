package com.kuronami.molta.registry;

import com.kuronami.molta.Molta;
import com.kuronami.molta.progression.MoltaProgression;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Molta.MODID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MOLTA_TAB =
            CREATIVE_MODE_TABS.register("main", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.molta.main"))
                    .icon(() -> new ItemStack(ModItems.SMITHING_HAMMER.get()))
                    .displayItems((parameters, output) -> {
                        // Progression order is the single source of truth in MoltaProgression.
                        for (MoltaProgression.Entry entry : MoltaProgression.ENTRIES) {
                            Item item = BuiltInRegistries.ITEM.get(
                                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, entry.id()));
                            if (item == Items.AIR) {
                                throw new IllegalStateException(
                                        "MoltaProgression entry is not a registered item: " + entry.id());
                            }
                            output.accept(item);
                        }
                        for (String crate : java.util.List.of("cast_iron_crate", "bronze_crate")) {
                            Item crateItem = BuiltInRegistries.ITEM.get(
                                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, crate));
                            if (crateItem == Items.AIR) {
                                throw new IllegalStateException(
                                        "Metal crate is not a registered item: " + crate);
                            }
                            output.accept(crateItem);
                        }
                        for (String distilled : ModFluids.DISTILLED) {
                            output.accept(ModItems.distilledBucket(distilled).get());
                        }
                        for (String metal : ModBlocks.METALS) {
                            if (ModBlocks.isMetalPresent(parameters.holders(), metal)) {
                                output.accept(ModItems.moltenBucket(metal).get());
                            }
                        }
                    })
                    .build());

    private ModCreativeTabs() {
    }

    public static void register(IEventBus modEventBus) {
        CREATIVE_MODE_TABS.register(modEventBus);
    }
}
