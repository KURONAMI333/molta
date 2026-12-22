package com.kuronami.molta.registry;

import com.kuronami.molta.Molta;
import com.kuronami.molta.platform.MoltaPlatform;
import com.kuronami.molta.progression.MoltaProgression;
import com.kuronami.molta.registry.bridge.MoltaReg;
import com.kuronami.molta.registry.bridge.MoltaRegistrar;
import com.kuronami.molta.registry.bridge.MoltaRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class ModCreativeTabs {
    public static final MoltaRegistry<CreativeModeTab> CREATIVE_MODE_TABS =
            MoltaRegistry.create(Molta.MODID);

    public static final MoltaReg<CreativeModeTab> MOLTA_TAB =
            CREATIVE_MODE_TABS.register("main", () -> MoltaPlatform.get().createCreativeTabBuilder()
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

    public static void registerAll(MoltaRegistrar<CreativeModeTab> registrar) {
        CREATIVE_MODE_TABS.registerAll(registrar);
    }
}
