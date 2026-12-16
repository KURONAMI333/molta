package com.kuronami.molta.gametest;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.kuronami.guide.server.ProgressData;
import com.kuronami.molta.Molta;
import com.kuronami.molta.logic.MagmaCoreSolver;
import com.kuronami.molta.registry.ModItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Verifies that Kuronami's Guide is loaded as Molta's required dependency and
 * that Molta's guide data validates cleanly (chapters present, no errors or
 * warnings). Also verifies every 3D guide scene exists as a resource, parses
 * as JSON, and only references registered blocks with valid block-state
 * property names and values.
 */
@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaKuronamiGuideGameTests {

    private static final List<String> SCENE_NAMES = List.of(
            "cast_iron_tank",
            "dwarven_workshop",
            "high_pressure_boiler",
            "magma_core",
            "open_magma_core",
            "molten_foundry_waterfall",
            "pressure_drum_loop",
            "condenser_closed_loop",
            "automaton_stoker");

    private static final Map<String, List<String>> REQUIRED_SCENE_BLOCKS = Map.ofEntries(
            Map.entry("molten_foundry_waterfall", List.of(
                    "molta:cast_iron_tank",
                    "molta:molten_trough",
                    "molta:molten_spout")),
            Map.entry("pressure_drum_loop", List.of(
                    "molta:steam_boiler",
                    "molta:cast_iron_fluid_pipe",
                    "molta:pressure_drum",
                    "molta:safety_relief_valve",
                    "molta:pressure_regulator",
                    "molta:pressure_gauge")),
            Map.entry("condenser_closed_loop", List.of(
                    "molta:steam_boiler",
                    "molta:steam_furnace",
                    "molta:steam_condenser",
                    "minecraft:packed_ice")),
            Map.entry("automaton_stoker", List.of(
                    "minecraft:chest",
                    "molta:steam_boiler",
                    "molta:steam_charging_stand",
                    "molta:copper_bellows")),
            Map.entry("open_magma_core", List.of(
                    "molta:forged_pillar",
                    "molta:blacksteel_casing",
                    "molta:magma_core_controller",
                    "molta:magma_core_forge_port",
                    "molta:core_rod")));

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void kuronamiGuideDataIsValid(GameTestHelper helper) {
        helper.assertTrue(ModList.get().isLoaded("kuronami_guide"),
                "Kuronami's Guide (kuronami_guide) must be loaded");
        ProgressData.refreshAchievability(helper.getLevel().getServer());
        String problems = ProgressData.problems().stream()
                .map(p -> p.format())
                .collect(Collectors.joining("\n"));
        helper.assertTrue(ProgressData.chapterCount() >= 5,
                "expected at least the 5 Molta chapters, got " + ProgressData.chapterCount()
                        + "; problems: " + problems);
        helper.assertTrue(ProgressData.errorCount() == 0,
                "Kuronami's Guide reported errors: " + problems);
        helper.assertTrue(ProgressData.warningCount() == 0,
                "Kuronami's Guide reported warnings: " + problems);
        helper.assertTrue(ModItems.ENGINEERS_MANUAL.isBound()
                        && BuiltInRegistries.ITEM.containsKey(
                                ResourceLocation.fromNamespaceAndPath(Molta.MODID, "engineers_manual")),
                "Engineer's Manual item (molta:engineers_manual) must be registered");
        JsonObject book = readGuideJson(helper, "books/molta.json");
        helper.assertTrue(book != null && book.has("preset")
                        && "guidebook".equals(book.get("preset").getAsString()),
                "books/molta.json must declare preset \"guidebook\"");
        JsonObject features = book != null ? book.getAsJsonObject("features") : null;
        helper.assertTrue(features != null, "books/molta.json has no features object");
        if (features != null) {
            helper.assertTrue(features.get("recipe_embeds").getAsBoolean(),
                    "books/molta.json features.recipe_embeds must be true (key recipes are embedded in guide pages)");
            helper.assertTrue(!features.get("unread_marks").getAsBoolean(),
                    "books/molta.json features.unread_marks must be false");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void kuronamiGuideScenesAreValid(GameTestHelper helper) {
        var resourceManager = helper.getLevel().getServer().getResourceManager();
        for (String sceneName : SCENE_NAMES) {
            ResourceLocation sceneId = ResourceLocation.fromNamespaceAndPath(
                    Molta.MODID, "kuronami_guide/scenes/" + sceneName + ".json");
            var resource = resourceManager.getResource(sceneId);
            helper.assertTrue(resource.isPresent(),
                    "missing Kuronami's Guide scene resource: " + sceneId);
            String json;
            try (InputStream input = resource.get().open()) {
                json = new String(input.readAllBytes(), StandardCharsets.UTF_8);
            } catch (IOException e) {
                helper.assertTrue(false, "failed to read scene " + sceneId + ": " + e);
                continue;
            }
            JsonObject root;
            try {
                root = JsonParser.parseString(json).getAsJsonObject();
            } catch (RuntimeException e) {
                helper.assertTrue(false, "scene " + sceneId + " is not valid JSON: " + e.getMessage());
                continue;
            }
            JsonArray blocks = root.getAsJsonArray("blocks");
            helper.assertTrue(blocks != null && blocks.size() > 0,
                    "scene " + sceneId + " has no non-empty blocks array");
            if (blocks == null) {
                continue;
            }
            Set<String> seenBlockIds = new HashSet<>();
            for (JsonElement element : blocks) {
                JsonElement stateElement = element.getAsJsonObject().get("state");
                helper.assertTrue(stateElement != null && stateElement.isJsonPrimitive(),
                        "scene " + sceneName + " has a block entry without a state: " + element);
                if (stateElement == null) {
                    continue;
                }
                String state = stateElement.getAsString();
                int bracket = state.indexOf('[');
                String blockIdString = bracket >= 0 ? state.substring(0, bracket) : state;
                ResourceLocation blockId = ResourceLocation.tryParse(blockIdString);
                helper.assertTrue(blockId != null,
                        "scene " + sceneName + " has an unparsable block id in state: " + state);
                if (blockId == null) {
                    continue;
                }
                seenBlockIds.add(blockId.toString());
                helper.assertTrue(BuiltInRegistries.BLOCK.containsKey(blockId),
                        "scene " + sceneName + " references unregistered block "
                                + blockIdString + " in state: " + state);
                if (!BuiltInRegistries.BLOCK.containsKey(blockId)) {
                    continue;
                }
                Block block = BuiltInRegistries.BLOCK.get(blockId);
                assertStatePropertiesValid(helper, sceneName, state, blockIdString, block);
            }
            for (String required : REQUIRED_SCENE_BLOCKS.getOrDefault(sceneName, List.of())) {
                helper.assertTrue(seenBlockIds.contains(required),
                        "scene " + sceneName + " must contain block " + required
                                + " (found " + seenBlockIds + ")");
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void openMagmaCoreSceneSolvesAsOpenTower(GameTestHelper helper) {
        JsonObject scene = readGuideJson(helper, "scenes/open_magma_core.json");
        if (scene == null) {
            return;
        }
        int size = scene.get("size").getAsInt();
        helper.assertValueEqual(size, 5, "open_magma_core scene size");
        String[] blocks = new String[size * size * size];
        java.util.Arrays.fill(blocks, MagmaCoreSolver.ID_AIR);
        for (JsonElement element : scene.getAsJsonArray("blocks")) {
            JsonObject entry = element.getAsJsonObject();
            String state = entry.get("state").getAsString();
            int bracket = state.indexOf('[');
            String blockId = bracket >= 0 ? state.substring(0, bracket) : state;
            if (entry.has("pos")) {
                JsonArray pos = entry.getAsJsonArray("pos");
                setSceneBlock(blocks, size, pos.get(0).getAsInt(), pos.get(1).getAsInt(),
                        pos.get(2).getAsInt(), blockId);
                continue;
            }
            JsonArray from = entry.getAsJsonArray("from");
            JsonArray to = entry.getAsJsonArray("to");
            for (int y = from.get(1).getAsInt(); y <= to.get(1).getAsInt(); y++) {
                for (int z = from.get(2).getAsInt(); z <= to.get(2).getAsInt(); z++) {
                    for (int x = from.get(0).getAsInt(); x <= to.get(0).getAsInt(); x++) {
                        setSceneBlock(blocks, size, x, y, z, blockId);
                    }
                }
            }
        }
        MagmaCoreSolver.BlockView view = (x, y, z) -> blocks[(y * size + z) * size + x];
        MagmaCoreSolver.Result result = MagmaCoreSolver.validateShell(view, size, size, size);
        helper.assertTrue(result.valid(), "open_magma_core scene must form a valid shell: "
                + result.error() + " at " + result.ex() + "," + result.ey() + "," + result.ez());
        helper.assertTrue(result.openTower(), "open_magma_core scene must be an open tower");
        helper.succeed();
    }

    private static void setSceneBlock(String[] blocks, int size, int x, int y, int z, String blockId) {
        if (x < 0 || y < 0 || z < 0 || x >= size || y >= size || z >= size) {
            return;
        }
        blocks[(y * size + z) * size + x] = blockId;
    }

    private static JsonObject readGuideJson(GameTestHelper helper, String relative) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(
                Molta.MODID, "kuronami_guide/" + relative);
        var resource = helper.getLevel().getServer().getResourceManager().getResource(id);
        helper.assertTrue(resource.isPresent(), "missing Kuronami's Guide resource: " + id);
        if (resource.isEmpty()) {
            return null;
        }
        try (InputStream input = resource.get().open()) {
            return JsonParser.parseString(new String(input.readAllBytes(), StandardCharsets.UTF_8))
                    .getAsJsonObject();
        } catch (IOException | RuntimeException e) {
            helper.assertTrue(false, "failed to parse " + id + ": " + e.getMessage());
            return null;
        }
    }

    private static void assertStatePropertiesValid(GameTestHelper helper, String sceneName,
                                                   String state, String blockIdString, Block block) {
        int bracket = state.indexOf('[');
        if (bracket < 0 || !state.endsWith("]")) {
            return;
        }
        String inside = state.substring(bracket + 1, state.length() - 1).trim();
        if (inside.isEmpty()) {
            return;
        }
        Map<String, Set<String>> possibleValues = new HashMap<>();
        for (Property<?> property : block.getStateDefinition().getProperties()) {
            possibleValues.put(property.getName(), possibleValueNames(property));
        }
        for (String pair : inside.split(",")) {
            String[] nameAndValue = pair.split("=", 2);
            helper.assertTrue(nameAndValue.length == 2,
                    "scene " + sceneName + " has a malformed property in state: " + state);
            if (nameAndValue.length != 2) {
                continue;
            }
            String name = nameAndValue[0].trim();
            String value = nameAndValue[1].trim();
            Set<String> values = possibleValues.get(name);
            helper.assertTrue(values != null,
                    "scene " + sceneName + " state " + state + " uses property '" + name
                            + "' which block " + blockIdString + " does not have");
            if (values != null) {
                helper.assertTrue(values.contains(value),
                        "scene " + sceneName + " state " + state + " sets property '" + name
                                + "' to '" + value + "' which is not a possible value " + values);
            }
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Set<String> possibleValueNames(Property<?> property) {
        Set<String> names = new HashSet<>();
        for (Object value : property.getPossibleValues()) {
            names.add(((Property) property).getName((Comparable) value));
        }
        return names;
    }
}
