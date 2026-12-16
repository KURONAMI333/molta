package com.kuronami.molta.progression;

import com.kuronami.molta.logic.RecipeDagValidator;
import com.kuronami.molta.logic.RecipeDagValidator.Recipe;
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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The four progression invariants, audited against the generated recipe data
 * with the independent yardstick in {@link ProgressionAuditPolicy}.
 */
class ProgressionInvariantsTest {

    private static final Map<String, Integer> TIER_ENTRY_MAX_INPUT_ERA = Map.of(
            "subterranean_bore", 2,
            "bronze_cinder_drill", 2,
            "high_pressure_boiler_controller", 2,
            "high_pressure_boiler_vent", 2,
            "distillation_alembic", 2,
            "quenching_bath", 2);

    // ------------------------------------------------------------------
    // 1. Tier non-inversion
    // ------------------------------------------------------------------

    @Test
    void eraNonInversion() throws IOException {
        List<String> violations = new ArrayList<>();
        for (Recipe recipe : recipes()) {
            int era = outputEra(recipe);
            if (era < 1 || era > 4) {
                continue;
            }
            for (String input : recipe.inputs()) {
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
    // 2. Single source: tab and guide integrity
    // ------------------------------------------------------------------

    @Test
    void singleSourceTabAndGuideIntegrity() throws IOException {
        Set<String> registered = registeredNames();
        Set<String> ids = new LinkedHashSet<>();
        int lastRank = -1;
        for (Entry entry : MoltaProgression.ENTRIES) {
            assertTrue(ids.add(entry.id()), "duplicate progression entry: " + entry.id());
            assertTrue(registered.contains(entry.id()),
                    "progression entry is not a registered item or block: " + entry.id());
            assertTrue(entry.era().rank() >= lastRank,
                    "progression order is not monotone at " + entry.id() + " (" + entry.era() + ")");
            lastRank = entry.era().rank();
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
        List<String> violations = new ArrayList<>();
        for (Recipe recipe : recipes()) {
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
        assertTrue(violations.isEmpty(), "molten value inflation (9x reversal or worse): " + violations);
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
        Path vanillaRecipes = generated("data/minecraft/recipe");
        assertTrue(!Files.isDirectory(vanillaRecipes) || jsonFilesUnder(vanillaRecipes).isEmpty(),
                "recipes leaked into the minecraft namespace: " + jsonFilesUnder(vanillaRecipes));

        List<Recipe> recipes = recipes();
        Map<String, List<String>> tags = tagMembers();
        Set<String> reached = RecipeDagValidator.reachableItems(
                recipes, ProgressionAuditPolicy.OVERWORLD_BASE_RESOURCES, tags);

        // 1. The Lv 2 doorway opens without any rare metal.
        assertTrue(reached.contains("molta:subterranean_bore"), "subterranean bore not reachable from overworld resources");
        assertTrue(reached.contains("molta:bronze_cinder_drill"), "bronze-cinder drill not reachable from overworld resources");

        // 2. Bedrock-band rare metal drops unlock only after the bore exists.
        Set<String> withBedrock = new TreeSet<>(reached);
        withBedrock.addAll(ProgressionAuditPolicy.BORE_BEDROCK_DROPS);
        reached = RecipeDagValidator.reachableItems(recipes, withBedrock, tags);

        // 3. Lv 3 chain.
        for (String target : List.of("molta:tantalum_ingot", "molta:palladium_ingot",
                "molta:geothermal_fuel", "molta:magma_core_controller")) {
            assertTrue(reached.contains(target), "unreachable without the nether: " + target);
        }

        // 4. Lv 4 chain.
        for (String target : List.of("molta:moltanium_ingot", "molta:anchor_core",
                "molta:subterranean_relay", "molta:great_forge_press", "molta:parallel_chamber",
                "molta:moltanium_drill", "molta:overpressure_chestplate")) {
            assertTrue(reached.contains(target), "unreachable without the nether: " + target);
        }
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
            members.put("c:molten_" + metal, List.of("molta:molten_" + metal));
        }
        return members;
    }

    // ------------------------------------------------------------------
    // Shared file helpers
    // ------------------------------------------------------------------

    private static Path generated(String relative) {
        return modRoot().resolve("src/generated/resources").resolve(relative);
    }

    private static Path modRoot() {
        Path direct = Path.of("src", "generated", "resources");
        if (Files.isDirectory(direct)) {
            return Path.of(".");
        }
        return Path.of("mod-183-molta");
    }

    private static List<Recipe> recipes() throws IOException {
        return RecipeDagValidator.load(generated("data/molta/recipe"));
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
        return names;
    }

    private static Set<String> sceneNames() throws IOException {
        Set<String> names = new HashSet<>();
        Path scenes = modRoot().resolve("src/main/resources/data/molta/kuronami_guide/scenes");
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
        for (Path json : jsonFilesUnder(generated("data/molta/recipe"))) {
            String name = json.getFileName().toString();
            ids.add(name.substring(0, name.length() - 5));
        }
        return ids;
    }

    private static List<Path> guideJsonFiles() throws IOException {
        return jsonFilesUnder(modRoot().resolve("src/main/resources/data/molta/kuronami_guide"));
    }
}
