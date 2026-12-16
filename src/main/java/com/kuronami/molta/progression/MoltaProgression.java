package com.kuronami.molta.progression;

import java.util.List;

/**
 * Single source of truth for Molta's four-era progression.
 *
 * <p>Every native item shown in the creative tab is declared here once with its
 * era, guide chapter and display order. The creative tab reads this list
 * directly, and the progression invariant tests audit it against the generated
 * recipe data. Compat metals (molten buckets of other mods' metals) are not
 * entries: they are appended in a presence-gated loop after this list.
 */
public final class MoltaProgression {

    /** Era of an item. {@code level} is 1..4; building/catalog items are outside the ladder. */
    public enum Era {
        LV1_STEAM(1, "tier1_steam"),
        LV2_ALLOY(2, "tier2_alloy"),
        LV3_RARE_METAL(3, "tier3_rare_metal"),
        LV4_CORE(4, "tier4_core"),
        BUILDING(0, "building");

        private final int level;
        private final String sourceKey;

        Era(int level, String sourceKey) {
            this.level = level;
            this.sourceKey = sourceKey;
        }

        public int level() {
            return level;
        }

        public String sourceKey() {
            return sourceKey;
        }

        /** Monotone display rank: eras 1..4 first, the building catalog last. */
        public int rank() {
            return this == BUILDING ? 5 : level;
        }
    }

    /** One creative-tab item: registry id, era, guide chapter and display order. */
    public record Entry(String id, Era era, String guideChapter, int order) {
    }

    public static final List<Entry> ENTRIES = List.of(
            new Entry("engineers_manual", Era.LV1_STEAM, "getting_started", 0),
            new Entry("smithing_hammer", Era.LV1_STEAM, "tier1_steam", 1),
            new Entry("water_intake", Era.LV1_STEAM, "tier1_steam", 2),
            new Entry("steam_boiler", Era.LV1_STEAM, "tier1_steam", 3),
            new Entry("cast_iron_fluid_pipe", Era.LV1_STEAM, "tier1_steam", 4),
            new Entry("cast_iron_item_pipe", Era.LV1_STEAM, "tier1_steam", 5),
            new Entry("copper_valve", Era.LV1_STEAM, "tier1_steam", 6),
            new Entry("pressure_gauge", Era.LV1_STEAM, "tier1_steam", 7),
            new Entry("cast_iron_tank", Era.LV1_STEAM, "tier1_steam", 8),
            new Entry("steam_crusher", Era.LV1_STEAM, "tier1_steam", 9),
            new Entry("steam_furnace", Era.LV1_STEAM, "tier1_steam", 10),
            new Entry("steam_roller", Era.LV1_STEAM, "tier1_steam", 11),
            new Entry("copper_bellows", Era.LV1_STEAM, "tier1_steam", 12),
            new Entry("steam_saver_valve", Era.LV1_STEAM, "tier1_steam", 13),
            new Entry("auto_eject_gear", Era.LV1_STEAM, "tier1_steam", 14),
            new Entry("tin_ore", Era.LV1_STEAM, "tier1_steam", 15),
            new Entry("deepslate_tin_ore", Era.LV1_STEAM, "tier1_steam", 16),
            new Entry("lead_ore", Era.LV1_STEAM, "tier1_steam", 17),
            new Entry("deepslate_lead_ore", Era.LV1_STEAM, "tier1_steam", 18),
            new Entry("raw_tin", Era.LV1_STEAM, "tier1_steam", 19),
            new Entry("raw_lead", Era.LV1_STEAM, "tier1_steam", 20),
            new Entry("cast_iron_ingot", Era.LV1_STEAM, "tier1_steam", 21),
            new Entry("cast_iron_nugget", Era.LV1_STEAM, "tier1_steam", 22),
            new Entry("cast_iron_dust", Era.LV1_STEAM, "tier1_steam", 23),
            new Entry("cast_iron_plate", Era.LV1_STEAM, "tier1_steam", 24),
            new Entry("cast_iron_gear", Era.LV1_STEAM, "tier1_steam", 25),
            new Entry("iron_dust", Era.LV1_STEAM, "tier1_steam", 26),
            new Entry("copper_dust", Era.LV1_STEAM, "tier1_steam", 27),
            new Entry("gold_dust", Era.LV1_STEAM, "tier1_steam", 28),
            new Entry("tin_dust", Era.LV1_STEAM, "tier1_steam", 29),
            new Entry("lead_dust", Era.LV1_STEAM, "tier1_steam", 30),
            new Entry("coal_dust", Era.LV1_STEAM, "tier1_steam", 31),
            new Entry("washed_iron_dust", Era.LV1_STEAM, "tier1_steam", 32),
            new Entry("washed_copper_dust", Era.LV1_STEAM, "tier1_steam", 33),
            new Entry("washed_gold_dust", Era.LV1_STEAM, "tier1_steam", 34),
            new Entry("washed_tin_dust", Era.LV1_STEAM, "tier1_steam", 35),
            new Entry("washed_lead_dust", Era.LV1_STEAM, "tier1_steam", 36),
            new Entry("sawdust", Era.LV1_STEAM, "tier1_steam", 37),
            new Entry("iron_plate", Era.LV1_STEAM, "tier1_steam", 38),
            new Entry("copper_plate", Era.LV1_STEAM, "tier1_steam", 39),
            new Entry("gold_plate", Era.LV1_STEAM, "tier1_steam", 40),
            new Entry("tin_plate", Era.LV1_STEAM, "tier1_steam", 41),
            new Entry("lead_plate", Era.LV1_STEAM, "tier1_steam", 42),
            new Entry("iron_gear", Era.LV1_STEAM, "tier1_steam", 43),
            new Entry("copper_gear", Era.LV1_STEAM, "tier1_steam", 44),
            new Entry("tin_gear", Era.LV1_STEAM, "tier1_steam", 45),
            new Entry("lead_gear", Era.LV1_STEAM, "tier1_steam", 46),
            new Entry("copper_nugget", Era.LV1_STEAM, "tier1_steam", 47),
            new Entry("tin_nugget", Era.LV1_STEAM, "tier1_steam", 48),
            new Entry("lead_nugget", Era.LV1_STEAM, "tier1_steam", 49),
            new Entry("raw_tin_block", Era.LV1_STEAM, "tier1_steam", 50),
            new Entry("raw_lead_block", Era.LV1_STEAM, "tier1_steam", 51),
            new Entry("cast_iron_block", Era.LV1_STEAM, "tier1_steam", 52),
            new Entry("tin_block", Era.LV1_STEAM, "tier1_steam", 53),
            new Entry("lead_block", Era.LV1_STEAM, "tier1_steam", 54),
            new Entry("steam_bucket", Era.LV1_STEAM, "tier1_steam", 55),
            new Entry("superheated_steam_bucket", Era.LV1_STEAM, "tier1_steam", 56),
            new Entry("crucible_melter", Era.LV2_ALLOY, "tier2_foundry", 57),
            new Entry("alloy_mixer", Era.LV2_ALLOY, "tier2_foundry", 58),
            new Entry("casting_stamper", Era.LV2_ALLOY, "tier2_foundry", 59),
            new Entry("pressure_drum", Era.LV2_ALLOY, "tier1_steam", 60),
            new Entry("safety_relief_valve", Era.LV2_ALLOY, "tier1_steam", 61),
            new Entry("molten_trough", Era.LV2_ALLOY, "tier1_steam", 62),
            new Entry("molten_spout", Era.LV2_ALLOY, "tier1_steam", 63),
            new Entry("pressure_regulator", Era.LV2_ALLOY, "tier1_steam", 64),
            new Entry("ingot_cast", Era.LV2_ALLOY, "tier2_foundry", 65),
            new Entry("plate_cast", Era.LV2_ALLOY, "tier2_foundry", 66),
            new Entry("gear_cast", Era.LV2_ALLOY, "tier2_foundry", 67),
            new Entry("rod_cast", Era.LV2_ALLOY, "tier2_foundry", 68),
            new Entry("nugget_cast", Era.LV2_ALLOY, "tier2_foundry", 69),
            new Entry("magma_boiler", Era.LV2_ALLOY, "tier2_foundry", 70),
            new Entry("waste_heat_boiler", Era.LV2_ALLOY, "tier2_foundry", 71),
            new Entry("side_port", Era.LV2_ALLOY, "tier2_foundry", 72),
            new Entry("bronze_fluid_pipe", Era.LV2_ALLOY, "tier2_foundry", 73),
            new Entry("bronze_item_pipe", Era.LV2_ALLOY, "tier2_foundry", 74),
            new Entry("fluid_filter", Era.LV2_ALLOY, "tier2_foundry", 75),
            new Entry("item_filter", Era.LV2_ALLOY, "tier2_foundry", 76),
            new Entry("ore_washer", Era.LV2_ALLOY, "tier2_foundry", 77),
            new Entry("steam_saw", Era.LV2_ALLOY, "tier2_foundry", 78),
            new Entry("steam_pump", Era.LV2_ALLOY, "tier2_foundry", 79),
            new Entry("byproduct_sieve", Era.LV2_ALLOY, "tier2_foundry", 80),
            new Entry("steam_charging_stand", Era.LV2_ALLOY, "tier2_foundry", 81),
            new Entry("steam_backtank", Era.LV2_ALLOY, "tier2_foundry", 82),
            new Entry("dwarven_goggles_helmet", Era.LV2_ALLOY, "tier2_foundry", 83),
            new Entry("dwarven_greaves", Era.LV2_ALLOY, "tier2_foundry", 84),
            new Entry("dwarven_boots", Era.LV2_ALLOY, "tier2_foundry", 85),
            new Entry("steam_grapple", Era.LV2_ALLOY, "tier2_foundry", 86),
            new Entry("seismic_sonar_hammer", Era.LV2_ALLOY, "tier2_foundry", 87),
            new Entry("steam_buggy", Era.LV2_ALLOY, "tier2_foundry", 88),
            new Entry("steam_automaton_core", Era.LV2_ALLOY, "tier2_foundry", 89),
            new Entry("automaton_stoker_shovel", Era.LV2_ALLOY, "tier2_foundry", 90),
            new Entry("automaton_porter_harness", Era.LV2_ALLOY, "tier2_foundry", 91),
            new Entry("bronze_cinder_drill", Era.LV2_ALLOY, "tier2_foundry", 92),
            new Entry("bronze_ingot", Era.LV2_ALLOY, "tier2_foundry", 93),
            new Entry("bronze_nugget", Era.LV2_ALLOY, "tier2_foundry", 94),
            new Entry("bronze_dust", Era.LV2_ALLOY, "tier2_foundry", 95),
            new Entry("bronze_plate", Era.LV2_ALLOY, "tier2_foundry", 96),
            new Entry("bronze_gear", Era.LV2_ALLOY, "tier2_foundry", 97),
            new Entry("cinder_gold_ingot", Era.LV2_ALLOY, "tier2_foundry", 98),
            new Entry("cinder_gold_nugget", Era.LV2_ALLOY, "tier2_foundry", 99),
            new Entry("cinder_gold_dust", Era.LV2_ALLOY, "tier2_foundry", 100),
            new Entry("cinder_gold_plate", Era.LV2_ALLOY, "tier2_foundry", 101),
            new Entry("cinder_gold_gear", Era.LV2_ALLOY, "tier2_foundry", 102),
            new Entry("bronze_block", Era.LV2_ALLOY, "tier2_foundry", 103),
            new Entry("cinder_gold_block", Era.LV2_ALLOY, "tier2_foundry", 104),
            new Entry("high_pressure_boiler_controller", Era.LV3_RARE_METAL, "tier3_superheated", 105),
            new Entry("high_pressure_boiler_vent", Era.LV3_RARE_METAL, "tier3_superheated", 106),
            new Entry("distillation_alembic", Era.LV3_RARE_METAL, "tier3_superheated", 107),
            new Entry("quenching_bath", Era.LV3_RARE_METAL, "tier3_superheated", 108),
            new Entry("cooling_jacket", Era.LV3_RARE_METAL, "tier3_superheated", 109),
            new Entry("subterranean_bore", Era.LV3_RARE_METAL, "tier3_superheated", 110),
            new Entry("cast_iron_vault", Era.LV3_RARE_METAL, "tier3_superheated", 111),
            new Entry("steam_dynamo", Era.LV3_RARE_METAL, "tier3_superheated", 112),
            new Entry("cinder_gold_fluid_pipe", Era.LV3_RARE_METAL, "tier3_superheated", 113),
            new Entry("copper_pipe_nozzle", Era.LV3_RARE_METAL, "tier3_superheated", 114),
            new Entry("handheld_nozzle", Era.LV3_RARE_METAL, "tier3_superheated", 115),
            new Entry("magma_core_controller", Era.LV3_RARE_METAL, "tier3_superheated", 116),
            new Entry("high_pressure_grapple", Era.LV3_RARE_METAL, "tier3_superheated", 117),
            new Entry("steam_pile_hammer", Era.LV3_RARE_METAL, "tier3_superheated", 118),
            new Entry("automaton_drill_arm", Era.LV3_RARE_METAL, "tier3_superheated", 119),
            new Entry("tantalum_buckler", Era.LV3_RARE_METAL, "tier3_superheated", 120),
            new Entry("tantalum_quenched_drill", Era.LV3_RARE_METAL, "tier3_superheated", 121),
            new Entry("buggy_supercharger", Era.LV3_RARE_METAL, "tier3_superheated", 122),
            new Entry("buggy_drill_module", Era.LV3_RARE_METAL, "tier3_superheated", 123),
            new Entry("buggy_tank_module", Era.LV3_RARE_METAL, "tier3_superheated", 124),
            new Entry("buggy_sonar_tower", Era.LV3_RARE_METAL, "tier3_superheated", 125),
            new Entry("raw_tantalum", Era.LV3_RARE_METAL, "tier3_superheated", 126),
            new Entry("tantalum_ingot", Era.LV3_RARE_METAL, "tier3_superheated", 127),
            new Entry("tantalum_nugget", Era.LV3_RARE_METAL, "tier3_superheated", 128),
            new Entry("tantalum_dust", Era.LV3_RARE_METAL, "tier3_superheated", 129),
            new Entry("tantalum_plate", Era.LV3_RARE_METAL, "tier3_superheated", 130),
            new Entry("tantalum_gear", Era.LV3_RARE_METAL, "tier3_superheated", 131),
            new Entry("raw_palladium", Era.LV3_RARE_METAL, "tier3_superheated", 132),
            new Entry("palladium_ingot", Era.LV3_RARE_METAL, "tier3_superheated", 133),
            new Entry("palladium_nugget", Era.LV3_RARE_METAL, "tier3_superheated", 134),
            new Entry("palladium_dust", Era.LV3_RARE_METAL, "tier3_superheated", 135),
            new Entry("palladium_plate", Era.LV3_RARE_METAL, "tier3_superheated", 136),
            new Entry("palladium_gear", Era.LV3_RARE_METAL, "tier3_superheated", 137),
            new Entry("quenched_pile_head", Era.LV3_RARE_METAL, "tier3_superheated", 138),
            new Entry("quenched_armor_plate", Era.LV3_RARE_METAL, "tier3_superheated", 139),
            new Entry("quenched_drill_bit", Era.LV3_RARE_METAL, "tier3_superheated", 140),
            new Entry("tantalum_block", Era.LV3_RARE_METAL, "tier3_superheated", 141),
            new Entry("palladium_block", Era.LV3_RARE_METAL, "tier3_superheated", 142),
            new Entry("anchor_core", Era.LV4_CORE, "tier3_superheated", 143),
            new Entry("subterranean_relay", Era.LV4_CORE, "tier3_superheated", 144),
            new Entry("great_forge_press", Era.LV4_CORE, "tier3_superheated", 145),
            new Entry("parallel_chamber", Era.LV4_CORE, "tier3_superheated", 146),
            new Entry("overpressure_goggles_helmet", Era.LV4_CORE, "tier3_superheated", 147),
            new Entry("overpressure_chestplate", Era.LV4_CORE, "tier3_superheated", 148),
            new Entry("overpressure_leggings", Era.LV4_CORE, "tier3_superheated", 149),
            new Entry("overpressure_boots", Era.LV4_CORE, "tier3_superheated", 150),
            new Entry("core_automaton_upgrade", Era.LV4_CORE, "tier3_superheated", 151),
            new Entry("moltanium_drill", Era.LV4_CORE, "tier3_superheated", 152),
            new Entry("moltanium_ingot", Era.LV4_CORE, "tier3_superheated", 153),
            new Entry("moltanium_nugget", Era.LV4_CORE, "tier3_superheated", 154),
            new Entry("moltanium_dust", Era.LV4_CORE, "tier3_superheated", 155),
            new Entry("moltanium_plate", Era.LV4_CORE, "tier3_superheated", 156),
            new Entry("moltanium_gear", Era.LV4_CORE, "tier3_superheated", 157),
            new Entry("moltanium_block", Era.LV4_CORE, "tier3_superheated", 158),
            new Entry("moltanium_tiles", Era.LV4_CORE, "tier3_superheated", 159),
            new Entry("moltanium_tiles_stairs", Era.LV4_CORE, "tier3_superheated", 160),
            new Entry("moltanium_tiles_slab", Era.LV4_CORE, "tier3_superheated", 161),
            new Entry("moltanium_core_pillar", Era.LV4_CORE, "tier3_superheated", 162),
            new Entry("cast_iron_casing", Era.BUILDING, "architecture", 163),
            new Entry("bronze_casing", Era.BUILDING, "architecture", 164),
            new Entry("tantalum_casing", Era.BUILDING, "architecture", 165),
            new Entry("forged_pillar", Era.BUILDING, "architecture", 166),
            new Entry("gilded_forge_tiles", Era.BUILDING, "architecture", 167),
            new Entry("gilded_forge_tiles_stairs", Era.BUILDING, "architecture", 168),
            new Entry("gilded_forge_tiles_slab", Era.BUILDING, "architecture", 169),
            new Entry("ember_grate", Era.BUILDING, "architecture", 170),
            new Entry("brass_sconce", Era.BUILDING, "architecture", 171),
            new Entry("steam_vent_grate", Era.BUILDING, "architecture", 172),
            new Entry("carved_dwarven_keystone", Era.BUILDING, "architecture", 173),
            new Entry("riveted_cast_iron_plate", Era.BUILDING, "architecture", 174),
            new Entry("riveted_cast_iron_plate_stairs", Era.BUILDING, "architecture", 175),
            new Entry("riveted_cast_iron_plate_slab", Era.BUILDING, "architecture", 176),
            new Entry("riveted_cast_iron_plate_wall", Era.BUILDING, "architecture", 177),
            new Entry("cast_iron_grate", Era.BUILDING, "architecture", 178),
            new Entry("copper_trimmed_deepslate_bricks", Era.BUILDING, "architecture", 179),
            new Entry("copper_trimmed_deepslate_bricks_stairs", Era.BUILDING, "architecture", 180),
            new Entry("copper_trimmed_deepslate_bricks_slab", Era.BUILDING, "architecture", 181),
            new Entry("copper_trimmed_deepslate_bricks_wall", Era.BUILDING, "architecture", 182),
            new Entry("decorative_chimney", Era.BUILDING, "architecture", 183),
            new Entry("forged_glass", Era.BUILDING, "architecture", 184),
            new Entry("steam_lantern", Era.BUILDING, "architecture", 185),
            new Entry("heavy_blast_door", Era.BUILDING, "architecture", 186),
            new Entry("camo_piston_panel", Era.BUILDING, "architecture", 187),
            new Entry("steam_whistle", Era.BUILDING, "architecture", 188),
            new Entry("grand_smokestack", Era.BUILDING, "architecture", 189)
    );

    public static Entry entry(String id) {
        for (Entry entry : ENTRIES) {
            if (entry.id().equals(id)) {
                return entry;
            }
        }
        throw new IllegalArgumentException("No progression entry: " + id);
    }

    private MoltaProgression() {
    }
}
