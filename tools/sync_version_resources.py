#!/usr/bin/env python3
"""Sync Molta's 1.21.1 canonical resources into a target Minecraft band.

Targets:
- 1.20.1 (Forge + Fabric overlays under mc-1.20.1/)
- 26.x (NeoForge + Fabric overlays under mc-26.x/): stringifies recipe
  Ingredients, generates 1.21.4+ item model definitions, keeps singular data
  directory names and omits pack.mcmeta.
"""

from __future__ import annotations

import argparse
import copy
import gzip
import json
import re
import shutil
import sys
from collections import Counter, defaultdict
from dataclasses import dataclass, field
from pathlib import Path
from typing import Any, Iterable

# Explicit vanilla ID fallbacks applied while emitting the 1.20.1 band.
# None means "drop this entry" (currently only used for tag values).
VANILLA_ID_FALLBACKS_1_20_1: dict[str, str | None] = {
    "minecraft:trial_spawner": None,
    "minecraft:vault": None,
    "minecraft:block.heavy_core.place": "minecraft:block.deepslate.place",
    "minecraft:block.copper_bulb.turn_on": "minecraft:block.lever.click",
    "minecraft:entity.wind_charge.throw": "minecraft:entity.snowball.throw",
}

# Broader guard list for IDs introduced after 1.20.1. This is not exhaustive;
# it catches the common 1.21+ trial-chamber, breeze, and pale-garden families so
# newly added IDs surface in the audit instead of silently shipping.
VANILLA_1_21_ONLY_IDS_1_20_1: tuple[str, ...] = (
    "minecraft:trial_spawner",
    "minecraft:vault",
    "minecraft:crafter",
    "minecraft:heavy_core",
    "minecraft:copper_bulb",
    "minecraft:copper_grate",
    "minecraft:chiseled_copper",
    "minecraft:exposed_copper_door",
    "minecraft:exposed_copper_trapdoor",
    "minecraft:oxidized_copper_door",
    "minecraft:oxidized_copper_trapdoor",
    "minecraft:weathered_copper_door",
    "minecraft:weathered_copper_trapdoor",
    "minecraft:waxed_copper_bulb",
    "minecraft:waxed_copper_grate",
    "minecraft:waxed_chiseled_copper",
    "minecraft:waxed_exposed_copper_door",
    "minecraft:waxed_exposed_copper_trapdoor",
    "minecraft:waxed_oxidized_copper_door",
    "minecraft:waxed_oxidized_copper_trapdoor",
    "minecraft:waxed_weathered_copper_door",
    "minecraft:waxed_weathered_copper_trapdoor",
    "minecraft:tuff_bricks",
    "minecraft:tuff_slab",
    "minecraft:tuff_stairs",
    "minecraft:tuff_wall",
    "minecraft:chiseled_tuff",
    "minecraft:polished_tuff",
    "minecraft:polished_tuff_slab",
    "minecraft:polished_tuff_stairs",
    "minecraft:polished_tuff_wall",
    "minecraft:chiseled_tuff_bricks",
    "minecraft:trial_key",
    "minecraft:ominous_trial_key",
    "minecraft:breeze_rod",
    "minecraft:wind_charge",
    "minecraft:mace",
    "minecraft:ominous_bottle",
    "minecraft:breeze_spawn_egg",
    "minecraft:bogged_spawn_egg",
    "minecraft:pale_oak_log",
    "minecraft:pale_oak_planks",
    "minecraft:pale_oak_sapling",
    "minecraft:creaking_heart",
    "minecraft:resin_clump",
    "minecraft:resin_block",
    "minecraft:resin_brick",
    "minecraft:eyeblossom",
)

VANILLA_1_21_ONLY_PREFIXES_1_20_1: tuple[str, ...] = (
    "minecraft:block.heavy_core.",
    "minecraft:block.copper_bulb.",
    "minecraft:block.copper_grate.",
    "minecraft:block.crafter.",
    "minecraft:block.trial_spawner.",
    "minecraft:block.vault.",
    "minecraft:block.creaking_heart.",
    "minecraft:entity.breeze.",
    "minecraft:entity.wind_charge.",
    "minecraft:entity.creaking.",
    "minecraft:item.mace.",
    "minecraft:item.wind_charge.",
    "minecraft:item.ominous_bottle.",
    "minecraft:item.breeze_rod.",
)

MOD_ID = "molta"
BAND_1201 = "mc-1.20.1"
BAND_26X = "mc-26.x"
OUTPUT_PARTS: tuple[str, str, str] = ("common", "forge", "fabric")
OUTPUT_PARTS_26X: tuple[str, str, str] = ("common", "neoforge", "fabric")
# Version-specific resource overlays for 26.x: 26.1.2/26.2 read the early
# datapack shapes (worldgen/configured_feature with "config", recipe_unlocked
# condition key "recipe"), 26.3/26.4 the renamed shapes (worldgen/feature
# flattened, condition key "recipes").
VERSION_PARTS_26X: tuple[str, str] = ("mcEarly", "mc263Plus")
ALL_PARTS_26X: tuple[str, ...] = OUTPUT_PARTS_26X + VERSION_PARTS_26X
PACK_FORMAT_1201 = 15
PACK_DESCRIPTION = "Molta"

# Band-specific allowlists for external-mod item ids used by generated compat
# recipes (data/molta/recipe/compat/**). A recipe id is accepted for a band
# only when its namespace is one of the compat mods below and the full id is
# listed for that band. 1.20.1 is the baseline; newer bands add ids that did not
# exist in 1.20.1 (for example Refined Storage's quartz_enriched_copper).
COMPAT_MOD_NAMESPACES: tuple[str, ...] = (
    "create",
    "ae2",
    "farmersdelight",
    "refinedstorage",
    "mekanism",
    "immersiveengineering",
)

_COMPAT_BASE_ITEM_IDS: dict[str, frozenset[str]] = {
    "create": frozenset(
        {
            "create:andesite_alloy",
            "create:copper_casing",
            "create:brass_casing",
            "create:zinc_ingot",
            "create:brass_ingot",
            "create:crushed_raw_iron",
            "create:crushed_raw_gold",
            "create:crushed_raw_copper",
            "create:crushed_raw_zinc",
            "create:experience_nugget",
            "create:shaft",
            "create:cogwheel",
            "create:large_cogwheel",
            "create:water_wheel",
            "create:crushing_wheel",
            "create:millstone",
            "create:mechanical_press",
            "create:mechanical_mixer",
            "create:empty_blaze_burner",
        }
    ),
    "ae2": frozenset(
        {
            "ae2:sky_stone_block",
            "ae2:sky_dust",
            "ae2:certus_quartz_crystal",
            "ae2:certus_quartz_dust",
            "ae2:fluix_crystal",
            "ae2:fluix_dust",
            "ae2:silicon",
            "ae2:logic_processor",
            "ae2:calculation_processor",
            "ae2:engineering_processor",
            "ae2:formation_core",
            "ae2:annihilation_core",
        }
    ),
    "farmersdelight": frozenset(
        {
            "farmersdelight:cabbage",
            "farmersdelight:cabbage_leaf",
            "farmersdelight:cabbage_seeds",
            "farmersdelight:rice_panicle",
            "farmersdelight:rice",
            "farmersdelight:cooked_rice",
            "farmersdelight:straw",
            "farmersdelight:tomato",
            "farmersdelight:tomato_sauce",
            "farmersdelight:onion",
            "farmersdelight:pie_crust",
            "farmersdelight:wheat_dough",
            "farmersdelight:rope",
            "farmersdelight:canvas",
            "farmersdelight:cutting_board",
            "farmersdelight:stove",
            "farmersdelight:cooking_pot",
            "farmersdelight:skillet",
        }
    ),
    "refinedstorage": frozenset(
        {
            "refinedstorage:quartz_enriched_iron",
            "refinedstorage:quartz_enriched_iron_block",
            "refinedstorage:silicon",
            "refinedstorage:processor_binding",
            "refinedstorage:processor_printing",
            "refinedstorage:raw_processor",
        }
    ),
    "mekanism": frozenset(
        {
            "mekanism:ingot_steel",
            "mekanism:dust_steel",
            "mekanism:ingot_osmium",
            "mekanism:raw_osmium",
            "mekanism:dust_osmium",
            "mekanism:ingot_tin",
            "mekanism:raw_tin",
            "mekanism:dust_tin",
            "mekanism:nugget_tin",
            "mekanism:ingot_lead",
            "mekanism:raw_lead",
            "mekanism:dust_lead",
            "mekanism:nugget_lead",
            "mekanism:ingot_uranium",
            "mekanism:dust_uranium",
            "mekanism:dust_sulfur",
        }
    ),
    "immersiveengineering": frozenset(
        {
            "immersiveengineering:ingot_steel",
            "immersiveengineering:dust_steel",
            "immersiveengineering:plate_steel",
            "immersiveengineering:stick_steel",
            "immersiveengineering:ingot_aluminum",
            "immersiveengineering:dust_aluminum",
            "immersiveengineering:plate_aluminum",
            "immersiveengineering:ingot_lead",
            "immersiveengineering:dust_lead",
            "immersiveengineering:plate_lead",
            "immersiveengineering:ingot_silver",
            "immersiveengineering:dust_silver",
            "immersiveengineering:plate_silver",
            "immersiveengineering:ingot_nickel",
            "immersiveengineering:dust_nickel",
            "immersiveengineering:plate_nickel",
            "immersiveengineering:ingot_uranium",
            "immersiveengineering:dust_uranium",
            "immersiveengineering:plate_uranium",
            "immersiveengineering:ingot_constantan",
            "immersiveengineering:ingot_electrum",
            "immersiveengineering:dust_sulfur",
            "immersiveengineering:coal_coke",
            "immersiveengineering:dust_coke",
            "immersiveengineering:wire_copper",
            "immersiveengineering:wire_electrum",
            "immersiveengineering:wire_aluminum",
            "immersiveengineering:wire_steel",
            "immersiveengineering:slag",
        }
    ),
}

_POST_1_20_1_COMPAT_ADDITIONS: dict[str, frozenset[str]] = {
    "refinedstorage": frozenset({"refinedstorage:quartz_enriched_copper"}),
}


def _compat_allowlist(additions: dict[str, frozenset[str]] | None) -> dict[str, frozenset[str]]:
    table = dict(_COMPAT_BASE_ITEM_IDS)
    if additions:
        for modid, ids in additions.items():
            table[modid] = table.get(modid, frozenset()) | ids
    return table


COMPAT_ALLOWED_ITEM_IDS: dict[str, dict[str, frozenset[str]]] = {
    "1.20.1": _compat_allowlist(None),
    "1.21.1": _compat_allowlist(_POST_1_20_1_COMPAT_ADDITIONS),
    "26.x": _compat_allowlist(_POST_1_20_1_COMPAT_ADDITIONS),
}

# 26.x Ingredient codec accepts only string ingredients ("ns:id" / "#ns:tag").
# These recipe keys hold Ingredient values (a direct object, a list of
# objects, or a map of pattern symbol -> object).
INGREDIENT_KEYS_26X: frozenset[str] = frozenset(
    {
        "key",
        "ingredient",
        "ingredients",
        "input",
        "inputs",
        "input_a",
        "input_b",
        "cast",
        "base",
        "addition",
        "template",
        "primary_ingredient",
        "secondary_ingredient",
    }
)

SKIPPED_COMMON_MAIN_26X: frozenset[str] = frozenset(
    {
        "META-INF/accesstransformer.cfg",
        "logo.png",
        "molta.accesswidener",
        "pack.mcmeta",
    }
)

SKIPPED_MAIN_METADATA: frozenset[str] = frozenset(
    {
        "META-INF/accesstransformer.cfg",
        "logo.png",
        "molta.accesswidener",
        "fabric.mod.json",
        "molta.fabric.mixins.json",
    }
)

TAG_DIR_PLURALS: dict[str, str] = {
    "block": "blocks",
    "item": "items",
    "fluid": "fluids",
    "entity_type": "entity_types",
    "game_event": "game_events",
}

DATA_DIR_PLURALS: dict[str, str] = {
    "recipe": "recipes",
    "loot_table": "loot_tables",
    "advancement": "advancements",
    "structure": "structures",
}

RECIPE_RESULT_ITEM_TYPES: frozenset[str] = frozenset(
    {
        "minecraft:crafting_shaped",
        "minecraft:crafting_shapeless",
        "minecraft:smithing_transform",
    }
)

# 1.20.1 parses these with SingleItemRecipe.Serializer: "result" must be the
# plain item id string and "count" sits at the top level of the recipe JSON.
RECIPE_RESULT_STRING_TYPES: frozenset[str] = frozenset(
    {
        "minecraft:stonecutting",
    }
)

RECIPE_COOKING_TYPES: frozenset[str] = frozenset(
    {
        "minecraft:smelting",
        "minecraft:blasting",
        "minecraft:smoking",
        "minecraft:campfire_cooking",
    }
)

CONDITION_KEYS: tuple[str, str] = ("neoforge:conditions", "fabric:load_conditions")

# Matches c: tag references without matching the tail of another namespace
# such as fabric:tags_populated. Group 1 is the optional leading '#'.
C_REF_RE = re.compile(r"(?<![A-Za-z0-9_:/.-])(#?)c:([a-z0-9_./-]+)")
VANILLA_TOKEN_RE = re.compile(r"minecraft:[A-Za-z0-9_./-]+")


@dataclass
class FallbackTracker:
    applied: Counter[str] = field(default_factory=Counter)

    def record(self, old_id: str) -> None:
        self.applied[old_id] += 1


@dataclass
class AuditResult:
    scanned_json: int = 0
    scanned_nbt: int = 0
    occurrences: Counter[str] = field(default_factory=Counter)
    files: dict[str, set[str]] = field(default_factory=lambda: defaultdict(set))


@dataclass
class Stats:
    recipes_total: int = 0
    recipes_common: int = 0
    recipes_forge: int = 0
    recipes_fabric: int = 0
    recipes_conditional: int = 0
    recipes_plain_c: int = 0
    custom_recipes: int = 0
    vanilla_result_id_to_item: int = 0
    single_item_result_to_string: int = 0
    vanilla_cooking_result_to_string: int = 0
    conditions_forge: int = 0
    fabric_conditions_kept: int = 0
    loot_tables: int = 0
    loot_match_tool_enchantments: int = 0
    advancements: int = 0
    adv_display_icons: int = 0
    adv_item_predicates: int = 0
    adv_telemetry_removed: int = 0
    tags_total: int = 0
    c_tags_declared: int = 0
    c_tags_placeholders: int = 0
    forge_tag_mirrors: int = 0
    growth_mist_split: int = 0
    tag_fallback_dropped: int = 0
    tag_fallback_replaced: int = 0
    sound_fallback_replacements: int = 0
    biome_modifiers: int = 0
    neoforge_data_maps_skipped: int = 0
    worldgen_files: int = 0
    guide_files: int = 0
    structure_files: int = 0
    skipped_main_metadata: int = 0
    main_assets_copied: int = 0
    generated_assets_copied: int = 0
    sounds_rewritten: int = 0
    render_type_files: int = 0
    gui_light_files: int = 0


@dataclass
class Stats26x:
    recipes_stringified: int = 0
    ingredients_item_to_string: int = 0
    ingredients_tag_to_string: int = 0
    model_item_sources: int = 0
    item_model_defs: int = 0
    item_model_defs_special: int = 0
    item_model_overrides: list[str] = field(default_factory=list)
    stripped_builtin_entity_parents: int = 0
    common_main_files: int = 0
    common_generated_files: int = 0
    early_version_files: int = 0
    late_version_files: int = 0
    neoforge_files: int = 0
    fabric_files: int = 0


@dataclass
class OutputPlan:
    name: str
    root: Path
    files: dict[Path, bytes] = field(default_factory=dict)
    sources: dict[Path, str] = field(default_factory=dict)

    def add_bytes(self, relpath: Path | str, content: bytes, source: str) -> None:
        rel = Path(relpath)
        if rel.is_absolute() or not rel.parts or ".." in rel.parts:
            raise ValueError(f"Invalid output path in {self.name}: {relpath!r}")
        if rel in self.files:
            raise ValueError(
                f"Duplicate output path in {self.name}: {rel} "
                f"(existing: {self.sources[rel]}, new: {source})"
            )
        self.files[rel] = content
        self.sources[rel] = source

    def add_json(self, relpath: Path | str, obj: Any, source: str) -> None:
        self.add_bytes(relpath, serialize_json(obj), source)

    def write(self) -> None:
        self.root.mkdir(parents=True, exist_ok=True)
        for rel in sorted(self.files):
            target = self.root / rel
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(self.files[rel])


def serialize_json(obj: Any) -> bytes:
    return (json.dumps(obj, indent=2, ensure_ascii=False) + "\n").encode("utf-8")


def load_json(path: Path) -> Any:
    return json.loads(path.read_text(encoding="utf-8"))


def walk_string_values(value: Any) -> Iterable[str]:
    if isinstance(value, dict):
        for item in value.values():
            yield from walk_string_values(item)
    elif isinstance(value, list):
        for item in value:
            yield from walk_string_values(item)
    elif isinstance(value, str):
        yield value


def walk_string_values_with_path(
    value: Any, path: tuple[Any, ...] = ()
) -> Iterable[tuple[tuple[Any, ...], str]]:
    if isinstance(value, dict):
        for key, item in value.items():
            yield from walk_string_values_with_path(item, path + (key,))
    elif isinstance(value, list):
        for index, item in enumerate(value):
            yield from walk_string_values_with_path(item, path + (index,))
    elif isinstance(value, str):
        yield path, value


def iter_all_json_strings(value: Any) -> Iterable[str]:
    if isinstance(value, dict):
        for key, item in value.items():
            if isinstance(key, str):
                yield key
            yield from iter_all_json_strings(item)
    elif isinstance(value, list):
        for item in value:
            yield from iter_all_json_strings(item)
    elif isinstance(value, str):
        yield value


def is_1_21_only_vanilla_id(token: str) -> bool:
    if token in VANILLA_ID_FALLBACKS_1_20_1:
        return True
    if token in VANILLA_1_21_ONLY_IDS_1_20_1:
        return True
    return token.startswith(VANILLA_1_21_ONLY_PREFIXES_1_20_1)


COMPAT_ID_RE = re.compile(r"^([a-z0-9_.-]+):([a-z0-9_./-]+)$")


class CompatRecipeIdError(ValueError):
    """Raised when a compat recipe references an external id not allowed in a band."""


def validate_compat_recipe_ids(
    recipe: Any, band: str, recipe_id: str = "<recipe>"
) -> tuple[str, ...]:
    """Validate every external-mod item id in a compat recipe against the band allowlist.

    Returns the sorted external ids found. Raises CompatRecipeIdError with the
    offending ids when any id is absent from the band's allowlist.
    """
    if band not in COMPAT_ALLOWED_ITEM_IDS:
        raise ValueError(
            f"Unknown Minecraft band {band!r}; expected one of {sorted(COMPAT_ALLOWED_ITEM_IDS)}"
        )
    allowed = COMPAT_ALLOWED_ITEM_IDS[band]
    external_ids: set[str] = set()
    for text in walk_string_values(recipe):
        match = COMPAT_ID_RE.match(text)
        if match and match.group(1) in COMPAT_MOD_NAMESPACES:
            external_ids.add(text)
    problems = sorted(
        full_id
        for full_id in external_ids
        if full_id not in allowed.get(full_id.split(":", 1)[0], frozenset())
    )
    if problems:
        raise CompatRecipeIdError(
            f"compat recipe {recipe_id} uses external mod id(s) not allowed for MC {band}: "
            + ", ".join(problems)
        )
    return tuple(sorted(external_ids))


def validate_compat_recipes_dir(recipe_root: Path, band: str) -> int:
    """Validate all JSON recipes under recipe_root/compat for one band; returns file count."""
    compat_root = recipe_root / "compat"
    if not compat_root.is_dir():
        return 0
    count = 0
    for path in sorted(compat_root.rglob("*.json")):
        raw = load_json(path)
        rel = path.relative_to(recipe_root).as_posix()
        validate_compat_recipe_ids(raw, band, rel)
        count += 1
    return count


def rewrite_c_refs_to_forge(text: str) -> str:
    return C_REF_RE.sub(
        lambda match: f"{match.group(1)}forge:{match.group(2)}", text
    )


def convert_to_forge_strings(value: Any) -> Any:
    if isinstance(value, dict):
        return {key: convert_to_forge_strings(item) for key, item in value.items()}
    if isinstance(value, list):
        return [convert_to_forge_strings(item) for item in value]
    if isinstance(value, str):
        text = rewrite_c_refs_to_forge(value)
        if text.startswith("neoforge:"):
            text = "forge:" + text[len("neoforge:") :]
        return text
    return value


def rewrite_tag_json_to_forge(tag_obj: dict[str, Any]) -> dict[str, Any]:
    out = copy.deepcopy(tag_obj)
    values = out.get("values")
    if not isinstance(values, list):
        raise ValueError("Tag JSON has no 'values' list")
    rewritten: list[Any] = []
    for entry in values:
        if isinstance(entry, str):
            rewritten.append(rewrite_c_refs_to_forge(entry))
        elif isinstance(entry, dict):
            new_entry = dict(entry)
            if isinstance(new_entry.get("id"), str):
                new_entry["id"] = rewrite_c_refs_to_forge(new_entry["id"])
            rewritten.append(new_entry)
        else:
            rewritten.append(entry)
    out["values"] = rewritten
    return out


def apply_tag_fallback(
    entry: str, tracker: FallbackTracker, stats: Stats
) -> str | None:
    prefix = "#" if entry.startswith("#") else ""
    bare = entry[1:] if prefix else entry
    if bare not in VANILLA_ID_FALLBACKS_1_20_1:
        return entry
    replacement = VANILLA_ID_FALLBACKS_1_20_1[bare]
    tracker.record(bare)
    if replacement is None:
        stats.tag_fallback_dropped += 1
        return None
    stats.tag_fallback_replaced += 1
    return prefix + replacement


def convert_tag_values(
    tag_obj: Any, tracker: FallbackTracker, stats: Stats
) -> dict[str, Any]:
    if not isinstance(tag_obj, dict):
        raise ValueError("Tag JSON root must be an object")
    out = copy.deepcopy(tag_obj)
    values = out.get("values")
    if not isinstance(values, list):
        raise ValueError("Tag JSON has no 'values' list")
    converted: list[Any] = []
    for entry in values:
        if isinstance(entry, str):
            new_entry = apply_tag_fallback(entry, tracker, stats)
            if new_entry is not None:
                converted.append(new_entry)
        elif isinstance(entry, dict):
            new_entry = dict(entry)
            raw_id = new_entry.get("id")
            if isinstance(raw_id, str):
                replaced_id = apply_tag_fallback(raw_id, tracker, stats)
                if replaced_id is None:
                    continue
                new_entry["id"] = replaced_id
            converted.append(new_entry)
        else:
            converted.append(entry)
    out["values"] = converted
    return out


def rewrite_sound_fallbacks(
    value: Any, tracker: FallbackTracker, stats: Stats
) -> Any:
    if isinstance(value, dict):
        out: dict[str, Any] = {}
        for key, item in value.items():
            if isinstance(item, str) and item in VANILLA_ID_FALLBACKS_1_20_1:
                replacement = VANILLA_ID_FALLBACKS_1_20_1[item]
                if replacement is None:
                    raise ValueError(f"Cannot drop sound event fallback: {item}")
                out[key] = replacement
                tracker.record(item)
                stats.sound_fallback_replacements += 1
            else:
                out[key] = rewrite_sound_fallbacks(item, tracker, stats)
        return out
    if isinstance(value, list):
        return [rewrite_sound_fallbacks(item, tracker, stats) for item in value]
    return value


def count_model_keys(data: bytes, stats: Stats) -> None:
    if b'"render_type"' in data:
        stats.render_type_files += 1
    if b'"gui_light"' in data:
        stats.gui_light_files += 1


def recipe_has_conditions(recipe: Any) -> bool:
    if not isinstance(recipe, dict):
        raise ValueError("Recipe JSON root must be an object")
    return any(key in recipe for key in CONDITION_KEYS)


def recipe_has_c_ref(recipe: Any) -> bool:
    return any(C_REF_RE.search(text) for text in walk_string_values(recipe))


def convert_vanilla_recipe_schema(recipe: dict[str, Any], stats: Stats) -> None:
    recipe_type = recipe.get("type")
    if recipe_type in RECIPE_RESULT_STRING_TYPES:
        result = recipe.get("result")
        if isinstance(result, dict) and "id" in result:
            extras = set(result) - {"id", "count"}
            if extras:
                raise ValueError(f"Unsupported single-item result fields: {sorted(extras)}")
            count = result.get("count", 1)
            if not isinstance(count, int) or isinstance(count, bool) or count < 1:
                raise ValueError(f"Single-item result count must be a positive int: {result}")
            recipe["result"] = result["id"]
            recipe["count"] = count
            stats.single_item_result_to_string += 1
        elif isinstance(result, str):
            count = recipe.get("count", 1)
            if not isinstance(count, int) or isinstance(count, bool) or count < 1:
                raise ValueError(f"Single-item recipe count must be a positive int: {count}")
            recipe["count"] = count
        else:
            raise ValueError(f"Unsupported single-item result: {result!r}")
    elif recipe_type in RECIPE_RESULT_ITEM_TYPES:
        result = recipe.get("result")
        if isinstance(result, dict) and "id" in result:
            new_result: dict[str, Any] = {}
            for key, value in result.items():
                if key == "id":
                    new_result["item"] = value
                else:
                    new_result[key] = value
            recipe["result"] = new_result
            stats.vanilla_result_id_to_item += 1
    elif recipe_type in RECIPE_COOKING_TYPES:
        result = recipe.get("result")
        if isinstance(result, dict) and "id" in result:
            if result.get("count", 1) != 1:
                raise ValueError(f"Cooking result count must be 1: {result}")
            extras = set(result) - {"id", "count"}
            if extras:
                raise ValueError(f"Unsupported cooking result fields: {sorted(extras)}")
            recipe["result"] = result["id"]
            stats.vanilla_cooking_result_to_string += 1


def build_forge_recipe(recipe: dict[str, Any], stats: Stats) -> dict[str, Any]:
    out: dict[str, Any] = {}
    for key, value in recipe.items():
        if key == "fabric:load_conditions":
            continue
        if key == "neoforge:conditions":
            if "conditions" in recipe:
                raise ValueError("Recipe already has a top-level 'conditions' key")
            out["conditions"] = copy.deepcopy(value)
            stats.conditions_forge += 1
        elif key == "conditions":
            raise ValueError("Unexpected pre-existing 'conditions' key in recipe")
        else:
            out[key] = copy.deepcopy(value)
    return convert_to_forge_strings(out)


def _neoforge_condition_to_fabric(cond: Any) -> dict[str, Any]:
    if not isinstance(cond, dict):
        raise ValueError(f"Unsupported NeoForge condition node: {cond!r}")
    ctype = cond.get("type")
    if ctype == "neoforge:not":
        inner = cond.get("value")
        if isinstance(inner, dict) and inner.get("type") == "neoforge:tag_empty":
            tag = inner.get("tag")
            if not isinstance(tag, str) or not tag:
                raise ValueError(f"Invalid tag_empty condition: {cond!r}")
            return {"condition": "fabric:tags_populated", "values": [tag]}
        return {"condition": "fabric:not", "value": _neoforge_condition_to_fabric(inner)}
    if ctype == "neoforge:mod_loaded":
        modid = cond.get("modid")
        if not isinstance(modid, str) or not modid:
            raise ValueError(f"Invalid mod_loaded condition: {cond!r}")
        return {"condition": "fabric:all_mods_loaded", "values": [modid]}
    if ctype == "neoforge:and":
        values = cond.get("values")
        if not isinstance(values, list):
            raise ValueError(f"Invalid and condition: {cond!r}")
        return {
            "condition": "fabric:and",
            "values": [_neoforge_condition_to_fabric(v) for v in values],
        }
    if ctype == "neoforge:or":
        values = cond.get("values")
        if not isinstance(values, list):
            raise ValueError(f"Invalid or condition: {cond!r}")
        return {
            "condition": "fabric:or",
            "values": [_neoforge_condition_to_fabric(v) for v in values],
        }
    if ctype == "neoforge:tag_empty":
        tag = cond.get("tag")
        if not isinstance(tag, str) or not tag:
            raise ValueError(f"Invalid tag_empty condition: {cond!r}")
        return {
            "condition": "fabric:not",
            "value": {"condition": "fabric:tags_populated", "values": [tag]},
        }
    raise ValueError(f"Unsupported NeoForge condition for Fabric translation: {cond!r}")


def neoforge_conditions_to_fabric(conditions: Any) -> list[dict[str, Any]]:
    if not isinstance(conditions, list):
        raise ValueError(f"neoforge:conditions must be a list: {conditions!r}")
    return [_neoforge_condition_to_fabric(c) for c in conditions]


def ensure_fabric_load_conditions(recipe: dict[str, Any]) -> bool:
    """Populate fabric:load_conditions from neoforge:conditions when absent or stale."""
    neo = recipe.get("neoforge:conditions")
    if not neo:
        return False
    expected = neoforge_conditions_to_fabric(neo)
    if recipe.get("fabric:load_conditions") == expected:
        return False
    # Place fabric:load_conditions right after neoforge:conditions for clean diffs.
    rebuilt: dict[str, Any] = {}
    for k, v in recipe.items():
        if k == "fabric:load_conditions":
            continue
        rebuilt[k] = v
        if k == "neoforge:conditions":
            rebuilt["fabric:load_conditions"] = expected
    recipe.clear()
    recipe.update(rebuilt)
    return True


def sync_canonical_fabric_conditions(root: Path, dry_run: bool) -> tuple[int, int]:
    recipe_root = root / "common" / "src" / "generated" / "resources" / "data" / MOD_ID / "recipe"
    scanned = 0
    updated = 0
    if not recipe_root.exists():
        return scanned, updated
    for path in sorted(recipe_root.rglob("*.json")):
        raw = load_json(path)
        if not isinstance(raw, dict):
            continue
        scanned += 1
        if ensure_fabric_load_conditions(raw):
            updated += 1
            if not dry_run:
                path.write_text(json.dumps(raw, indent=2) + "\n", encoding="utf-8")
    return scanned, updated


FABRIC_1201_BRIDGE_METALS: tuple[str, ...] = (
    "iron", "copper", "gold", "tin", "lead", "bronze",
    "zinc", "silver", "nickel", "aluminum", "osmium", "uranium",
    "brass", "electrum", "invar", "constantan", "steel",
)
FABRIC_1201_BRIDGE_KINDS: tuple[tuple[str, str], ...] = (
    ("ingots", "{m}_ingots"),
    ("raw_materials", "raw_{m}_ores"),
    ("ores", "{m}_ores"),
    ("dusts", "{m}_dusts"),
    ("plates", "{m}_plates"),
    ("nuggets", "{m}_nuggets"),
    ("rods", "{m}_rods"),
    ("storage_blocks", "{m}_blocks"),
)


def add_fabric_1201_c_tag_bridges(plans: dict[str, OutputPlan]) -> int:
    """Bridge modern c:<kind>/<metal> tags to legacy Fabric v1 c:<metal>_<kind> tags."""
    common_plan = plans["common"]
    fabric_plan = plans["fabric"]
    added = 0
    for kind, legacy_tpl in FABRIC_1201_BRIDGE_KINDS:
        for metal in FABRIC_1201_BRIDGE_METALS:
            rel = Path("data") / "c" / "tags" / "items" / kind / f"{metal}.json"
            legacy_ref = {"id": f"#c:{legacy_tpl.format(m=metal)}", "required": False}
            if rel in common_plan.files:
                existing = json.loads(common_plan.files[rel].decode("utf-8"))
                values = existing.setdefault("values", [])
                if legacy_ref not in values and legacy_ref["id"] not in values:
                    values.append(legacy_ref)
                    common_plan.files[rel] = (json.dumps(existing, indent=2) + "\n").encode("utf-8")
                    added += 1
            elif rel in fabric_plan.files:
                existing = json.loads(fabric_plan.files[rel].decode("utf-8"))
                values = existing.setdefault("values", [])
                if legacy_ref not in values and legacy_ref["id"] not in values:
                    values.append(legacy_ref)
                    fabric_plan.files[rel] = (json.dumps(existing, indent=2) + "\n").encode("utf-8")
                    added += 1
            else:
                payload = {"replace": False, "values": [legacy_ref]}
                fabric_plan.add_json(rel, payload, "fabric-1201-c-tag-bridge")
                added += 1
    # Fabric 1.20.1 fabric-convention-tags-v1 does not define c:seeds; populate
    # vanilla seeds so plant_oil and catalyst_oil recipes work without other mods.
    seeds_rel = Path("data") / "c" / "tags" / "items" / "seeds.json"
    vanilla_seeds = [
        "minecraft:wheat_seeds",
        "minecraft:beetroot_seeds",
        "minecraft:melon_seeds",
        "minecraft:pumpkin_seeds",
        "minecraft:torchflower_seeds",
        "minecraft:pitcher_pod",
    ]
    if seeds_rel in common_plan.files:
        existing = json.loads(common_plan.files[seeds_rel].decode("utf-8"))
        values = existing.setdefault("values", [])
        changed = False
        for seed_id in vanilla_seeds:
            if seed_id not in values:
                values.append(seed_id)
                changed = True
        if changed:
            common_plan.files[seeds_rel] = (json.dumps(existing, indent=2) + "\n").encode("utf-8")
            added += 1
    else:
        fabric_plan.add_json(
            seeds_rel, {"replace": False, "values": vanilla_seeds}, "fabric-1201-c-seeds"
        )
        added += 1
    return added


def build_fabric_recipe(recipe: dict[str, Any], stats: Stats) -> dict[str, Any]:
    working = copy.deepcopy(recipe)
    if "neoforge:conditions" in working and "fabric:load_conditions" not in working:
        ensure_fabric_load_conditions(working)
    out = {
        key: copy.deepcopy(value)
        for key, value in working.items()
        if key != "neoforge:conditions"
    }
    if "fabric:load_conditions" in out:
        stats.fabric_conditions_kept += 1
    return out


def convert_loot_table(obj: Any, stats: Stats) -> Any:
    def walk(node: Any) -> Any:
        if isinstance(node, dict):
            if node.get("condition") == "minecraft:match_tool":
                predicate = node.get("predicate")
                if isinstance(predicate, dict):
                    predicates = predicate.get("predicates")
                    if isinstance(predicates, dict):
                        enchants = predicates.get("minecraft:enchantments")
                        if isinstance(enchants, list):
                            converted_enchants: list[Any] = []
                            for entry in enchants:
                                if isinstance(entry, dict) and "enchantments" in entry:
                                    new_entry: dict[str, Any] = {}
                                    for key, value in entry.items():
                                        if key == "enchantments":
                                            new_entry["enchantment"] = value
                                        else:
                                            new_entry[key] = value
                                    converted_enchants.append(new_entry)
                                    stats.loot_match_tool_enchantments += 1
                                else:
                                    converted_enchants.append(entry)
                            predicates["minecraft:enchantments"] = converted_enchants
            return {key: walk(value) for key, value in node.items()}
        if isinstance(node, list):
            return [walk(item) for item in node]
        return node

    return walk(copy.deepcopy(obj))


def convert_advancement(obj: Any, stats: Stats) -> Any:
    if not isinstance(obj, dict):
        raise ValueError("Advancement JSON root must be an object")
    out = copy.deepcopy(obj)
    if "sends_telemetry_event" in out:
        del out["sends_telemetry_event"]
        stats.adv_telemetry_removed += 1

    display = out.get("display")
    if isinstance(display, dict):
        icon = display.get("icon")
        if isinstance(icon, dict) and "id" in icon:
            new_icon: dict[str, Any] = {}
            for key, value in icon.items():
                if key == "id":
                    new_icon["item"] = value
                elif key == "count" and value == 1:
                    continue
                else:
                    new_icon[key] = value
            display["icon"] = new_icon
            stats.adv_display_icons += 1

    def walk_items(node: Any) -> Any:
        if isinstance(node, dict):
            out_node: dict[str, Any] = {}
            for key, value in node.items():
                if key == "items" and isinstance(value, str):
                    out_node[key] = [value]
                    stats.adv_item_predicates += 1
                else:
                    out_node[key] = walk_items(value)
            return out_node
        if isinstance(node, list):
            return [walk_items(item) for item in node]
        return node

    return walk_items(out)


def pluralize_tag_rel(rel: Path) -> Path:
    parts = list(rel.parts)
    if parts and parts[0] in TAG_DIR_PLURALS:
        parts[0] = TAG_DIR_PLURALS[parts[0]]
    return Path(*parts)


def pluralize_data_rel(rel: Path) -> Path:
    parts = list(rel.parts)
    if parts and parts[0] in DATA_DIR_PLURALS:
        parts[0] = DATA_DIR_PLURALS[parts[0]]
    return Path(*parts)


def discover_c_tags(data_root: Path) -> tuple[dict[str, set[str]], int]:
    declared: dict[str, set[str]] = defaultdict(set)
    file_count = 0
    tags_root = data_root / "c" / "tags"
    if not tags_root.is_dir():
        return declared, 0
    for path in sorted(tags_root.rglob("*.json")):
        rel = path.relative_to(tags_root).with_suffix("")
        if len(rel.parts) < 2:
            raise ValueError(f"Unexpected c tag path: {path}")
        tag_type = rel.parts[0]
        name = "/".join(rel.parts[1:])
        declared[name].add(tag_type)
        file_count += 1
    return declared, file_count


def record_missing_ref(
    missing: dict[str, str],
    name: str,
    tag_type: str,
    source: Path,
) -> None:
    existing = missing.get(name)
    if existing is not None and existing != tag_type:
        raise ValueError(
            f"Missing c:{name} inferred as both {existing} and {tag_type} at {source}"
        )
    missing[name] = tag_type


def infer_recipe_c_ref_type(obj_path: tuple[Any, ...]) -> str:
    if obj_path:
        tail = obj_path[-1]
        if isinstance(tail, str) and (tail == "fluid" or "fluid" in tail):
            return "fluid"
    return "item"


def discover_missing_unconditional_c_tags(
    data_root: Path, declared: dict[str, set[str]]
) -> dict[str, str]:
    declared_names = set(declared)
    missing: dict[str, str] = {}

    recipe_root = data_root / MOD_ID / "recipe"
    if recipe_root.is_dir():
        for path in sorted(recipe_root.rglob("*.json")):
            recipe = load_json(path)
            if recipe_has_conditions(recipe):
                continue
            for obj_path, text in walk_string_values_with_path(recipe):
                for match in C_REF_RE.finditer(text):
                    name = match.group(2)
                    if name in declared_names:
                        continue
                    tag_type = infer_recipe_c_ref_type(obj_path)
                    record_missing_ref(missing, name, tag_type, path)

    tag_type_by_dir = {"block": "block", "item": "item", "fluid": "fluid"}
    for path in sorted(data_root.glob("*/tags/**/*.json")):
        rel = path.relative_to(data_root)
        tag_type = tag_type_by_dir.get(rel.parts[2]) if len(rel.parts) > 2 else None
        tag_obj = load_json(path)
        if not isinstance(tag_obj, dict):
            continue
        values = tag_obj.get("values")
        if not isinstance(values, list):
            continue
        for entry in values:
            text: str | None = None
            if isinstance(entry, str):
                text = entry
            elif isinstance(entry, dict) and isinstance(entry.get("id"), str):
                text = entry["id"]
            if text is None:
                continue
            for match in C_REF_RE.finditer(text):
                name = match.group(2)
                if name in declared_names:
                    continue
                if tag_type is None:
                    raise ValueError(
                        f"Cannot infer registry type for missing c:{name} at {path}"
                    )
                record_missing_ref(missing, name, tag_type, path)

    return missing


def plan_tag_file(
    plans: dict[str, OutputPlan],
    stats: Stats,
    tracker: FallbackTracker,
    namespace: str,
    tag_rel: Path,
    source_path: Path,
    source_label: str,
) -> None:
    raw = load_json(source_path)
    stats.tags_total += 1
    plural_rel = pluralize_tag_rel(tag_rel)

    if (
        namespace == MOD_ID
        and tag_rel.as_posix() == "item/growth_mist_plants.json"
    ):
        converted = convert_tag_values(raw, tracker, stats)
        dest_rel = Path("data") / namespace / "tags" / plural_rel
        plans["fabric"].add_json(dest_rel, converted, source_label)
        plans["forge"].add_json(
            dest_rel, rewrite_tag_json_to_forge(converted), source_label
        )
        stats.growth_mist_split += 1
        return

    converted = convert_tag_values(raw, tracker, stats)
    common_rel = Path("data") / namespace / "tags" / plural_rel
    plans["common"].add_json(common_rel, converted, source_label)

    if namespace == "c":
        forge_rel = Path("data") / "forge" / "tags" / plural_rel
        plans["forge"].add_json(
            forge_rel, rewrite_tag_json_to_forge(converted), source_label
        )
        stats.forge_tag_mirrors += 1


def add_c_tag_placeholders(
    plans: dict[str, OutputPlan],
    stats: Stats,
    missing: dict[str, str],
) -> None:
    tag_dir_by_type = {"block": "blocks", "item": "items", "fluid": "fluids"}
    for name in sorted(missing):
        tag_type = missing[name]
        if tag_type not in tag_dir_by_type:
            raise ValueError(f"Unsupported c tag registry type: {tag_type}")
        rel = Path(tag_dir_by_type[tag_type]) / Path(name + ".json")
        placeholder = {"values": []}
        label = f"placeholder:c:{name}"
        plans["common"].add_json(
            Path("data") / "c" / "tags" / rel, placeholder, label
        )
        plans["forge"].add_json(
            Path("data") / "forge" / "tags" / rel, placeholder, label
        )
        stats.c_tags_placeholders += 1
        stats.forge_tag_mirrors += 1


def generated_resources_root(band_root: Path, part: str) -> Path:
    return band_root / part / "src" / "generated" / "resources"


def plan_main_resources(
    root: Path,
    common_plan: OutputPlan,
    stats: Stats,
    tracker: FallbackTracker,
) -> None:
    main_root = root / "common" / "src" / "main" / "resources"
    if not main_root.is_dir():
        raise FileNotFoundError(f"Main resources directory not found: {main_root}")

    for path in sorted(main_root.rglob("*")):
        if not path.is_file():
            continue
        rel = path.relative_to(main_root)
        rel_str = rel.as_posix()
        label = f"main:{rel_str}"

        if rel_str in SKIPPED_MAIN_METADATA:
            stats.skipped_main_metadata += 1
            continue

        if rel.parts[0] == "assets":
            if rel_str == "assets/molta/sounds.json":
                raw = json.loads(path.read_text(encoding="utf-8"))
                rewritten = rewrite_sound_fallbacks(raw, tracker, stats)
                common_plan.add_json(rel, rewritten, label)
                stats.sounds_rewritten += 1
            else:
                data = path.read_bytes()
                common_plan.add_bytes(rel, data, label)
                stats.main_assets_copied += 1
                if path.suffix.lower() == ".json":
                    count_model_keys(data, stats)
            continue

        if rel.parts[:3] == ("data", MOD_ID, "kuronami_guide"):
            common_plan.add_bytes(rel, path.read_bytes(), label)
            stats.guide_files += 1
            continue

        if rel.parts[:3] == ("data", MOD_ID, "structure"):
            rest = Path(*rel.parts[3:]) if len(rel.parts) > 3 else Path("")
            if not rest.parts:
                raise ValueError(f"Unexpected structure path: {rel_str}")
            dest = Path("data") / MOD_ID / "structures" / rest
            common_plan.add_bytes(dest, path.read_bytes(), label)
            stats.structure_files += 1
            continue

        raise ValueError(f"Unexpected main resource: {rel_str}")


def plan_generated_assets(
    gen_root: Path,
    common_plan: OutputPlan,
    stats: Stats,
) -> None:
    assets_root = gen_root / "assets"
    if not assets_root.is_dir():
        return
    for path in sorted(assets_root.rglob("*")):
        if not path.is_file():
            continue
        rel = path.relative_to(gen_root)
        data = path.read_bytes()
        common_plan.add_bytes(rel, data, f"generated:{rel.as_posix()}")
        stats.generated_assets_copied += 1
        if path.suffix.lower() == ".json":
            count_model_keys(data, stats)


def plan_generated_data(
    data_root: Path,
    plans: dict[str, OutputPlan],
    stats: Stats,
    tracker: FallbackTracker,
) -> None:
    declared_c_tags, c_tag_file_count = discover_c_tags(data_root)
    stats.c_tags_declared = c_tag_file_count
    missing_c_tags = discover_missing_unconditional_c_tags(data_root, declared_c_tags)

    for path in sorted(data_root.rglob("*")):
        if not path.is_file():
            continue
        rel = path.relative_to(data_root)
        parts = rel.parts
        if len(parts) < 2:
            raise ValueError(f"Unexpected data path: {rel}")
        namespace = parts[0]
        label = f"generated:data/{rel.as_posix()}"

        if namespace == MOD_ID:
            subset = parts[1]
            if subset == "tags":
                plan_tag_file(
                    plans,
                    stats,
                    tracker,
                    namespace,
                    Path(*parts[2:]),
                    path,
                    label,
                )
                continue

            if subset == "recipe":
                raw = load_json(path)
                if not isinstance(raw, dict):
                    raise ValueError(f"Recipe root must be an object: {path}")
                stats.recipes_total += 1
                base = copy.deepcopy(raw)
                convert_vanilla_recipe_schema(base, stats)
                recipe_type = base.get("type")
                if not isinstance(recipe_type, str):
                    raise ValueError(f"Recipe has no string type: {path}")
                if not recipe_type.startswith("minecraft:"):
                    stats.custom_recipes += 1
                has_conditions = recipe_has_conditions(raw)
                has_c_ref = recipe_has_c_ref(raw)
                if has_conditions:
                    stats.recipes_conditional += 1
                dest_rel = (
                    Path("data")
                    / namespace
                    / pluralize_data_rel(Path(*parts[1:]))
                )
                if not (has_conditions or has_c_ref):
                    plans["common"].add_json(dest_rel, base, label)
                    stats.recipes_common += 1
                else:
                    plans["forge"].add_json(
                        dest_rel, build_forge_recipe(base, stats), label
                    )
                    stats.recipes_forge += 1
                    plans["fabric"].add_json(
                        dest_rel, build_fabric_recipe(base, stats), label
                    )
                    stats.recipes_fabric += 1
                    if not has_conditions:
                        stats.recipes_plain_c += 1
                continue

            if subset == "loot_table":
                raw = load_json(path)
                converted = convert_loot_table(raw, stats)
                stats.loot_tables += 1
                dest_rel = (
                    Path("data")
                    / namespace
                    / pluralize_data_rel(Path(*parts[1:]))
                )
                plans["common"].add_json(dest_rel, converted, label)
                continue

            if subset == "advancement":
                raw = load_json(path)
                converted = convert_advancement(raw, stats)
                stats.advancements += 1
                dest_rel = (
                    Path("data")
                    / namespace
                    / pluralize_data_rel(Path(*parts[1:]))
                )
                plans["common"].add_json(dest_rel, converted, label)
                continue

            if subset == "worldgen":
                plans["common"].add_bytes(Path("data") / rel, path.read_bytes(), label)
                stats.worldgen_files += 1
                continue

            if subset == "neoforge":
                if len(parts) != 4 or parts[2] != "biome_modifier":
                    raise ValueError(f"Unexpected NeoForge data path: {rel}")
                raw = load_json(path)
                converted = convert_to_forge_strings(raw)
                dest_rel = (
                    Path("data")
                    / namespace
                    / "forge"
                    / "biome_modifier"
                    / parts[3]
                )
                plans["forge"].add_json(dest_rel, converted, label)
                stats.biome_modifiers += 1
                continue

            raise ValueError(f"Unexpected data/{MOD_ID} path: {rel}")

        if namespace in {"c", "minecraft", "create", "curios"}:
            if parts[1] != "tags":
                raise ValueError(f"Unexpected data/{namespace} path: {rel}")
            plan_tag_file(
                plans,
                stats,
                tracker,
                namespace,
                Path(*parts[2:]),
                path,
                label,
            )
            continue

        if namespace == "neoforge":
            if len(parts) >= 3 and parts[1] == "data_maps":
                stats.neoforge_data_maps_skipped += 1
                continue
            raise ValueError(f"Unexpected data/neoforge path: {rel}")

        raise ValueError(f"Unexpected data namespace: {rel}")

    add_c_tag_placeholders(plans, stats, missing_c_tags)
    add_fabric_1201_c_tag_bridges(plans)


def plan_loader_main_resources(
    root: Path,
    plans: dict[str, OutputPlan],
    stats: Stats,
    tracker: FallbackTracker,
) -> None:
    for part in OUTPUT_PARTS:
        if part == "common":
            # common main resources are planned by plan_main_resources.
            continue
        loader_root = root / part / "src" / "main" / "resources"
        if not loader_root.is_dir():
            continue
        for path in sorted(loader_root.rglob("*")):
            if not path.is_file():
                continue
            rel = path.relative_to(loader_root)
            rel_str = rel.as_posix()
            if rel_str in SKIPPED_MAIN_METADATA:
                stats.skipped_main_metadata += 1
                continue
            if not rel.parts or rel.parts[0] != "data":
                raise ValueError(f"Unexpected loader main resource: {rel_str}")
            parts = rel.parts[1:]
            if (
                len(parts) < 3
                or parts[0] not in {"c", "minecraft", "create", "curios"}
                or parts[1] != "tags"
            ):
                raise ValueError(f"Unexpected loader data path: {rel_str}")
            namespace = parts[0]
            tag_rel = Path(*parts[2:])
            raw = load_json(path)
            stats.tags_total += 1
            converted = convert_tag_values(raw, tracker, stats)
            plural_rel = pluralize_tag_rel(tag_rel)
            dest_rel = Path("data") / namespace / "tags" / plural_rel
            plans[part].add_json(
                dest_rel, converted, f"loader:{part}:{rel_str}"
            )


def generated_resources_root_26x(band_root: Path, part: str) -> Path:
    return band_root / part / "src" / "generated" / "resources"


def version_resources_root_26x(band_root: Path, part: str) -> Path:
    """Overlay resources consumed only by one 26.x version family."""
    return band_root / "common" / "src" / part / "generated" / "resources"


def stringify_ingredient_26x(value: Any, stats: Stats26x) -> Any:
    if isinstance(value, dict):
        if len(value) == 1:
            only_key = next(iter(value))
            only_val = value[only_key]
            if only_key == "item" and isinstance(only_val, str):
                stats.ingredients_item_to_string += 1
                return only_val
            if only_key == "tag" and isinstance(only_val, str):
                stats.ingredients_tag_to_string += 1
                return "#" + only_val
        return {
            key: stringify_ingredient_26x(item, stats)
            for key, item in value.items()
        }
    if isinstance(value, list):
        return [stringify_ingredient_26x(item, stats) for item in value]
    return copy.deepcopy(value)


def convert_recipe_ingredients_26x(node: Any, stats: Stats26x) -> Any:
    """Stringify Ingredient codec fields only; output stacks and conditions stay."""
    if isinstance(node, dict):
        out: dict[str, Any] = {}
        for key, value in node.items():
            if key in CONDITION_KEYS:
                out[key] = copy.deepcopy(value)
            elif key in INGREDIENT_KEYS_26X:
                out[key] = stringify_ingredient_26x(value, stats)
            else:
                out[key] = convert_recipe_ingredients_26x(value, stats)
        return out
    if isinstance(node, list):
        return [convert_recipe_ingredients_26x(item, stats) for item in node]
    return copy.deepcopy(node)


def item_model_definition_26x(item_id: str, parent: Any) -> dict[str, Any]:
    if parent == "minecraft:builtin/entity":
        return {
            "model": {
                "type": "minecraft:special",
                "base": f"{MOD_ID}:item/{item_id}",
                "model": {"type": "geckolib:geckolib"},
            }
        }
    return {
        "model": {
            "type": "minecraft:model",
            "model": f"{MOD_ID}:item/{item_id}",
        }
    }


def collect_item_model_sources_26x(root: Path) -> tuple[dict[str, Path], int]:
    sources: dict[str, Path] = {}
    raw_count = 0
    for base in (
        root / "common" / "src" / "main" / "resources",
        root / "common" / "src" / "generated" / "resources",
    ):
        item_dir = base / "assets" / MOD_ID / "models" / "item"
        if not item_dir.is_dir():
            continue
        for path in sorted(item_dir.rglob("*.json")):
            raw_count += 1
            item_id = path.stem
            if item_id in sources:
                raise ValueError(
                    f"Duplicate item model id {item_id!r}: "
                    f"{sources[item_id]} and {path}"
                )
            sources[item_id] = path
    return sources, raw_count


def plan_item_model_definitions_26x(
    root: Path, common_plan: OutputPlan, stats: Stats26x
) -> None:
    sources, raw_count = collect_item_model_sources_26x(root)
    stats.model_item_sources = raw_count
    for item_id in sorted(sources):
        path = sources[item_id]
        raw = load_json(path)
        if not isinstance(raw, dict):
            raise ValueError(f"Item model root must be an object: {path}")
        if "overrides" in raw:
            stats.item_model_overrides.append(
                f"{item_id} ({path.relative_to(root).as_posix()})"
            )
        definition = item_model_definition_26x(item_id, raw.get("parent"))
        if definition["model"]["type"] == "minecraft:special":
            stats.item_model_defs_special += 1
        rel = Path("assets") / MOD_ID / "items" / f"{item_id}.json"
        common_plan.add_json(rel, definition, f"item_model:{item_id}")
        stats.item_model_defs += 1
    if stats.item_model_defs != stats.model_item_sources:
        raise ValueError(
            "Item model definition count mismatch: "
            f"models/item={stats.model_item_sources} "
            f"items={stats.item_model_defs}"
        )


def remap_geckolib5_asset_path(rel: Path) -> Path:
    parts = rel.parts
    if len(parts) >= 4 and parts[0] == "assets" and parts[1] == MOD_ID:
        if parts[2] == "geo":
            return Path("assets", MOD_ID, "geckolib", "models", *parts[3:])
        if parts[2] == "animations":
            return Path("assets", MOD_ID, "geckolib", "animations", *parts[3:])
    return rel


def plan_common_main_resources_26x(
    root: Path, common_plan: OutputPlan, stats: Stats26x
) -> None:
    main_root = root / "common" / "src" / "main" / "resources"
    if not main_root.is_dir():
        raise FileNotFoundError(f"Main resources directory not found: {main_root}")
    for path in sorted(main_root.rglob("*")):
        if not path.is_file():
            continue
        rel = path.relative_to(main_root)
        rel_str = rel.as_posix()
        if rel_str in SKIPPED_COMMON_MAIN_26X or path.name == "pack.mcmeta":
            continue
        if not rel.parts or rel.parts[0] not in {"assets", "data"}:
            raise ValueError(f"Unexpected common main resource: {rel_str}")
        common_plan.add_bytes(remap_geckolib5_asset_path(rel), path.read_bytes(), f"main:{rel_str}")
        stats.common_main_files += 1


def plan_common_generated_resources_26x(
    root: Path,
    common_plan: OutputPlan,
    early_plan: OutputPlan,
    late_plan: OutputPlan,
    stats: Stats26x,
) -> None:
    gen_root = root / "common" / "src" / "generated" / "resources"
    if not gen_root.is_dir():
        raise FileNotFoundError(
            f"Generated resources directory not found: {gen_root}"
        )
    for top in ("assets", "data"):
        top_root = gen_root / top
        if not top_root.is_dir():
            continue
        for path in sorted(top_root.rglob("*")):
            if not path.is_file():
                continue
            rel = path.relative_to(gen_root)
            if path.name == "pack.mcmeta":
                continue
            label = f"generated:{rel.as_posix()}"
            parts = rel.parts
            # NeoForge-only data (data/neoforge/** and data/<ns>/neoforge/**) belongs
            # solely in neoforge/src/generated/resources (planned by plan_neoforge_resources_26x).
            if (
                parts[0] == "data"
                and len(parts) >= 4
                and (parts[1] == "neoforge" or parts[2] == "neoforge")
            ):
                continue
            if (
                parts[0] == "data"
                and len(parts) >= 5
                and parts[2] == "tags"
                and parts[3] == "fluid"
                and path.suffix.lower() == ".json"
            ):
                raw = load_json(path)
                if isinstance(raw, dict):
                    make_flowing_fluid_entries_optional_26x(raw)
                    common_plan.add_json(rel, raw, label)
                    stats.common_generated_files += 1
                    continue
            if (
                parts[0] == "data"
                and len(parts) >= 4
                and parts[2] == "worldgen"
                and parts[3] == "configured_feature"
                and path.suffix.lower() == ".json"
            ):
                # 26.1.2/26.2 keep worldgen/configured_feature with a top-level
                # "config"; 26.3 renamed the directory to worldgen/feature and
                # flattened the config into the feature root.
                raw = load_json(path)
                if not isinstance(raw, dict):
                    raise ValueError(f"Feature root must be an object: {path}")
                early_plan.add_json(rel, raw, label)
                stats.early_version_files += 1
                converted_feat: dict[str, Any] = {}
                if "type" in raw:
                    converted_feat["type"] = raw["type"]
                cfg = raw.get("config")
                if isinstance(cfg, dict):
                    for k, v in cfg.items():
                        converted_feat[k] = v
                for k, v in raw.items():
                    if k not in ("type", "config"):
                        converted_feat[k] = v
                if isinstance(converted_feat.get("targets"), list):
                    for tgt in converted_feat["targets"]:
                        if (
                            isinstance(tgt, dict)
                            and isinstance(tgt.get("state"), dict)
                            and "Name" in tgt["state"]
                            and "Properties" not in tgt["state"]
                        ):
                            tgt["state"] = tgt["state"]["Name"]
                dest_rel = Path("data", parts[1], "worldgen", "feature", *parts[4:])
                late_plan.add_json(dest_rel, converted_feat, label)
                stats.late_version_files += 1
                continue
            if (
                parts[0] == "data"
                and len(parts) >= 4
                and parts[2] == "advancement"
                and path.suffix.lower() == ".json"
            ):
                raw = load_json(path)
                if not isinstance(raw, dict):
                    raise ValueError(f"Advancement root must be an object: {path}")
                criteria = raw.get("criteria")
                has_recipe_unlocked = False
                if isinstance(criteria, dict):
                    for crit in criteria.values():
                        if (
                            isinstance(crit, dict)
                            and crit.get("trigger") == "minecraft:recipe_unlocked"
                        ):
                            has_recipe_unlocked = True
                if not has_recipe_unlocked:
                    common_plan.add_json(rel, raw, label)
                    stats.common_generated_files += 1
                    continue
                # MC 26.3 renamed the recipe_unlocked condition key
                # "recipe" -> "recipes"; 26.1.2/26.2 keep the original JSON.
                early_plan.add_json(rel, raw, label)
                stats.early_version_files += 1
                converted_adv = copy.deepcopy(raw)
                converted_criteria = converted_adv.get("criteria")
                if isinstance(converted_criteria, dict):
                    for crit in converted_criteria.values():
                        if (
                            isinstance(crit, dict)
                            and crit.get("trigger") == "minecraft:recipe_unlocked"
                            and isinstance(crit.get("conditions"), dict)
                            and "recipe" in crit["conditions"]
                            and "recipes" not in crit["conditions"]
                        ):
                            crit["conditions"]["recipes"] = crit["conditions"].pop("recipe")
                late_plan.add_json(rel, converted_adv, label)
                stats.late_version_files += 1
                continue
            if (
                parts[0] == "data"
                and len(parts) >= 4
                and parts[2] == "recipe"
                and path.suffix.lower() == ".json"
            ):
                raw = load_json(path)
                if not isinstance(raw, dict):
                    raise ValueError(f"Recipe root must be an object: {path}")
                if "neoforge:conditions" in raw and "fabric:load_conditions" not in raw:
                    ensure_fabric_load_conditions(raw)
                converted = convert_recipe_ingredients_26x(raw, stats)
                common_plan.add_json(rel, converted, label)
                stats.recipes_stringified += 1
                continue
            if (
                parts[0] == "assets"
                and len(parts) >= 5
                and parts[1] == MOD_ID
                and parts[2] == "models"
                and parts[3] == "item"
                and path.suffix.lower() == ".json"
            ):
                # 26.x no longer resolves the geckolib item parent
                # "minecraft:builtin/entity"; keep display/transform data and
                # drop only the parent so the client stops logging
                # "Missing block model".
                raw = load_json(path)
                if isinstance(raw, dict) and raw.get("parent") in (
                    "minecraft:builtin/entity",
                    "builtin/entity",
                ):
                    raw.pop("parent")
                    common_plan.add_json(rel, raw, label)
                    stats.stripped_builtin_entity_parents += 1
                    continue
            common_plan.add_bytes(remap_geckolib5_asset_path(rel), path.read_bytes(), label)
            stats.common_generated_files += 1


def copy_loader_tree_26x(
    source_root: Path,
    plan: OutputPlan,
    *,
    label_prefix: str,
    skip_fn: Any = None,
) -> int:
    if not source_root.is_dir():
        return 0
    added = 0
    for path in sorted(source_root.rglob("*")):
        if not path.is_file():
            continue
        if path.name == "pack.mcmeta":
            continue
        rel = path.relative_to(source_root)
        if skip_fn is not None and skip_fn(rel):
            continue
        plan.add_bytes(rel, path.read_bytes(), f"{label_prefix}:{rel.as_posix()}")
        added += 1
    return added


def plan_neoforge_resources_26x(
    root: Path, plan: OutputPlan, stats: Stats26x
) -> None:
    stats.neoforge_files += copy_loader_tree_26x(
        root / "neoforge" / "src" / "generated" / "resources",
        plan,
        label_prefix="neoforge-generated",
    )
    stats.neoforge_files += copy_loader_tree_26x(
        root / "neoforge" / "src" / "main" / "resources",
        plan,
        label_prefix="neoforge-main",
        skip_fn=lambda rel: (
            rel.as_posix() == "META-INF/neoforge.mods.toml"
            or rel.name == "neoforge.mods.toml"
        ),
    )
    # In the 1.21.1 canonical tree, NeoForge-only data is generated into common
    # (data/neoforge/** and data/<ns>/neoforge/**). Mirror it for 26.x NeoForge.
    common_gen = root / "common" / "src" / "generated" / "resources"
    if common_gen.is_dir():
        for path in sorted(common_gen.rglob("*")):
            if not path.is_file() or path.name == "pack.mcmeta":
                continue
            rel = path.relative_to(common_gen)
            parts = rel.parts
            if len(parts) < 4 or parts[0] != "data":
                continue
            if parts[1] != "neoforge" and parts[2] != "neoforge":
                continue
            plan.add_bytes(rel, path.read_bytes(), f"generated:{rel.as_posix()}")
            stats.neoforge_files += 1
    logo = root / "common" / "src" / "main" / "resources" / "logo.png"
    if logo.is_file() and Path("logo.png") not in plan.files:
        plan.add_bytes(Path("logo.png"), logo.read_bytes(), "main:logo.png")
        stats.neoforge_files += 1


def make_flowing_fluid_entries_optional_26x(raw: dict[str, Any]) -> None:
    """MC 26.4 merged flowing/still fluids into single IDs; mark flowing_* / *_flowing
    fluid tag entries optional so 26.1.2-26.3 include them and 26.4 skips them cleanly."""
    values = raw.get("values")
    if not isinstance(values, list):
        return
    updated: list[Any] = []
    for entry in values:
        if isinstance(entry, str) and not entry.startswith("#"):
            path_part = entry.split(":", 1)[1] if ":" in entry else entry
            if path_part.startswith("flowing_") or path_part.endswith("_flowing"):
                updated.append({"id": entry, "required": False})
                continue
        updated.append(entry)
    raw["values"] = updated


def plan_fabric_resources_26x(
    root: Path, plan: OutputPlan, stats: Stats26x
) -> None:
    stats.fabric_files += copy_loader_tree_26x(
        root / "fabric" / "src" / "generated" / "resources",
        plan,
        label_prefix="fabric-generated",
    )
    stats.fabric_files += copy_loader_tree_26x(
        root / "fabric" / "src" / "main" / "resources",
        plan,
        label_prefix="fabric-main",
        skip_fn=lambda rel: (
            rel.as_posix() == "fabric.mod.json"
            or rel.name == "fabric.mod.json"
            or rel.name.endswith(".mixins.json")
        ),
    )
    for rel, content in list(plan.files.items()):
        parts = rel.parts
        if (
            len(parts) >= 5
            and parts[0] == "data"
            and parts[2] == "tags"
            and parts[3] == "fluid"
            and rel.suffix.lower() == ".json"
        ):
            raw = json.loads(content.decode("utf-8"))
            if isinstance(raw, dict):
                make_flowing_fluid_entries_optional_26x(raw)
                plan.files[rel] = (json.dumps(raw, indent=2) + "\n").encode("utf-8")
    logo = root / "common" / "src" / "main" / "resources" / "logo.png"
    if logo.is_file() and Path("logo.png") not in plan.files:
        plan.add_bytes(Path("logo.png"), logo.read_bytes(), "main:logo.png")
        stats.fabric_files += 1


def build_plans_26x(
    root: Path, output_root: Path
) -> tuple[dict[str, OutputPlan], Stats26x, Path]:
    main_root = root / "common" / "src" / "main" / "resources"
    gen_root = root / "common" / "src" / "generated" / "resources"
    if not main_root.is_dir():
        raise FileNotFoundError(f"Main resources directory not found: {main_root}")
    if not gen_root.is_dir():
        raise FileNotFoundError(f"Generated resources directory not found: {gen_root}")

    band_root = output_root / BAND_26X
    plans = {
        part: OutputPlan(part, generated_resources_root_26x(band_root, part))
        for part in OUTPUT_PARTS_26X
    }
    validate_compat_recipes_dir(gen_root / "data" / MOD_ID / "recipe", "1.21.1")
    validate_compat_recipes_dir(gen_root / "data" / MOD_ID / "recipe", "26.x")
    for part in VERSION_PARTS_26X:
        plans[part] = OutputPlan(part, version_resources_root_26x(band_root, part))
    stats = Stats26x()

    plan_common_main_resources_26x(root, plans["common"], stats)
    plan_common_generated_resources_26x(
        root, plans["common"], plans["mcEarly"], plans["mc263Plus"], stats
    )
    plan_item_model_definitions_26x(root, plans["common"], stats)
    plan_neoforge_resources_26x(root, plans["neoforge"], stats)
    plan_fabric_resources_26x(root, plans["fabric"], stats)
    return plans, stats, band_root


def build_plans(
    root: Path, output_root: Path
) -> tuple[dict[str, OutputPlan], Stats, FallbackTracker, Path]:
    main_root = root / "common" / "src" / "main" / "resources"
    gen_root = root / "common" / "src" / "generated" / "resources"
    if not main_root.is_dir():
        raise FileNotFoundError(f"Main resources directory not found: {main_root}")
    if not gen_root.is_dir():
        raise FileNotFoundError(f"Generated resources directory not found: {gen_root}")

    band_root = output_root / BAND_1201
    plans = {
        part: OutputPlan(part, generated_resources_root(band_root, part))
        for part in OUTPUT_PARTS
    }
    stats = Stats()
    tracker = FallbackTracker()

    plan_main_resources(root, plans["common"], stats, tracker)
    plan_loader_main_resources(root, plans, stats, tracker)
    plan_generated_assets(gen_root, plans["common"], stats)
    data_root = gen_root / "data"
    if not data_root.is_dir():
        raise FileNotFoundError(f"Generated data directory not found: {data_root}")
    validate_compat_recipes_dir(gen_root / "data" / MOD_ID / "recipe", "1.21.1")
    validate_compat_recipes_dir(gen_root / "data" / MOD_ID / "recipe", "1.20.1")
    plan_generated_data(data_root, plans, stats, tracker)

    plans["common"].add_json(
        Path("pack.mcmeta"),
        {"pack": {"pack_format": PACK_FORMAT_1201, "description": PACK_DESCRIPTION}},
        "generated:pack.mcmeta",
    )
    return plans, stats, tracker, band_root


def audit_vanilla_1_21_ids(root: Path) -> AuditResult:
    result = AuditResult()
    bases = [
        root / "common" / "src" / "main" / "resources",
        root / "common" / "src" / "generated" / "resources",
    ]
    for base in bases:
        if not base.is_dir():
            continue
        for path in sorted(base.rglob("*")):
            if not path.is_file():
                continue
            rel_obj = path.relative_to(base)
            if ".cache" in rel_obj.parts:
                continue
            suffix = path.suffix.lower()
            rel = path.relative_to(root).as_posix()
            if suffix == ".json":
                result.scanned_json += 1
                obj = json.loads(path.read_text(encoding="utf-8"))
                for text in iter_all_json_strings(obj):
                    for token in VANILLA_TOKEN_RE.findall(text):
                        if is_1_21_only_vanilla_id(token):
                            result.occurrences[token] += 1
                            result.files[token].add(rel)
            elif suffix == ".nbt":
                result.scanned_nbt += 1
                raw = path.read_bytes()
                if raw[:2] == b"\x1f\x8b":
                    raw = gzip.decompress(raw)
                text = raw.decode("latin-1")
                for token in VANILLA_TOKEN_RE.findall(text):
                    if is_1_21_only_vanilla_id(token):
                        result.occurrences[token] += 1
                        result.files[token].add(rel)
    return result


def print_summary(
    root: Path,
    band_root: Path,
    plans: dict[str, OutputPlan],
    stats: Stats,
    tracker: FallbackTracker,
    audit: AuditResult,
    dry_run: bool,
) -> None:
    mode = "dry-run; no files written" if dry_run else "write mode"
    print(f"Target: 1.20.1 ({mode})")
    print(f"Canonical root: {root}")
    print(f"Band root: {band_root}")
    print("Output plans:")
    for part in OUTPUT_PARTS:
        plan = plans[part]
        print(f"  {part}: {len(plan.files)} files -> {plan.root}")

    print("Recipe conversion:")
    print(
        f"  input={stats.recipes_total} common={stats.recipes_common} "
        f"forge={stats.recipes_forge} fabric={stats.recipes_fabric} "
        f"conditional={stats.recipes_conditional} "
        f"plain_c={stats.recipes_plain_c} "
        f"custom_untouched={stats.custom_recipes}"
    )
    print(
        f"  vanilla result id->item={stats.vanilla_result_id_to_item}, "
        f"single-item result->string={stats.single_item_result_to_string}, "
        f"cooking result dict->string={stats.vanilla_cooking_result_to_string}"
    )
    print(
        f"  forge conditions={stats.conditions_forge}, "
        f"fabric load_conditions kept={stats.fabric_conditions_kept}"
    )
    print("Loot tables:")
    print(
        f"  files={stats.loot_tables}, "
        f"match_tool enchantments->enchantment={stats.loot_match_tool_enchantments}"
    )
    print("Advancements:")
    print(
        f"  files={stats.advancements}, "
        f"display icon id->item={stats.adv_display_icons}, "
        f"item predicates wrapped={stats.adv_item_predicates}, "
        f"telemetry removed={stats.adv_telemetry_removed}"
    )
    print("Tags:")
    print(
        f"  input files={stats.tags_total}, "
        f"c tags declared={stats.c_tags_declared}, "
        f"c placeholders={stats.c_tags_placeholders}, "
        f"forge mirrors={stats.forge_tag_mirrors}, "
        f"growth_mist split={stats.growth_mist_split}, "
        f"fallback dropped={stats.tag_fallback_dropped}, "
        f"fallback replaced={stats.tag_fallback_replaced}"
    )
    print("Biome modifiers and worldgen:")
    print(
        f"  forge biome_modifier={stats.biome_modifiers}, "
        f"skipped neoforge data_maps={stats.neoforge_data_maps_skipped}, "
        f"worldgen={stats.worldgen_files}, guide={stats.guide_files}, "
        f"structures={stats.structure_files}"
    )
    print("Assets:")
    print(
        f"  main copied={stats.main_assets_copied}, "
        f"sounds rewritten={stats.sounds_rewritten} "
        f"(fallback replacements={stats.sound_fallback_replacements}), "
        f"generated copied={stats.generated_assets_copied}"
    )
    print(
        f"  render_type models kept={stats.render_type_files}, "
        f"gui_light models kept={stats.gui_light_files}, "
        f"skipped main metadata={stats.skipped_main_metadata}"
    )

    print("Vanilla 1.21-only ID audit:")
    print(
        f"  scanned json={audit.scanned_json} nbt={audit.scanned_nbt}; "
        f"found occurrences={sum(audit.occurrences.values())} "
        f"distinct={len(audit.occurrences)} "
        f"files={len({f for files in audit.files.values() for f in files})}"
    )
    for token in sorted(audit.occurrences):
        if token in VANILLA_ID_FALLBACKS_1_20_1:
            replacement = VANILLA_ID_FALLBACKS_1_20_1[token]
            mapped = f"-> {replacement}" if replacement is not None else "-> dropped"
        else:
            mapped = "-> UNMAPPED"
        files_text = ", ".join(sorted(audit.files[token]))
        print(f"    {token} x{audit.occurrences[token]} {mapped} [{files_text}]")

    applied_parts: list[str] = []
    for token in sorted(tracker.applied):
        applied_parts.append(f"{token}={tracker.applied[token]}")
    print(
        f"  fallback applied: total={sum(tracker.applied.values())} "
        f"({', '.join(applied_parts) if applied_parts else 'none'})"
    )
    mismatches: list[str] = []
    for token in sorted(VANILLA_ID_FALLBACKS_1_20_1):
        found = audit.occurrences.get(token, 0)
        applied = tracker.applied.get(token, 0)
        if found != applied:
            mismatches.append(f"{token}: found={found} applied={applied}")
    if mismatches:
        print("  WARNING: audit/fallback count mismatch: " + "; ".join(mismatches))
    else:
        print("  audit/fallback count mismatch: none")

    unmapped = sorted(
        token
        for token in audit.occurrences
        if token not in VANILLA_ID_FALLBACKS_1_20_1
    )
    if unmapped:
        print("  UNMAPPED 1.21-only IDs: " + ", ".join(unmapped))
    else:
        print("  UNMAPPED 1.21-only IDs: none")


def print_summary_26x(
    root: Path,
    band_root: Path,
    plans: dict[str, OutputPlan],
    stats: Stats26x,
    dry_run: bool,
) -> None:
    mode = "dry-run; no files written" if dry_run else "write mode"
    print(f"Target: 26.x ({mode})")
    print(f"Canonical root: {root}")
    print(f"Band root: {band_root}")
    print("Output plans:")
    for part in ALL_PARTS_26X:
        plan = plans[part]
        print(f"  {part}: {len(plan.files)} files -> {plan.root}")
    print("Recipes:")
    print(
        f"  converted={stats.recipes_stringified} "
        f"ingredient item->string={stats.ingredients_item_to_string} "
        f"tag->string={stats.ingredients_tag_to_string}"
    )
    print("Item model definitions:")
    print(
        f"  models/item={stats.model_item_sources} "
        f"items={stats.item_model_defs} "
        f"special(geckolib)={stats.item_model_defs_special} "
        f"model={stats.item_model_defs - stats.item_model_defs_special} "
        f"builtin/entity parent stripped={stats.stripped_builtin_entity_parents}"
    )
    if stats.item_model_overrides:
        print(f"  overrides present ({len(stats.item_model_overrides)}):")
        for entry in stats.item_model_overrides:
            print(f"    {entry}")
    else:
        print("  overrides present: none")
    print("Resource copies:")
    print(
        f"  common main={stats.common_main_files} "
        f"common generated={stats.common_generated_files} "
        f"mcEarly={stats.early_version_files} "
        f"mc263Plus={stats.late_version_files} "
        f"neoforge={stats.neoforge_files} fabric={stats.fabric_files}"
    )
    print("pack.mcmeta: omitted")


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(
        description=(
            "Sync Molta's 1.21.1 canonical resources into mc-1.20.1 "
            "(Phase 3) or mc-26.x (Phase 4)."
        )
    )
    parser.add_argument(
        "--target",
        required=False,
        default=None,
        help="Target Minecraft band: 1.20.1 or 26.x",
    )
    parser.add_argument(
        "--sync-canonical-fabric-conditions",
        action="store_true",
        help="Inject/refresh fabric:load_conditions from neoforge:conditions in 1.21.1 canonical generated recipes",
    )
    parser.add_argument(
        "--dry-run",
        action="store_true",
        help="Build and print the conversion plan without writing files",
    )
    parser.add_argument(
        "--root",
        type=Path,
        default=Path(__file__).resolve().parent.parent,
        help="Canonical Molta root (default: parent of tools/)",
    )
    parser.add_argument(
        "--output-root",
        type=Path,
        default=None,
        help="Root that receives mc-1.20.1/ or mc-26.x/ (default: --root)",
    )
    args = parser.parse_args(argv)

    root = args.root.resolve()
    output_root = args.output_root.resolve() if args.output_root else root

    if args.sync_canonical_fabric_conditions:
        scanned, updated = sync_canonical_fabric_conditions(root, args.dry_run)
        mode = "DRY-RUN" if args.dry_run else "UPDATED"
        print(
            f"Canonical fabric:load_conditions ({mode}): "
            f"scanned={scanned} updated={updated}"
        )
        if args.target is None:
            return 0

    if args.target not in {"1.20.1", "26.x"}:
        print(
            f"Unsupported target: {args.target} (expected 1.20.1 or 26.x)",
            file=sys.stderr,
        )
        return 2

    if args.target == "26.x":
        try:
            plans_26x, stats_26x, band_root_26x = build_plans_26x(root, output_root)
        except (FileNotFoundError, ValueError, OSError, json.JSONDecodeError) as exc:
            print(f"ERROR: {exc}", file=sys.stderr)
            return 1
        print_summary_26x(
            root, band_root_26x, plans_26x, stats_26x, args.dry_run
        )
        if args.dry_run:
            return 0
        total_files = 0
        for part in ALL_PARTS_26X:
            plan = plans_26x[part]
            if plan.root.exists():
                shutil.rmtree(plan.root)
            plan.write()
            total_files += len(plan.files)
        print(f"Wrote {total_files} files under {band_root_26x}")
        return 0

    try:
        plans, stats, tracker, band_root = build_plans(root, output_root)
        audit = audit_vanilla_1_21_ids(root)
    except (FileNotFoundError, ValueError, OSError, json.JSONDecodeError) as exc:
        print(f"ERROR: {exc}", file=sys.stderr)
        return 1

    print_summary(root, band_root, plans, stats, tracker, audit, args.dry_run)
    if args.dry_run:
        return 0

    total_files = 0
    for part in OUTPUT_PARTS:
        plan = plans[part]
        if plan.root.exists():
            shutil.rmtree(plan.root)
        plan.write()
        total_files += len(plan.files)
    print(f"Wrote {total_files} files under {band_root}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
