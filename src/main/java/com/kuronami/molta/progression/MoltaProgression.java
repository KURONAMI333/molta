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
            new Entry("engineers_manual", Era.LV1_STEAM, "tier1_steam", 0),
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
            new Entry("tin_ingot", Era.LV1_STEAM, "tier1_steam", 22),
            new Entry("lead_ingot", Era.LV1_STEAM, "tier1_steam", 23),
            new Entry("cast_iron_nugget", Era.LV1_STEAM, "tier1_steam", 24),
            new Entry("cast_iron_dust", Era.LV1_STEAM, "tier1_steam", 25),
            new Entry("cast_iron_plate", Era.LV1_STEAM, "tier1_steam", 26),
            new Entry("cast_iron_gear", Era.LV1_STEAM, "tier1_steam", 27),
            new Entry("iron_dust", Era.LV1_STEAM, "tier1_steam", 28),
            new Entry("copper_dust", Era.LV1_STEAM, "tier1_steam", 29),
            new Entry("gold_dust", Era.LV1_STEAM, "tier1_steam", 30),
            new Entry("tin_dust", Era.LV1_STEAM, "tier1_steam", 31),
            new Entry("lead_dust", Era.LV1_STEAM, "tier1_steam", 32),
            new Entry("coal_dust", Era.LV1_STEAM, "tier1_steam", 33),
            new Entry("washed_iron_dust", Era.LV1_STEAM, "tier1_steam", 34),
            new Entry("washed_copper_dust", Era.LV1_STEAM, "tier1_steam", 35),
            new Entry("washed_gold_dust", Era.LV1_STEAM, "tier1_steam", 36),
            new Entry("washed_tin_dust", Era.LV1_STEAM, "tier1_steam", 37),
            new Entry("washed_lead_dust", Era.LV1_STEAM, "tier1_steam", 38),
            new Entry("sawdust", Era.LV1_STEAM, "tier1_steam", 39),
            new Entry("iron_plate", Era.LV1_STEAM, "tier1_steam", 40),
            new Entry("copper_plate", Era.LV1_STEAM, "tier1_steam", 41),
            new Entry("gold_plate", Era.LV1_STEAM, "tier1_steam", 42),
            new Entry("tin_plate", Era.LV1_STEAM, "tier1_steam", 43),
            new Entry("lead_plate", Era.LV1_STEAM, "tier1_steam", 44),
            new Entry("iron_gear", Era.LV1_STEAM, "tier1_steam", 45),
            new Entry("copper_gear", Era.LV1_STEAM, "tier1_steam", 46),
            new Entry("tin_gear", Era.LV1_STEAM, "tier1_steam", 47),
            new Entry("lead_gear", Era.LV1_STEAM, "tier1_steam", 48),
            new Entry("copper_nugget", Era.LV1_STEAM, "tier1_steam", 49),
            new Entry("tin_nugget", Era.LV1_STEAM, "tier1_steam", 50),
            new Entry("lead_nugget", Era.LV1_STEAM, "tier1_steam", 51),
            new Entry("raw_tin_block", Era.LV1_STEAM, "tier1_steam", 52),
            new Entry("raw_lead_block", Era.LV1_STEAM, "tier1_steam", 53),
            new Entry("cast_iron_block", Era.LV1_STEAM, "tier1_steam", 54),
            new Entry("tin_block", Era.LV1_STEAM, "tier1_steam", 55),
            new Entry("lead_block", Era.LV1_STEAM, "tier1_steam", 56),
            new Entry("steam_bucket", Era.LV1_STEAM, "tier1_steam", 57),
            new Entry("superheated_steam_bucket", Era.LV1_STEAM, "tier1_steam", 58),
            new Entry("crucible_melter", Era.LV2_ALLOY, "tier2_alloy", 59),
            new Entry("alloy_mixer", Era.LV2_ALLOY, "tier2_alloy", 60),
            new Entry("casting_stamper", Era.LV2_ALLOY, "tier2_alloy", 61),
            new Entry("pressure_drum", Era.LV2_ALLOY, "tier2_alloy", 62),
            new Entry("safety_relief_valve", Era.LV2_ALLOY, "tier2_alloy", 63),
            new Entry("molten_trough", Era.LV2_ALLOY, "tier2_alloy", 64),
            new Entry("molten_spout", Era.LV2_ALLOY, "tier2_alloy", 65),
            new Entry("pressure_regulator", Era.LV2_ALLOY, "tier2_alloy", 66),
            new Entry("ingot_cast", Era.LV2_ALLOY, "tier2_alloy", 67),
            new Entry("plate_cast", Era.LV2_ALLOY, "tier2_alloy", 68),
            new Entry("gear_cast", Era.LV2_ALLOY, "tier2_alloy", 69),
            new Entry("rod_cast", Era.LV2_ALLOY, "tier2_alloy", 70),
            new Entry("nugget_cast", Era.LV2_ALLOY, "tier2_alloy", 71),
            new Entry("magma_boiler", Era.LV2_ALLOY, "tier2_alloy", 72),
            new Entry("waste_heat_boiler", Era.LV2_ALLOY, "tier2_alloy", 73),
            new Entry("side_port", Era.LV2_ALLOY, "tier2_alloy", 74),
            new Entry("bronze_fluid_pipe", Era.LV2_ALLOY, "tier2_alloy", 75),
            new Entry("bronze_item_pipe", Era.LV2_ALLOY, "tier2_alloy", 76),
            new Entry("fluid_filter", Era.LV2_ALLOY, "tier2_alloy", 77),
            new Entry("item_filter", Era.LV2_ALLOY, "tier2_alloy", 78),
            new Entry("ore_washer", Era.LV2_ALLOY, "tier2_alloy", 79),
            new Entry("steam_saw", Era.LV2_ALLOY, "tier2_alloy", 80),
            new Entry("steam_pump", Era.LV2_ALLOY, "tier2_alloy", 81),
            new Entry("byproduct_sieve", Era.LV2_ALLOY, "tier2_alloy", 82),
            new Entry("steam_charging_stand", Era.LV2_ALLOY, "tier2_alloy", 83),
            new Entry("steam_backtank", Era.LV2_ALLOY, "tier2_alloy", 84),
            new Entry("dwarven_goggles_helmet", Era.LV2_ALLOY, "tier2_alloy", 85),
            new Entry("dwarven_greaves", Era.LV2_ALLOY, "tier2_alloy", 86),
            new Entry("dwarven_boots", Era.LV2_ALLOY, "tier2_alloy", 87),
            new Entry("steam_grapple", Era.LV2_ALLOY, "tier2_alloy", 88),
            new Entry("seismic_sonar_hammer", Era.LV2_ALLOY, "tier2_alloy", 89),
            new Entry("steam_buggy", Era.LV2_ALLOY, "tier2_alloy", 90),
            new Entry("steam_automaton_core", Era.LV2_ALLOY, "tier2_alloy", 91),
            new Entry("automaton_stoker_shovel", Era.LV2_ALLOY, "tier2_alloy", 92),
            new Entry("automaton_porter_harness", Era.LV2_ALLOY, "tier2_alloy", 93),
            new Entry("bronze_cinder_drill", Era.LV2_ALLOY, "tier2_alloy", 94),
            new Entry("bronze_ingot", Era.LV2_ALLOY, "tier2_alloy", 95),
            new Entry("bronze_nugget", Era.LV2_ALLOY, "tier2_alloy", 96),
            new Entry("bronze_dust", Era.LV2_ALLOY, "tier2_alloy", 97),
            new Entry("bronze_plate", Era.LV2_ALLOY, "tier2_alloy", 98),
            new Entry("bronze_gear", Era.LV2_ALLOY, "tier2_alloy", 99),
            new Entry("cinder_gold_ingot", Era.LV2_ALLOY, "tier2_alloy", 100),
            new Entry("cinder_gold_nugget", Era.LV2_ALLOY, "tier2_alloy", 101),
            new Entry("cinder_gold_dust", Era.LV2_ALLOY, "tier2_alloy", 102),
            new Entry("cinder_gold_plate", Era.LV2_ALLOY, "tier2_alloy", 103),
            new Entry("cinder_gold_gear", Era.LV2_ALLOY, "tier2_alloy", 104),
            new Entry("bronze_block", Era.LV2_ALLOY, "tier2_alloy", 105),
            new Entry("cinder_gold_block", Era.LV2_ALLOY, "tier2_alloy", 106),
            new Entry("high_pressure_boiler_controller", Era.LV3_RARE_METAL, "tier3_rare_metal", 107),
            new Entry("high_pressure_boiler_vent", Era.LV3_RARE_METAL, "tier3_rare_metal", 108),
            new Entry("distillation_alembic", Era.LV3_RARE_METAL, "tier3_rare_metal", 109),
            new Entry("quenching_bath", Era.LV3_RARE_METAL, "tier3_rare_metal", 110),
            new Entry("cooling_jacket", Era.LV3_RARE_METAL, "tier3_rare_metal", 111),
            new Entry("subterranean_bore", Era.LV3_RARE_METAL, "tier3_rare_metal", 112),
            new Entry("cast_iron_vault", Era.LV3_RARE_METAL, "tier3_rare_metal", 113),
            new Entry("steam_dynamo", Era.LV3_RARE_METAL, "tier3_rare_metal", 114),
            new Entry("cinder_gold_fluid_pipe", Era.LV3_RARE_METAL, "tier3_rare_metal", 115),
            new Entry("copper_pipe_nozzle", Era.LV3_RARE_METAL, "tier3_rare_metal", 116),
            new Entry("handheld_nozzle", Era.LV3_RARE_METAL, "tier3_rare_metal", 117),
            new Entry("magma_core_controller", Era.LV3_RARE_METAL, "tier3_rare_metal", 118),
            new Entry("high_pressure_grapple", Era.LV3_RARE_METAL, "tier3_rare_metal", 119),
            new Entry("steam_pile_hammer", Era.LV3_RARE_METAL, "tier3_rare_metal", 120),
            new Entry("automaton_drill_arm", Era.LV3_RARE_METAL, "tier3_rare_metal", 121),
            new Entry("tantalum_buckler", Era.LV3_RARE_METAL, "tier3_rare_metal", 122),
            new Entry("tantalum_quenched_drill", Era.LV3_RARE_METAL, "tier3_rare_metal", 123),
            new Entry("buggy_supercharger", Era.LV3_RARE_METAL, "tier3_rare_metal", 124),
            new Entry("buggy_drill_module", Era.LV3_RARE_METAL, "tier3_rare_metal", 125),
            new Entry("buggy_tank_module", Era.LV3_RARE_METAL, "tier3_rare_metal", 126),
            new Entry("buggy_sonar_tower", Era.LV3_RARE_METAL, "tier3_rare_metal", 127),
            new Entry("raw_tantalum", Era.LV3_RARE_METAL, "tier3_rare_metal", 128),
            new Entry("tantalum_ingot", Era.LV3_RARE_METAL, "tier3_rare_metal", 129),
            new Entry("tantalum_nugget", Era.LV3_RARE_METAL, "tier3_rare_metal", 130),
            new Entry("tantalum_dust", Era.LV3_RARE_METAL, "tier3_rare_metal", 131),
            new Entry("tantalum_plate", Era.LV3_RARE_METAL, "tier3_rare_metal", 132),
            new Entry("tantalum_gear", Era.LV3_RARE_METAL, "tier3_rare_metal", 133),
            new Entry("raw_palladium", Era.LV3_RARE_METAL, "tier3_rare_metal", 134),
            new Entry("palladium_ingot", Era.LV3_RARE_METAL, "tier3_rare_metal", 135),
            new Entry("palladium_nugget", Era.LV3_RARE_METAL, "tier3_rare_metal", 136),
            new Entry("palladium_dust", Era.LV3_RARE_METAL, "tier3_rare_metal", 137),
            new Entry("palladium_plate", Era.LV3_RARE_METAL, "tier3_rare_metal", 138),
            new Entry("palladium_gear", Era.LV3_RARE_METAL, "tier3_rare_metal", 139),
            new Entry("quenched_pile_head", Era.LV3_RARE_METAL, "tier3_rare_metal", 140),
            new Entry("quenched_armor_plate", Era.LV3_RARE_METAL, "tier3_rare_metal", 141),
            new Entry("quenched_drill_bit", Era.LV3_RARE_METAL, "tier3_rare_metal", 142),
            new Entry("tantalum_block", Era.LV3_RARE_METAL, "tier3_rare_metal", 143),
            new Entry("palladium_block", Era.LV3_RARE_METAL, "tier3_rare_metal", 144),
            new Entry("anchor_core", Era.LV4_CORE, "tier4_core", 145),
            new Entry("subterranean_relay", Era.LV4_CORE, "tier4_core", 146),
            new Entry("great_forge_press", Era.LV4_CORE, "tier4_core", 147),
            new Entry("parallel_chamber", Era.LV4_CORE, "tier4_core", 148),
            new Entry("overpressure_goggles_helmet", Era.LV4_CORE, "tier4_core", 149),
            new Entry("overpressure_chestplate", Era.LV4_CORE, "tier4_core", 150),
            new Entry("overpressure_leggings", Era.LV4_CORE, "tier4_core", 151),
            new Entry("overpressure_boots", Era.LV4_CORE, "tier4_core", 152),
            new Entry("core_automaton_upgrade", Era.LV4_CORE, "tier4_core", 153),
            new Entry("moltanium_drill", Era.LV4_CORE, "tier4_core", 154),
            new Entry("moltanium_ingot", Era.LV4_CORE, "tier4_core", 155),
            new Entry("moltanium_nugget", Era.LV4_CORE, "tier4_core", 156),
            new Entry("moltanium_dust", Era.LV4_CORE, "tier4_core", 157),
            new Entry("moltanium_plate", Era.LV4_CORE, "tier4_core", 158),
            new Entry("moltanium_gear", Era.LV4_CORE, "tier4_core", 159),
            new Entry("moltanium_block", Era.LV4_CORE, "tier4_core", 160),
            new Entry("moltanium_tiles", Era.LV4_CORE, "tier4_core", 161),
            new Entry("moltanium_tiles_stairs", Era.LV4_CORE, "tier4_core", 162),
            new Entry("moltanium_tiles_slab", Era.LV4_CORE, "tier4_core", 163),
            new Entry("moltanium_core_pillar", Era.LV4_CORE, "tier4_core", 164),
            new Entry("cast_iron_casing", Era.BUILDING, "building", 165),
            new Entry("bronze_casing", Era.BUILDING, "building", 166),
            new Entry("tantalum_casing", Era.BUILDING, "building", 167),
            new Entry("forged_pillar", Era.BUILDING, "building", 168),
            new Entry("gilded_forge_tiles", Era.BUILDING, "building", 169),
            new Entry("gilded_forge_tiles_stairs", Era.BUILDING, "building", 170),
            new Entry("gilded_forge_tiles_slab", Era.BUILDING, "building", 171),
            new Entry("ember_grate", Era.BUILDING, "building", 172),
            new Entry("brass_sconce", Era.BUILDING, "building", 173),
            new Entry("steam_vent_grate", Era.BUILDING, "building", 174),
            new Entry("carved_dwarven_keystone", Era.BUILDING, "building", 175),
            new Entry("riveted_cast_iron_plate", Era.BUILDING, "building", 176),
            new Entry("riveted_cast_iron_plate_stairs", Era.BUILDING, "building", 177),
            new Entry("riveted_cast_iron_plate_slab", Era.BUILDING, "building", 178),
            new Entry("riveted_cast_iron_plate_wall", Era.BUILDING, "building", 179),
            new Entry("cast_iron_grate", Era.BUILDING, "building", 180),
            new Entry("copper_trimmed_deepslate_bricks", Era.BUILDING, "building", 181),
            new Entry("copper_trimmed_deepslate_bricks_stairs", Era.BUILDING, "building", 182),
            new Entry("copper_trimmed_deepslate_bricks_slab", Era.BUILDING, "building", 183),
            new Entry("copper_trimmed_deepslate_bricks_wall", Era.BUILDING, "building", 184),
            new Entry("decorative_chimney", Era.BUILDING, "building", 185),
            new Entry("forged_glass", Era.BUILDING, "building", 186),
            new Entry("steam_lantern", Era.BUILDING, "building", 187),
            new Entry("heavy_blast_door", Era.BUILDING, "building", 188),
            new Entry("camo_piston_panel", Era.BUILDING, "building", 189),
            new Entry("steam_whistle", Era.BUILDING, "building", 190),
            new Entry("grand_smokestack", Era.BUILDING, "building", 191)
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
