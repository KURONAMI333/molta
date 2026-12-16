package com.kuronami.molta;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Guards the progression-first creative tab order: every named item appears
 * exactly once, in the declared order, with the bucket loops preserved.
 */
class CreativeTabOrderTest {
    private static final List<String> EXPECTED = List.of(
            "ENGINEERS_MANUAL",
            "SMITHING_HAMMER",
            "WATER_INTAKE",
            "STEAM_BOILER",
            "CAST_IRON_FLUID_PIPE",
            "CAST_IRON_ITEM_PIPE",
            "COPPER_VALVE",
            "PRESSURE_GAUGE",
            "PRESSURE_REGULATOR",
            "CAST_IRON_TANK",
            "PRESSURE_DRUM",
            "SAFETY_RELIEF_VALVE",
            "MOLTEN_TROUGH",
            "MOLTEN_SPOUT",
            "STEAM_CONDENSER",
            "STEAM_CRUSHER",
            "STEAM_FURNACE",
            "STEAM_ROLLER",
            "COPPER_BELLOWS",
            "GAUGE_DIAL",
            "STEAM_SAVER_VALVE",
            "AUTO_EJECT_GEAR",
            "CRUCIBLE_MELTER",
            "ALLOY_MIXER",
            "CASTING_STAMPER",
            "INGOT_CAST",
            "PLATE_CAST",
            "GEAR_CAST",
            "ROD_CAST",
            "NUGGET_CAST",
            "MAGMA_BOILER",
            "WASTE_HEAT_BOILER",
            "AUXILIARY_BURNER",
            "SIDE_PORT",
            "BRONZE_FLUID_PIPE",
            "BRONZE_ITEM_PIPE",
            "FLUID_FILTER",
            "ITEM_FILTER",
            "STEAM_ASSEMBLER",
            "ORE_WASHER",
            "STEAM_SAW",
            "STEAM_PUMP",
            "BYPRODUCT_SIEVE",
            "OVERPRESSURE_CORE",
            "STEAM_CHARGING_STAND",
            "STEAM_BACKTANK",
            "DWARVEN_GOGGLES_HELMET",
            "DWARVEN_GREAVES",
            "DWARVEN_BOOTS",
            "OVERPRESSURE_GOGGLES_HELMET",
            "OVERPRESSURE_CHESTPLATE",
            "OVERPRESSURE_LEGGINGS",
            "OVERPRESSURE_BOOTS",
            "STEAM_GRAPPLE",
            "HIGH_PRESSURE_GRAPPLE",
            "SEISMIC_SONAR_HAMMER",
            "STEAM_PILE_HAMMER",
            "STEAM_BUGGY",
            "STEAM_AUTOMATON_CORE",
            "AUTOMATON_STOKER_SHOVEL",
            "AUTOMATON_PORTER_HARNESS",
            "AUTOMATON_DRILL_ARM",
            "AUTOMATON_BRASS_BUCKLER",
            "CORE_AUTOMATON_UPGRADE",
            "HIGH_PRESSURE_BOILER_CONTROLLER",
            "HIGH_PRESSURE_BOILER_VENT",
            "DISTILLATION_ALEMBIC",
            "QUENCHING_BATH",
            "METAL_CRYSTAL_GROWER",
            "COOLING_JACKET",
            "SUBTERRANEAN_BORE",
            "CAST_IRON_VAULT",
            "STEAM_DYNAMO",
            "CINDER_GOLD_FLUID_PIPE",
            "COPPER_PIPE_NOZZLE",
            "HANDHELD_NOZZLE",
            "MAGMA_CORE_CONTROLLER",
            "MAGMA_CORE_STEAM_PORT",
            "MAGMA_CORE_FLUID_PORT",
            "MAGMA_CORE_FORGE_PORT",
            "CORE_ROD",
            "CORE_REFLECTOR",
            "CORE_HEAT_PIPE",
            "CORE_EXCHANGER",
            "CORE_COOLANT_DUCT",
            "CORE_CATALYST_INJECTOR",
            "ANCHOR_CORE",
            "SUBTERRANEAN_RELAY",
            "GREAT_FORGE_PRESS",
            "PRECISION_REGULATOR",
            "PARALLEL_CHAMBER",
            "BUGGY_SUPERCHARGER",
            "BUGGY_DRILL_MODULE",
            "BUGGY_TANK_MODULE",
            "BUGGY_SONAR_TOWER",
            "CAST_IRON_CASING",
            "BRONZE_CASING",
            "BLACKSTEEL_CASING",
            "FORGED_PILLAR",
            "GILDED_FORGE_TILES",
            "GILDED_FORGE_TILES_STAIRS",
            "GILDED_FORGE_TILES_SLAB",
            "EMBER_GRATE",
            "BRASS_SCONCE",
            "STEAM_VENT_GRATE",
            "CARVED_DWARVEN_KEYSTONE",
            "RIVETED_CAST_IRON_PLATE",
            "RIVETED_CAST_IRON_PLATE_STAIRS",
            "RIVETED_CAST_IRON_PLATE_SLAB",
            "RIVETED_CAST_IRON_PLATE_WALL",
            "CAST_IRON_GRATE",
            "COPPER_TRIMMED_DEEPSLATE_BRICKS",
            "COPPER_TRIMMED_DEEPSLATE_BRICKS_STAIRS",
            "COPPER_TRIMMED_DEEPSLATE_BRICKS_SLAB",
            "COPPER_TRIMMED_DEEPSLATE_BRICKS_WALL",
            "DECORATIVE_CHIMNEY",
            "FORGED_GLASS",
            "STEAM_LANTERN",
            "HEAVY_BLAST_DOOR",
            "STEAM_LIFT_CONTROLLER",
            "STEAM_LIFT_RAIL",
            "STEAM_LIFT_CALL_BUTTON",
            "CAMO_PISTON_PANEL",
            "STEAM_WHISTLE",
            "TIN_ORE",
            "DEEPSLATE_TIN_ORE",
            "LEAD_ORE",
            "DEEPSLATE_LEAD_ORE",
            "RAW_TIN",
            "RAW_LEAD",
            "CAST_IRON_INGOT",
            "TIN_INGOT",
            "LEAD_INGOT",
            "BRONZE_INGOT",
            "CINDER_GOLD_INGOT",
            "HOT_STEEL_INGOT",
            "TEMPERED_BLACKSTEEL_INGOT",
            "QUENCHED_PILE_HEAD",
            "QUENCHED_ARMOR_PLATE",
            "QUENCHED_DRILL_BIT",
            "CORE_ALLOY_INGOT",
            "CAST_IRON_NUGGET",
            "TIN_NUGGET",
            "LEAD_NUGGET",
            "COPPER_NUGGET",
            "BRONZE_NUGGET",
            "CINDER_GOLD_NUGGET",
            "TEMPERED_BLACKSTEEL_NUGGET",
            "CAST_IRON_DUST",
            "IRON_DUST",
            "COPPER_DUST",
            "GOLD_DUST",
            "TIN_DUST",
            "LEAD_DUST",
            "BRONZE_DUST",
            "CINDER_GOLD_DUST",
            "COAL_DUST",
            "WASHED_IRON_DUST",
            "WASHED_COPPER_DUST",
            "WASHED_GOLD_DUST",
            "WASHED_TIN_DUST",
            "WASHED_LEAD_DUST",
            "SAWDUST",
            "CAST_IRON_PLATE",
            "IRON_PLATE",
            "COPPER_PLATE",
            "GOLD_PLATE",
            "TIN_PLATE",
            "LEAD_PLATE",
            "BRONZE_PLATE",
            "CINDER_GOLD_PLATE",
            "TEMPERED_BLACKSTEEL_PLATE",
            "CORE_ALLOY_PLATE",
            "CAST_IRON_GEAR",
            "IRON_GEAR",
            "COPPER_GEAR",
            "TIN_GEAR",
            "LEAD_GEAR",
            "BRONZE_GEAR",
            "CINDER_GOLD_GEAR",
            "TEMPERED_BLACKSTEEL_GEAR",
            "RAW_TIN_BLOCK",
            "RAW_LEAD_BLOCK",
            "CAST_IRON_BLOCK",
            "TIN_BLOCK",
            "LEAD_BLOCK",
            "BRONZE_BLOCK",
            "CINDER_GOLD_BLOCK",
            "TEMPERED_BLACKSTEEL_BLOCK",
            "CORE_ALLOY_BLOCK",
            "STEAM_BUCKET",
            "SUPERHEATED_STEAM_BUCKET",
            "EXHAUST_STEAM_BUCKET",
            "CONDENSATE_WATER_BUCKET");

    private static String tabSource() throws Exception {
        Path path = Path.of("src/main/java/com/kuronami/molta/registry/ModCreativeTabs.java");
        if (!Files.exists(path)) {
            path = Path.of("mod-183-molta/src/main/java/com/kuronami/molta/registry/ModCreativeTabs.java");
        }
        return Files.readString(path);
    }

    @Test
    void tabKeepsEveryItemExactlyOnceInProgressionOrder() throws Exception {
        String source = tabSource();
        Matcher matcher = Pattern.compile("output\\.accept\\(ModItems\\.([A-Z_]+)").matcher(source);
        List<String> actual = new ArrayList<>();
        while (matcher.find()) {
            actual.add(matcher.group(1));
        }
        assertEquals(194, actual.size());
        assertEquals(actual.size(), new HashSet<>(actual).size(), "duplicate item in creative tab");
        assertEquals(EXPECTED, actual);
    }

    @Test
    void tabKeepsBucketLoopsAtTheBack() throws Exception {
        String source = tabSource();
        int buckets = source.indexOf("ModItems.SUPERHEATED_STEAM_BUCKET");
        int distilled = source.indexOf("ModFluids.DISTILLED");
        int molten = source.indexOf("ModBlocks.METALS");
        int boiler = source.indexOf("ModItems.STEAM_BOILER");
        assertTrue(boiler >= 0 && boiler < distilled, "Tier 1 must precede buckets");
        assertTrue(buckets >= 0 && buckets < distilled, "named buckets must precede bucket loops");
        assertTrue(distilled >= 0 && distilled < molten, "distilled bucket loop must precede molten bucket loop");
    }

    private static String blocksSource() throws Exception {
        Path path = Path.of("src/main/java/com/kuronami/molta/registry/ModBlocks.java");
        if (!Files.exists(path)) {
            path = Path.of("mod-183-molta/src/main/java/com/kuronami/molta/registry/ModBlocks.java");
        }
        return Files.readString(path);
    }

    @Test
    void compatMetalBucketsAreHiddenWhenAbsent() throws Exception {
        String tab = tabSource();
        // The molten bucket loop must be gated by metal presence, not added unconditionally.
        Matcher loop = Pattern.compile(
                "for \\(String metal : ModBlocks\\.METALS\\) \\{([^}]*)}", Pattern.DOTALL)
                .matcher(tab);
        assertTrue(loop.find(), "molten bucket loop must exist");
        assertTrue(loop.group(1).contains("ModBlocks.isMetalPresent(parameters.holders(), metal)"),
                "molten bucket loop must filter by isMetalPresent");

        String blocks = blocksSource();
        assertTrue(blocks.contains("NATIVE_METALS"), "native metal list must exist");
        assertTrue(blocks.contains("COMPAT_METALS"), "compat metal list must exist");
        assertTrue(blocks.contains("public static boolean isMetalPresent("),
                "isMetalPresent helper must exist");
        // The eight self-defined metals are always present.
        for (String nativeMetal : List.of("iron", "copper", "gold", "tin", "lead",
                "cast_iron", "bronze", "cinder_gold")) {
            assertTrue(blocks.contains("\"" + nativeMetal + "\""), nativeMetal + " must be listed");
        }
    }
}
