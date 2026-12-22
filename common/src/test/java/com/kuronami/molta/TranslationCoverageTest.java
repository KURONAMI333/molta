package com.kuronami.molta;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every fluid type, block, item and entity registered by Molta must have a
 * non-blank translation in the generated {@code en_us.json} and
 * {@code ja_jp.json}. The unit-test classpath has no Minecraft classes, so the
 * registered ids are read from the registry sources instead of loaded.
 *
 * <p>Block items (simple block items and GeoLib machine block items) use their
 * block's {@code block.molta.<id>} key; all other items use
 * {@code item.molta.<id>}. Loop-registered molten buckets, distilled buckets,
 * molten blocks and distilled blocks are expanded from the metal and distilled
 * fluid lists. Run {@code runData} after changing registrations so the generated
 * language files catch up before this test is used.
 */
class TranslationCoverageTest {

    private static final String MOD_ID = "molta";

    private static final Pattern BLOCK_ID = Pattern.compile(
            "(?:BLOCKS\\.)?register(?:Block|MetalBlock|StorageBlock)\\(\\s*\"([a-z0-9_]+)\"\\s*,",
            Pattern.DOTALL);

    private static final Pattern BLOCK_CONSTANT = Pattern.compile(
            "([A-Z][A-Z0-9_]+)\\s*=\\s*(?:BLOCKS\\.)?register(?:Block|MetalBlock|StorageBlock)\\(\\s*\"([a-z0-9_]+)\"",
            Pattern.DOTALL);

    private static final Pattern SIMPLE_BLOCK_ITEM = Pattern.compile(
            "ITEMS\\.registerSimpleBlockItem\\(ModBlocks\\.([A-Z0-9_]+)\\)");

    private static final Pattern ITEM_ID = Pattern.compile(
            "registerItem\\(\\s*\"([a-z0-9_]+)\"\\s*,", Pattern.DOTALL);

    private static final Pattern HELPER_ITEM_ID = Pattern.compile(
            "(?:plain|stacksOne)\\(\\s*\"([a-z0-9_]+)\"\\s*\\)");

    private static final Pattern FLUID_TYPE_ID = Pattern.compile(
            "(?:FLUID_TYPES\\.register|define)\\(\\s*\"([a-z0-9_]+)\"\\s*,", Pattern.DOTALL);

    private static final Pattern DISTILLED_FLUID_TYPE_ID = Pattern.compile(
            "(?:registerDistilledType|defineDistilled)\\(\\s*\"([a-z0-9_]+)\"\\s*,");

    private static final Pattern METAL_FLUID_TYPE_ID = Pattern.compile(
            "(?:registerMetalType|defineMolten)\\(\\s*\"([a-z0-9_]+)\"\\s*,");

    private static final Pattern ENTITY_ID = Pattern.compile(
            "ENTITY_TYPES\\.register\\(\\s*\"([a-z0-9_]+)\"\\s*,", Pattern.DOTALL);

    @Test
    void everyRegisteredFluidBlockItemAndEntityHasEnAndJaTranslation() throws IOException {
        List<String> metals = listOf("registry/ModBlocks.java", "NATIVE_METALS");
        metals.addAll(listOf("registry/ModBlocks.java", "COMPAT_METALS"));
        List<String> distilled = listOf("registry/ModFluids.java", "DISTILLED");

        // Guard the parsers: an empty or truncated source scan must not pass silently.
        assertTrue(metals.containsAll(List.of("iron", "tantalum", "moltanium", "steel")),
                "ModBlocks metal lists were not parsed: " + metals);
        assertTrue(distilled.containsAll(List.of("catalyst_oil", "growth_mist", "healing_mist")),
                "ModFluids DISTILLED list was not parsed: " + distilled);

        Set<String> blocks = new TreeSet<>(findAll(
                readSource("registry/ModBlocks.java"), BLOCK_ID, 1));
        for (String metal : metals) {
            blocks.add("molten_" + metal + "_block");
        }
        for (String fluid : distilled) {
            blocks.add(fluid + "_block");
        }

        Map<String, String> blockIdByConstant = new LinkedHashMap<>();
        Matcher blockConstant = BLOCK_CONSTANT.matcher(readSource("registry/ModBlocks.java"));
        while (blockConstant.find()) {
            blockIdByConstant.put(blockConstant.group(1), blockConstant.group(2));
        }

        Set<String> items = new TreeSet<>(findAll(
                readSource("registry/ModItems.java"), ITEM_ID, 1));
        items.addAll(findAll(readSource("registry/ModItems.java"), HELPER_ITEM_ID, 1));
        for (String metal : metals) {
            items.add("molten_" + metal + "_bucket");
        }
        for (String fluid : distilled) {
            items.add(fluid + "_bucket");
        }

        Set<String> fluidTypes = new TreeSet<>(findAll(
                readSource("registry/ModFluids.java"), FLUID_TYPE_ID, 1));
        fluidTypes.addAll(findAll(readSource("registry/ModFluids.java"), DISTILLED_FLUID_TYPE_ID, 1));
        for (String metal : findAll(readSource("registry/ModFluids.java"), METAL_FLUID_TYPE_ID, 1)) {
            fluidTypes.add("molten_" + metal);
        }
        Set<String> entities = new TreeSet<>(findAll(
                readSource("registry/ModEntities.java"), ENTITY_ID, 1));

        assertTrue(fluidTypes.containsAll(List.of("steam", "superheated_steam", "molten_tantalum",
                        "molten_palladium", "molten_moltanium")),
                "ModFluids types were not parsed: " + fluidTypes);
        assertFalse(blocks.isEmpty(), "No blocks parsed from ModBlocks");
        assertTrue(items.contains("sawdust_briquette"), "ModItems items were not parsed: " + items);
        assertTrue(entities.containsAll(List.of("steam_buggy", "steam_automaton")),
                "ModEntities entities were not parsed: " + entities);

        Set<String> expectedKeys = new LinkedHashSet<>();
        for (String fluid : fluidTypes) {
            expectedKeys.add("fluid." + MOD_ID + "." + fluid);
        }
        for (String block : blocks) {
            expectedKeys.add("block." + MOD_ID + "." + block);
        }
        for (String entity : entities) {
            expectedKeys.add("entity." + MOD_ID + "." + entity);
        }
        for (String item : items) {
            // Block items use the block's translation key; plain items use item.<modid>.<id>.
            expectedKeys.add((blocks.contains(item) ? "block." : "item.") + MOD_ID + "." + item);
        }
        List<String> unmappedBlockItems = new ArrayList<>();
        for (String constant : findAll(readSource("registry/ModItems.java"), SIMPLE_BLOCK_ITEM, 1)) {
            String blockId = blockIdByConstant.get(constant);
            if (blockId == null) {
                unmappedBlockItems.add(constant);
            } else {
                expectedKeys.add("block." + MOD_ID + "." + blockId);
            }
        }
        assertTrue(unmappedBlockItems.isEmpty(),
                "Simple block items referencing unknown ModBlocks constants: " + unmappedBlockItems);

        List<String> missing = new ArrayList<>();
        for (String locale : List.of("en_us", "ja_jp")) {
            JsonObject lang = lang(locale);
            for (String key : expectedKeys) {
                if (!hasText(lang, key)) {
                    missing.add(locale + ": " + key);
                }
            }
        }
        assertTrue(missing.isEmpty(),
                "Registered objects missing a non-blank en_us/ja_jp translation: " + missing);
    }

    private static boolean hasText(JsonObject lang, String key) {
        return lang.has(key) && lang.get(key).isJsonPrimitive()
                && !lang.get(key).getAsString().isBlank();
    }

    private static Set<String> findAll(String source, Pattern pattern, int group) {
        Matcher matcher = pattern.matcher(source);
        Set<String> found = new LinkedHashSet<>();
        while (matcher.find()) {
            found.add(matcher.group(group));
        }
        return found;
    }

    private static List<String> listOf(String relativeSource, String constantName) throws IOException {
        String source = readSource(relativeSource);
        Pattern pattern = Pattern.compile(
                constantName + "\\s*=\\s*(?:java\\.util\\.)?List\\.of\\((.*?)\\);",
                Pattern.DOTALL);
        Matcher matcher = pattern.matcher(source);
        List<String> values = new ArrayList<>();
        if (!matcher.find()) {
            return values;
        }
        Matcher entry = Pattern.compile("\"([a-z0-9_]+)\"").matcher(matcher.group(1));
        while (entry.find()) {
            values.add(entry.group(1));
        }
        return values;
    }

    private static JsonObject lang(String locale) throws IOException {
        Path generated = modRoot().resolve("src/generated/resources/assets/" + MOD_ID + "/lang/"
                + locale + ".json");
        Path main = modRoot().resolve("src/main/resources/assets/" + MOD_ID + "/lang/" + locale + ".json");
        Path file = Files.exists(generated) ? generated : main;
        return JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    private static String readSource(String relative) throws IOException {
        return Files.readString(modRoot().resolve("src/main/java/com/kuronami/molta").resolve(relative),
                StandardCharsets.UTF_8);
    }

    private static Path modRoot() {
        if (Files.isDirectory(Path.of("src", "main", "resources"))) {
            return Path.of(".");
        }
        return Path.of("mod-183-molta");
    }
}
