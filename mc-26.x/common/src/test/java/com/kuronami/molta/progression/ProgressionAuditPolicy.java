package com.kuronami.molta.progression;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Independent audit policy for Molta's progression invariants.
 *
 * <p>This file is the auditor's own contract, written from the design
 * documents rather than derived from the implementation: it deliberately does
 * not import any registry class. The invariant test uses it as the yardstick
 * for what counts as an overworld-obtainable start, where the bedrock-only
 * rare-metal drops enter the graph, and how a molten-metal recipe is valued.
 */
public final class ProgressionAuditPolicy {

    /**
     * Everything a player can gather in the overworld before any Molta machine
     * exists (vanilla overworld materials, overworld fluids, and Molta's own
     * surface ores with their raw drops). Nether-only items are never listed:
     * no netherite scrap, no blaze powder, no nether stems, no magma block.
     */
    public static final Set<String> OVERWORLD_BASE_RESOURCES = Set.of(
            // vanilla metals, nuggets and raw ores from overworld mining
            "minecraft:iron_ingot", "minecraft:copper_ingot", "minecraft:gold_ingot",
            "minecraft:iron_nugget", "minecraft:gold_nugget",
            "minecraft:raw_iron", "minecraft:raw_copper", "minecraft:raw_gold",
            "minecraft:iron_block", "minecraft:copper_block", "minecraft:gold_block",
            // vanilla overworld fuels
            "minecraft:coal", "minecraft:charcoal",
            // vanilla overworld stone, wood and odds and ends used by Molta recipes
            "minecraft:stone_bricks", "minecraft:deepslate_bricks", "minecraft:deepslate_tiles",
            "minecraft:cobblestone", "minecraft:gravel", "minecraft:glass", "minecraft:ice",
            "minecraft:blue_ice", "minecraft:lapis_lazuli", "minecraft:slime_ball",
            "minecraft:redstone", "minecraft:redstone_block",
            "minecraft:leather", "minecraft:stick", "minecraft:book", "minecraft:chest",
            "minecraft:piston", "minecraft:torch", "minecraft:iron_bars",
            "minecraft:wheat", "minecraft:wheat_seeds", "minecraft:sweet_berries",
            "minecraft:bone_meal", "minecraft:bone", "minecraft:rotten_flesh",
            "minecraft:apple", "minecraft:carrot", "minecraft:melon_slice",
            "minecraft:red_mushroom", "minecraft:glistering_melon_slice",
            "minecraft:golden_carrot",
            "minecraft:oak_log", "minecraft:spruce_log", "minecraft:birch_log", "minecraft:jungle_log",
            "minecraft:acacia_log", "minecraft:dark_oak_log", "minecraft:mangrove_log",
            "minecraft:cherry_log",
            // overworld fluids (lava lakes, water)
            "minecraft:water", "minecraft:lava",
            // Molta surface ores (tin and lead are Lv 1 ores)
            "molta:tin_ore", "molta:deepslate_tin_ore", "molta:lead_ore", "molta:deepslate_lead_ore",
            "molta:raw_tin", "molta:raw_lead");

    /**
     * Bedrock-band drops of the subterranean bore. They are not worldgen ores
     * and only enter the audit after the bore and its Lv 2 bronze-cinder drill
     * are reachable, so they are kept separate from the base resources above.
     */
    public static final Set<String> BORE_BEDROCK_DROPS = Set.of(
            "molta:raw_tantalum", "molta:raw_palladium");

    /** Molten value of a nugget. */
    public static final int NUGGET_MB = 16;
    /** Molten value of an ingot, dust, plate or raw ore. */
    public static final int STANDARD_MB = 144;
    /** Molten value of a gear. */
    public static final int GEAR_MB = 576;
    /** Molten value of a storage block (9 ingots). */
    public static final int BLOCK_MB = 1296;

    /**
     * Documented exceptions to the molten value table: non-metal binders
     * (andesite) and cross-mod composite alloys whose ingot cost is 1 nugget
     * (Create andesite alloy = 16 mB).
     */
    public static final Map<String, Integer> MOLTEN_MB_EXCEPTIONS = Map.ofEntries(
            Map.entry("minecraft:andesite", 0),
            // Non-metal binder: polished deepslate is not meltable.
            Map.entry("minecraft:polished_deepslate", 0),
            Map.entry("minecraft:deepslate_bricks", 0),
            Map.entry("minecraft:polished_blackstone", 0),
            Map.entry("minecraft:apple", 0),
            Map.entry("minecraft:carrot", 0),
            Map.entry("minecraft:melon_slice", 0),
            Map.entry("minecraft:golden_apple", 576),
            Map.entry("minecraft:golden_carrot", 96),
            Map.entry("minecraft:glistering_melon_slice", 96),
            Map.entry("minecraft:lightning_rod", 288),
            Map.entry("create:andesite_alloy", NUGGET_MB),
            Map.entry("create:copper_casing", STANDARD_MB),
            Map.entry("create:brass_casing", STANDARD_MB),
            // Coating products conserve the sum of their ingredients' molten values.
            Map.entry("molta:cast_iron_casing", 432),
            Map.entry("molta:bronze_casing", 1008),
            Map.entry("molta:tantalum_casing", 864),
            Map.entry("molta:copper_trimmed_deepslate_bricks", 72),
            Map.entry("molta:cast_iron_fluid_pipe", 54),
            Map.entry("molta:cast_iron_item_pipe", 36),
            Map.entry("molta:bronze_fluid_pipe", 54),
            Map.entry("molta:bronze_item_pipe", 36),
            Map.entry("molta:cinder_gold_fluid_pipe", 54),
            Map.entry("molta:moltanium_tiles", 72),
            Map.entry("molta:moltanium_core_pillar", STANDARD_MB));

    /** Tags owned by other mods; recipes guarded by them sit outside the overworld audit. */
    public static final Set<String> EXTERNAL_COMPAT_TAGS = Set.of(
            "c:dusts/aluminum", "c:dusts/brass", "c:dusts/charcoal", "c:dusts/constantan",
            "c:dusts/certus_quartz", "c:dusts/electrum", "c:dusts/ender_pearl", "c:dusts/fluorite",
            "c:dusts/fluix", "c:dusts/invar", "c:dusts/nickel", "c:dusts/osmium", "c:dusts/silver",
            "c:dusts/steel", "c:dusts/sulfur", "c:dusts/uranium", "c:dusts/zinc",
            "c:flours/wheat",
            "c:gems/certus_quartz", "c:gems/fluix", "c:gems/fluorite",
            "c:plantoil", "c:silicon", "c:stripped_logs",
            "c:ingots/aluminum", "c:ingots/brass", "c:ingots/constantan", "c:ingots/electrum",
            "c:ingots/invar", "c:ingots/nickel", "c:ingots/osmium", "c:ingots/silver",
            "c:ingots/steel", "c:ingots/uranium", "c:ingots/zinc",
            "c:nuggets/aluminum", "c:nuggets/brass", "c:nuggets/constantan", "c:nuggets/electrum",
            "c:nuggets/invar", "c:nuggets/nickel", "c:nuggets/osmium", "c:nuggets/silver",
            "c:nuggets/steel", "c:nuggets/uranium", "c:nuggets/zinc",
            "c:ores/aluminum", "c:ores/nickel", "c:ores/osmium", "c:ores/silver",
            "c:ores/uranium", "c:ores/zinc",
            "c:plates/aluminum", "c:plates/brass", "c:plates/constantan", "c:plates/electrum",
            "c:plates/invar", "c:plates/nickel", "c:plates/osmium", "c:plates/silver",
            "c:plates/steel", "c:plates/uranium", "c:plates/zinc",
            "c:raw_materials/aluminum", "c:raw_materials/nickel", "c:raw_materials/osmium",
            "c:raw_materials/silver", "c:raw_materials/uranium", "c:raw_materials/zinc",
            "c:storage_blocks/aluminum", "c:storage_blocks/brass", "c:storage_blocks/constantan",
            "c:storage_blocks/electrum", "c:storage_blocks/invar", "c:storage_blocks/nickel",
            "c:storage_blocks/osmium", "c:storage_blocks/silver", "c:storage_blocks/steel",
            "c:storage_blocks/zinc");

    /**
     * Reusable foundry tools: they are moulds and hammers, not consumed
     * material, so they carry no molten value on either side of a recipe.
     */
    public static final Set<String> REUSABLE_TOOLS = Set.of(
            "molta:ingot_cast", "molta:plate_cast", "molta:gear_cast",
            "molta:nugget_cast", "molta:smithing_hammer");

    /** Every native metal of the metal system, in solid and molten form. */
    public static final List<String> NATIVE_METALS = List.of(
            "iron", "copper", "gold", "tin", "lead", "cast_iron", "bronze", "cinder_gold",
            "tantalum", "palladium", "moltanium");

    /** Form suffixes with a molten value; a raw ore is recognised by its raw_ prefix. */
    public static final Map<String, Integer> MOLTEN_MB_BY_FORM = Map.of(
            "nugget", NUGGET_MB,
            "ingot", STANDARD_MB,
            "dust", STANDARD_MB,
            "plate", STANDARD_MB,
            "gear", GEAR_MB,
            "block", BLOCK_MB);

    /**
     * Maximum molten metal mB recoverable from vanilla iron and gold
     * equipment, independently derived from vanilla crafting costs (one ingot
     * = 144 mB) as an upper bound; it is not copied from the mod's melting
     * recipe table.
     */
    private static final Map<String, Integer> VANILLA_EQUIPMENT_MB = Map.ofEntries(
            Map.entry("minecraft:iron_sword", 288), Map.entry("minecraft:iron_shovel", 144),
            Map.entry("minecraft:iron_pickaxe", 432), Map.entry("minecraft:iron_axe", 432),
            Map.entry("minecraft:iron_hoe", 288), Map.entry("minecraft:iron_helmet", 720),
            Map.entry("minecraft:iron_chestplate", 1152), Map.entry("minecraft:iron_leggings", 1008),
            Map.entry("minecraft:iron_boots", 576), Map.entry("minecraft:iron_horse_armor", 864),
            Map.entry("minecraft:chainmail_helmet", 360), Map.entry("minecraft:chainmail_chestplate", 576),
            Map.entry("minecraft:chainmail_leggings", 504), Map.entry("minecraft:chainmail_boots", 288),
            Map.entry("minecraft:golden_sword", 288), Map.entry("minecraft:golden_shovel", 144),
            Map.entry("minecraft:golden_pickaxe", 432), Map.entry("minecraft:golden_axe", 432),
            Map.entry("minecraft:golden_hoe", 288), Map.entry("minecraft:golden_helmet", 720),
            Map.entry("minecraft:golden_chestplate", 1152), Map.entry("minecraft:golden_leggings", 1008),
            Map.entry("minecraft:golden_boots", 576), Map.entry("minecraft:golden_horse_armor", 864));

    /**
     * Molten value of a solid item id, or -1 when the item has no molten form.
     * Only native metals count: a {@code _dust} or {@code _gear} suffix alone is
     * not enough, so {@code coal_dust} or {@code auto_eject_gear} stay unvalued.
     */
    public static int moltenValueMb(String itemId) {
        Integer exception = MOLTEN_MB_EXCEPTIONS.get(itemId);
        if (exception != null) {
            return exception;
        }
        Integer equipment = VANILLA_EQUIPMENT_MB.get(itemId);
        if (equipment != null) {
            return equipment;
        }
        String path = itemId.substring(itemId.indexOf(':') + 1);
        for (Map.Entry<String, Integer> form : MOLTEN_MB_BY_FORM.entrySet()) {
            String suffix = "_" + form.getKey();
            if (!path.endsWith(suffix)) {
                continue;
            }
            String prefix = path.substring(0, path.length() - suffix.length());
            if (prefix.startsWith("raw_")) {
                prefix = prefix.substring("raw_".length());
            }
            return NATIVE_METALS.contains(prefix) ? form.getValue() : -1;
        }
        if (path.startsWith("raw_") && NATIVE_METALS.contains(path.substring("raw_".length()))) {
            return STANDARD_MB;
        }
        return -1;
    }

    /** Era level (1..4) of a tag naming a native metal, or 0 when it is not one. */
    public static int metalTagEra(String tag) {
        String path = tag.startsWith("c:") ? tag.substring(2) : tag;
        for (String metal : NATIVE_METALS) {
            if (path.equals("molten_" + metal) || path.endsWith("/" + metal)) {
                return metalEra(metal);
            }
        }
        return 0;
    }

    /** Era level of a native metal: 1 base, 2 bronze/cinder gold, 3 tantalum/palladium, 4 moltanium. */
    public static int metalEra(String metal) {
        return switch (metal) {
            case "tantalum", "palladium" -> 3;
            case "moltanium" -> 4;
            case "bronze", "cinder_gold" -> 2;
            default -> 1;
        };
    }

    private ProgressionAuditPolicy() {
    }
}
