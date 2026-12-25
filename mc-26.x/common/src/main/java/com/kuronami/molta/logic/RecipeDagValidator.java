package com.kuronami.molta.logic;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

/**
 * Pure-Java recipe graph validator over the generated recipe JSON files.
 * No Minecraft dependency: item and tag ids are plain strings.
 *
 * <p>Storage conversions (9x compress/expand pairs between a block or ingot
 * and its nuggets/raw form) are excluded from cycle detection because they
 * are reversible by design. A remaining cycle is progression-breaking only
 * when none of its members can be reached from the base resources, i.e. the
 * cycle is the sole way in.
 */
public final class RecipeDagValidator {

    public static final Map<String, List<String>> DEFAULT_TAG_MEMBERS = Map.of(
            "minecraft:coals", List.of("minecraft:coal", "minecraft:charcoal"));

    private RecipeDagValidator() {
    }

    public record Recipe(String id, String type, Set<String> inputs, Set<String> tagInputs,
            Set<String> outputs, Map<String, Integer> inputCounts, Map<String, Integer> outputCounts,
            Map<String, Integer> inputFluidAmounts, Map<String, Integer> outputFluidAmounts,
            Map<String, Integer> tagInputCounts, Map<String, Double> expectedOutputCounts) {
    }

    /** Loads every {@code .json} recipe under each directory (recursively, sorted by path). */
    public static List<Recipe> load(Path... directories) throws IOException {
        List<Recipe> recipes = new ArrayList<>();
        for (Path directory : directories) {
            if (directory == null || !Files.isDirectory(directory)) {
                continue;
            }
            List<Path> files;
            try (Stream<Path> stream = Files.walk(directory)) {
                files = stream.filter(p -> p.getFileName().toString().endsWith(".json"))
                        .sorted(Comparator.comparing(Path::toString))
                        .toList();
            } catch (java.nio.file.NoSuchFileException absent) {
                continue;
            }
            for (Path file : files) {
                recipes.add(parseRecipe(file.getFileName().toString(),
                        Files.readString(file, StandardCharsets.UTF_8)));
            }
        }
        return recipes;
    }

    static Recipe parseRecipe(String fileName, String text) {
        Object root = JsonParser.parse(text);
        if (!(root instanceof Map<?, ?> map)) {
            throw new IllegalArgumentException("Recipe JSON root is not an object: " + fileName);
        }
        String type = asString(map.get("type"));
        LinkedHashSet<String> inputs = new LinkedHashSet<>();
        LinkedHashSet<String> tagInputs = new LinkedHashSet<>();
        Map<String, Integer> inputCounts = new LinkedHashMap<>();
        Map<String, Integer> tagInputCounts = new LinkedHashMap<>();
        LinkedHashSet<String> outputs = new LinkedHashSet<>();
        Map<String, Integer> outputCounts = new LinkedHashMap<>();
        Map<String, Integer> inputFluidAmounts = new LinkedHashMap<>();
        Map<String, Integer> outputFluidAmounts = new LinkedHashMap<>();

        switch (type) {
            case "minecraft:crafting_shaped" -> {
                collectIngredientObject(map.get("key"), inputs, tagInputs, inputCounts, tagInputCounts, 1);
                countShapedInputs(map, inputs, tagInputs, inputCounts, tagInputCounts);
            }
            case "minecraft:crafting_shapeless" -> collectIngredientList(map.get("ingredients"),
                    inputs, tagInputs, inputCounts, tagInputCounts);
            case "molta:steam_smelting" -> {
                collectIngredientObject(map.get("primary_ingredient"), inputs, tagInputs, inputCounts,
                        tagInputCounts, 1);
                if (asInt(map.get("secondary_count"), 0) > 0) {
                    collectIngredientObject(map.get("secondary_ingredient"), inputs, tagInputs, inputCounts,
                            tagInputCounts, 1);
                }
            }
            case "molta:distilling" -> {
                collectIngredientObject(map.get("input_a"), inputs, tagInputs, inputCounts, tagInputCounts,
                        Math.max(1, asInt(map.get("input_a_count"), 1)));
                if (asInt(map.get("input_b_count"), 0) > 0) {
                    collectIngredientObject(map.get("input_b"), inputs, tagInputs, inputCounts, tagInputCounts,
                            Math.max(1, asInt(map.get("input_b_count"), 1)));
                }
                collectFluidId(map.get("input_fluid"), inputs, inputCounts);
                recordFluidAmount(map.get("input_fluid"), inputFluidAmounts);
                recordFluidAmount(map.get("output_fluid"), outputFluidAmounts);
                collectOutput(map.get("result_item"), outputs, outputCounts);
            }
            case "molta:casting" -> {
                // The reusable mould is a real ingredient; the bath is a fluid tag.
                collectIngredientObject(map.get("cast"), inputs, tagInputs, inputCounts, tagInputCounts, 1);
                collectFluidTagId(map.get("fluid"), tagInputs);
                recordTagFluidAmount(map.get("fluid"), map.get("amount"), inputFluidAmounts);
            }
            case "molta:alloying" -> {
                // Alloying mixes two fluid tags into one fluid output.
                collectFluidTagId(map.get("input_a"), tagInputs);
                collectFluidTagId(map.get("input_b"), tagInputs);
                recordTagFluidAmount(map.get("input_a"), map.get("amount_a"), inputFluidAmounts);
                recordTagFluidAmount(map.get("input_b"), map.get("amount_b"), inputFluidAmounts);
                collectOutput(map.get("output"), outputs, outputCounts);
                recordFluidAmount(map.get("output"), outputFluidAmounts);
            }
            case "molta:quenching" -> {
                collectIngredientObject(map.get("input"), inputs, tagInputs, inputCounts, tagInputCounts,
                        Math.max(1, asInt(map.get("input_count"), 1)));
                collectFluidId(map.get("quench_fluid"), inputs, inputCounts);
                recordFluidAmount(map.get("quench_fluid"), inputFluidAmounts);
            }
            case "molta:crushing" -> collectIngredientObject(map.get("input"), inputs, tagInputs, inputCounts,
                    tagInputCounts, 1);
            case "molta:rolling" -> collectIngredientObject(map.get("input"), inputs, tagInputs, inputCounts,
                    tagInputCounts, Math.max(1, asInt(map.get("input_count"), 1)));
            case "minecraft:smelting", "minecraft:blasting", "minecraft:smoking", "minecraft:campfire_cooking" ->
                    collectIngredientObject(map.get("ingredient"), inputs, tagInputs, inputCounts,
                            tagInputCounts, 1);
            default -> {
                collectIngredientObject(map.get("ingredient"), inputs, tagInputs, inputCounts,
                        tagInputCounts, 1);
                collectIngredientList(map.get("ingredients"), inputs, tagInputs, inputCounts, tagInputCounts);
                collectIngredientObject(map.get("input"), inputs, tagInputs, inputCounts, tagInputCounts,
                        Math.max(1, asInt(map.get("input_count"), 1)));
                collectIngredientObject(map.get("primary_ingredient"), inputs, tagInputs, inputCounts,
                        tagInputCounts, 1);
                // Fluid outputs (melting / alloying) also enter the graph.
                collectOutput(map.get("output"), outputs, outputCounts);
                recordFluidAmount(map.get("output"), outputFluidAmounts);
                // Fluid-tag inputs (casting mould bath / alloying inputs) and their amounts.
                recordTagFluidAmount(map.get("fluid"), map.get("amount"), inputFluidAmounts);
                recordTagFluidAmount(map.get("input_a"), map.get("amount_a"), inputFluidAmounts);
                recordTagFluidAmount(map.get("input_b"), map.get("amount_b"), inputFluidAmounts);
            }
        }

        collectOutput(map.get("result"), outputs, outputCounts);
        collectOutput(map.get("primary_output"), outputs, outputCounts);
        if ("molta:crushing".equals(type)
                && asInt(map.get("secondary_chance"), 0) >= 1.0F) {
            // Chance byproducts are not guaranteed value; only deterministic outputs count.
            collectOutput(map.get("secondary_output"), outputs, outputCounts);
        }
        if ("molta:distilling".equals(type)) {
            collectOutput(map.get("output_fluid"), outputs, outputCounts);
        }
        Map<String, Double> expectedOutputs = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> entry : outputCounts.entrySet()) {
            expectedOutputs.merge(entry.getKey(), entry.getValue().doubleValue(), Double::sum);
        }
        if ("molta:crushing".equals(type)) {
            addExpectedOutput(map.get("secondary_output"), asDouble(map.get("secondary_chance"), 0.0),
                    expectedOutputs);
        } else if ("molta:washing".equals(type)) {
            addExpectedOutput(map.get("bonus_primary_nugget"), asDouble(map.get("bonus_primary_chance"), 0.0),
                    expectedOutputs);
            addExpectedOutput(map.get("bonus_byproduct_nugget"),
                    asDouble(map.get("bonus_byproduct_chance"), 0.0), expectedOutputs);
        }
        return new Recipe(fileName, type, Set.copyOf(inputs), Set.copyOf(tagInputs),
                Set.copyOf(outputs), Map.copyOf(inputCounts), Map.copyOf(outputCounts),
                Map.copyOf(inputFluidAmounts), Map.copyOf(outputFluidAmounts),
                Map.copyOf(tagInputCounts), Map.copyOf(expectedOutputs));
    }

    private static void addExpectedOutput(Object node, double chance, Map<String, Double> expectedOutputs) {
        if (chance <= 0.0 || !(node instanceof Map<?, ?> m) || !(m.get("id") instanceof String id)) {
            return;
        }
        int count = Math.max(1, asInt(m.get("count"), 1));
        expectedOutputs.merge(id, count * chance, Double::sum);
    }

    private static void countShapedInputs(Map<?, ?> map, Set<String> inputs, Set<String> tagInputs,
            Map<String, Integer> inputCounts, Map<String, Integer> tagInputCounts) {
        // Recount from the pattern so 9-cell compressions are recognised.
        inputCounts.clear();
        tagInputCounts.clear();
        if (!(map.get("key") instanceof Map<?, ?> key)) {
            return;
        }
        Map<Character, String> itemByKeyChar = new HashMap<>();
        Map<Character, String> tagByKeyChar = new HashMap<>();
        for (Map.Entry<?, ?> entry : key.entrySet()) {
            String ch = String.valueOf(entry.getKey());
            if (ch.length() != 1) {
                continue;
            }
            collectKeys(entry.getValue(), itemByKeyChar, tagByKeyChar, ch.charAt(0), inputs, tagInputs);
        }
        if (!(map.get("pattern") instanceof List<?> pattern)) {
            return;
        }
        for (Object rowObj : pattern) {
            if (!(rowObj instanceof String row)) {
                continue;
            }
            for (char c : row.toCharArray()) {
                if (c == ' ') {
                    continue;
                }
                String item = itemByKeyChar.get(c);
                if (item != null) {
                    inputCounts.merge(item, 1, Integer::sum);
                }
                String tag = tagByKeyChar.get(c);
                if (tag != null) {
                    tagInputCounts.merge(tag, 1, Integer::sum);
                }
            }
        }
    }

    private static void collectKeys(Object node, Map<Character, String> items, Map<Character, String> tags,
            char keyChar, Set<String> inputs, Set<String> tagInputs) {
        if (node instanceof Map<?, ?> m) {
            if (m.get("item") instanceof String item) {
                items.put(keyChar, item);
                inputs.add(item);
            } else if (m.get("tag") instanceof String tag) {
                tags.put(keyChar, tag);
                tagInputs.add(tag);
            }
        } else if (node instanceof List<?> list) {
            for (Object entry : list) {
                collectKeys(entry, items, tags, keyChar, inputs, tagInputs);
            }
        }
    }

    private static void collectIngredientList(Object node, Set<String> inputs, Set<String> tagInputs,
            Map<String, Integer> inputCounts, Map<String, Integer> tagInputCounts) {
        if (node instanceof List<?> list) {
            for (Object entry : list) {
                collectIngredientObject(entry, inputs, tagInputs, inputCounts, tagInputCounts, 1);
            }
        }
    }

    private static void collectIngredientObject(Object node, Set<String> inputs, Set<String> tagInputs,
            Map<String, Integer> inputCounts, Map<String, Integer> tagInputCounts, int multiplicity) {
        if (node instanceof Map<?, ?> m) {
            if (m.get("item") instanceof String item) {
                inputs.add(item);
                inputCounts.merge(item, multiplicity, Integer::sum);
            } else if (m.get("tag") instanceof String tag) {
                tagInputs.add(tag);
                tagInputCounts.merge(tag, multiplicity, Integer::sum);
            }
        } else if (node instanceof List<?> list) {
            for (Object entry : list) {
                collectIngredientObject(entry, inputs, tagInputs, inputCounts, tagInputCounts, multiplicity);
            }
        }
    }

    private static void collectFluidId(Object node, Set<String> inputs, Map<String, Integer> inputCounts) {
        if (node instanceof Map<?, ?> m && m.get("id") instanceof String id) {
            inputs.add(id);
            inputCounts.merge(id, 1, Integer::sum);
        }
    }

    /** Adds a fluid tag string (casting bath / alloying inputs) to the tag inputs. */
    private static void collectFluidTagId(Object node, Set<String> tagInputs) {
        if (node instanceof String tag && !tag.isEmpty()) {
            tagInputs.add(tag);
        }
    }

    /** Records the mB amount of a FluidStack JSON object ({@code {"id": ..., "amount": ...}}). */
    private static void recordFluidAmount(Object node, Map<String, Integer> amounts) {
        if (node instanceof Map<?, ?> m && m.get("id") instanceof String id) {
            amounts.merge(id, asInt(m.get("amount"), 0), Integer::sum);
        }
    }

    /** Records the mB amount when a fluid input is a tag string with a separate amount field. */
    private static void recordTagFluidAmount(Object node, Object amountNode, Map<String, Integer> amounts) {
        if (node instanceof String tag && !tag.isEmpty()) {
            amounts.merge(tag, asInt(amountNode, 0), Integer::sum);
        }
    }

    private static void collectOutput(Object node, Set<String> outputs, Map<String, Integer> outputCounts) {
        if (node instanceof Map<?, ?> m && m.get("id") instanceof String id) {
            outputs.add(id);
            outputCounts.merge(id, Math.max(1, asInt(m.get("count"), 1)), Integer::sum);
        }
    }

    private static String asString(Object node) {
        return node instanceof String s ? s : "";
    }

    private static int asInt(Object node, int fallback) {
        return node instanceof Number n ? n.intValue() : fallback;
    }

    private static double asDouble(Object node, double fallback) {
        return node instanceof Number n ? n.doubleValue() : fallback;
    }

    /** Recipes forming a 9x compress/expand pair with another recipe (both directions). */
    public static Set<Recipe> storageConversionRecipes(List<Recipe> recipes) {
        Set<Recipe> storage = new LinkedHashSet<>();
        for (Recipe a : recipes) {
            if (a.inputs().size() != 1 || a.outputs().size() != 1 || !a.tagInputs().isEmpty()) {
                continue;
            }
            String in = a.inputs().iterator().next();
            String out = a.outputs().iterator().next();
            // Only the 1 -> 9 expansion (one block into nine units) is a storage
            // conversion. The 9 -> 1 compression stays under value verification.
            boolean expansion = a.inputCounts().getOrDefault(in, 1) == 1
                    && a.outputCounts().getOrDefault(out, 1) == 9;
            if (!expansion) {
                continue;
            }
            for (Recipe b : recipes) {
                if (b.inputs().equals(Set.of(out)) && b.outputs().equals(Set.of(in))
                        && b.tagInputs().isEmpty()) {
                    storage.add(a);
                    storage.add(b);
                    break;
                }
            }
        }
        return storage;
    }

    /** Fixpoint reachability from {@code baseItems} using every recipe (storage included). */
    public static Set<String> reachableItems(List<Recipe> recipes, Set<String> baseItems,
            Map<String, List<String>> tagMembers) {
        Set<String> reached = new TreeSet<>(baseItems);
        boolean changed = true;
        while (changed) {
            changed = false;
            for (Recipe recipe : recipes) {
                if (!reached.containsAll(recipe.inputs())) {
                    continue;
                }
                boolean tagsSatisfied = true;
                for (String tag : recipe.tagInputs()) {
                    List<String> members = tagMembers.getOrDefault(tag, List.of());
                    boolean any = false;
                    for (String member : members) {
                        if (reached.contains(member)) {
                            any = true;
                            break;
                        }
                    }
                    if (!any) {
                        tagsSatisfied = false;
                        break;
                    }
                }
                if (!tagsSatisfied) {
                    continue;
                }
                if (reached.addAll(recipe.outputs())) {
                    changed = true;
                }
            }
        }
        return reached;
    }

    public static Set<String> reachableItems(List<Recipe> recipes, Set<String> baseItems) {
        return reachableItems(recipes, baseItems, DEFAULT_TAG_MEMBERS);
    }

    /**
     * Strongly connected components (size &gt; 1, or a self-loop) of the recipe graph,
     * excluding storage-conversion recipes, that cannot be entered from any reachable
     * item. Each returned set is one progression-breaking cycle.
     */
    public static List<Set<String>> progressionBreakingCycles(List<Recipe> recipes, Set<String> baseItems,
            Map<String, List<String>> tagMembers) {
        Set<Recipe> storage = storageConversionRecipes(recipes);
        Set<String> reached = reachableItems(recipes, baseItems, tagMembers);

        Map<String, Set<String>> edges = new HashMap<>();
        for (Recipe recipe : recipes) {
            if (storage.contains(recipe)) {
                continue;
            }
            for (String input : recipe.inputs()) {
                for (String output : recipe.outputs()) {
                    edges.computeIfAbsent(input, k -> new TreeSet<>()).add(output);
                    edges.putIfAbsent(output, new TreeSet<>());
                }
            }
            for (String tag : recipe.tagInputs()) {
                for (String member : tagMembers.getOrDefault(tag, List.of())) {
                    for (String output : recipe.outputs()) {
                        edges.computeIfAbsent(member, k -> new TreeSet<>()).add(output);
                        edges.putIfAbsent(output, new TreeSet<>());
                    }
                }
            }
        }

        List<Set<String>> breaking = new ArrayList<>();
        for (Set<String> scc : stronglyConnectedComponents(edges)) {
            boolean cyclic = scc.size() > 1
                    || scc.stream().anyMatch(n -> edges.getOrDefault(n, Set.of()).contains(n));
            if (!cyclic) {
                continue;
            }
            boolean entered = scc.stream().anyMatch(reached::contains);
            if (!entered) {
                breaking.add(scc);
            }
        }
        return breaking;
    }

    public static List<Set<String>> progressionBreakingCycles(List<Recipe> recipes, Set<String> baseItems) {
        return progressionBreakingCycles(recipes, baseItems, DEFAULT_TAG_MEMBERS);
    }

    /** Cycle gain above this factor counts as unbounded metal production. */
    public static final double PROFIT_THRESHOLD = 1.0001;

    private static final Set<String> MASS_FLOW_TYPES = Set.of(
            "molta:crushing", "molta:washing",
            "create:crushing", "create:compacting", "create:milling",
            "immersiveengineering:crusher", "ae2:crushing",
            "minecraft:smelting", "minecraft:blasting", "minecraft:smoking", "minecraft:campfire_cooking",
            "minecraft:crafting_shaped", "minecraft:crafting_shapeless");

    private record ConversionRule(String recipeId, String input, int inputCount,
            Map<String, Double> outputs) {
    }

    /**
     * Detects self-sustaining conversions among {@code trackedItems} whose expected
     * yield is greater than 1.0001 (crushing, washing, smelting and storage
     * compression/expansion only). Unlike a simple edge-product cycle check, this
     * resolves branching outputs: one unit of an item can produce several outputs,
     * each of which may flow back around the loop. Returns one description per
     * profitable starting item; an empty list means no positive-yield circulation exists.
     */
    public static List<String> profitableConversionCycles(List<Recipe> recipes, Set<String> trackedItems,
            Map<String, List<String>> tagMembers) {
        List<ConversionRule> rules = conversionRules(recipes, trackedItems, tagMembers);
        List<String> profitable = new ArrayList<>();
        for (String start : new TreeSet<>(trackedItems)) {
            Map<String, Double> value = new HashMap<>();
            value.put(start, 1.0);
            for (int iteration = 0; iteration < 256; iteration++) {
                Map<String, Double> next = new HashMap<>(value);
                boolean changed = false;
                for (ConversionRule rule : rules) {
                    double produced = 0.0;
                    for (Map.Entry<String, Double> output : rule.outputs().entrySet()) {
                        produced += output.getValue() * value.getOrDefault(output.getKey(), 0.0);
                    }
                    double candidate = produced / rule.inputCount();
                    if (candidate > next.getOrDefault(rule.input(), 0.0) + 1.0e-12) {
                        next.put(rule.input(), candidate);
                        changed = true;
                    }
                }
                value = next;
                if (value.getOrDefault(start, 0.0) > PROFIT_THRESHOLD) {
                    profitable.add(String.format(java.util.Locale.ROOT, "%s (x%.4f after %d passes)",
                            start, value.get(start), iteration + 1));
                    break;
                }
                if (!changed) {
                    break;
                }
            }
        }
        return profitable;
    }

    private static List<ConversionRule> conversionRules(List<Recipe> recipes, Set<String> trackedItems,
            Map<String, List<String>> tagMembers) {
        List<ConversionRule> rules = new ArrayList<>();
        for (Recipe recipe : recipes) {
            if (!MASS_FLOW_TYPES.contains(recipe.type())) {
                continue;
            }
            Map<String, Double> outputs = new LinkedHashMap<>();
            for (Map.Entry<String, Double> entry : recipe.expectedOutputCounts().entrySet()) {
                if (trackedItems.contains(entry.getKey()) && entry.getValue() > 0.0) {
                    outputs.put(entry.getKey(), entry.getValue());
                }
            }
            if (outputs.isEmpty()) {
                continue;
            }
            Map<String, Integer> expandedInputs = new LinkedHashMap<>();
            for (Map.Entry<String, Integer> entry : recipe.inputCounts().entrySet()) {
                expandedInputs.merge(entry.getKey(), entry.getValue(), Integer::sum);
            }
            for (Map.Entry<String, Integer> entry : recipe.tagInputCounts().entrySet()) {
                List<String> members = tagMembers.get(entry.getKey());
                if (members == null) {
                    throw new IllegalArgumentException("Unresolved ingredient tag " + entry.getKey()
                            + " in recipe " + recipe.id());
                }
                for (String member : members) {
                    expandedInputs.merge(member, entry.getValue(), Integer::sum);
                }
            }
            if (expandedInputs.size() != 1) {
                // Multi-input recipes cannot be attributed to a single circulating item.
                continue;
            }
            Map.Entry<String, Integer> input = expandedInputs.entrySet().iterator().next();
            if (!trackedItems.contains(input.getKey()) || input.getValue() <= 0) {
                continue;
            }
            rules.add(new ConversionRule(recipe.id(), input.getKey(), input.getValue(), outputs));
        }
        return rules;
    }

    /** Tarjan's algorithm over the directed graph. */
    static List<Set<String>> stronglyConnectedComponents(Map<String, Set<String>> edges) {
        Map<String, Integer> index = new HashMap<>();
        Map<String, Integer> low = new HashMap<>();
        Deque<String> stack = new ArrayDeque<>();
        Set<String> onStack = new HashSet<>();
        List<Set<String>> result = new ArrayList<>();
        int[] counter = {0};
        for (String node : new TreeSet<>(edges.keySet())) {
            if (!index.containsKey(node)) {
                strongConnect(node, edges, index, low, stack, onStack, result, counter);
            }
        }
        return result;
    }

    private static void strongConnect(String v, Map<String, Set<String>> edges,
            Map<String, Integer> index, Map<String, Integer> low, Deque<String> stack,
            Set<String> onStack, List<Set<String>> result, int[] counter) {
        index.put(v, counter[0]);
        low.put(v, counter[0]);
        counter[0]++;
        stack.push(v);
        onStack.add(v);
        for (String w : edges.getOrDefault(v, Set.of())) {
            if (!index.containsKey(w)) {
                strongConnect(w, edges, index, low, stack, onStack, result, counter);
                low.put(v, Math.min(low.get(v), low.get(w)));
            } else if (onStack.contains(w)) {
                low.put(v, Math.min(low.get(v), index.get(w)));
            }
        }
        if (low.get(v).equals(index.get(v))) {
            Set<String> component = new LinkedHashSet<>();
            String w;
            do {
                w = stack.pop();
                onStack.remove(w);
                component.add(w);
            } while (!w.equals(v));
            result.add(component);
        }
    }

    /** Minimal JSON parser producing Map/List/String/Number/Boolean/null. */
    static final class JsonParser {
        private final String text;
        private int pos;

        private JsonParser(String text) {
            this.text = text;
        }

        static Object parse(String text) {
            JsonParser parser = new JsonParser(text);
            Object value = parser.readValue();
            parser.skipWhitespace();
            return value;
        }

        private void skipWhitespace() {
            while (pos < text.length() && Character.isWhitespace(text.charAt(pos))) {
                pos++;
            }
        }

        private Object readValue() {
            skipWhitespace();
            if (pos >= text.length()) {
                throw new IllegalArgumentException("Unexpected end of JSON");
            }
            char c = text.charAt(pos);
            return switch (c) {
                case '{' -> readObject();
                case '[' -> readArray();
                case '"' -> readString();
                case 't' -> { expect("true"); yield Boolean.TRUE; }
                case 'f' -> { expect("false"); yield Boolean.FALSE; }
                case 'n' -> { expect("null"); yield null; }
                default -> readNumber();
            };
        }

        private void expect(String literal) {
            if (!text.startsWith(literal, pos)) {
                throw new IllegalArgumentException("Invalid JSON literal at " + pos);
            }
            pos += literal.length();
        }

        private Map<String, Object> readObject() {
            Map<String, Object> map = new LinkedHashMap<>();
            pos++;
            skipWhitespace();
            if (pos < text.length() && text.charAt(pos) == '}') {
                pos++;
                return map;
            }
            while (true) {
                skipWhitespace();
                String key = readString();
                skipWhitespace();
                if (pos >= text.length() || text.charAt(pos) != ':') {
                    throw new IllegalArgumentException("Expected ':' in JSON object at " + pos);
                }
                pos++;
                map.put(key, readValue());
                skipWhitespace();
                if (pos < text.length() && text.charAt(pos) == ',') {
                    pos++;
                    continue;
                }
                if (pos < text.length() && text.charAt(pos) == '}') {
                    pos++;
                    return map;
                }
                throw new IllegalArgumentException("Expected ',' or '}' in JSON object at " + pos);
            }
        }

        private List<Object> readArray() {
            List<Object> list = new ArrayList<>();
            pos++;
            skipWhitespace();
            if (pos < text.length() && text.charAt(pos) == ']') {
                pos++;
                return list;
            }
            while (true) {
                list.add(readValue());
                skipWhitespace();
                if (pos < text.length() && text.charAt(pos) == ',') {
                    pos++;
                    continue;
                }
                if (pos < text.length() && text.charAt(pos) == ']') {
                    pos++;
                    return list;
                }
                throw new IllegalArgumentException("Expected ',' or ']' in JSON array at " + pos);
            }
        }

        private String readString() {
            if (pos >= text.length() || text.charAt(pos) != '"') {
                throw new IllegalArgumentException("Expected JSON string at " + pos);
            }
            pos++;
            StringBuilder sb = new StringBuilder();
            while (pos < text.length()) {
                char c = text.charAt(pos++);
                if (c == '"') {
                    return sb.toString();
                }
                if (c == '\\' && pos < text.length()) {
                    char e = text.charAt(pos++);
                    switch (e) {
                        case 'n' -> sb.append('\n');
                        case 't' -> sb.append('\t');
                        case 'r' -> sb.append('\r');
                        case 'b' -> sb.append('\b');
                        case 'f' -> sb.append('\f');
                        case 'u' -> {
                            sb.append((char) Integer.parseInt(text.substring(pos, pos + 4), 16));
                            pos += 4;
                        }
                        default -> sb.append(e);
                    }
                } else {
                    sb.append(c);
                }
            }
            throw new IllegalArgumentException("Unterminated JSON string");
        }

        private Number readNumber() {
            int start = pos;
            while (pos < text.length() && "-+0123456789.eE".indexOf(text.charAt(pos)) >= 0) {
                pos++;
            }
            String token = text.substring(start, pos);
            try {
                return Long.parseLong(token);
            } catch (NumberFormatException ignored) {
                return Double.parseDouble(token);
            }
        }
    }
}
