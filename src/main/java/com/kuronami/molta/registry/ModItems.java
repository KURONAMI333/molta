package com.kuronami.molta.registry;

import com.kuronami.molta.Molta;
import com.kuronami.molta.item.DwarvenBootsItem;
import com.kuronami.molta.item.DwarvenGogglesItem;
import com.kuronami.molta.item.DwarvenGreavesItem;
import com.kuronami.molta.item.EngineersManualItem;
import com.kuronami.molta.item.GeoMachineBlockItem;
import com.kuronami.molta.item.HandheldNozzleItem;
import com.kuronami.molta.item.HighPressureGrappleItem;
import com.kuronami.molta.item.OverpressureBootsItem;
import com.kuronami.molta.item.OverpressureChestplateItem;
import com.kuronami.molta.item.OverpressureGogglesHelmetItem;
import com.kuronami.molta.item.OverpressureLeggingsItem;
import com.kuronami.molta.item.SeismicSonarHammerItem;
import com.kuronami.molta.item.SteamBacktankItem;
import com.kuronami.molta.item.SteamGrappleItem;
import com.kuronami.molta.item.SteamPileHammerItem;
import com.kuronami.molta.item.SmithingHammerItem;
import com.kuronami.molta.item.SteamBucketItem;
import com.kuronami.molta.item.SteamAutomatonCoreItem;
import com.kuronami.molta.item.SteamBuggyItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Molta.MODID);

    public static final java.util.Map<String, DeferredItem<net.minecraft.world.item.BucketItem>> MOLTEN_BUCKETS =
            new java.util.LinkedHashMap<>();

    static {
        for (String metal : ModBlocks.METALS) {
            MOLTEN_BUCKETS.put(metal, ITEMS.registerItem("molten_" + metal + "_bucket",
                    props -> new net.minecraft.world.item.BucketItem(ModFluids.sourceFor(metal).get(),
                            props.craftRemainder(net.minecraft.world.item.Items.BUCKET).stacksTo(1)),
                    new Item.Properties()));
        }
    }

    public static DeferredItem<net.minecraft.world.item.BucketItem> moltenBucket(String metal) {
        return MOLTEN_BUCKETS.get(metal);
    }

    public static final DeferredItem<BlockItem> TIN_ORE = ITEMS.registerSimpleBlockItem(ModBlocks.TIN_ORE);
    public static final DeferredItem<BlockItem> DEEPSLATE_TIN_ORE = ITEMS.registerSimpleBlockItem(ModBlocks.DEEPSLATE_TIN_ORE);
    public static final DeferredItem<BlockItem> LEAD_ORE = ITEMS.registerSimpleBlockItem(ModBlocks.LEAD_ORE);
    public static final DeferredItem<BlockItem> DEEPSLATE_LEAD_ORE = ITEMS.registerSimpleBlockItem(ModBlocks.DEEPSLATE_LEAD_ORE);
    public static final DeferredItem<BlockItem> RAW_TIN_BLOCK = ITEMS.registerSimpleBlockItem(ModBlocks.RAW_TIN_BLOCK);
    public static final DeferredItem<BlockItem> RAW_LEAD_BLOCK = ITEMS.registerSimpleBlockItem(ModBlocks.RAW_LEAD_BLOCK);
    public static final DeferredItem<BlockItem> CAST_IRON_BLOCK = ITEMS.registerSimpleBlockItem(ModBlocks.CAST_IRON_BLOCK);
    public static final DeferredItem<BlockItem> TIN_BLOCK = ITEMS.registerSimpleBlockItem(ModBlocks.TIN_BLOCK);
    public static final DeferredItem<BlockItem> LEAD_BLOCK = ITEMS.registerSimpleBlockItem(ModBlocks.LEAD_BLOCK);
    public static final DeferredItem<BlockItem> CAST_IRON_CASING = ITEMS.registerSimpleBlockItem(ModBlocks.CAST_IRON_CASING);
    public static final DeferredItem<BlockItem> BRONZE_BLOCK = ITEMS.registerSimpleBlockItem(ModBlocks.BRONZE_BLOCK);
    public static final DeferredItem<BlockItem> BRONZE_CASING = ITEMS.registerSimpleBlockItem(ModBlocks.BRONZE_CASING);
    public static final DeferredItem<BlockItem> CINDER_GOLD_BLOCK = ITEMS.registerSimpleBlockItem(ModBlocks.CINDER_GOLD_BLOCK);
    public static final DeferredItem<BlockItem> RIVETED_CAST_IRON_PLATE = ITEMS.registerSimpleBlockItem(ModBlocks.RIVETED_CAST_IRON_PLATE);
    public static final DeferredItem<BlockItem> RIVETED_CAST_IRON_PLATE_STAIRS = ITEMS.registerSimpleBlockItem(ModBlocks.RIVETED_CAST_IRON_PLATE_STAIRS);
    public static final DeferredItem<BlockItem> RIVETED_CAST_IRON_PLATE_SLAB = ITEMS.registerSimpleBlockItem(ModBlocks.RIVETED_CAST_IRON_PLATE_SLAB);
    public static final DeferredItem<BlockItem> RIVETED_CAST_IRON_PLATE_WALL = ITEMS.registerSimpleBlockItem(ModBlocks.RIVETED_CAST_IRON_PLATE_WALL);
    public static final DeferredItem<BlockItem> CAST_IRON_GRATE = ITEMS.registerSimpleBlockItem(ModBlocks.CAST_IRON_GRATE);
    public static final DeferredItem<BlockItem> COPPER_TRIMMED_DEEPSLATE_BRICKS = ITEMS.registerSimpleBlockItem(ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS);
    public static final DeferredItem<BlockItem> COPPER_TRIMMED_DEEPSLATE_BRICKS_STAIRS = ITEMS.registerSimpleBlockItem(ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS_STAIRS);
    public static final DeferredItem<BlockItem> COPPER_TRIMMED_DEEPSLATE_BRICKS_SLAB = ITEMS.registerSimpleBlockItem(ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS_SLAB);
    public static final DeferredItem<BlockItem> COPPER_TRIMMED_DEEPSLATE_BRICKS_WALL = ITEMS.registerSimpleBlockItem(ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS_WALL);
    public static final DeferredItem<BlockItem> DECORATIVE_CHIMNEY = ITEMS.registerSimpleBlockItem(ModBlocks.DECORATIVE_CHIMNEY);
    public static final DeferredItem<BlockItem> FORGED_GLASS = ITEMS.registerSimpleBlockItem(ModBlocks.FORGED_GLASS);
    public static final DeferredItem<BlockItem> STEAM_LANTERN = ITEMS.registerSimpleBlockItem(ModBlocks.STEAM_LANTERN);
    public static final DeferredItem<BlockItem> FORGED_PILLAR = ITEMS.registerSimpleBlockItem(ModBlocks.FORGED_PILLAR);
    public static final DeferredItem<BlockItem> EMBER_GRATE = ITEMS.registerSimpleBlockItem(ModBlocks.EMBER_GRATE);
    public static final DeferredItem<BlockItem> GILDED_FORGE_TILES = ITEMS.registerSimpleBlockItem(ModBlocks.GILDED_FORGE_TILES);
    public static final DeferredItem<BlockItem> GILDED_FORGE_TILES_STAIRS = ITEMS.registerSimpleBlockItem(ModBlocks.GILDED_FORGE_TILES_STAIRS);
    public static final DeferredItem<BlockItem> GILDED_FORGE_TILES_SLAB = ITEMS.registerSimpleBlockItem(ModBlocks.GILDED_FORGE_TILES_SLAB);
    public static final DeferredItem<BlockItem> BRASS_SCONCE = ITEMS.registerSimpleBlockItem(ModBlocks.BRASS_SCONCE);
    public static final DeferredItem<BlockItem> STEAM_VENT_GRATE = ITEMS.registerSimpleBlockItem(ModBlocks.STEAM_VENT_GRATE);
    public static final DeferredItem<BlockItem> CARVED_DWARVEN_KEYSTONE = ITEMS.registerSimpleBlockItem(ModBlocks.CARVED_DWARVEN_KEYSTONE);
    public static final DeferredItem<BlockItem> WATER_INTAKE = ITEMS.registerSimpleBlockItem(ModBlocks.WATER_INTAKE);
    public static final DeferredItem<BlockItem> CAST_IRON_FLUID_PIPE = ITEMS.registerSimpleBlockItem(ModBlocks.CAST_IRON_FLUID_PIPE);
    public static final DeferredItem<BlockItem> CAST_IRON_ITEM_PIPE = ITEMS.registerSimpleBlockItem(ModBlocks.CAST_IRON_ITEM_PIPE);
    public static final DeferredItem<BlockItem> COPPER_VALVE = ITEMS.registerSimpleBlockItem(ModBlocks.COPPER_VALVE);
    public static final DeferredItem<BlockItem> PRESSURE_GAUGE = ITEMS.registerSimpleBlockItem(ModBlocks.PRESSURE_GAUGE);
    public static final DeferredItem<BlockItem> PRESSURE_REGULATOR = ITEMS.registerSimpleBlockItem(ModBlocks.PRESSURE_REGULATOR);
    public static final DeferredItem<BlockItem> STEAM_CONDENSER = ITEMS.registerSimpleBlockItem(ModBlocks.STEAM_CONDENSER);
    public static final DeferredItem<BlockItem> CAST_IRON_TANK = ITEMS.registerSimpleBlockItem(ModBlocks.CAST_IRON_TANK);
    public static final DeferredItem<BlockItem> MOLTEN_TROUGH = ITEMS.registerSimpleBlockItem(ModBlocks.MOLTEN_TROUGH);
    public static final DeferredItem<BlockItem> MOLTEN_SPOUT = ITEMS.registerSimpleBlockItem(ModBlocks.MOLTEN_SPOUT);
    public static final DeferredItem<GeoMachineBlockItem> STEAM_BOILER = ITEMS.registerItem("steam_boiler",
            props -> new GeoMachineBlockItem(ModBlocks.STEAM_BOILER.get(), "steam_boiler", props),
            new Item.Properties());
    public static final DeferredItem<GeoMachineBlockItem> STEAM_CRUSHER = ITEMS.registerItem("steam_crusher",
            props -> new GeoMachineBlockItem(ModBlocks.STEAM_CRUSHER.get(), "steam_crusher", props),
            new Item.Properties());
    public static final DeferredItem<GeoMachineBlockItem> STEAM_FURNACE = ITEMS.registerItem("steam_furnace",
            props -> new GeoMachineBlockItem(ModBlocks.STEAM_FURNACE.get(), "steam_furnace", props),
            new Item.Properties());
    public static final DeferredItem<GeoMachineBlockItem> STEAM_ROLLER = ITEMS.registerItem("steam_roller",
            props -> new GeoMachineBlockItem(ModBlocks.STEAM_ROLLER.get(), "steam_roller", props),
            new Item.Properties());
    public static final DeferredItem<GeoMachineBlockItem> ANCHOR_CORE = ITEMS.registerItem("anchor_core",
            props -> new GeoMachineBlockItem(ModBlocks.ANCHOR_CORE.get(), "anchor_core", props),
            new Item.Properties());
    public static final DeferredItem<GeoMachineBlockItem> SUBTERRANEAN_RELAY = ITEMS.registerItem("subterranean_relay",
            props -> new GeoMachineBlockItem(ModBlocks.SUBTERRANEAN_RELAY.get(), "subterranean_relay", props),
            new Item.Properties());
    public static final DeferredItem<GeoMachineBlockItem> GREAT_FORGE_PRESS = ITEMS.registerItem("great_forge_press",
            props -> new GeoMachineBlockItem(ModBlocks.GREAT_FORGE_PRESS.get(), "great_forge_press", props),
            new Item.Properties());
    public static final DeferredItem<GeoMachineBlockItem> PRESSURE_DRUM = ITEMS.registerItem("pressure_drum",
            props -> new GeoMachineBlockItem(ModBlocks.PRESSURE_DRUM.get(), "pressure_drum", props),
            new Item.Properties());
    public static final DeferredItem<GeoMachineBlockItem> SAFETY_RELIEF_VALVE = ITEMS.registerItem("safety_relief_valve",
            props -> new GeoMachineBlockItem(ModBlocks.SAFETY_RELIEF_VALVE.get(), "safety_relief_valve", props),
            new Item.Properties());
    public static final DeferredItem<GeoMachineBlockItem> STEAM_ASSEMBLER = ITEMS.registerItem("steam_assembler",
            props -> new GeoMachineBlockItem(ModBlocks.STEAM_ASSEMBLER.get(), "steam_assembler", props),
            new Item.Properties());
    public static final DeferredItem<GeoMachineBlockItem> ORE_WASHER = ITEMS.registerItem("ore_washer",
            props -> new GeoMachineBlockItem(ModBlocks.ORE_WASHER.get(), "ore_washer", props),
            new Item.Properties());
    public static final DeferredItem<GeoMachineBlockItem> STEAM_SAW = ITEMS.registerItem("steam_saw",
            props -> new GeoMachineBlockItem(ModBlocks.STEAM_SAW.get(), "steam_saw", props),
            new Item.Properties());
    public static final DeferredItem<GeoMachineBlockItem> STEAM_PUMP = ITEMS.registerItem("steam_pump",
            props -> new GeoMachineBlockItem(ModBlocks.STEAM_PUMP.get(), "steam_pump", props),
            new Item.Properties());
    public static final DeferredItem<GeoMachineBlockItem> HEAVY_BLAST_DOOR = ITEMS.registerItem("heavy_blast_door",
            props -> new GeoMachineBlockItem(ModBlocks.HEAVY_BLAST_DOOR.get(), "heavy_blast_door", props),
            new Item.Properties());
    public static final DeferredItem<GeoMachineBlockItem> CRUCIBLE_MELTER = ITEMS.registerItem("crucible_melter",
            props -> new GeoMachineBlockItem(ModBlocks.CRUCIBLE_MELTER.get(), "crucible_melter", props),
            new Item.Properties());
    public static final DeferredItem<GeoMachineBlockItem> ALLOY_MIXER = ITEMS.registerItem("alloy_mixer",
            props -> new GeoMachineBlockItem(ModBlocks.ALLOY_MIXER.get(), "alloy_mixer", props),
            new Item.Properties());
    public static final DeferredItem<GeoMachineBlockItem> CASTING_STAMPER = ITEMS.registerItem("casting_stamper",
            props -> new GeoMachineBlockItem(ModBlocks.CASTING_STAMPER.get(), "casting_stamper", props),
            new Item.Properties());

    public static final DeferredItem<GeoMachineBlockItem> MAGMA_BOILER = ITEMS.registerItem("magma_boiler",
            props -> new GeoMachineBlockItem(ModBlocks.MAGMA_BOILER.get(), "magma_boiler", props),
            new Item.Properties());
    public static final DeferredItem<GeoMachineBlockItem> WASTE_HEAT_BOILER = ITEMS.registerItem("waste_heat_boiler",
            props -> new GeoMachineBlockItem(ModBlocks.WASTE_HEAT_BOILER.get(), "waste_heat_boiler", props),
            new Item.Properties());
    public static final DeferredItem<GeoMachineBlockItem> AUXILIARY_BURNER = ITEMS.registerItem("auxiliary_burner",
            props -> new GeoMachineBlockItem(ModBlocks.AUXILIARY_BURNER.get(), "auxiliary_burner", props),
            new Item.Properties());
    public static final DeferredItem<GeoMachineBlockItem> SIDE_PORT = ITEMS.registerItem("side_port",
            props -> new GeoMachineBlockItem(ModBlocks.SIDE_PORT.get(), "side_port", props),
            new Item.Properties());
    public static final DeferredItem<BlockItem> BRONZE_FLUID_PIPE = ITEMS.registerSimpleBlockItem(ModBlocks.BRONZE_FLUID_PIPE);
    public static final DeferredItem<BlockItem> BRONZE_ITEM_PIPE = ITEMS.registerSimpleBlockItem(ModBlocks.BRONZE_ITEM_PIPE);
    public static final DeferredItem<BlockItem> ITEM_FILTER = ITEMS.registerSimpleBlockItem(ModBlocks.ITEM_FILTER);
    public static final DeferredItem<BlockItem> FLUID_FILTER = ITEMS.registerSimpleBlockItem(ModBlocks.FLUID_FILTER);

    public static final DeferredItem<Item> STEAM_SAVER_VALVE = ITEMS.registerItem("steam_saver_valve",
            Item::new, new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> BYPRODUCT_SIEVE = ITEMS.registerItem("byproduct_sieve",
            Item::new, new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> OVERPRESSURE_CORE = ITEMS.registerItem("overpressure_core",
            Item::new, new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> AUTO_EJECT_GEAR = ITEMS.registerItem("auto_eject_gear",
            Item::new, new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> PARALLEL_CHAMBER = ITEMS.registerItem("parallel_chamber",
            Item::new, new Item.Properties().stacksTo(3));
    public static final DeferredItem<Item> BUGGY_SUPERCHARGER = ITEMS.registerItem("buggy_supercharger",
            Item::new, new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> BUGGY_DRILL_MODULE = ITEMS.registerItem("buggy_drill_module",
            Item::new, new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> BUGGY_TANK_MODULE = ITEMS.registerItem("buggy_tank_module",
            Item::new, new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> BUGGY_SONAR_TOWER = ITEMS.registerItem("buggy_sonar_tower",
            Item::new, new Item.Properties().stacksTo(1));
    public static final DeferredItem<GeoMachineBlockItem> COPPER_BELLOWS = ITEMS.registerItem("copper_bellows",
            props -> new GeoMachineBlockItem(ModBlocks.COPPER_BELLOWS.get(), "copper_bellows", props),
            new Item.Properties());
    public static final DeferredItem<GeoMachineBlockItem> GAUGE_DIAL = ITEMS.registerItem("gauge_dial",
            props -> new GeoMachineBlockItem(ModBlocks.GAUGE_DIAL.get(), "gauge_dial", props),
            new Item.Properties());

    /** GUI module slot whitelist: only items in this tag may enter a machine module slot. */
    public static final net.minecraft.tags.TagKey<Item> MACHINE_UPGRADE_MODULES = net.minecraft.tags.TagKey.create(
            net.minecraft.core.registries.Registries.ITEM,
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Molta.MODID, "machine_upgrade_modules"));

    public static final DeferredItem<GeoMachineBlockItem> STEAM_CHARGING_STAND = ITEMS.registerItem("steam_charging_stand",
            props -> new GeoMachineBlockItem(ModBlocks.STEAM_CHARGING_STAND.get(), "steam_charging_stand", props),
            new Item.Properties());

    public static final DeferredItem<SteamBacktankItem> STEAM_BACKTANK = ITEMS.registerItem("steam_backtank",
            SteamBacktankItem::new, new Item.Properties().stacksTo(1).durability(240));

    public static final DeferredItem<SteamGrappleItem> STEAM_GRAPPLE = ITEMS.registerItem("steam_grapple",
            SteamGrappleItem::new, new Item.Properties().stacksTo(1));

    public static final DeferredItem<SeismicSonarHammerItem> SEISMIC_SONAR_HAMMER = ITEMS.registerItem("seismic_sonar_hammer",
            SeismicSonarHammerItem::new, new Item.Properties().stacksTo(1));

    public static final DeferredItem<DwarvenGogglesItem> DWARVEN_GOGGLES_HELMET = ITEMS.registerItem("dwarven_goggles_helmet",
            DwarvenGogglesItem::new, new Item.Properties().stacksTo(1).durability(165));

    public static final DeferredItem<DwarvenGreavesItem> DWARVEN_GREAVES = ITEMS.registerItem("dwarven_greaves",
            DwarvenGreavesItem::new, new Item.Properties().stacksTo(1).durability(225));

    public static final DeferredItem<DwarvenBootsItem> DWARVEN_BOOTS = ITEMS.registerItem("dwarven_boots",
            DwarvenBootsItem::new, new Item.Properties().stacksTo(1).durability(195)
                    .attributes(DwarvenBootsItem.modifiers()));

    public static final DeferredItem<OverpressureGogglesHelmetItem> OVERPRESSURE_GOGGLES_HELMET =
            ITEMS.registerItem("overpressure_goggles_helmet",
                    OverpressureGogglesHelmetItem::new, new Item.Properties().stacksTo(1).durability(407));

    public static final DeferredItem<OverpressureChestplateItem> OVERPRESSURE_CHESTPLATE =
            ITEMS.registerItem("overpressure_chestplate",
                    OverpressureChestplateItem::new, new Item.Properties().stacksTo(1).durability(592));

    public static final DeferredItem<OverpressureLeggingsItem> OVERPRESSURE_LEGGINGS =
            ITEMS.registerItem("overpressure_leggings",
                    OverpressureLeggingsItem::new, new Item.Properties().stacksTo(1).durability(555));

    public static final DeferredItem<OverpressureBootsItem> OVERPRESSURE_BOOTS =
            ITEMS.registerItem("overpressure_boots",
                    OverpressureBootsItem::new, new Item.Properties().stacksTo(1).durability(481));

    public static final DeferredItem<HighPressureGrappleItem> HIGH_PRESSURE_GRAPPLE =
            ITEMS.registerItem("high_pressure_grapple",
                    HighPressureGrappleItem::new, new Item.Properties().stacksTo(1));

    public static final DeferredItem<SteamPileHammerItem> STEAM_PILE_HAMMER =
            ITEMS.registerItem("steam_pile_hammer",
                    SteamPileHammerItem::new, new Item.Properties().stacksTo(1)
                            .attributes(SteamPileHammerItem.modifiers()));

    public static final DeferredItem<Item> CORE_AUTOMATON_UPGRADE = ITEMS.registerItem("core_automaton_upgrade",
            Item::new, new Item.Properties().stacksTo(1));

    public static final DeferredItem<SteamBucketItem> STEAM_BUCKET = ITEMS.registerItem("steam_bucket",
            props -> new SteamBucketItem(ModFluids.STEAM, props), new Item.Properties().stacksTo(1));

    public static final DeferredItem<SteamBucketItem> SUPERHEATED_STEAM_BUCKET = ITEMS.registerItem("superheated_steam_bucket",
            props -> new SteamBucketItem(ModFluids.SUPERHEATED_STEAM, props), new Item.Properties().stacksTo(1));

    public static final DeferredItem<SteamBucketItem> EXHAUST_STEAM_BUCKET = ITEMS.registerItem("exhaust_steam_bucket",
            props -> new SteamBucketItem(ModFluids.EXHAUST_STEAM, props), new Item.Properties().stacksTo(1));

    public static final DeferredItem<SteamBucketItem> CONDENSATE_WATER_BUCKET = ITEMS.registerItem("condensate_water_bucket",
            props -> new SteamBucketItem(ModFluids.CONDENSATE_WATER, props), new Item.Properties().stacksTo(1));

    public static final java.util.Map<String, DeferredItem<net.minecraft.world.item.BucketItem>> DISTILLED_BUCKETS =
            new java.util.LinkedHashMap<>();

    static {
        for (String name : ModFluids.DISTILLED) {
            DISTILLED_BUCKETS.put(name, ITEMS.registerItem(name + "_bucket",
                    props -> new net.minecraft.world.item.BucketItem(ModFluids.sourceForDistilled(name).get(),
                            props.craftRemainder(net.minecraft.world.item.Items.BUCKET).stacksTo(1)),
                    new Item.Properties()));
        }
    }

    public static DeferredItem<net.minecraft.world.item.BucketItem> distilledBucket(String name) {
        return DISTILLED_BUCKETS.get(name);
    }

    public static final DeferredItem<Item> HOT_STEEL_INGOT = plain("hot_steel_ingot");
    public static final DeferredItem<Item> TEMPERED_BLACKSTEEL_INGOT = plain("tempered_blacksteel_ingot");
    public static final DeferredItem<Item> QUENCHED_PILE_HEAD = plain("quenched_pile_head");
    public static final DeferredItem<Item> QUENCHED_ARMOR_PLATE = plain("quenched_armor_plate");
    public static final DeferredItem<Item> QUENCHED_DRILL_BIT = plain("quenched_drill_bit");
    public static final DeferredItem<Item> TEMPERED_BLACKSTEEL_NUGGET = plain("tempered_blacksteel_nugget");
    public static final DeferredItem<Item> TEMPERED_BLACKSTEEL_PLATE = plain("tempered_blacksteel_plate");
    public static final DeferredItem<Item> TEMPERED_BLACKSTEEL_GEAR = plain("tempered_blacksteel_gear");

    public static final DeferredItem<BlockItem> TEMPERED_BLACKSTEEL_BLOCK = ITEMS.registerSimpleBlockItem(ModBlocks.TEMPERED_BLACKSTEEL_BLOCK);
    public static final DeferredItem<BlockItem> BLACKSTEEL_CASING = ITEMS.registerSimpleBlockItem(ModBlocks.BLACKSTEEL_CASING);
    public static final DeferredItem<Item> CORE_ALLOY_INGOT = plain("core_alloy_ingot");
    public static final DeferredItem<Item> CORE_ALLOY_PLATE = plain("core_alloy_plate");
    public static final DeferredItem<BlockItem> CORE_ALLOY_BLOCK = ITEMS.registerSimpleBlockItem(ModBlocks.CORE_ALLOY_BLOCK);
    public static final DeferredItem<BlockItem> MAGMA_CORE_CONTROLLER = ITEMS.registerSimpleBlockItem(ModBlocks.MAGMA_CORE_CONTROLLER);
    public static final DeferredItem<BlockItem> MAGMA_CORE_STEAM_PORT = ITEMS.registerSimpleBlockItem(ModBlocks.MAGMA_CORE_STEAM_PORT);
    public static final DeferredItem<BlockItem> MAGMA_CORE_FLUID_PORT = ITEMS.registerSimpleBlockItem(ModBlocks.MAGMA_CORE_FLUID_PORT);
    public static final DeferredItem<BlockItem> MAGMA_CORE_FORGE_PORT = ITEMS.registerSimpleBlockItem(ModBlocks.MAGMA_CORE_FORGE_PORT);
    public static final DeferredItem<BlockItem> CORE_ROD = ITEMS.registerSimpleBlockItem(ModBlocks.CORE_ROD);
    public static final DeferredItem<BlockItem> CORE_REFLECTOR = ITEMS.registerSimpleBlockItem(ModBlocks.CORE_REFLECTOR);
    public static final DeferredItem<BlockItem> CORE_HEAT_PIPE = ITEMS.registerSimpleBlockItem(ModBlocks.CORE_HEAT_PIPE);
    public static final DeferredItem<BlockItem> CORE_EXCHANGER = ITEMS.registerSimpleBlockItem(ModBlocks.CORE_EXCHANGER);
    public static final DeferredItem<BlockItem> CORE_COOLANT_DUCT = ITEMS.registerSimpleBlockItem(ModBlocks.CORE_COOLANT_DUCT);
    public static final DeferredItem<BlockItem> CORE_CATALYST_INJECTOR = ITEMS.registerSimpleBlockItem(ModBlocks.CORE_CATALYST_INJECTOR);
    public static final DeferredItem<BlockItem> HIGH_PRESSURE_BOILER_CONTROLLER = ITEMS.registerSimpleBlockItem(ModBlocks.HIGH_PRESSURE_BOILER_CONTROLLER);
    public static final DeferredItem<BlockItem> HIGH_PRESSURE_BOILER_VENT = ITEMS.registerSimpleBlockItem(ModBlocks.HIGH_PRESSURE_BOILER_VENT);

    public static final DeferredItem<GeoMachineBlockItem> DISTILLATION_ALEMBIC = ITEMS.registerItem("distillation_alembic",
            props -> new GeoMachineBlockItem(ModBlocks.DISTILLATION_ALEMBIC.get(), "distillation_alembic", props),
            new Item.Properties());
    public static final DeferredItem<GeoMachineBlockItem> QUENCHING_BATH = ITEMS.registerItem("quenching_bath",
            props -> new GeoMachineBlockItem(ModBlocks.QUENCHING_BATH.get(), "quenching_bath", props),
            new Item.Properties());
    public static final DeferredItem<GeoMachineBlockItem> METAL_CRYSTAL_GROWER = ITEMS.registerItem("metal_crystal_grower",
            props -> new GeoMachineBlockItem(ModBlocks.METAL_CRYSTAL_GROWER.get(), "metal_crystal_grower", props),
            new Item.Properties());
    public static final DeferredItem<GeoMachineBlockItem> COOLING_JACKET = ITEMS.registerItem("cooling_jacket",
            props -> new GeoMachineBlockItem(ModBlocks.COOLING_JACKET.get(), "cooling_jacket", props),
            new Item.Properties());
    public static final DeferredItem<GeoMachineBlockItem> SUBTERRANEAN_BORE = ITEMS.registerItem("subterranean_bore",
            props -> new GeoMachineBlockItem(ModBlocks.SUBTERRANEAN_BORE.get(), "subterranean_bore", props),
            new Item.Properties());
    public static final DeferredItem<GeoMachineBlockItem> STEAM_DYNAMO = ITEMS.registerItem("steam_dynamo",
            props -> new GeoMachineBlockItem(ModBlocks.STEAM_DYNAMO.get(), "steam_dynamo", props),
            new Item.Properties());
    public static final DeferredItem<BlockItem> CAST_IRON_VAULT = ITEMS.registerSimpleBlockItem(ModBlocks.CAST_IRON_VAULT);
    public static final DeferredItem<BlockItem> CINDER_GOLD_FLUID_PIPE = ITEMS.registerSimpleBlockItem(ModBlocks.CINDER_GOLD_FLUID_PIPE);
    public static final DeferredItem<Item> PRECISION_REGULATOR = ITEMS.registerItem("precision_regulator",
            Item::new, new Item.Properties().stacksTo(1));

    /** Whitelist of ingot samples accepted by the metal crystal grower. */
    public static final net.minecraft.tags.TagKey<Item> CRYSTAL_GROWER_METALS = net.minecraft.tags.TagKey.create(
            net.minecraft.core.registries.Registries.ITEM,
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Molta.MODID, "crystal_grower_metals"));

    public static final DeferredItem<EngineersManualItem> ENGINEERS_MANUAL = ITEMS.registerItem("engineers_manual",
            EngineersManualItem::new, new Item.Properties().stacksTo(1));

    public static final DeferredItem<SmithingHammerItem> SMITHING_HAMMER = ITEMS.registerItem("smithing_hammer",
            SmithingHammerItem::new, new Item.Properties().stacksTo(1));

    public static final DeferredItem<SteamBuggyItem> STEAM_BUGGY = ITEMS.registerItem("steam_buggy",
            SteamBuggyItem::new, new Item.Properties().stacksTo(1));

    public static final DeferredItem<SteamAutomatonCoreItem> STEAM_AUTOMATON_CORE = ITEMS.registerItem("steam_automaton_core",
            SteamAutomatonCoreItem::new, new Item.Properties().stacksTo(1));

    public static final DeferredItem<Item> AUTOMATON_STOKER_SHOVEL = ITEMS.registerItem("automaton_stoker_shovel",
            Item::new, new Item.Properties().stacksTo(1));

    public static final DeferredItem<Item> AUTOMATON_PORTER_HARNESS = ITEMS.registerItem("automaton_porter_harness",
            Item::new, new Item.Properties().stacksTo(1));

    public static final DeferredItem<Item> AUTOMATON_DRILL_ARM = ITEMS.registerItem("automaton_drill_arm",
            Item::new, new Item.Properties().stacksTo(1));

    public static final DeferredItem<Item> AUTOMATON_BRASS_BUCKLER = ITEMS.registerItem("automaton_brass_buckler",
            Item::new, new Item.Properties().stacksTo(1));

    public static final DeferredItem<GeoMachineBlockItem> STEAM_LIFT_CONTROLLER = ITEMS.registerItem("steam_lift_controller",
            props -> new GeoMachineBlockItem(ModBlocks.STEAM_LIFT_CONTROLLER.get(), "steam_lift_controller", props),
            new Item.Properties());
    public static final DeferredItem<BlockItem> STEAM_LIFT_RAIL = ITEMS.registerSimpleBlockItem(ModBlocks.STEAM_LIFT_RAIL);
    public static final DeferredItem<BlockItem> STEAM_LIFT_CALL_BUTTON = ITEMS.registerSimpleBlockItem(ModBlocks.STEAM_LIFT_CALL_BUTTON);
    public static final DeferredItem<BlockItem> CAMO_PISTON_PANEL = ITEMS.registerSimpleBlockItem(ModBlocks.CAMO_PISTON_PANEL);
    public static final DeferredItem<GeoMachineBlockItem> STEAM_WHISTLE = ITEMS.registerItem("steam_whistle",
            props -> new GeoMachineBlockItem(ModBlocks.STEAM_WHISTLE.get(), "steam_whistle", props),
            new Item.Properties());
    public static final DeferredItem<GeoMachineBlockItem> COPPER_PIPE_NOZZLE = ITEMS.registerItem("copper_pipe_nozzle",
            props -> new GeoMachineBlockItem(ModBlocks.COPPER_PIPE_NOZZLE.get(), "copper_pipe_nozzle", props),
            new Item.Properties());
    public static final DeferredItem<HandheldNozzleItem> HANDHELD_NOZZLE = ITEMS.registerItem("handheld_nozzle",
            HandheldNozzleItem::new, new Item.Properties().stacksTo(1));

    public static final DeferredItem<Item> RAW_TIN = plain("raw_tin");
    public static final DeferredItem<Item> RAW_LEAD = plain("raw_lead");

    public static final DeferredItem<Item> CAST_IRON_INGOT = plain("cast_iron_ingot");
    public static final DeferredItem<Item> TIN_INGOT = plain("tin_ingot");
    public static final DeferredItem<Item> LEAD_INGOT = plain("lead_ingot");

    public static final DeferredItem<Item> CAST_IRON_NUGGET = plain("cast_iron_nugget");
    public static final DeferredItem<Item> TIN_NUGGET = plain("tin_nugget");
    public static final DeferredItem<Item> LEAD_NUGGET = plain("lead_nugget");
    public static final DeferredItem<Item> COPPER_NUGGET = plain("copper_nugget");

    public static final DeferredItem<Item> CAST_IRON_DUST = plain("cast_iron_dust");
    public static final DeferredItem<Item> TIN_DUST = plain("tin_dust");
    public static final DeferredItem<Item> LEAD_DUST = plain("lead_dust");
    public static final DeferredItem<Item> IRON_DUST = plain("iron_dust");
    public static final DeferredItem<Item> COPPER_DUST = plain("copper_dust");
    public static final DeferredItem<Item> GOLD_DUST = plain("gold_dust");
    public static final DeferredItem<Item> COAL_DUST = plain("coal_dust");
    public static final DeferredItem<Item> WASHED_IRON_DUST = plain("washed_iron_dust");
    public static final DeferredItem<Item> WASHED_COPPER_DUST = plain("washed_copper_dust");
    public static final DeferredItem<Item> WASHED_GOLD_DUST = plain("washed_gold_dust");
    public static final DeferredItem<Item> WASHED_TIN_DUST = plain("washed_tin_dust");
    public static final DeferredItem<Item> WASHED_LEAD_DUST = plain("washed_lead_dust");
    public static final DeferredItem<Item> SAWDUST = plain("sawdust");

    public static final DeferredItem<Item> CAST_IRON_PLATE = plain("cast_iron_plate");
    public static final DeferredItem<Item> TIN_PLATE = plain("tin_plate");
    public static final DeferredItem<Item> LEAD_PLATE = plain("lead_plate");
    public static final DeferredItem<Item> IRON_PLATE = plain("iron_plate");
    public static final DeferredItem<Item> COPPER_PLATE = plain("copper_plate");
    public static final DeferredItem<Item> GOLD_PLATE = plain("gold_plate");

    public static final DeferredItem<Item> CAST_IRON_GEAR = plain("cast_iron_gear");

    public static final DeferredItem<Item> BRONZE_INGOT = plain("bronze_ingot");
    public static final DeferredItem<Item> BRONZE_NUGGET = plain("bronze_nugget");
    public static final DeferredItem<Item> BRONZE_DUST = plain("bronze_dust");
    public static final DeferredItem<Item> BRONZE_PLATE = plain("bronze_plate");
    public static final DeferredItem<Item> BRONZE_GEAR = plain("bronze_gear");

    public static final DeferredItem<Item> CINDER_GOLD_INGOT = plain("cinder_gold_ingot");
    public static final DeferredItem<Item> CINDER_GOLD_NUGGET = plain("cinder_gold_nugget");
    public static final DeferredItem<Item> CINDER_GOLD_DUST = plain("cinder_gold_dust");
    public static final DeferredItem<Item> CINDER_GOLD_PLATE = plain("cinder_gold_plate");
    public static final DeferredItem<Item> CINDER_GOLD_GEAR = plain("cinder_gold_gear");

    public static final DeferredItem<Item> INGOT_CAST = stacksOne("ingot_cast");
    public static final DeferredItem<Item> PLATE_CAST = stacksOne("plate_cast");
    public static final DeferredItem<Item> GEAR_CAST = stacksOne("gear_cast");
    public static final DeferredItem<Item> ROD_CAST = stacksOne("rod_cast");
    public static final DeferredItem<Item> NUGGET_CAST = stacksOne("nugget_cast");
    public static final DeferredItem<Item> TIN_GEAR = plain("tin_gear");
    public static final DeferredItem<Item> LEAD_GEAR = plain("lead_gear");
    public static final DeferredItem<Item> IRON_GEAR = plain("iron_gear");
    public static final DeferredItem<Item> COPPER_GEAR = plain("copper_gear");

    private ModItems() {
    }

    private static DeferredItem<Item> plain(String name) {
        return ITEMS.registerItem(name, Item::new, new Item.Properties());
    }

    private static DeferredItem<Item> stacksOne(String name) {
        return ITEMS.registerItem(name, Item::new, new Item.Properties().stacksTo(1));
    }

    public static void register(IEventBus modEventBus) {
        ITEMS.register(modEventBus);
    }
}
