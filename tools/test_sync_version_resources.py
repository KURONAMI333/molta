#!/usr/bin/env python3
"""Unit tests for sync_version_resources compat recipe id validation."""

from __future__ import annotations

import sys
import unittest
from pathlib import Path

TOOLS_DIR = Path(__file__).resolve().parent
if str(TOOLS_DIR) not in sys.path:
    sys.path.insert(0, str(TOOLS_DIR))

import sync_version_resources as sync  # noqa: E402

MOD_ROOT = TOOLS_DIR.parent
RECIPE_ROOT = MOD_ROOT / "common" / "src" / "generated" / "resources" / "data" / "molta" / "recipe"
COMPAT_ROOT = RECIPE_ROOT / "compat"
BANDS = ("1.20.1", "1.21.1", "26.x")


class ValidateCompatRecipeIdsTest(unittest.TestCase):
    def test_current_compat_recipes_pass_all_bands(self) -> None:
        self.assertTrue(COMPAT_ROOT.is_dir(), f"missing compat recipe directory: {COMPAT_ROOT}")
        files = sorted(COMPAT_ROOT.rglob("*.json"))
        self.assertEqual(
            len(files),
            5,
            f"expected the 5 current compat recipes (Create 2, AE2 1, FD 2), got {files}",
        )
        for band in BANDS:
            with self.subTest(band=band):
                count = sync.validate_compat_recipes_dir(RECIPE_ROOT, band)
                self.assertEqual(count, 5)
                for path in files:
                    raw = sync.load_json(path)
                    rel = path.relative_to(RECIPE_ROOT).as_posix()
                    ids = sync.validate_compat_recipe_ids(raw, band, rel)
                    self.assertTrue(ids, f"no external ids found in {rel}")

    def test_current_compat_recipe_ids_cover_expected_mods(self) -> None:
        found: set[str] = set()
        for path in sorted(COMPAT_ROOT.rglob("*.json")):
            raw = sync.load_json(path)
            found.update(sync.validate_compat_recipe_ids(raw, "1.20.1", path.name))
        self.assertIn("ae2:sky_stone_block", found)
        self.assertIn("ae2:sky_dust", found)
        self.assertIn("create:andesite_alloy", found)
        self.assertIn("farmersdelight:cabbage", found)
        self.assertIn("farmersdelight:rice", found)

    def test_1_20_1_rejects_id_only_present_in_newer_band(self) -> None:
        recipe = {
            "type": "molta:crushing",
            "input": {"item": "minecraft:copper_ingot"},
            "primary_output": {"id": "refinedstorage:quartz_enriched_copper", "count": 1},
        }
        with self.assertRaises(sync.CompatRecipeIdError) as ctx:
            sync.validate_compat_recipe_ids(recipe, "1.20.1", "compat/rs/quartz_enriched_copper.json")
        message = str(ctx.exception)
        self.assertIn("refinedstorage:quartz_enriched_copper", message)
        self.assertIn("1.20.1", message)
        self.assertIn("compat/rs/quartz_enriched_copper.json", message)

        # The same id is allowed in the newer bands (proves the table is band-specific).
        for band in ("1.21.1", "26.x"):
            ids = sync.validate_compat_recipe_ids(recipe, band, "compat/rs/quartz_enriched_copper.json")
            self.assertIn("refinedstorage:quartz_enriched_copper", ids)

    def test_1_20_1_allows_baseline_refinedstorage_id(self) -> None:
        recipe = {"input": {"item": "refinedstorage:quartz_enriched_iron"}}
        ids = sync.validate_compat_recipe_ids(recipe, "1.20.1")
        self.assertEqual(ids, ("refinedstorage:quartz_enriched_iron",))

    def test_unknown_band_is_rejected(self) -> None:
        with self.assertRaises(ValueError):
            sync.validate_compat_recipe_ids({}, "1.19.2")


if __name__ == "__main__":
    unittest.main()
