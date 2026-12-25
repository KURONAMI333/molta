package com.kuronami.molta.progression;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.kuronami.molta.logic.RecipeDagValidator;
import com.kuronami.molta.logic.RecipeDagValidator.Recipe;
import com.kuronami.molta.logic.VersionedRecipeLoader;
import com.kuronami.molta.progression.MoltaProgression.Era;
import com.kuronami.molta.progression.MoltaProgression.Entry;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The four progression invariants, audited against the generated recipe data
 * with the independent yardstick in {@link ProgressionAuditPolicy}, plus the
 * guidebook checks that keep Kuronami's Guide on the same single source.
 */
class ProgressionInvariantsTest {

    /** The five guide chapters in book order: the four eras, then the building catalog. */
    private static final List<String> GUIDE_CHAPTERS = List.of(
            "tier1_steam", "tier2_alloy", "tier3_rare_metal", "tier4_core", "building");

    private static final Map<String, String> CHAPTER_TITLES_JA = Map.of(
            "tier1_steam", "1. 蒸気の時代",
            "tier2_alloy", "2. 合金の時代",
            "tier3_rare_metal", "3. 希少金属の時代",
            "tier4_core", "4. 炉心の時代",
            "building", "建築とからくり");

    private static final Map<String, String> CHAPTER_TITLES_EN = Map.of(
            "tier1_steam", "1. Age of Steam",
            "tier2_alloy", "2. Age of Alloys",
            "tier3_rare_metal", "3. Age of Rare Metals",
            "tier4_core", "4. Age of the Core",
            "building", "Architecture & Contraptions");

    /** Display tokens that introduce an item on a guide page. */
    private static final Pattern INTRO_TOKEN =
            Pattern.compile("\\{(spotlight|item_grid|item):([^}]*)}");

    /** Main metal ingots the guide must introduce in their own chapter. */
    private static final Set<String> MAIN_INGOTS = Set.of(
            "cast_iron_ingot", "tin_ingot", "lead_ingot", "bronze_ingot",
            "cinder_gold_ingot", "tantalum_ingot", "palladium_ingot", "moltanium_ingot");

    /** Contraption gimmicks and one representative from every building catalog page. */
    private static final Set<String> REPRESENTATIVE_BUILDING_ITEMS = Set.of(
            "cast_iron_casing", "bronze_casing", "tantalum_casing", "forged_pillar",
            "gilded_forge_tiles", "riveted_cast_iron_plate", "copper_trimmed_deepslate_bricks",
            "carved_dwarven_keystone", "ember_grate", "forged_glass", "steam_lantern",
            "grand_smokestack", "heavy_blast_door", "steam_whistle");

    /**
     * Items the guide must never drop: every machine and piece of gear, plus the
     * main ingots. Intermediate forms (dusts, plates, gears, nuggets, buckets)
     * are browsable in JEI and are not forced into pages.
     */
    private static boolean mustBeIntroduced(Entry entry) {
        return entry.category() == MoltaProgression.Category.MACHINES_AND_GEAR
                || MAIN_INGOTS.contains(entry.id());
    }

    /**
     * Derived forms the guide does not have to show as separate cards: each maps
     * to the parent item that carries the same material story on a guide page
     * (ore -> deepslate ore, ingot -> nugget/dust/plate/gear/block, block ->
     * stairs/slab/wall, machine/tool/product -> its own derived items). A
     * vanilla parent is implicitly available in every chapter.
     */
    private static final Map<String, String> DERIVED_ITEMS = Map.ofEntries(
            // Era 1: material derivatives and buckets
            Map.entry("deepslate_tin_ore", "tin_ore"),
            Map.entry("deepslate_lead_ore", "lead_ore"),
            Map.entry("cast_iron_nugget", "cast_iron_ingot"),
            Map.entry("cast_iron_dust", "cast_iron_ingot"),
            Map.entry("cast_iron_plate", "cast_iron_ingot"),
            Map.entry("cast_iron_gear", "cast_iron_ingot"),
            Map.entry("cast_iron_block", "cast_iron_ingot"),
            Map.entry("iron_dust", "minecraft:iron_ingot"),
            Map.entry("iron_plate", "minecraft:iron_ingot"),
            Map.entry("iron_gear", "minecraft:iron_ingot"),
            Map.entry("copper_dust", "minecraft:copper_ingot"),
            Map.entry("copper_gear", "minecraft:copper_ingot"),
            Map.entry("copper_nugget", "minecraft:copper_ingot"),
            Map.entry("gold_dust", "minecraft:gold_ingot"),
            Map.entry("gold_plate", "minecraft:gold_ingot"),
            Map.entry("tin_dust", "tin_ingot"),
            Map.entry("tin_plate", "tin_ingot"),
            Map.entry("tin_gear", "tin_ingot"),
            Map.entry("tin_nugget", "tin_ingot"),
            Map.entry("tin_block", "tin_ingot"),
            Map.entry("lead_dust", "lead_ingot"),
            Map.entry("lead_plate", "lead_ingot"),
            Map.entry("lead_gear", "lead_ingot"),
            Map.entry("lead_nugget", "lead_ingot"),
            Map.entry("lead_block", "lead_ingot"),
            Map.entry("coal_dust", "minecraft:coal"),
            Map.entry("raw_tin_block", "raw_tin"),
            Map.entry("raw_lead_block", "raw_lead"),
            Map.entry("steam_bucket", "steam_boiler"),
            // Era 2: alloy intermediates and workshop products
            Map.entry("sawdust", "steam_saw"),
            Map.entry("bronze_nugget", "bronze_ingot"),
            Map.entry("bronze_dust", "bronze_ingot"),
            Map.entry("bronze_plate", "bronze_ingot"),
            Map.entry("bronze_gear", "bronze_ingot"),
            Map.entry("bronze_block", "bronze_ingot"),
            Map.entry("cinder_gold_nugget", "cinder_gold_ingot"),
            Map.entry("cinder_gold_dust", "cinder_gold_ingot"),
            Map.entry("cinder_gold_plate", "cinder_gold_ingot"),
            Map.entry("cinder_gold_gear", "cinder_gold_ingot"),
            Map.entry("cinder_gold_block", "cinder_gold_ingot"),
            // Era 3: rare-metal intermediates and high-pressure steam
            Map.entry("tantalum_nugget", "tantalum_ingot"),
            Map.entry("tantalum_dust", "tantalum_ingot"),
            Map.entry("tantalum_plate", "tantalum_ingot"),
            Map.entry("tantalum_gear", "tantalum_ingot"),
            Map.entry("tantalum_block", "tantalum_ingot"),
            Map.entry("palladium_nugget", "palladium_ingot"),
            Map.entry("palladium_dust", "palladium_ingot"),
            Map.entry("palladium_plate", "palladium_ingot"),
            Map.entry("palladium_gear", "palladium_ingot"),
            Map.entry("palladium_block", "palladium_ingot"),
            Map.entry("superheated_steam_bucket", "high_pressure_boiler_controller"),
            // Era 4: moltanium derivatives and building shapes
            Map.entry("moltanium_nugget", "moltanium_ingot"),
            Map.entry("moltanium_dust", "moltanium_ingot"),
            Map.entry("moltanium_plate", "moltanium_ingot"),
            Map.entry("moltanium_gear", "moltanium_ingot"),
            Map.entry("moltanium_tiles_stairs", "moltanium_tiles"),
            Map.entry("moltanium_tiles_slab", "moltanium_tiles"),
            // Building chapter: stairs, slabs and walls derived from their base block
            Map.entry("gilded_forge_tiles_stairs", "gilded_forge_tiles"),
            Map.entry("gilded_forge_tiles_slab", "gilded_forge_tiles"),
            Map.entry("riveted_cast_iron_plate_stairs", "riveted_cast_iron_plate"),
            Map.entry("riveted_cast_iron_plate_slab", "riveted_cast_iron_plate"),
            Map.entry("riveted_cast_iron_plate_wall", "riveted_cast_iron_plate"),
            Map.entry("copper_trimmed_deepslate_bricks_stairs", "copper_trimmed_deepslate_bricks"),
            Map.entry("copper_trimmed_deepslate_bricks_slab", "copper_trimmed_deepslate_bricks"),
            Map.entry("copper_trimmed_deepslate_bricks_wall", "copper_trimmed_deepslate_bricks")
    );

    private static void assertIntroducedOrDerived(Set<String> introducedSoFar, Entry entry, String chapter) {
        if (introducedSoFar.contains(entry.id())) {
            return;
        }
        if (mustBeIntroduced(entry)) {
            assertTrue(false, "the guide never introduces " + entry.id() + " by the end of " + chapter);
        }
        String parent = DERIVED_ITEMS.get(entry.id());
        assertTrue(parent != null, "the guide never introduces " + entry.id() + " by the end of "
                + chapter + " and no derived parent is declared for it");
        if (parent.startsWith("minecraft:")) {
            return;
        }
        assertTrue(introducedSoFar.contains(parent),
                "the guide omits " + entry.id() + " in " + chapter
                        + " but its parent " + parent + " is not introduced by then");
    }

    /** Recipe references; an embed/link of a bare item id introduces that item too. */
    private static final Pattern RECIPE_TOKEN =
            Pattern.compile("\\{(recipe|embed):([^} ]+)");

    private static final Map<String, Integer> TIER_ENTRY_MAX_INPUT_ERA = Map.of(
            "subterranean_bore", 2,
            "bronze_cinder_drill", 2,
            "high_pressure_boiler_controller", 2,
            "high_pressure_boiler_vent", 2,
            "distillation_alembic", 2);

    // ------------------------------------------------------------------
    // 1. Tier non-inversion
    // ------------------------------------------------------------------

    /**
     * Vanilla furnace conversions turn a refined material back into an earlier-era
     * form (metal dust into its ingot). They are yield upgrades, not gates: the
     * base ore route to the same ingot stays in the lower era, so they are not an
     * era inversion.
     */
    private static final Set<String> REFINING_RECIPE_TYPES = Set.of(
            "minecraft:smelting", "minecraft:blasting");

    @Test
    void eraNonInversion() throws IOException {
        List<String> violations = new ArrayList<>();
        for (Recipe recipe : recipes()) {
            int era = outputEra(recipe);
            if (era < 1 || era > 4 || REFINING_RECIPE_TYPES.contains(recipe.type())) {
                continue;
            }
            for (String input : recipe.inputs()) {
                if (ProgressionAuditPolicy.REUSABLE_TOOLS.contains(input)) {
                    continue; // moulds and hammers are carried, never consumed
                }
                int inputEra = eraOfItem(input);
                if (inputEra > era) {
                    violations.add(recipe.id() + ": era " + era + " needs " + input + " (era " + inputEra + ")");
                }
            }
            for (String tag : recipe.tagInputs()) {
                int tagEra = ProgressionAuditPolicy.metalTagEra(tag);
                if (tagEra > era) {
                    violations.add(recipe.id() + ": era " + era + " needs tag " + tag + " (era " + tagEra + ")");
                }
            }
        }
        assertTrue(violations.isEmpty(), "era inversion (higher-era material inside a lower-era recipe): " + violations);

        // The Lv 2 -> Lv 3 doorway must open with Lv 2 materials only.
        for (Map.Entry<String, Integer> target : TIER_ENTRY_MAX_INPUT_ERA.entrySet()) {
            int max = maxInputEra(target.getKey());
            assertTrue(max >= 0, "no recipe produces molta:" + target.getKey());
            assertTrue(max <= target.getValue(),
                    "molta:" + target.getKey() + " must be craftable with era <= " + target.getValue()
                            + " materials, but its recipes need era " + max);
        }
    }

    private static int outputEra(Recipe recipe) {
        int era = 0;
        for (String output : recipe.outputs()) {
            era = Math.max(era, eraOfItem(output));
        }
        return era;
    }

    private static int eraOfItem(String id) {
        for (Entry entry : MoltaProgression.ENTRIES) {
            if (("molta:" + entry.id()).equals(id)) {
                return entry.era() == Era.BUILDING ? 0 : entry.era().level();
            }
        }
        return ProgressionAuditPolicy.metalTagEra(id);
    }

    private static int maxInputEra(String itemId) throws IOException {
        int max = -1;
        String target = "molta:" + itemId;
        for (Recipe recipe : recipes()) {
            if (!recipe.outputs().contains(target)) {
                continue;
            }
            int recipeMax = 0;
            for (String input : recipe.inputs()) {
                if (ProgressionAuditPolicy.REUSABLE_TOOLS.contains(input)) {
                    continue; // moulds and hammers are carried, never consumed
                }
                recipeMax = Math.max(recipeMax, eraOfItem(input));
            }
            for (String tag : recipe.tagInputs()) {
                recipeMax = Math.max(recipeMax, ProgressionAuditPolicy.metalTagEra(tag));
            }
            max = Math.max(max, recipeMax);
        }
        return max;
    }

    // ------------------------------------------------------------------
    // 1b. A recipe's machine era never gates a lower-era output
    // ------------------------------------------------------------------

    /** Era of the machine a recipe type runs in. Types not listed need no era check. */
    private static final Map<String, Integer> MACHINE_ERA = Map.of(
            "molta:core_forging", 4,
            "molta:distilling", 3,
            "molta:quenching", 3,
            "molta:digesting", 2,
            "molta:melting", 2,
            "molta:alloying", 2,
            "molta:casting", 2,
            "molta:steam_smelting", 1);

    /**
     * No item is gated behind a machine from a later era: when a recipe runs in
     * an era-N machine but outputs an item of a lower era, the check only fails
     * if that machine is also the earliest route to the item. An alternative
     * route (a Lv 2 stamper casting a Lv 1 ingot that a furnace also makes) is
     * not a gate; a Lv 4 core forging being the only source of a Lv 3 tool is.
     */
    @Test
    void noRecipeNeedsALaterEraMachineThanItsOutput() throws IOException {
        List<Recipe> recipes = recipes();
        Map<String, Integer> earliestMachineEra = new HashMap<>();
        for (Recipe recipe : recipes) {
            Integer machineEra = MACHINE_ERA.get(recipe.type());
            int required = machineEra == null ? 0 : machineEra;
            for (String output : recipe.outputs()) {
                earliestMachineEra.merge(output, required, Math::min);
            }
        }
        List<String> violations = new ArrayList<>();
        for (Recipe recipe : recipes) {
            Integer machineEra = MACHINE_ERA.get(recipe.type());
            if (machineEra == null) {
                continue;
            }
            int outputEra = outputEra(recipe);
            if (outputEra < 1 || machineEra <= outputEra) {
                continue;
            }
            for (String output : recipe.outputs()) {
                if (earliestMachineEra.getOrDefault(output, machineEra) > outputEra) {
                    violations.add(recipe.id() + ": " + recipe.type() + " (era " + machineEra
                            + ") is the earliest route to " + output + " (era " + outputEra + ")");
                }
            }
        }
        assertTrue(violations.isEmpty(),
                "an item needs a later-era machine than its own era: " + violations);
    }

    // ------------------------------------------------------------------
    // 2. Single source: tab and guide integrity
    // ------------------------------------------------------------------

    @Test
    void singleSourceTabAndGuideIntegrity() throws IOException {
        Set<String> registered = registeredNames();
        Set<String> ids = new LinkedHashSet<>();
        int lastCategoryRank = -1;
        Map<MoltaProgression.Category, Integer> lastEraRank = new HashMap<>();
        for (Entry entry : MoltaProgression.ENTRIES) {
            assertTrue(ids.add(entry.id()), "duplicate progression entry: " + entry.id());
            assertTrue(registered.contains(entry.id()),
                    "progression entry is not a registered item or block: " + entry.id());
            assertTrue(entry.category().rank() >= lastCategoryRank,
                    "progression sections are not ordered at " + entry.id() + " (" + entry.category() + ")");
            lastCategoryRank = entry.category().rank();
            if (entry.category() != MoltaProgression.Category.BUILDING) {
                int eraRank = entry.era().rank();
                assertTrue(eraRank >= lastEraRank.getOrDefault(entry.category(), -1),
                        "progression era run is not monotone at " + entry.id() + " (" + entry.era() + ")");
                lastEraRank.put(entry.category(), eraRank);
            }
        }
        assertFalse(MoltaProgression.ENTRIES.isEmpty(), "progression list is empty");

        String tab = readSource("registry/ModCreativeTabs.java");
        assertTrue(tab.contains("MoltaProgression.ENTRIES"),
                "creative tab must be driven by MoltaProgression");
        assertFalse(Pattern.compile("output\\.accept\\(ModItems\\.[A-Z_]+\\.get\\(\\)\\)").matcher(tab).find(),
                "direct item accepts must live in MoltaProgression, not ModCreativeTabs");

        // Every molta: reference in the guide must name a live item, block, scene or recipe.
        Set<String> allowed = new HashSet<>(registered);
        allowed.addAll(sceneNames());
        allowed.addAll(recipeIds());
        allowed.addAll(entityNames());
        List<String> dangling = new ArrayList<>();
        for (Path json : guideJsonFiles()) {
            String text = Files.readString(json, StandardCharsets.UTF_8);
            Matcher matcher = Pattern.compile("molta:([a-z0-9_/]+)").matcher(text);
            while (matcher.find()) {
                String ref = matcher.group(1);
                if (ref.contains("/")) {
                    continue; // quest path molta:<chapter>/<node>
                }
                if (!allowed.contains(ref)) {
                    dangling.add(json.getFileName() + " -> molta:" + ref);
                }
            }
        }
        assertTrue(dangling.isEmpty(), "guide references deleted or unknown ids: " + dangling);
    }

    // ------------------------------------------------------------------
    // 3. Molten mB value conservation
    // ------------------------------------------------------------------

    @Test
    void moltenMbValueConservation() throws IOException {
        assertMoltenMbValueConservation(recipes(), "fabric");
    }

    @Test
    void forgeLoaderMoltenMbValueConservation() throws IOException {
        List<Recipe> fabricRecipes = recipes();
        List<Recipe> forgeRecipes = forgeRecipes();
        assertEquals(fabricRecipes.size(), forgeRecipes.size(),
                "Forge 1.20.1 recipe set must match Fabric 1.20.1 recipe count");
        assertMoltenMbValueConservation(forgeRecipes, "forge");
    }

    private static void assertMoltenMbValueConservation(List<Recipe> recipeList, String loader) {
        List<String> violations = new ArrayList<>();
        for (Recipe recipe : recipeList) {
            long input = value(recipe.inputCounts(), recipe.inputFluidAmounts());
            long output = value(recipe.outputCounts(), recipe.outputFluidAmounts());
            boolean touchesMolten = touchesMolten(recipe);
            if (input < 0 || output < 0 || hasUncoveredTag(recipe)) {
                if (touchesMolten && !onlyExternalTags(recipe)) {
                    violations.add(recipe.id() + ": molten recipe cannot be valued");
                }
                continue;
            }
            if (output > input) {
                violations.add(recipe.id() + ": output " + output + " mB > input " + input + " mB");
            }
        }
        assertTrue(violations.isEmpty(),
                loader + " molten value inflation (9x reversal or worse): " + violations);
    }

    private static long value(Map<String, Integer> itemCounts, Map<String, Integer> fluidAmounts) {
        long total = 0;
        for (Map.Entry<String, Integer> count : itemCounts.entrySet()) {
            if (fluidAmounts.containsKey(count.getKey())) {
                continue;
            }
            if (ProgressionAuditPolicy.REUSABLE_TOOLS.contains(count.getKey())) {
                continue;
            }
            int unit = ProgressionAuditPolicy.moltenValueMb(count.getKey());
            if (unit < 0) {
                return -1;
            }
            total += (long) unit * count.getValue();
        }
        for (Map.Entry<String, Integer> amount : fluidAmounts.entrySet()) {
            if (amount.getKey().contains("molten")) {
                total += amount.getValue();
            }
        }
        return total;
    }

    private static boolean touchesMolten(Recipe recipe) {
        return recipe.inputs().stream().anyMatch(ProgressionInvariantsTest::isMoltenMetal)
                || recipe.outputs().stream().anyMatch(ProgressionInvariantsTest::isMoltenMetal)
                || recipe.inputFluidAmounts().keySet().stream().anyMatch(id -> id.contains("molten"))
                || recipe.outputFluidAmounts().keySet().stream().anyMatch(id -> id.contains("molten"));
    }

    /** Molten-metal item ids only: {@code molten_<metal>}, its bucket and its fluid block. */
    private static boolean isMoltenMetal(String id) {
        String path = id.substring(id.indexOf(':') + 1);
        return path.startsWith("molten_") && !path.equals("molten_trough") && !path.equals("molten_spout");
    }

    private static boolean hasUncoveredTag(Recipe recipe) {
        for (String tag : recipe.tagInputs()) {
            if (!recipe.inputFluidAmounts().containsKey(tag)) {
                return true;
            }
        }
        return false;
    }

    private static boolean onlyExternalTags(Recipe recipe) {
        boolean any = false;
        for (String tag : recipe.tagInputs()) {
            if (recipe.inputFluidAmounts().containsKey(tag)) {
                continue;
            }
            if (!ProgressionAuditPolicy.EXTERNAL_COMPAT_TAGS.contains(tag)) {
                return false;
            }
            any = true;
        }
        return any;
    }

    // ------------------------------------------------------------------
    // 4. Overworld-only reachability and namespace leaks
    // ------------------------------------------------------------------

    @Test
    void overworldOnlyReachabilityAndZeroNamespaceLeaks() throws IOException {
        for (Path vanillaRecipes : recipeDirs("data/minecraft/recipes")) {
            assertTrue(jsonFilesUnder(vanillaRecipes).isEmpty(),
                    "recipes leaked into the minecraft namespace: " + jsonFilesUnder(vanillaRecipes));
        }

        List<Recipe> recipes = recipes();
        Map<String, List<String>> tags = tagMembers();

        // 0. Nothing is free: an empty start reaches no core metal.
        Set<String> fromNothing = RecipeDagValidator.reachableItems(recipes, Set.of(), tags);
        assertFalse(fromNothing.contains("molta:moltanium_ingot"),
                "moltanium is reachable without any resource: " + fromNothing);

        // 1. The overworld-only start opens the Lv 2 doorway but no rare metal.
        Set<String> reached = RecipeDagValidator.reachableItems(
                recipes, ProgressionAuditPolicy.OVERWORLD_BASE_RESOURCES, tags);
        assertTrue(reached.contains("molta:subterranean_bore"), "subterranean bore not reachable from overworld resources");
        assertTrue(reached.contains("molta:bronze_cinder_drill"), "bronze-cinder drill not reachable from overworld resources");
        assertTrue(reached.contains("molta:geothermal_fuel"), "geothermal fuel must be an overworld recipe");
        assertFalse(reached.contains("molta:tantalum_ingot"),
                "tantalum is reachable without the bedrock-band drops");

        // 2. Bedrock-band rare metal drops unlock only after the bore exists.
        Set<String> withBedrock = new TreeSet<>(reached);
        withBedrock.addAll(ProgressionAuditPolicy.BORE_BEDROCK_DROPS);
        reached = RecipeDagValidator.reachableItems(recipes, withBedrock, tags);

        // 3. Lv 3 chain.
        for (String target : List.of("molta:tantalum_ingot", "molta:palladium_ingot",
                "molta:geothermal_fuel", "molta:magma_core_controller")) {
            assertTrue(reached.contains(target), "unreachable without the nether: " + target);
        }

        // 4. Lv 4 chain: every Lv 4 item of the single progression source.
        for (Entry entry : MoltaProgression.ENTRIES) {
            if (entry.era() == Era.LV4_CORE) {
                assertTrue(reached.contains("molta:" + entry.id()),
                        "unreachable without the nether: molta:" + entry.id());
            }
        }
    }

    @Test
    void everyMoltaRecipeConsumesAnInput() throws IOException {
        List<String> free = new ArrayList<>();
        for (Recipe recipe : recipes()) {
            if (recipe.inputs().isEmpty() && recipe.tagInputs().isEmpty()) {
                free.add(recipe.id());
            }
        }
        assertTrue(free.isEmpty(), "Molta recipes with no input at all: " + free);
    }

    @Test
    void everyPlayerFacingItemHasAProgressionEntry() throws IOException {
        Set<String> entries = new HashSet<>();
        for (Entry entry : MoltaProgression.ENTRIES) {
            entries.add(entry.id());
        }
        List<String> missing = new ArrayList<>();
        for (String item : playerFacingItemNames()) {
            if (!entries.contains(item)) {
                missing.add(item);
            }
        }
        missing.sort(null);
        assertTrue(missing.isEmpty(), "ModItems without a MoltaProgression entry: " + missing);
    }

    private static Map<String, List<String>> tagMembers() {
        Map<String, List<String>> members = new HashMap<>(RecipeDagValidator.DEFAULT_TAG_MEMBERS);
        members.put("c:seeds", List.of("minecraft:wheat_seeds"));
        members.put("c:dusts/iron", List.of("molta:iron_dust"));
        members.put("c:dusts/copper", List.of("molta:copper_dust"));
        members.put("c:dusts/gold", List.of("molta:gold_dust"));
        members.put("c:dusts/tin", List.of("molta:tin_dust"));
        members.put("c:dusts/lead", List.of("molta:lead_dust"));
        members.put("c:ingots/tin", List.of("molta:tin_ingot"));
        members.put("c:ingots/lead", List.of("molta:lead_ingot"));
        members.put("c:ingots/bronze", List.of("molta:bronze_ingot"));
        members.put("c:ingots/cinder_gold", List.of("molta:cinder_gold_ingot"));
        for (String metal : ProgressionAuditPolicy.NATIVE_METALS) {
            members.put("molta:molten_" + metal, List.of("molta:molten_" + metal));
        }
        return members;
    }

    // ------------------------------------------------------------------
    // 5. Guide single source: chapters follow eras, introduction precedes requirement
    // ------------------------------------------------------------------

    @Test
    void guideChaptersFollowErasAndIntroduceBeforeRequire() throws IOException {
        JsonObject book = JsonParser.parseString(Files.readString(
                guidePath("books/molta.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        List<String> chapters = new ArrayList<>();
        for (JsonElement chapter : book.getAsJsonArray("chapters")) {
            chapters.add(chapter.getAsString());
        }
        assertEquals(GUIDE_CHAPTERS, chapters,
                "books/molta.json must list exactly the four era chapters and the building chapter");

        Map<String, Integer> rank = new HashMap<>();
        for (int i = 0; i < GUIDE_CHAPTERS.size(); i++) {
            rank.put(GUIDE_CHAPTERS.get(i), i + 1);
        }
        for (Entry entry : MoltaProgression.ENTRIES) {
            assertEquals(entry.era().sourceKey(), entry.guideChapter(),
                    "progression entry must sit in its era's guide chapter: " + entry.id());
        }

        Map<String, Set<String>> ja = introducedByChapter("ja_jp");
        Map<String, Set<String>> en = introducedByChapter("en_us");
        Set<String> introducedSoFar = new HashSet<>();
        List<Recipe> recipes = recipes();
        for (String chapter : GUIDE_CHAPTERS.subList(0, 4)) {
            assertEquals(en.get(chapter), ja.get(chapter),
                    "ja_jp and en_us must show the same items in " + chapter);
            int chapterRank = rank.get(chapter);

            // Introduction precedes requirement: an item shown in chapter N is at most era N...
            for (String id : en.get(chapter)) {
                Entry entry = entryOrNull(id);
                if (entry == null || entry.era() == Era.BUILDING) {
                    continue;
                }
                assertTrue(entry.era().level() <= chapterRank,
                        chapter + " introduces " + id + " (era " + entry.era().level()
                                + ") before its own chapter " + entry.guideChapter());
            }
            // ...and its own materials come from chapter N or earlier.
            for (String id : en.get(chapter)) {
                for (Recipe recipe : recipes) {
                    if (!recipe.outputs().contains("molta:" + id)
                            || REFINING_RECIPE_TYPES.contains(recipe.type())) {
                        continue; // furnace refining of a later material is not a gate
                    }
                    for (String input : recipe.inputs()) {
                        if (ProgressionAuditPolicy.REUSABLE_TOOLS.contains(input)) {
                            continue; // moulds and hammers are carried, never consumed
                        }
                        assertTrue(eraOfItem(input) <= chapterRank,
                                chapter + " introduces " + id + " but " + recipe.id()
                                        + " needs " + input + " from a later chapter");
                    }
                    for (String tag : recipe.tagInputs()) {
                        assertTrue(ProgressionAuditPolicy.metalTagEra(tag) <= chapterRank,
                                chapter + " introduces " + id + " but " + recipe.id()
                                        + " needs tag " + tag + " from a later chapter");
                    }
                }
            }

            // Every machine, gear piece and main ingot is introduced by the end of its chapter.
            // Derived forms (dusts, plates, nuggets, stairs...) may stay in JEI, but their
            // declared parent item must be introduced no later than the same chapter.
            introducedSoFar.addAll(en.get(chapter));
            for (Entry entry : MoltaProgression.ENTRIES) {
                if (entry.era() == Era.BUILDING || entry.era().level() > chapterRank) {
                    continue;
                }
                assertIntroducedOrDerived(introducedSoFar, entry, chapter);
            }
        }

        // The building chapter keeps every gimmick and one representative per catalog page.
        assertEquals(en.get("building"), ja.get("building"),
                "ja_jp and en_us must show the same items in building");
        for (String id : REPRESENTATIVE_BUILDING_ITEMS) {
            assertTrue(en.get("building").contains(id),
                    "the building chapter no longer introduces " + id);
        }
        introducedSoFar.addAll(en.get("building"));
        for (Entry entry : MoltaProgression.ENTRIES) {
            if (!"building".equals(entry.guideChapter())) {
                continue;
            }
            assertIntroducedOrDerived(introducedSoFar, entry, "building");
        }
    }

    @Test
    void guideNodesExistInBothLanguages() throws IOException {
        JsonObject ja = langJson("ja_jp");
        JsonObject en = langJson("en_us");
        assertEquals(CHAPTER_TITLES_JA.get("building"), ja.get("progression.molta.building.title").getAsString());
        assertEquals(CHAPTER_TITLES_EN.get("building"), en.get("progression.molta.building.title").getAsString());
        for (String chapter : GUIDE_CHAPTERS) {
            String chapterKey = "progression.molta." + chapter + ".title";
            assertEquals(CHAPTER_TITLES_JA.get(chapter), ja.get(chapterKey).getAsString(),
                    "chapter title (ja_jp): " + chapter);
            assertEquals(CHAPTER_TITLES_EN.get(chapter), en.get(chapterKey).getAsString(),
                    "chapter title (en_us): " + chapter);

            JsonObject chapterJson = JsonParser.parseString(Files.readString(
                    guidePath("chapters/" + chapter + ".json"), StandardCharsets.UTF_8)).getAsJsonObject();
            JsonObject nodes = chapterJson.getAsJsonObject("nodes");
            assertTrue(nodes != null && !nodes.isEmpty(), "chapter " + chapter + " has no nodes");

            Set<String> nodeIds = new HashSet<>();
            for (String node : nodes.keySet()) {
                nodeIds.add(node);
                String base = "progression.molta." + chapter + "." + node;
                for (Map.Entry<String, JsonObject> lang : Map.of("ja_jp", ja, "en_us", en).entrySet()) {
                    assertTrue(lang.getValue().has(base + ".title"),
                            "missing " + base + ".title in " + lang.getKey());
                    assertTrue(lang.getValue().has(base + ".desc"),
                            "missing " + base + ".desc in " + lang.getKey());
                }
            }

            Pattern nodeKey = Pattern.compile(
                    "progression\\.molta\\." + chapter + "\\.([a-z0-9_]+)\\.(?:title|desc)");
            for (JsonObject lang : List.of(ja, en)) {
                for (String key : lang.keySet()) {
                    Matcher matcher = nodeKey.matcher(key);
                    if (matcher.matches()) {
                        assertTrue(nodeIds.contains(matcher.group(1)),
                                "language key names a node that no longer exists: " + key);
                    }
                }
            }
        }
    }

    @Test
    void guideRecipeTargetsExist() throws IOException {
        Set<String> recipePaths = new HashSet<>();
        for (Path recipeDir : recipeDirs("data/molta/recipes")) {
            for (Path json : jsonFilesUnder(recipeDir)) {
                String relative = recipeDir.relativize(json).toString().replace('\\', '/');
                recipePaths.add("molta:" + relative.substring(0, relative.length() - 5));
            }
        }
        Set<String> outputs = new HashSet<>();
        for (Recipe recipe : recipes()) {
            outputs.addAll(recipe.outputs());
        }
        Set<String> registered = registeredNames();
        List<String> dangling = new ArrayList<>();
        for (String locale : List.of("ja_jp", "en_us")) {
            JsonObject lang = langJson(locale);
            for (Map.Entry<String, JsonElement> entry : lang.entrySet()) {
                if (!entry.getValue().isJsonPrimitive()) {
                    continue;
                }
                Matcher matcher = RECIPE_TOKEN.matcher(entry.getValue().getAsString());
                while (matcher.find()) {
                    String target = matcher.group(2);
                    if (!target.startsWith("molta:")) {
                        continue;
                    }
                    boolean known = target.contains("/")
                            ? recipePaths.contains(target)
                            : outputs.contains(target)
                                    || registered.contains(target.substring("molta:".length()));
                    if (!known) {
                        dangling.add(locale + ": " + entry.getKey() + " -> {" + matcher.group(1) + ":" + target + "}");
                    }
                }
            }
        }
        assertTrue(dangling.isEmpty(), "guide points at recipes that do not exist: " + dangling);
    }

    /**
     * Inline item tokens in the guidebook must use Kuronami's Guide 2.1.3's
     * label syntax and name only items that exist in the game:
     * {@code {item:molta:<id> label}} renders the icon with the real in-game
     * display name (never a bare token or a hand-written name), and
     * {@code {item_name:molta:<id>}} injects the display name directly.
     */
    @Test
    void guideInlineItemNamesMatchInGameLang() throws IOException {
        Pattern itemToken = Pattern.compile("\\{item:([^}]*)}");
        Pattern itemNameToken = Pattern.compile("\\{item_name:([^}]*)}");
        List<String> problems = new ArrayList<>();
        for (String locale : List.of("ja_jp", "en_us")) {
            JsonObject inGame = JsonParser.parseString(Files.readString(
                    generated("assets/molta/lang/" + locale + ".json"), StandardCharsets.UTF_8))
                    .getAsJsonObject();
            JsonObject guide = langJson(locale);
            for (Map.Entry<String, JsonElement> entry : guide.entrySet()) {
                if (!entry.getValue().isJsonPrimitive()) {
                    continue;
                }
                String text = entry.getValue().getAsString();
                Matcher matcher = itemToken.matcher(text);
                while (matcher.find()) {
                    String body = matcher.group(1).strip();
                    String[] parts = body.isEmpty() ? new String[0] : body.split("\\s+");
                    if (parts.length < 2 || !parts[0].startsWith("molta:")) {
                        problems.add(locale + " " + entry.getKey()
                                + ": malformed inline item token '" + matcher.group() + "'");
                        continue;
                    }
                    boolean labelled = false;
                    for (int i = 1; i < parts.length; i++) {
                        String part = parts[i];
                        if (part.equals("label") || part.equals("label=true") || part.equals("name")) {
                            labelled = true;
                        }
                    }
                    if (!labelled) {
                        problems.add(locale + " " + entry.getKey()
                                + ": inline item token must use label syntax: " + matcher.group());
                    }
                    String id = parts[0].substring("molta:".length());
                    if (!hasInGameLang(inGame, id)) {
                        problems.add(locale + " " + entry.getKey()
                                + ": no in-game lang for molta:" + id);
                    }
                }
                Matcher nameMatcher = itemNameToken.matcher(text);
                while (nameMatcher.find()) {
                    String target = nameMatcher.group(1).strip();
                    if (!target.startsWith("molta:")) {
                        problems.add(locale + " " + entry.getKey()
                                + ": malformed item name token '" + nameMatcher.group() + "'");
                        continue;
                    }
                    String id = target.substring("molta:".length());
                    if (!id.matches("[a-z0-9_]+") || !hasInGameLang(inGame, id)) {
                        problems.add(locale + " " + entry.getKey()
                                + ": no in-game lang for molta:" + id);
                    }
                }
            }
        }
        assertTrue(problems.isEmpty(),
                "inline {item:... label} / {item_name:...} tokens malformed or missing in-game names: " + problems);
    }

    private static boolean hasInGameLang(JsonObject inGame, String id) {
        return (inGame.has("block.molta." + id) && inGame.get("block.molta." + id).isJsonPrimitive())
                || (inGame.has("item.molta." + id) && inGame.get("item.molta." + id).isJsonPrimitive());
    }

    /**
     * Display names retired by renames. They must never come back into the
     * generated in-game lang or the guidebook.
     */
    private static final List<String> DEPRECATED_NAMES = List.of(
            "蒸気オートマトン", "地下中継機", "蒸気ダイナモ", "赤金流体パイプ", "おがくずブリケット",
            "焼入れ槽", "鍛造焼入れ", "パイルハンマー", "ドリルビット", "パイルヘッド",
            "溶融トラフ", "溶融スパウト", "鋳造スタンパー", "耐圧蒸気ドラム", "蒸気破砕ドリル",
            "蒸気ゴーレムコア", "炉心ゴーレム強化コア", "アンカーコア", "タンタル耐熱パイプ",
            "過圧ジェットアーマー", "ホワイトリスト", "ブラックリスト",
            "蒸気回収ドック", "蒸気農耕ドック", "蒸気ドローンポート", "過熱ブースト",
            "Steam Automaton", "Subterranean Relay", "Steam Dynamo",
            "Cinder Gold Fluid Pipe", "Cinder-Gold Fluid Pipe", "Sawdust Briquette",
            "Steam Pile Hammer", "Casting Stamper", "Pressure Drum", "Steam Breaker",
            "Steam Scavenger Dock", "Steam Harvester Dock", "Steam Drone Port",
            "Steam Golem Core", "Core Golem Upgrade", "Anchor Core",
            "Tantalum Heatproof Pipe", "Overpressure Jet Armor", "Whitelist", "Blacklist");

    @Test
    void noDeprecatedNamesInLangOrGuide() throws IOException {
        List<String> hits = new ArrayList<>();
        for (String locale : List.of("ja_jp", "en_us")) {
            for (Path file : List.of(
                    generated("assets/molta/lang/" + locale + ".json"),
                    guidePath("lang/" + locale + ".json"))) {
                String text = Files.readString(file, StandardCharsets.UTF_8);
                for (String deprecated : DEPRECATED_NAMES) {
                    if (text.contains(deprecated)) {
                        hits.add(file.getFileName() + " still says '" + deprecated + "'");
                    }
                }
            }
        }
        assertTrue(hits.isEmpty(), "deprecated display names came back: " + hits);
    }

    @Test
    void allItemGridsShowLiveLabels() throws IOException {
        Pattern grid = Pattern.compile("\\{item_grid:[^}]+\\}");
        List<String> violations = new ArrayList<>();
        for (String locale : List.of("ja_jp", "en_us")) {
            JsonObject lang = langJson(locale);
            for (Map.Entry<String, JsonElement> entry : lang.entrySet()) {
                if (!entry.getValue().isJsonPrimitive()) {
                    continue;
                }
                Matcher m = grid.matcher(entry.getValue().getAsString());
                while (m.find()) {
                    String tag = m.group();
                    if (tag.contains("labels=false") || (!tag.contains("labels=true") && !tag.contains("label=true"))) {
                        violations.add(locale + ":" + entry.getKey() + " -> " + tag);
                    }
                }
            }
        }
        assertTrue(violations.isEmpty(), "every guide item_grid must enable labels=true: " + violations);
    }

    private static Map<String, Set<String>> introducedByChapter(String locale) throws IOException {
        JsonObject lang = langJson(locale);
        Map<String, Set<String>> result = new LinkedHashMap<>();
        for (String chapter : GUIDE_CHAPTERS) {
            Set<String> ids = new HashSet<>();
            Pattern desc = Pattern.compile(
                    "progression\\.molta\\." + chapter + "\\.[a-z0-9_]+\\.desc");
            for (Map.Entry<String, JsonElement> entry : lang.entrySet()) {
                if (desc.matcher(entry.getKey()).matches() && entry.getValue().isJsonPrimitive()) {
                    collectIntroduced(entry.getValue().getAsString(), ids);
                }
            }
            result.put(chapter, ids);
        }
        return result;
    }

    /** Items introduced by one page: spotlight/item_grid/item specs plus recipe targets naming an item. */
    private static void collectIntroduced(String text, Set<String> into) {
        Matcher intro = INTRO_TOKEN.matcher(text);
        while (intro.find()) {
            String body = intro.group(2).strip();
            String first = body.isEmpty() ? "" : body.split("\\s+")[0];
            if (intro.group(1).equals("item")) {
                addItemSpec(into, first);
            } else {
                for (String part : first.split(",")) {
                    addItemSpec(into, part);
                }
            }
        }
        Matcher recipe = RECIPE_TOKEN.matcher(text);
        while (recipe.find()) {
            addItemSpec(into, recipe.group(2));
        }
    }

    private static void addItemSpec(Set<String> into, String spec) {
        if (spec == null) {
            return;
        }
        String id = spec.strip();
        int count = id.indexOf('*');
        if (count >= 0) {
            id = id.substring(0, count);
        }
        if (id.isEmpty() || id.startsWith("#")) {
            return;
        }
        into.add(id.startsWith("molta:") ? id.substring("molta:".length()) : id);
    }

    private static Entry entryOrNull(String id) {
        for (Entry entry : MoltaProgression.ENTRIES) {
            if (entry.id().equals(id)) {
                return entry;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------
    // Shared file helpers
    // ------------------------------------------------------------------

    private static Path guidePath(String relative) {
        Path source = modRoot().resolve("src/main/resources/data/molta/kuronami_guide").resolve(relative);
        if (Files.exists(source)) {
            return source;
        }
        return modRoot().resolve("src/generated/resources/data/molta/kuronami_guide").resolve(relative);
    }

    private static JsonObject langJson(String locale) throws IOException {
        return JsonParser.parseString(Files.readString(
                guidePath("lang/" + locale + ".json"), StandardCharsets.UTF_8)).getAsJsonObject();
    }

    private static Path generated(String relative) {
        return modRoot().resolve("src/generated/resources").resolve(relative);
    }

    private static Path generatedData(String relative) {
        Path path = generated(relative);
        if (Files.exists(path)) {
            return path;
        }
        int slash = relative.indexOf('/');
        if (slash >= 0) {
            String head = relative.substring(0, slash);
            String rest = relative.substring(slash + 1);
            if (!head.endsWith("s")) {
                Path plural = generated(head + "s/" + rest);
                if (Files.exists(plural)) {
                    return plural;
                }
            }
        }
        return path;
    }

    private static Path modRoot() {
        Path direct = Path.of("src", "generated", "resources");
        if (Files.isDirectory(direct)) {
            return Path.of(".");
        }
        return Path.of("mod-183-molta");
    }

    private static List<Path> recipeDirs(String relative) {
        return recipeDirs(relative, "fabric");
    }

    private static List<Path> recipeDirs(String relative, String loader) {
        List<Path> dirs = new ArrayList<>();
        Path common = generatedData(relative);
        if (Files.isDirectory(common)) {
            dirs.add(common);
        }
        for (Path base : List.of(
                Path.of("..", loader, "src", "generated", "resources"),
                Path.of(loader, "src", "generated", "resources"),
                Path.of("mc-1.20.1", loader, "src", "generated", "resources"))) {
            Path candidate = base.resolve(relative);
            if (Files.isDirectory(candidate)) {
                dirs.add(candidate);
                break;
            }
        }
        return dirs;
    }

    private static List<Recipe> recipes() throws IOException {
        List<Path> dirs = recipeDirs("data/molta/recipes", "fabric");
        return VersionedRecipeLoader.load(dirs.toArray(Path[]::new));
    }

    private static List<Recipe> forgeRecipes() throws IOException {
        List<Path> dirs = recipeDirs("data/molta/recipes", "forge");
        return VersionedRecipeLoader.loadForgeNormalized(dirs.toArray(Path[]::new));
    }

    private static List<Path> jsonFilesUnder(Path directory) throws IOException {
        if (!Files.isDirectory(directory)) {
            return List.of();
        }
        try (Stream<Path> stream = Files.walk(directory)) {
            return stream.filter(p -> p.toString().endsWith(".json")).sorted().toList();
        }
    }

    private static String readSource(String relative) throws IOException {
        Path direct = Path.of("src/main/java/com/kuronami/molta").resolve(relative);
        if (Files.exists(direct)) {
            return Files.readString(direct, StandardCharsets.UTF_8);
        }
        return Files.readString(Path.of("mod-183-molta/src/main/java/com/kuronami/molta").resolve(relative),
                StandardCharsets.UTF_8);
    }

    /** Item and block ids declared in the registry sources. */
    private static Set<String> registeredNames() throws IOException {
        Set<String> names = new HashSet<>();
        String items = readSource("registry/ModItems.java");
        Matcher itemNames = Pattern.compile(
                "(?:registerItem|plain|stacksOne)\\(\"([a-z0-9_]+)\"").matcher(items);
        while (itemNames.find()) {
            names.add(itemNames.group(1));
        }
        String blocks = readSource("registry/ModBlocks.java");
        Matcher blockNames = Pattern.compile(
                "(?:registerBlock|registerStorageBlock|registerMetalBlock)\\(\\s*\"([a-z0-9_]+)\"").matcher(blocks);
        while (blockNames.find()) {
            names.add(blockNames.group(1));
        }
        String fluids = readSource("registry/ModFluids.java");
        Matcher distilledList = Pattern.compile("DISTILLED\\s*=\\s*List\\.of\\(([^)]+)\\)", Pattern.DOTALL)
                .matcher(fluids);
        if (distilledList.find()) {
            Matcher entry = Pattern.compile("\"([a-z0-9_]+)\"").matcher(distilledList.group(1));
            while (entry.find()) {
                names.add(entry.group(1) + "_bucket");
            }
        }
        return names;
    }

    /** Internal multi-cell proxy items: never shown in the creative tab. */
    private static final Set<String> INTERNAL_ITEMS = Set.of(
            "machine_part", "blast_door_part", "hp_boiler_part");

    /**
     * Every single player-facing item registered in ModItems (loop-registered
     * compat buckets are not single items and are left out), for the reverse
     * check that the tab's progression source covers all of them.
     */
    private static Set<String> playerFacingItemNames() throws IOException {
        String items = readSource("registry/ModItems.java");
        Set<String> names = new HashSet<>();
        Matcher direct = Pattern.compile("(?:registerItem|plain|stacksOne)\\(\\s*\"([a-z0-9_]+)\"\\s*[,)]")
                .matcher(items);
        while (direct.find()) {
            names.add(direct.group(1));
        }
        Map<String, String> blockNames = new HashMap<>();
        Matcher block = Pattern.compile(
                "([A-Z][A-Z0-9_]+)\\s*=\\s*(?:[A-Za-z_]+\\.)?register(?:Block|StorageBlock|MetalBlock)\\(\\s*\"([a-z0-9_]+)\"",
                Pattern.DOTALL).matcher(readSource("registry/ModBlocks.java"));
        while (block.find()) {
            blockNames.put(block.group(1), block.group(2));
        }
        Matcher blockItem = Pattern.compile("ITEMS\\.registerSimpleBlockItem\\(ModBlocks\\.([A-Z0-9_]+)\\)")
                .matcher(items);
        while (blockItem.find()) {
            String name = blockNames.get(blockItem.group(1));
            if (name != null) {
                names.add(name);
            }
        }
        names.removeAll(INTERNAL_ITEMS);
        return names;
    }

    private static Set<String> sceneNames() throws IOException {
        Set<String> names = new HashSet<>();
        Path scenes = guidePath("scenes");
        if (Files.isDirectory(scenes)) {
            try (Stream<Path> stream = Files.list(scenes)) {
                stream.map(p -> p.getFileName().toString())
                        .filter(n -> n.endsWith(".json"))
                        .forEach(n -> names.add(n.substring(0, n.length() - 5)));
            }
        }
        return names;
    }

    /** Entity ids declared in ModEntities (guide entity views reference these). */
    private static Set<String> entityNames() throws IOException {
        Set<String> names = new HashSet<>();
        Matcher matcher = Pattern.compile("ENTITY_TYPES\\.register\\(\"([a-z0-9_]+)\"")
                .matcher(readSource("registry/ModEntities.java"));
        while (matcher.find()) {
            names.add(matcher.group(1));
        }
        return names;
    }

    private static Set<String> recipeIds() throws IOException {
        Set<String> ids = new HashSet<>();
        for (Path recipeDir : recipeDirs("data/molta/recipes")) {
            for (Path json : jsonFilesUnder(recipeDir)) {
                String name = json.getFileName().toString();
                ids.add(name.substring(0, name.length() - 5));
            }
        }
        return ids;
    }

    private static List<Path> guideJsonFiles() throws IOException {
        return jsonFilesUnder(guidePath(""));
    }
}
