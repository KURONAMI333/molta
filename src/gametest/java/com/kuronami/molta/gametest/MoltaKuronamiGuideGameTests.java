package com.kuronami.molta.gametest;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.kuronami.guide.scene.SceneSpec;
import com.kuronami.guide.server.ProgressData;
import com.kuronami.molta.Molta;
import com.kuronami.molta.logic.HighPressureBoilerLogic;
import com.kuronami.molta.logic.TankMultiblockLogic;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.block.MagmaCoreControllerBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Verifies that Kuronami's Guide is loaded as Molta's required dependency and
 * that Molta's guide data validates cleanly: exactly the five era/building
 * chapters, no errors or warnings. Every 3D scene must exist, parse through
 * the guide's own {@link SceneSpec}, and reference only registered blocks with
 * valid block-state properties. Functional scenes must stand on a neutral
 * vanilla floor, the high-pressure boiler scene must pass the real
 * {@link HighPressureBoilerLogic} solver in a live world, and the magma core
 * scene must keep the monument's 3x3x3 footprint clear.
 */
@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaKuronamiGuideGameTests {

    private static final List<String> SCENE_NAMES = List.of(
            "cast_iron_tank",
            "dwarven_workshop",
            "high_pressure_boiler",
            "large_bronze_tank",
            "magma_core",
            "molten_foundry_waterfall",
            "pressure_drum_loop",
            "steam_starter_loop",
            "subterranean_bore");

    /** The one scene allowed to use Molta's own decorative blocks as its floor. */
    private static final String BUILDING_SCENE = "dwarven_workshop";

    /** Vanilla blocks a functional scene may use as its floor. */
    private static final Set<String> NEUTRAL_FLOOR = Set.of(
            "minecraft:smooth_stone",
            "minecraft:andesite",
            "minecraft:stone",
            "minecraft:stone_bricks",
            "minecraft:polished_andesite",
            "minecraft:cobbled_deepslate",
            "minecraft:deepslate_tiles",
            "minecraft:bedrock");

    private static final List<String> GUIDE_CHAPTERS = List.of(
            "tier1_steam", "tier2_alloy", "tier3_rare_metal", "tier4_core", "building");

    private static final Map<String, List<String>> REQUIRED_SCENE_BLOCKS = Map.ofEntries(
            Map.entry("steam_starter_loop", List.of(
                    "molta:water_intake",
                    "molta:steam_boiler",
                    "molta:steam_crusher")),
            Map.entry("cast_iron_tank", List.of(
                    "molta:cast_iron_tank",
                    "molta:cast_iron_fluid_pipe",
                    "molta:copper_valve")),
            Map.entry("molten_foundry_waterfall", List.of(
                    "molta:crucible_melter",
                    "molta:molten_trough",
                    "molta:molten_spout",
                    "molta:casting_stamper")),
            Map.entry("pressure_drum_loop", List.of(
                    "molta:steam_boiler",
                    "molta:cast_iron_fluid_pipe",
                    "molta:pressure_drum",
                    "molta:safety_relief_valve",
                    "molta:pressure_regulator",
                    "molta:pressure_gauge")),
            Map.entry("high_pressure_boiler", List.of(
                    "molta:bronze_casing",
                    "molta:lead_block",
                    "molta:high_pressure_boiler_controller",
                    "molta:high_pressure_boiler_vent")),
            Map.entry("large_bronze_tank", List.of(
                    "molta:large_bronze_tank",
                    "molta:bronze_fluid_pipe",
                    "molta:pressure_gauge")),
            Map.entry("magma_core", List.of(
                    "molta:magma_core_controller",
                    "molta:cinder_gold_fluid_pipe",
                    "molta:bronze_fluid_pipe",
                    "molta:cast_iron_fluid_pipe")),
            Map.entry("subterranean_bore", List.of(
                    "minecraft:bedrock",
                    "molta:subterranean_bore",
                    "molta:cinder_gold_fluid_pipe")),
            Map.entry("dwarven_workshop", List.of(
                    "molta:grand_smokestack",
                    "molta:forged_pillar",
                    "molta:gilded_forge_tiles")));

    private static final Pattern FACING = Pattern.compile("facing=([a-z]+)");

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void kuronamiGuideDataIsValid(GameTestHelper helper) {
        helper.assertTrue(ModList.get().isLoaded("kuronami_guide"),
                "Kuronami's Guide (kuronami_guide) must be loaded");
        ProgressData.refreshAchievability(helper.getLevel().getServer());
        String problems = ProgressData.problems().stream()
                .map(p -> p.format())
                .collect(Collectors.joining("\n"));
        helper.assertTrue(ProgressData.chapterCount() == 5,
                "expected exactly the 5 Molta chapters, got " + ProgressData.chapterCount()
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
        helper.assertTrue(book != null && book.has("theme")
                        && "forge".equals(book.get("theme").getAsString()),
                "books/molta.json must keep theme \"forge\"");
        JsonObject backdrop = book != null && book.has("backdrop") ? book.getAsJsonObject("backdrop") : null;
        helper.assertTrue(backdrop != null && backdrop.has("blur")
                        && !backdrop.get("blur").getAsBoolean(),
                "books/molta.json backdrop.blur must be false");
        JsonObject features = book != null ? book.getAsJsonObject("features") : null;
        helper.assertTrue(features != null, "books/molta.json has no features object");
        if (features != null) {
            helper.assertTrue(features.has("index_layout")
                            && "book_tree".equals(features.get("index_layout").getAsString()),
                    "books/molta.json features.index_layout must be \"book_tree\"");
            helper.assertTrue(features.has("page_layout")
                            && "spread".equals(features.get("page_layout").getAsString()),
                    "books/molta.json features.page_layout must be \"spread\"");
            helper.assertTrue(features.get("recipe_embeds").getAsBoolean(),
                    "books/molta.json features.recipe_embeds must be true (key recipes are embedded in guide pages)");
            helper.assertTrue(!features.get("unread_marks").getAsBoolean(),
                    "books/molta.json features.unread_marks must be false");
        }
        if (book != null && book.has("chapters")) {
            List<String> chapters = new ArrayList<>();
            for (JsonElement chapter : book.getAsJsonArray("chapters")) {
                chapters.add(chapter.getAsString());
            }
            helper.assertTrue(GUIDE_CHAPTERS.equals(chapters),
                    "books/molta.json must list exactly " + GUIDE_CHAPTERS + ", got " + chapters);
        } else {
            helper.assertTrue(false, "books/molta.json has no chapters array");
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
            if (resource.isEmpty()) {
                continue;
            }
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
            SceneSpec.Result parsed = SceneSpec.parse(json);
            helper.assertTrue(parsed.ok(),
                    "scene " + sceneName + " does not parse through SceneSpec: " + parsed.errors());

            Map<Vec3i, String> blocks = sceneBlocks(root);
            helper.assertTrue(!blocks.isEmpty(), "scene " + sceneId + " has no non-empty blocks array");
            Set<String> seenBlockIds = new LinkedHashSet<>();
            for (Map.Entry<Vec3i, String> entry : blocks.entrySet()) {
                String state = entry.getValue();
                String blockIdString = blockId(state);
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
    public static void functionalSceneFloorsAreNeutral(GameTestHelper helper) {
        for (String sceneName : SCENE_NAMES) {
            if (sceneName.equals(BUILDING_SCENE)) {
                continue;
            }
            JsonObject scene = readGuideJson(helper, "scenes/" + sceneName + ".json");
            if (scene == null) {
                continue;
            }
            Map<Vec3i, String> blocks = sceneBlocks(scene);
            int minY = Integer.MAX_VALUE;
            for (Vec3i pos : blocks.keySet()) {
                minY = Math.min(minY, pos.getY());
            }
            helper.assertTrue(minY != Integer.MAX_VALUE && minY >= 0,
                    "scene " + sceneName + " has no blocks");
            if (minY == Integer.MAX_VALUE) {
                continue;
            }
            int floorCells = 0;
            List<String> offenders = new ArrayList<>();
            for (Map.Entry<Vec3i, String> entry : blocks.entrySet()) {
                if (entry.getKey().getY() != minY) {
                    continue;
                }
                floorCells++;
                String id = blockId(entry.getValue());
                if (!NEUTRAL_FLOOR.contains(id)) {
                    offenders.add(id);
                }
            }
            helper.assertTrue(offenders.isEmpty(),
                    "functional scene " + sceneName + " must stand on a neutral vanilla floor ("
                            + NEUTRAL_FLOOR + "), found " + offenders);
            helper.assertTrue(floorCells >= 9,
                    "functional scene " + sceneName + " needs a floor of at least 3x3, found "
                            + floorCells + " cells");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void highPressureBoilerSceneSolvesInWorld(GameTestHelper helper) {
        JsonObject scene = readGuideJson(helper, "scenes/high_pressure_boiler.json");
        if (scene == null) {
            return;
        }
        Map<Vec3i, String> blocks = sceneBlocks(scene);
        BlockPos origin = new BlockPos(1, 1, 1);
        for (Map.Entry<Vec3i, String> entry : blocks.entrySet()) {
            String id = blockId(entry.getValue());
            if (id.equals("minecraft:air")) {
                continue;
            }
            Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
            helper.setBlock(origin.offset(entry.getKey()), block.defaultBlockState());
        }
        // The scene stands at y >= 1 over its floor, so the shell's min corner is one up and one in.
        BlockPos shell = origin.offset(1, 1, 1);
        HighPressureBoilerLogic.BlockView view = (x, y, z) -> String.valueOf(BuiltInRegistries.BLOCK.getKey(
                helper.getBlockState(shell.offset(x, y, z)).getBlock()));
        HighPressureBoilerLogic.StatusResult result =
                HighPressureBoilerLogic.validateWithStatus(view, 3);
        helper.assertTrue(result.valid() && result.height() == 3,
                "high_pressure_boiler scene must satisfy the real boiler solver for height 3, got "
                        + result.state() + " height " + result.height());
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void magmaCoreSceneKeepsFootprintClear(GameTestHelper helper) {
        JsonObject scene = readGuideJson(helper, "scenes/magma_core.json");
        if (scene == null) {
            return;
        }
        Map<Vec3i, String> blocks = sceneBlocks(scene);
        Vec3i controller = null;
        Direction facing = Direction.NORTH;
        for (Map.Entry<Vec3i, String> entry : blocks.entrySet()) {
            if (blockId(entry.getValue()).equals("molta:magma_core_controller")) {
                controller = entry.getKey();
                Matcher matcher = FACING.matcher(entry.getValue());
                if (matcher.find()) {
                    facing = Direction.byName(matcher.group(1));
                }
            }
        }
        helper.assertTrue(controller != null, "magma_core scene has no magma_core_controller");
        if (controller == null) {
            return;
        }
        Set<Vec3i> footprint = new HashSet<>();
        footprint.add(controller);
        for (Vec3i offset : MagmaCoreControllerBlock.FOOTPRINT.worldOffsets(facing)) {
            footprint.add(controller.offset(offset));
        }
        helper.assertTrue(footprint.size() == 27,
                "magma core footprint must be 27 cells (3x3x3), got " + footprint.size());
        List<String> intruders = new ArrayList<>();
        for (Map.Entry<Vec3i, String> entry : blocks.entrySet()) {
            if (footprint.contains(entry.getKey())
                    && !blockId(entry.getValue()).equals("molta:magma_core_controller")) {
                intruders.add(entry.getKey() + "=" + entry.getValue());
            }
        }
        helper.assertTrue(intruders.isEmpty(),
                "magma_core scene pipes intrude into the 3x3x3 monument footprint: " + intruders);

        // Place the scene for real: the controller must unfold all 26 proxy cells
        // without overwriting a single pipe.
        BlockPos origin = new BlockPos(1, 1, 1);
        Map<BlockPos, Block> placed = new LinkedHashMap<>();
        for (Map.Entry<Vec3i, String> entry : blocks.entrySet()) {
            String id = blockId(entry.getValue());
            if (id.equals("minecraft:air") || id.equals("molta:magma_core_controller")) {
                continue;
            }
            Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
            BlockPos pos = origin.offset(entry.getKey());
            helper.setBlock(pos, block.defaultBlockState());
            placed.put(pos, block);
        }
        BlockPos controllerPos = origin.offset(controller);
        helper.setBlock(controllerPos, ModBlocks.MAGMA_CORE_CONTROLLER.get().defaultBlockState());
        ModBlocks.MAGMA_CORE_CONTROLLER.get().setPlacedBy(helper.getLevel(),
                helper.absolutePos(controllerPos), helper.getBlockState(controllerPos), null,
                net.minecraft.world.item.ItemStack.EMPTY);
        int parts = 0;
        for (Vec3i offset : MagmaCoreControllerBlock.FOOTPRINT.worldOffsets(facing)) {
            if (helper.getBlockState(controllerPos.offset(offset)).is(ModBlocks.MACHINE_PART.get())) {
                parts++;
            }
        }
        helper.assertTrue(parts == 26, "expected 26 proxy cells around the magma core, found " + parts);
        for (Map.Entry<BlockPos, Block> entry : placed.entrySet()) {
            helper.assertTrue(helper.getBlockState(entry.getKey()).is(entry.getValue()),
                    "the unfolding monument overwrote the scene block at " + entry.getKey());
        }
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void castIronTankSceneIsASolidCuboid(GameTestHelper helper) {
        JsonObject scene = readGuideJson(helper, "scenes/cast_iron_tank.json");
        if (scene == null) {
            return;
        }
        Set<TankMultiblockLogic.Pos3i> cells = new LinkedHashSet<>();
        for (Map.Entry<Vec3i, String> entry : sceneBlocks(scene).entrySet()) {
            if (blockId(entry.getValue()).equals("molta:cast_iron_tank")) {
                cells.add(new TankMultiblockLogic.Pos3i(
                        entry.getKey().getX(), entry.getKey().getY(), entry.getKey().getZ()));
            }
        }
        var prism = TankMultiblockLogic.prismOf(cells);
        helper.assertTrue(prism.isPresent(), "cast_iron_tank scene is not a solid cuboid: " + cells.size() + " cells");
        prism.ifPresent(p -> {
            helper.assertTrue(p.width() == 1 && p.height() == 3,
                    "cast_iron_tank scene must show a 1x1x3 tank, got " + p.width() + "x" + p.width()
                            + "x" + p.height());
            helper.assertTrue(p.capacityMb() == 3 * TankMultiblockLogic.PER_BLOCK_MB,
                    "1x1x3 tank capacity mismatch: " + p.capacityMb());
        });
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void eraChaptersUseTreeLayoutWithExpectedRootsAndValidEdges(GameTestHelper helper) {
        List<String> eraChapters = List.of(
                "tier1_steam", "tier2_alloy", "tier3_rare_metal", "tier4_core");
        List<String> expectedRoots = List.of(
                "ores_and_metals", "foundry", "high_pressure_boiler", "moltanium");
        for (int i = 0; i < eraChapters.size(); i++) {
            String chapterName = eraChapters.get(i);
            String mapNode = "era" + (i + 1) + "_map";
            JsonObject chapter = readGuideJson(helper, "chapters/" + chapterName + ".json");
            if (chapter == null) {
                continue;
            }
            helper.assertTrue(chapter.has("layout")
                            && "tree".equals(chapter.get("layout").getAsString()),
                    chapterName + " must declare layout \"tree\"");
            helper.assertTrue(chapter.has("autofocus")
                            && expectedRoots.get(i).equals(chapter.get("autofocus").getAsString()),
                    chapterName + " must autofocus its root (" + expectedRoots.get(i) + ")");
            JsonObject nodes = chapter.getAsJsonObject("nodes");
            helper.assertTrue(nodes != null && !nodes.isEmpty(),
                    chapterName + " must have nodes");
            if (nodes == null || nodes.isEmpty()) {
                continue;
            }
            helper.assertTrue(!nodes.has(mapNode),
                    chapterName + " must not keep the removed " + mapNode + " node");
            Set<String> nodeIds = new LinkedHashSet<>(nodes.keySet());
            for (String nodeName : nodeIds) {
                JsonObject node = nodes.getAsJsonObject(nodeName);
                if (node == null || !node.has("requires")) {
                    continue;
                }
                JsonObject requires = node.getAsJsonObject("requires");
                JsonArray required = requires != null && requires.has("nodes")
                        ? requires.getAsJsonArray("nodes") : null;
                helper.assertTrue(required != null,
                        chapterName + "." + nodeName + " requires.nodes must be an array");
                if (required == null) {
                    continue;
                }
                for (JsonElement edge : required) {
                    helper.assertTrue(edge.isJsonPrimitive(),
                            chapterName + "." + nodeName + " requires.nodes must hold node ids");
                    if (!edge.isJsonPrimitive()) {
                        continue;
                    }
                    String target = edge.getAsString();
                    helper.assertTrue(nodeIds.contains(target),
                            chapterName + "." + nodeName + " requires unknown node " + target);
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void guideLangCoversCratesAndRespectsProgressionOrder(GameTestHelper helper) {
        JsonObject ja = readGuideJson(helper, "lang/ja_jp.json");
        JsonObject en = readGuideJson(helper, "lang/en_us.json");
        helper.assertTrue(ja != null && en != null, "guide ja_jp.json and en_us.json must exist");
        if (ja == null || en == null) {
            return;
        }
        helper.assertTrue(ja.keySet().equals(en.keySet()),
                "guide lang JA and EN key sets must match");
        String jaAll = ja.toString();
        String enAll = en.toString();
        for (String required : List.of("molta:cast_iron_crate", "molta:bronze_crate", "molta:cinder_gold_fluid_pipe")) {
            helper.assertTrue(jaAll.contains(required) && enAll.contains(required),
                    "both JA and EN guide lang must mention " + required);
        }
        JsonObject tier2 = readGuideJson(helper, "chapters/tier2_alloy.json");
        helper.assertTrue(tier2 != null, "chapters/tier2_alloy.json must exist");
        if (tier2 != null) {
            JsonObject nodes = tier2.getAsJsonObject("nodes");
            helper.assertTrue(requiresNode(nodes.getAsJsonObject("autonomous_docks"), "automation"),
                    "automation (precision_gearwork) must precede autonomous_docks");
            helper.assertTrue(requiresNode(nodes.getAsJsonObject("automaton"), "automation"),
                    "automation (precision_gearwork) must precede automaton");
            double xDrill = nodes.getAsJsonObject("drill_entry").get("x").getAsDouble();
            double maxX = Double.NEGATIVE_INFINITY;
            for (String nodeName : nodes.keySet()) {
                maxX = Math.max(maxX, nodes.getAsJsonObject(nodeName).get("x").getAsDouble());
            }
            helper.assertTrue(xDrill >= maxX,
                    "drill_entry must sit at the end of tier2_alloy as the bridge to tier3_rare_metal");
        }
        helper.succeed();
    }

    /** True when a node's requires.nodes array names the given node id. */
    private static boolean requiresNode(JsonObject node, String target) {
        if (node == null || !node.has("requires")) {
            return false;
        }
        JsonObject requires = node.getAsJsonObject("requires");
        if (requires == null || !requires.has("nodes")) {
            return false;
        }
        for (JsonElement edge : requires.getAsJsonArray("nodes")) {
            if (edge.isJsonPrimitive() && target.equals(edge.getAsString())) {
                return true;
            }
        }
        return false;
    }

    /** Every block of the scene as a position to state map; a later entry wins over an earlier fill. */
    private static Map<Vec3i, String> sceneBlocks(JsonObject root) {
        Map<Vec3i, String> blocks = new LinkedHashMap<>();
        JsonArray array = root.getAsJsonArray("blocks");
        if (array == null) {
            return blocks;
        }
        for (JsonElement element : array) {
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject entry = element.getAsJsonObject();
            if (!entry.has("state") || !entry.get("state").isJsonPrimitive()) {
                continue;
            }
            String state = entry.get("state").getAsString();
            if (entry.has("pos")) {
                JsonArray pos = entry.getAsJsonArray("pos");
                blocks.put(new Vec3i(pos.get(0).getAsInt(), pos.get(1).getAsInt(), pos.get(2).getAsInt()), state);
            } else if (entry.has("from") && entry.has("to")) {
                JsonArray from = entry.getAsJsonArray("from");
                JsonArray to = entry.getAsJsonArray("to");
                int minX = Math.min(from.get(0).getAsInt(), to.get(0).getAsInt());
                int maxX = Math.max(from.get(0).getAsInt(), to.get(0).getAsInt());
                int minY = Math.min(from.get(1).getAsInt(), to.get(1).getAsInt());
                int maxY = Math.max(from.get(1).getAsInt(), to.get(1).getAsInt());
                int minZ = Math.min(from.get(2).getAsInt(), to.get(2).getAsInt());
                int maxZ = Math.max(from.get(2).getAsInt(), to.get(2).getAsInt());
                for (int y = minY; y <= maxY; y++) {
                    for (int x = minX; x <= maxX; x++) {
                        for (int z = minZ; z <= maxZ; z++) {
                            blocks.put(new Vec3i(x, y, z), state);
                        }
                    }
                }
            }
        }
        return blocks;
    }

    /** Registrar id of a block-state string ({@code ns:path[prop=value,...]}). */
    private static String blockId(String state) {
        int bracket = state.indexOf('[');
        return bracket >= 0 ? state.substring(0, bracket) : state;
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
