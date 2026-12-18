package com.kuronami.molta.progression;

import java.util.List;

/**
 * Single source of truth for Molta's four-era progression.
 *
 * <p>Every native item shown in the creative tab is declared here once with its
 * creative-tab category, era, guide chapter and display order. The creative tab
 * reads this list directly, and the progression invariant tests audit it against
 * the generated recipe data. Compat metals (molten buckets of other mods' metals)
 * are not entries: they are appended in a presence-gated loop after this list.
 *
 * <p>The list is grouped the way the tab reads: machines, equipment and
 * pipelines first (era 1 to 4 in a row), then the building catalog, then the
 * material and bucket catalog (era 1 to 4 in a row). The first screens show the
 * whole game loop; the raw material lists sit at the back where JEI-like
 * browsing belongs.
 */
public final class MoltaProgression {

    /** Creative-tab section. Rank is the display order of the sections. */
    public enum Category {
        MACHINES_AND_GEAR(0, "machines_and_gear"),
        BUILDING(1, "building"),
        MATERIALS_AND_BUCKETS(2, "materials_and_buckets");

        private final int rank;
        private final String id;

        Category(int rank, String id) {
            this.rank = rank;
            this.id = id;
        }

        public int rank() {
            return rank;
        }

        public String id() {
            return id;
        }
    }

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

        /** Monotone display rank inside a section: eras 1..4 first, the building catalog last. */
        public int rank() {
            return this == BUILDING ? 5 : level;
        }
    }

    /** One creative-tab item: registry id, section, era, guide chapter and display order. */
    public record Entry(String id, Category category, Era era, String guideChapter, int order) {
    }

    public static final List<Entry> ENTRIES = List.of(
            // ---- Machines, equipment and pipelines: era 1 ----
            new Entry("engineers_manual", Category.MACHINES_AND_GEAR, Era.LV1_STEAM, "tier1_steam", 0),
            new Entry("smithing_hammer", Category.MACHINES_AND_GEAR, Era.LV1_STEAM, "tier1_steam", 1),
            new Entry("water_intake", Category.MACHINES_AND_GEAR, Era.LV1_STEAM, "tier1_steam", 2),
            new Entry("steam_boiler", Category.MACHINES_AND_GEAR, Era.LV1_STEAM, "tier1_steam", 3),
            new Entry("cast_iron_fluid_pipe", Category.MACHINES_AND_GEAR, Era.LV1_STEAM, "tier1_steam", 4),
            new Entry("cast_iron_item_pipe", Category.MACHINES_AND_GEAR, Era.LV1_STEAM, "tier1_steam", 5),
            new Entry("copper_valve", Category.MACHINES_AND_GEAR, Era.LV1_STEAM, "tier1_steam", 6),
            new Entry("pressure_gauge", Category.MACHINES_AND_GEAR, Era.LV1_STEAM, "tier1_steam", 7),
            new Entry("safety_relief_valve", Category.MACHINES_AND_GEAR, Era.LV1_STEAM, "tier1_steam", 8),
            new Entry("cast_iron_tank", Category.MACHINES_AND_GEAR, Era.LV1_STEAM, "tier1_steam", 9),
            new Entry("steam_crusher", Category.MACHINES_AND_GEAR, Era.LV1_STEAM, "tier1_steam", 10),
            new Entry("steam_furnace", Category.MACHINES_AND_GEAR, Era.LV1_STEAM, "tier1_steam", 11),
            new Entry("steam_roller", Category.MACHINES_AND_GEAR, Era.LV1_STEAM, "tier1_steam", 12),
            new Entry("copper_bellows", Category.MACHINES_AND_GEAR, Era.LV1_STEAM, "tier1_steam", 13),
            new Entry("steam_saver_valve", Category.MACHINES_AND_GEAR, Era.LV1_STEAM, "tier1_steam", 14),
            new Entry("auto_eject_gear", Category.MACHINES_AND_GEAR, Era.LV1_STEAM, "tier1_steam", 15),
            // ---- Machines, equipment and pipelines: era 2 ----
            new Entry("crucible_melter", Category.MACHINES_AND_GEAR, Era.LV2_ALLOY, "tier2_alloy", 16),
            new Entry("alloy_mixer", Category.MACHINES_AND_GEAR, Era.LV2_ALLOY, "tier2_alloy", 17),
            new Entry("casting_stamper", Category.MACHINES_AND_GEAR, Era.LV2_ALLOY, "tier2_alloy", 18),
            new Entry("pressure_drum", Category.MACHINES_AND_GEAR, Era.LV2_ALLOY, "tier2_alloy", 19),
            new Entry("molten_trough", Category.MACHINES_AND_GEAR, Era.LV2_ALLOY, "tier2_alloy", 20),
            new Entry("molten_spout", Category.MACHINES_AND_GEAR, Era.LV2_ALLOY, "tier2_alloy", 21),
            new Entry("pressure_regulator", Category.MACHINES_AND_GEAR, Era.LV2_ALLOY, "tier2_alloy", 22),
            new Entry("ingot_cast", Category.MACHINES_AND_GEAR, Era.LV2_ALLOY, "tier2_alloy", 23),
            new Entry("plate_cast", Category.MACHINES_AND_GEAR, Era.LV2_ALLOY, "tier2_alloy", 24),
            new Entry("gear_cast", Category.MACHINES_AND_GEAR, Era.LV2_ALLOY, "tier2_alloy", 25),
            new Entry("rod_cast", Category.MACHINES_AND_GEAR, Era.LV2_ALLOY, "tier2_alloy", 26),
            new Entry("nugget_cast", Category.MACHINES_AND_GEAR, Era.LV2_ALLOY, "tier2_alloy", 27),
            new Entry("magma_boiler", Category.MACHINES_AND_GEAR, Era.LV2_ALLOY, "tier2_alloy", 28),
            new Entry("waste_heat_boiler", Category.MACHINES_AND_GEAR, Era.LV2_ALLOY, "tier2_alloy", 29),
            new Entry("side_port", Category.MACHINES_AND_GEAR, Era.LV2_ALLOY, "tier2_alloy", 30),
            new Entry("bronze_fluid_pipe", Category.MACHINES_AND_GEAR, Era.LV2_ALLOY, "tier2_alloy", 31),
            new Entry("bronze_item_pipe", Category.MACHINES_AND_GEAR, Era.LV2_ALLOY, "tier2_alloy", 32),
            new Entry("fluid_filter", Category.MACHINES_AND_GEAR, Era.LV2_ALLOY, "tier2_alloy", 34),
            new Entry("item_filter", Category.MACHINES_AND_GEAR, Era.LV2_ALLOY, "tier2_alloy", 35),
            new Entry("ore_washer", Category.MACHINES_AND_GEAR, Era.LV2_ALLOY, "tier2_alloy", 36),
            new Entry("steam_saw", Category.MACHINES_AND_GEAR, Era.LV2_ALLOY, "tier2_alloy", 37),
            new Entry("steam_pump", Category.MACHINES_AND_GEAR, Era.LV2_ALLOY, "tier2_alloy", 38),
            new Entry("byproduct_sieve", Category.MACHINES_AND_GEAR, Era.LV2_ALLOY, "tier2_alloy", 39),
            new Entry("steam_charging_stand", Category.MACHINES_AND_GEAR, Era.LV2_ALLOY, "tier2_alloy", 40),
            new Entry("steam_backtank", Category.MACHINES_AND_GEAR, Era.LV2_ALLOY, "tier2_alloy", 41),
            new Entry("dwarven_goggles_helmet", Category.MACHINES_AND_GEAR, Era.LV2_ALLOY, "tier2_alloy", 42),
            new Entry("dwarven_greaves", Category.MACHINES_AND_GEAR, Era.LV2_ALLOY, "tier2_alloy", 43),
            new Entry("dwarven_boots", Category.MACHINES_AND_GEAR, Era.LV2_ALLOY, "tier2_alloy", 44),
            new Entry("steam_grapple", Category.MACHINES_AND_GEAR, Era.LV2_ALLOY, "tier2_alloy", 45),
            new Entry("seismic_sonar_hammer", Category.MACHINES_AND_GEAR, Era.LV2_ALLOY, "tier2_alloy", 46),
            new Entry("steam_buggy", Category.MACHINES_AND_GEAR, Era.LV2_ALLOY, "tier2_alloy", 47),
            new Entry("steam_automaton_core", Category.MACHINES_AND_GEAR, Era.LV2_ALLOY, "tier2_alloy", 48),
            new Entry("steam_scavenger_dock", Category.MACHINES_AND_GEAR, Era.LV2_ALLOY, "tier2_alloy", 49),
            new Entry("steam_harvester_dock", Category.MACHINES_AND_GEAR, Era.LV2_ALLOY, "tier2_alloy", 50),
            new Entry("steam_drone_port", Category.MACHINES_AND_GEAR, Era.LV2_ALLOY, "tier2_alloy", 51),
            new Entry("drone_route_card", Category.MACHINES_AND_GEAR, Era.LV2_ALLOY, "tier2_alloy", 52),
            new Entry("portable_steam_boiler", Category.MACHINES_AND_GEAR, Era.LV2_ALLOY, "tier2_alloy", 53),
            new Entry("bronze_cinder_drill", Category.MACHINES_AND_GEAR, Era.LV2_ALLOY, "tier2_alloy", 54),
            new Entry("large_bronze_tank", Category.MACHINES_AND_GEAR, Era.LV2_ALLOY, "tier2_alloy", 55),
            new Entry("large_bronze_vault", Category.MACHINES_AND_GEAR, Era.LV2_ALLOY, "tier2_alloy", 56),
            new Entry("steam_crafter", Category.MACHINES_AND_GEAR, Era.LV2_ALLOY, "tier2_alloy", 57),
            new Entry("steam_breaker", Category.MACHINES_AND_GEAR, Era.LV2_ALLOY, "tier2_alloy", 58),
            new Entry("steam_vacuum", Category.MACHINES_AND_GEAR, Era.LV2_ALLOY, "tier2_alloy", 59),
            new Entry("fluid_bottler", Category.MACHINES_AND_GEAR, Era.LV2_ALLOY, "tier2_alloy", 60),
            // ---- Machines, equipment and pipelines: era 3 ----
            new Entry("high_pressure_boiler_controller", Category.MACHINES_AND_GEAR, Era.LV3_RARE_METAL, "tier3_rare_metal", 51),
            new Entry("high_pressure_boiler_vent", Category.MACHINES_AND_GEAR, Era.LV3_RARE_METAL, "tier3_rare_metal", 52),
            new Entry("distillation_alembic", Category.MACHINES_AND_GEAR, Era.LV3_RARE_METAL, "tier3_rare_metal", 53),
            new Entry("quenching_bath", Category.MACHINES_AND_GEAR, Era.LV3_RARE_METAL, "tier3_rare_metal", 54),
            new Entry("cooling_jacket", Category.MACHINES_AND_GEAR, Era.LV3_RARE_METAL, "tier3_rare_metal", 55),
            new Entry("subterranean_bore", Category.MACHINES_AND_GEAR, Era.LV3_RARE_METAL, "tier3_rare_metal", 56),
            new Entry("cinder_gold_fluid_pipe", Category.MACHINES_AND_GEAR, Era.LV3_RARE_METAL, "tier3_rare_metal", 57),
            new Entry("copper_pipe_nozzle", Category.MACHINES_AND_GEAR, Era.LV3_RARE_METAL, "tier3_rare_metal", 60),
            new Entry("handheld_nozzle", Category.MACHINES_AND_GEAR, Era.LV3_RARE_METAL, "tier3_rare_metal", 61),
            new Entry("magma_core_controller", Category.MACHINES_AND_GEAR, Era.LV3_RARE_METAL, "tier3_rare_metal", 62),
            new Entry("high_pressure_grapple", Category.MACHINES_AND_GEAR, Era.LV3_RARE_METAL, "tier3_rare_metal", 63),
            new Entry("steam_pile_hammer", Category.MACHINES_AND_GEAR, Era.LV3_RARE_METAL, "tier3_rare_metal", 64),
            new Entry("tantalum_buckler", Category.MACHINES_AND_GEAR, Era.LV3_RARE_METAL, "tier3_rare_metal", 66),
            new Entry("tantalum_quenched_drill", Category.MACHINES_AND_GEAR, Era.LV3_RARE_METAL, "tier3_rare_metal", 67),
            new Entry("buggy_supercharger", Category.MACHINES_AND_GEAR, Era.LV3_RARE_METAL, "tier3_rare_metal", 68),
            new Entry("buggy_drill_module", Category.MACHINES_AND_GEAR, Era.LV3_RARE_METAL, "tier3_rare_metal", 69),
            new Entry("buggy_tank_module", Category.MACHINES_AND_GEAR, Era.LV3_RARE_METAL, "tier3_rare_metal", 70),
            new Entry("buggy_sonar_tower", Category.MACHINES_AND_GEAR, Era.LV3_RARE_METAL, "tier3_rare_metal", 71),
            // ---- Machines, equipment and pipelines: era 4 ----
            new Entry("anchor_core", Category.MACHINES_AND_GEAR, Era.LV4_CORE, "tier4_core", 72),
            new Entry("subterranean_relay", Category.MACHINES_AND_GEAR, Era.LV4_CORE, "tier4_core", 73),
            new Entry("great_forge_press", Category.MACHINES_AND_GEAR, Era.LV4_CORE, "tier4_core", 74),
            new Entry("parallel_chamber", Category.MACHINES_AND_GEAR, Era.LV4_CORE, "tier4_core", 75),
            new Entry("overpressure_goggles_helmet", Category.MACHINES_AND_GEAR, Era.LV4_CORE, "tier4_core", 76),
            new Entry("overpressure_chestplate", Category.MACHINES_AND_GEAR, Era.LV4_CORE, "tier4_core", 77),
            new Entry("overpressure_leggings", Category.MACHINES_AND_GEAR, Era.LV4_CORE, "tier4_core", 78),
            new Entry("overpressure_boots", Category.MACHINES_AND_GEAR, Era.LV4_CORE, "tier4_core", 79),
            new Entry("core_automaton_upgrade", Category.MACHINES_AND_GEAR, Era.LV4_CORE, "tier4_core", 80),
            new Entry("moltanium_drill", Category.MACHINES_AND_GEAR, Era.LV4_CORE, "tier4_core", 81),
            // ---- Building catalog and contraptions ----
            new Entry("cast_iron_casing", Category.BUILDING, Era.BUILDING, "building", 82),
            new Entry("bronze_casing", Category.BUILDING, Era.BUILDING, "building", 83),
            new Entry("tantalum_casing", Category.BUILDING, Era.BUILDING, "building", 84),
            new Entry("forged_pillar", Category.BUILDING, Era.BUILDING, "building", 85),
            new Entry("gilded_forge_tiles", Category.BUILDING, Era.BUILDING, "building", 86),
            new Entry("gilded_forge_tiles_stairs", Category.BUILDING, Era.BUILDING, "building", 87),
            new Entry("gilded_forge_tiles_slab", Category.BUILDING, Era.BUILDING, "building", 88),
            new Entry("ember_grate", Category.BUILDING, Era.BUILDING, "building", 89),
            new Entry("brass_sconce", Category.BUILDING, Era.BUILDING, "building", 90),
            new Entry("steam_vent_grate", Category.BUILDING, Era.BUILDING, "building", 91),
            new Entry("carved_dwarven_keystone", Category.BUILDING, Era.BUILDING, "building", 92),
            new Entry("riveted_cast_iron_plate", Category.BUILDING, Era.BUILDING, "building", 93),
            new Entry("riveted_cast_iron_plate_stairs", Category.BUILDING, Era.BUILDING, "building", 94),
            new Entry("riveted_cast_iron_plate_slab", Category.BUILDING, Era.BUILDING, "building", 95),
            new Entry("riveted_cast_iron_plate_wall", Category.BUILDING, Era.BUILDING, "building", 96),
            new Entry("cast_iron_grate", Category.BUILDING, Era.BUILDING, "building", 97),
            new Entry("copper_trimmed_deepslate_bricks", Category.BUILDING, Era.BUILDING, "building", 98),
            new Entry("copper_trimmed_deepslate_bricks_stairs", Category.BUILDING, Era.BUILDING, "building", 99),
            new Entry("copper_trimmed_deepslate_bricks_slab", Category.BUILDING, Era.BUILDING, "building", 100),
            new Entry("copper_trimmed_deepslate_bricks_wall", Category.BUILDING, Era.BUILDING, "building", 101),
            new Entry("decorative_chimney", Category.BUILDING, Era.BUILDING, "building", 102),
            new Entry("forged_glass", Category.BUILDING, Era.BUILDING, "building", 103),
            new Entry("steam_lantern", Category.BUILDING, Era.BUILDING, "building", 104),
            new Entry("heavy_blast_door", Category.BUILDING, Era.BUILDING, "building", 105),
            new Entry("camo_piston_panel", Category.BUILDING, Era.BUILDING, "building", 106),
            new Entry("steam_whistle", Category.BUILDING, Era.BUILDING, "building", 107),
            new Entry("grand_smokestack", Category.BUILDING, Era.BUILDING, "building", 108),
            new Entry("moltanium_tiles", Category.BUILDING, Era.LV4_CORE, "tier4_core", 109),
            new Entry("moltanium_tiles_stairs", Category.BUILDING, Era.LV4_CORE, "tier4_core", 110),
            new Entry("moltanium_tiles_slab", Category.BUILDING, Era.LV4_CORE, "tier4_core", 111),
            new Entry("moltanium_core_pillar", Category.BUILDING, Era.LV4_CORE, "tier4_core", 112),
            // ---- Materials and buckets: era 1 ----
            new Entry("tin_ore", Category.MATERIALS_AND_BUCKETS, Era.LV1_STEAM, "tier1_steam", 113),
            new Entry("deepslate_tin_ore", Category.MATERIALS_AND_BUCKETS, Era.LV1_STEAM, "tier1_steam", 114),
            new Entry("lead_ore", Category.MATERIALS_AND_BUCKETS, Era.LV1_STEAM, "tier1_steam", 115),
            new Entry("deepslate_lead_ore", Category.MATERIALS_AND_BUCKETS, Era.LV1_STEAM, "tier1_steam", 116),
            new Entry("raw_tin", Category.MATERIALS_AND_BUCKETS, Era.LV1_STEAM, "tier1_steam", 117),
            new Entry("raw_lead", Category.MATERIALS_AND_BUCKETS, Era.LV1_STEAM, "tier1_steam", 118),
            new Entry("cast_iron_ingot", Category.MATERIALS_AND_BUCKETS, Era.LV1_STEAM, "tier1_steam", 119),
            new Entry("tin_ingot", Category.MATERIALS_AND_BUCKETS, Era.LV1_STEAM, "tier1_steam", 120),
            new Entry("lead_ingot", Category.MATERIALS_AND_BUCKETS, Era.LV1_STEAM, "tier1_steam", 121),
            new Entry("cast_iron_nugget", Category.MATERIALS_AND_BUCKETS, Era.LV1_STEAM, "tier1_steam", 122),
            new Entry("cast_iron_dust", Category.MATERIALS_AND_BUCKETS, Era.LV1_STEAM, "tier1_steam", 123),
            new Entry("cast_iron_plate", Category.MATERIALS_AND_BUCKETS, Era.LV1_STEAM, "tier1_steam", 124),
            new Entry("cast_iron_gear", Category.MATERIALS_AND_BUCKETS, Era.LV1_STEAM, "tier1_steam", 125),
            new Entry("iron_dust", Category.MATERIALS_AND_BUCKETS, Era.LV1_STEAM, "tier1_steam", 126),
            new Entry("copper_dust", Category.MATERIALS_AND_BUCKETS, Era.LV1_STEAM, "tier1_steam", 127),
            new Entry("gold_dust", Category.MATERIALS_AND_BUCKETS, Era.LV1_STEAM, "tier1_steam", 128),
            new Entry("tin_dust", Category.MATERIALS_AND_BUCKETS, Era.LV1_STEAM, "tier1_steam", 129),
            new Entry("lead_dust", Category.MATERIALS_AND_BUCKETS, Era.LV1_STEAM, "tier1_steam", 130),
            new Entry("coal_dust", Category.MATERIALS_AND_BUCKETS, Era.LV1_STEAM, "tier1_steam", 131),
            new Entry("iron_plate", Category.MATERIALS_AND_BUCKETS, Era.LV1_STEAM, "tier1_steam", 132),
            new Entry("copper_plate", Category.MATERIALS_AND_BUCKETS, Era.LV1_STEAM, "tier1_steam", 133),
            new Entry("gold_plate", Category.MATERIALS_AND_BUCKETS, Era.LV1_STEAM, "tier1_steam", 134),
            new Entry("tin_plate", Category.MATERIALS_AND_BUCKETS, Era.LV1_STEAM, "tier1_steam", 135),
            new Entry("lead_plate", Category.MATERIALS_AND_BUCKETS, Era.LV1_STEAM, "tier1_steam", 136),
            new Entry("iron_gear", Category.MATERIALS_AND_BUCKETS, Era.LV1_STEAM, "tier1_steam", 137),
            new Entry("copper_gear", Category.MATERIALS_AND_BUCKETS, Era.LV1_STEAM, "tier1_steam", 138),
            new Entry("tin_gear", Category.MATERIALS_AND_BUCKETS, Era.LV1_STEAM, "tier1_steam", 139),
            new Entry("lead_gear", Category.MATERIALS_AND_BUCKETS, Era.LV1_STEAM, "tier1_steam", 140),
            new Entry("copper_nugget", Category.MATERIALS_AND_BUCKETS, Era.LV1_STEAM, "tier1_steam", 141),
            new Entry("tin_nugget", Category.MATERIALS_AND_BUCKETS, Era.LV1_STEAM, "tier1_steam", 142),
            new Entry("lead_nugget", Category.MATERIALS_AND_BUCKETS, Era.LV1_STEAM, "tier1_steam", 143),
            new Entry("raw_tin_block", Category.MATERIALS_AND_BUCKETS, Era.LV1_STEAM, "tier1_steam", 144),
            new Entry("raw_lead_block", Category.MATERIALS_AND_BUCKETS, Era.LV1_STEAM, "tier1_steam", 145),
            new Entry("cast_iron_block", Category.MATERIALS_AND_BUCKETS, Era.LV1_STEAM, "tier1_steam", 146),
            new Entry("tin_block", Category.MATERIALS_AND_BUCKETS, Era.LV1_STEAM, "tier1_steam", 147),
            new Entry("lead_block", Category.MATERIALS_AND_BUCKETS, Era.LV1_STEAM, "tier1_steam", 148),
            new Entry("steam_bucket", Category.MATERIALS_AND_BUCKETS, Era.LV1_STEAM, "tier1_steam", 149),
            // ---- Materials and buckets: era 2 ----
            new Entry("washed_iron_dust", Category.MATERIALS_AND_BUCKETS, Era.LV2_ALLOY, "tier2_alloy", 150),
            new Entry("washed_copper_dust", Category.MATERIALS_AND_BUCKETS, Era.LV2_ALLOY, "tier2_alloy", 151),
            new Entry("washed_gold_dust", Category.MATERIALS_AND_BUCKETS, Era.LV2_ALLOY, "tier2_alloy", 152),
            new Entry("washed_tin_dust", Category.MATERIALS_AND_BUCKETS, Era.LV2_ALLOY, "tier2_alloy", 153),
            new Entry("washed_lead_dust", Category.MATERIALS_AND_BUCKETS, Era.LV2_ALLOY, "tier2_alloy", 154),
            new Entry("sawdust", Category.MATERIALS_AND_BUCKETS, Era.LV2_ALLOY, "tier2_alloy", 155),
            new Entry("sawdust_briquette", Category.MATERIALS_AND_BUCKETS, Era.LV2_ALLOY, "tier2_alloy", 156),
            new Entry("bronze_ingot", Category.MATERIALS_AND_BUCKETS, Era.LV2_ALLOY, "tier2_alloy", 156),
            new Entry("bronze_nugget", Category.MATERIALS_AND_BUCKETS, Era.LV2_ALLOY, "tier2_alloy", 157),
            new Entry("bronze_dust", Category.MATERIALS_AND_BUCKETS, Era.LV2_ALLOY, "tier2_alloy", 158),
            new Entry("bronze_plate", Category.MATERIALS_AND_BUCKETS, Era.LV2_ALLOY, "tier2_alloy", 159),
            new Entry("bronze_gear", Category.MATERIALS_AND_BUCKETS, Era.LV2_ALLOY, "tier2_alloy", 160),
            new Entry("cinder_gold_ingot", Category.MATERIALS_AND_BUCKETS, Era.LV2_ALLOY, "tier2_alloy", 161),
            new Entry("cinder_gold_nugget", Category.MATERIALS_AND_BUCKETS, Era.LV2_ALLOY, "tier2_alloy", 162),
            new Entry("cinder_gold_dust", Category.MATERIALS_AND_BUCKETS, Era.LV2_ALLOY, "tier2_alloy", 163),
            new Entry("cinder_gold_plate", Category.MATERIALS_AND_BUCKETS, Era.LV2_ALLOY, "tier2_alloy", 164),
            new Entry("cinder_gold_gear", Category.MATERIALS_AND_BUCKETS, Era.LV2_ALLOY, "tier2_alloy", 165),
            new Entry("bronze_block", Category.MATERIALS_AND_BUCKETS, Era.LV2_ALLOY, "tier2_alloy", 166),
            new Entry("cinder_gold_block", Category.MATERIALS_AND_BUCKETS, Era.LV2_ALLOY, "tier2_alloy", 167),
            new Entry("precision_gearwork", Category.MATERIALS_AND_BUCKETS, Era.LV2_ALLOY, "tier2_alloy", 168),
            // ---- Materials and buckets: era 3 ----
            new Entry("raw_tantalum", Category.MATERIALS_AND_BUCKETS, Era.LV3_RARE_METAL, "tier3_rare_metal", 168),
            new Entry("tantalum_ingot", Category.MATERIALS_AND_BUCKETS, Era.LV3_RARE_METAL, "tier3_rare_metal", 169),
            new Entry("tantalum_nugget", Category.MATERIALS_AND_BUCKETS, Era.LV3_RARE_METAL, "tier3_rare_metal", 170),
            new Entry("tantalum_dust", Category.MATERIALS_AND_BUCKETS, Era.LV3_RARE_METAL, "tier3_rare_metal", 171),
            new Entry("tantalum_plate", Category.MATERIALS_AND_BUCKETS, Era.LV3_RARE_METAL, "tier3_rare_metal", 172),
            new Entry("tantalum_gear", Category.MATERIALS_AND_BUCKETS, Era.LV3_RARE_METAL, "tier3_rare_metal", 173),
            new Entry("raw_palladium", Category.MATERIALS_AND_BUCKETS, Era.LV3_RARE_METAL, "tier3_rare_metal", 174),
            new Entry("palladium_ingot", Category.MATERIALS_AND_BUCKETS, Era.LV3_RARE_METAL, "tier3_rare_metal", 175),
            new Entry("palladium_nugget", Category.MATERIALS_AND_BUCKETS, Era.LV3_RARE_METAL, "tier3_rare_metal", 176),
            new Entry("palladium_dust", Category.MATERIALS_AND_BUCKETS, Era.LV3_RARE_METAL, "tier3_rare_metal", 177),
            new Entry("palladium_plate", Category.MATERIALS_AND_BUCKETS, Era.LV3_RARE_METAL, "tier3_rare_metal", 178),
            new Entry("palladium_gear", Category.MATERIALS_AND_BUCKETS, Era.LV3_RARE_METAL, "tier3_rare_metal", 179),
            new Entry("quenched_pile_head", Category.MATERIALS_AND_BUCKETS, Era.LV3_RARE_METAL, "tier3_rare_metal", 180),
            new Entry("quenched_armor_plate", Category.MATERIALS_AND_BUCKETS, Era.LV3_RARE_METAL, "tier3_rare_metal", 181),
            new Entry("quenched_drill_bit", Category.MATERIALS_AND_BUCKETS, Era.LV3_RARE_METAL, "tier3_rare_metal", 182),
            new Entry("tantalum_block", Category.MATERIALS_AND_BUCKETS, Era.LV3_RARE_METAL, "tier3_rare_metal", 183),
            new Entry("palladium_block", Category.MATERIALS_AND_BUCKETS, Era.LV3_RARE_METAL, "tier3_rare_metal", 184),
            new Entry("superheated_steam_bucket", Category.MATERIALS_AND_BUCKETS, Era.LV3_RARE_METAL, "tier3_rare_metal", 185),
            // ---- Materials and buckets: era 4 ----
            new Entry("moltanium_ingot", Category.MATERIALS_AND_BUCKETS, Era.LV4_CORE, "tier4_core", 186),
            new Entry("moltanium_nugget", Category.MATERIALS_AND_BUCKETS, Era.LV4_CORE, "tier4_core", 187),
            new Entry("moltanium_dust", Category.MATERIALS_AND_BUCKETS, Era.LV4_CORE, "tier4_core", 188),
            new Entry("moltanium_plate", Category.MATERIALS_AND_BUCKETS, Era.LV4_CORE, "tier4_core", 189),
            new Entry("moltanium_gear", Category.MATERIALS_AND_BUCKETS, Era.LV4_CORE, "tier4_core", 190),
            new Entry("moltanium_block", Category.MATERIALS_AND_BUCKETS, Era.LV4_CORE, "tier4_core", 191)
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
