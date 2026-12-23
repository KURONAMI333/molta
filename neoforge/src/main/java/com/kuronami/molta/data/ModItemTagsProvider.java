package com.kuronami.molta.data;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.ItemTagsProvider;
import net.minecraft.data.tags.TagsProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;

import java.util.concurrent.CompletableFuture;

public class ModItemTagsProvider extends ItemTagsProvider {
    public ModItemTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider,
            CompletableFuture<TagsProvider.TagLookup<Block>> blockTags) {
        super(output, lookupProvider, blockTags);
    }

    private static TagKey<Item> cTag(String path) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", path));
    }

    private static TagKey<Block> cBlockTag(String path) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("c", path));
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        this.tag(cTag("raw_materials/tin")).add(ModItems.RAW_TIN.get());
        this.tag(cTag("raw_materials/lead")).add(ModItems.RAW_LEAD.get());

        this.tag(cTag("ingots/cast_iron")).add(ModItems.CAST_IRON_INGOT.get());
        this.tag(cTag("ingots/tin")).add(ModItems.TIN_INGOT.get());
        this.tag(cTag("ingots/lead")).add(ModItems.LEAD_INGOT.get());
        this.tag(cTag("ingots/bronze")).add(ModItems.BRONZE_INGOT.get());
        this.tag(cTag("ingots/cinder_gold")).add(ModItems.CINDER_GOLD_INGOT.get());

        this.tag(cTag("nuggets/cast_iron")).add(ModItems.CAST_IRON_NUGGET.get());
        this.tag(cTag("nuggets/tin")).add(ModItems.TIN_NUGGET.get());
        this.tag(cTag("nuggets/lead")).add(ModItems.LEAD_NUGGET.get());
        this.tag(cTag("nuggets/copper")).add(ModItems.COPPER_NUGGET.get());
        this.tag(cTag("nuggets/bronze")).add(ModItems.BRONZE_NUGGET.get());
        this.tag(cTag("nuggets/cinder_gold")).add(ModItems.CINDER_GOLD_NUGGET.get());

        this.tag(cTag("dusts/cast_iron")).add(ModItems.CAST_IRON_DUST.get());
        this.tag(cTag("dusts/tin")).add(ModItems.TIN_DUST.get());
        this.tag(cTag("dusts/lead")).add(ModItems.LEAD_DUST.get());
        this.tag(cTag("dusts/iron")).add(ModItems.IRON_DUST.get());
        this.tag(cTag("dusts/copper")).add(ModItems.COPPER_DUST.get());
        this.tag(cTag("dusts/gold")).add(ModItems.GOLD_DUST.get());
        this.tag(cTag("dusts/coal")).add(ModItems.COAL_DUST.get());
        this.tag(cTag("dusts/bronze")).add(ModItems.BRONZE_DUST.get());
        this.tag(cTag("dusts/cinder_gold")).add(ModItems.CINDER_GOLD_DUST.get());
        this.tag(cTag("dusts/wood")).add(ModItems.SAWDUST.get());

        this.tag(cTag("plates/cast_iron")).add(ModItems.CAST_IRON_PLATE.get());
        this.tag(cTag("plates/tin")).add(ModItems.TIN_PLATE.get());
        this.tag(cTag("plates/lead")).add(ModItems.LEAD_PLATE.get());
        this.tag(cTag("plates/iron")).add(ModItems.IRON_PLATE.get());
        this.tag(cTag("plates/copper")).add(ModItems.COPPER_PLATE.get());
        this.tag(cTag("plates/gold")).add(ModItems.GOLD_PLATE.get());
        this.tag(cTag("plates/bronze")).add(ModItems.BRONZE_PLATE.get());
        this.tag(cTag("plates/cinder_gold")).add(ModItems.CINDER_GOLD_PLATE.get());

        this.tag(cTag("gears/cast_iron")).add(ModItems.CAST_IRON_GEAR.get());
        this.tag(cTag("gears/tin")).add(ModItems.TIN_GEAR.get());
        this.tag(cTag("gears/lead")).add(ModItems.LEAD_GEAR.get());
        this.tag(cTag("gears/iron")).add(ModItems.IRON_GEAR.get());
        this.tag(cTag("gears/copper")).add(ModItems.COPPER_GEAR.get());
        this.tag(cTag("gears/bronze")).add(ModItems.BRONZE_GEAR.get());
        this.tag(cTag("gears/cinder_gold")).add(ModItems.CINDER_GOLD_GEAR.get());

        this.tag(cTag("tools/wrench")).add(ModItems.SMITHING_HAMMER.get());
        this.tag(cTag("tools/wrench")).add(ModItems.STEAM_PILE_HAMMER.get());
        this.tag(cTag("buckets/steam")).add(ModItems.STEAM_BUCKET.get());
        this.tag(cTag("buckets/superheated_steam")).add(ModItems.SUPERHEATED_STEAM_BUCKET.get());
        this.tag(cTag("raw_materials/tantalum")).add(ModItems.RAW_TANTALUM.get());
        this.tag(cTag("raw_materials/palladium")).add(ModItems.RAW_PALLADIUM.get());
        this.tag(cTag("ingots/tantalum")).add(ModItems.TANTALUM_INGOT.get());
        this.tag(cTag("ingots/palladium")).add(ModItems.PALLADIUM_INGOT.get());
        this.tag(cTag("ingots/moltanium")).add(ModItems.MOLTANIUM_INGOT.get());
        this.tag(cTag("nuggets/tantalum")).add(ModItems.TANTALUM_NUGGET.get());
        this.tag(cTag("nuggets/palladium")).add(ModItems.PALLADIUM_NUGGET.get());
        this.tag(cTag("nuggets/moltanium")).add(ModItems.MOLTANIUM_NUGGET.get());
        this.tag(cTag("dusts/tantalum")).add(ModItems.TANTALUM_DUST.get());
        this.tag(cTag("dusts/palladium")).add(ModItems.PALLADIUM_DUST.get());
        this.tag(cTag("dusts/moltanium")).add(ModItems.MOLTANIUM_DUST.get());
        this.tag(cTag("plates/tantalum")).add(ModItems.TANTALUM_PLATE.get());
        this.tag(cTag("plates/palladium")).add(ModItems.PALLADIUM_PLATE.get());
        this.tag(cTag("plates/moltanium")).add(ModItems.MOLTANIUM_PLATE.get());
        this.tag(cTag("gears/tantalum")).add(ModItems.TANTALUM_GEAR.get());
        this.tag(cTag("gears/palladium")).add(ModItems.PALLADIUM_GEAR.get());
        this.tag(cTag("gears/moltanium")).add(ModItems.MOLTANIUM_GEAR.get());

        var hammerIngots = TagKey.create(Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath(Molta.MODID, "hammer_plate_ingots"));
        this.tag(hammerIngots).add(ModItems.CAST_IRON_INGOT.get(), ModItems.TIN_INGOT.get(), ModItems.LEAD_INGOT.get(),
                ModItems.BRONZE_INGOT.get(), ModItems.CINDER_GOLD_INGOT.get());
        this.tag(hammerIngots).add(Items.IRON_INGOT, Items.COPPER_INGOT, Items.GOLD_INGOT);

        TagKey<Item> growthMistPlants = TagKey.create(Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath(Molta.MODID, "growth_mist_plants"));
        this.tag(growthMistPlants)
                .add(ModItems.SAWDUST.get(), Items.WHEAT, Items.SUGAR_CANE, Items.KELP,
                        Items.MOSS_BLOCK, Items.MOSS_CARPET, Items.VINE, Items.SWEET_BERRIES,
                        Items.GLOW_BERRIES, Items.BAMBOO, Items.CACTUS, Items.BROWN_MUSHROOM,
                        Items.RED_MUSHROOM, Items.CRIMSON_FUNGUS, Items.WARPED_FUNGUS,
                        Items.POTATO, Items.CARROT, Items.BEETROOT, Items.PUMPKIN,
                        Items.MELON_SLICE, Items.NETHER_WART, Items.COCOA_BEANS,
                        Items.CHORUS_FRUIT, Items.SEAGRASS, Items.LILY_PAD,
                        Items.SMALL_DRIPLEAF, Items.BIG_DRIPLEAF,
                        Items.TWISTING_VINES, Items.WEEPING_VINES)
                .addOptionalTag(ItemTags.SAPLINGS)
                .addOptionalTag(ItemTags.FLOWERS)
                .addOptionalTag(ItemTags.LEAVES)
                .addOptionalTag(cTag("seeds"))
                .addOptionalTag(cTag("crops"));

        this.tag(ModItems.MACHINE_UPGRADE_MODULES).add(ModItems.STEAM_SAVER_VALVE.get(),
                ModItems.AUTO_EJECT_GEAR.get(), ModItems.BYPRODUCT_SIEVE.get(),
                ModItems.PARALLEL_CHAMBER.get());

        // Curios "back" slot: lets the chestplate armor also be worn as a curio.
        this.tag(TagKey.create(Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath("curios", "back")))
                .add(ModItems.STEAM_BACKTANK.get());
        copy(cBlockTag("ores"), cTag("ores"));
        copy(cBlockTag("ores/tin"), cTag("ores/tin"));
        copy(cBlockTag("ores/lead"), cTag("ores/lead"));
        copy(cBlockTag("ores_in_ground/stone"), cTag("ores_in_ground/stone"));
        copy(cBlockTag("ores_in_ground/deepslate"), cTag("ores_in_ground/deepslate"));
        copy(cBlockTag("storage_blocks"), cTag("storage_blocks"));
        copy(cBlockTag("storage_blocks/raw_tin"), cTag("storage_blocks/raw_tin"));
        copy(cBlockTag("storage_blocks/raw_lead"), cTag("storage_blocks/raw_lead"));
        copy(cBlockTag("storage_blocks/cast_iron"), cTag("storage_blocks/cast_iron"));
        copy(cBlockTag("storage_blocks/tin"), cTag("storage_blocks/tin"));
        copy(cBlockTag("storage_blocks/lead"), cTag("storage_blocks/lead"));
        copy(cBlockTag("storage_blocks/bronze"), cTag("storage_blocks/bronze"));
        copy(cBlockTag("storage_blocks/cinder_gold"), cTag("storage_blocks/cinder_gold"));
        copy(cBlockTag("storage_blocks/tantalum"), cTag("storage_blocks/tantalum"));
        copy(cBlockTag("storage_blocks/palladium"), cTag("storage_blocks/palladium"));
        copy(cBlockTag("storage_blocks/moltanium"), cTag("storage_blocks/moltanium"));

        this.tag(ItemTags.STAIRS).add(ModItems.RIVETED_CAST_IRON_PLATE_STAIRS.get());
        this.tag(ItemTags.STAIRS).add(ModItems.COPPER_TRIMMED_DEEPSLATE_BRICKS_STAIRS.get());
        this.tag(ItemTags.STAIRS).add(ModItems.MOLTANIUM_TILES_STAIRS.get());
        this.tag(ItemTags.SLABS).add(ModItems.MOLTANIUM_TILES_SLAB.get());
        this.tag(ItemTags.SLABS).add(ModItems.RIVETED_CAST_IRON_PLATE_SLAB.get());
        this.tag(ItemTags.SLABS).add(ModItems.COPPER_TRIMMED_DEEPSLATE_BRICKS_SLAB.get());
        this.tag(ItemTags.WALLS).add(ModItems.RIVETED_CAST_IRON_PLATE_WALL.get());
        this.tag(ItemTags.WALLS).add(ModItems.COPPER_TRIMMED_DEEPSLATE_BRICKS_WALL.get());
        this.tag(net.neoforged.neoforge.common.Tags.Items.GLASS_BLOCKS).add(ModItems.FORGED_GLASS.get());
        this.tag(net.neoforged.neoforge.common.Tags.Items.GLASS_BLOCKS_COLORLESS)
                .add(ModItems.FORGED_GLASS.get());
        this.tag(com.kuronami.molta.registry.blockentity.SlagDrainBlockEntity.SLAG_DRAIN_PROTECTED)
                .add(ModItems.CAST_IRON_CRATE.get(), ModItems.BRONZE_CRATE.get())
                .addOptionalTag(ResourceLocation.fromNamespaceAndPath("c", "shulker_boxes"))
                .addOptionalTag(ResourceLocation.fromNamespaceAndPath("sophisticatedbackpacks", "backpacks"))
                .addOptionalTag(ResourceLocation.fromNamespaceAndPath("travelersbackpack", "custom_travelers_backpack"));
    }
}
