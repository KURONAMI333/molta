#!/usr/bin/env python3
"""Audit Java source differences between the canonical 1.21.1 common tree and bands.

Compares same-name .java files under common/src/main/java with each band's
common/src/main/java tree (mc-1.20.1 and mc-26.x when present). Missing band
directories are reported and do not cause a non-zero exit.
"""

from __future__ import annotations

import argparse
import difflib
import sys
from dataclasses import dataclass
from pathlib import Path

DEFAULT_THRESHOLD = 0.3
BAND_JAVA_DIRS: tuple[tuple[str, Path], ...] = (
    ("mc-1.20.1", Path("mc-1.20.1/common/src/main/java")),
    ("mc-26.x", Path("mc-26.x/common/src/main/java")),
)


@dataclass
class FileRow:
    relpath: str
    status: str
    ratio: float | None = None
    changed_lines: int | None = None
    base_lines: int | None = None
    band_lines: int | None = None


def collect_java_files(java_root: Path) -> dict[str, Path]:
    files: dict[str, Path] = {}
    if not java_root.is_dir():
        return files
    for path in sorted(java_root.rglob("*.java")):
        if path.is_file():
            files[path.relative_to(java_root).as_posix()] = path
    return files


def read_lines(path: Path) -> list[str]:
    return path.read_text(encoding="utf-8", errors="replace").splitlines()


def changed_line_ratio(
    base_lines: list[str], band_lines: list[str]
) -> tuple[float, int]:
    matcher = difflib.SequenceMatcher(
        None, base_lines, band_lines, autojunk=False
    )
    changed_lines = 0
    for tag, i1, i2, j1, j2 in matcher.get_opcodes():
        if tag != "equal":
            changed_lines += max(i2 - i1, j2 - j1)
    denominator = max(len(base_lines), len(band_lines), 1)
    return changed_lines / denominator, changed_lines


def compare_band(
    base_files: dict[str, Path], band_files: dict[str, Path]
) -> list[FileRow]:
    rows: list[FileRow] = []
    for relpath in sorted(set(base_files) | set(band_files)):
        base_path = base_files.get(relpath)
        band_path = band_files.get(relpath)
        if base_path is None:
            assert band_path is not None
            rows.append(
                FileRow(
                    relpath,
                    "added",
                    band_lines=len(read_lines(band_path)),
                )
            )
            continue
        if band_path is None:
            rows.append(
                FileRow(
                    relpath,
                    "missing",
                    base_lines=len(read_lines(base_path)),
                )
            )
            continue
        base_lines = read_lines(base_path)
        band_lines = read_lines(band_path)
        if base_lines == band_lines:
            rows.append(
                FileRow(
                    relpath,
                    "identical",
                    ratio=0.0,
                    changed_lines=0,
                    base_lines=len(base_lines),
                    band_lines=len(band_lines),
                )
            )
        else:
            ratio, changed_lines = changed_line_ratio(base_lines, band_lines)
            rows.append(
                FileRow(
                    relpath,
                    "changed",
                    ratio=ratio,
                    changed_lines=changed_lines,
                    base_lines=len(base_lines),
                    band_lines=len(band_lines),
                )
            )
    return rows


def print_band_summary(
    label: str,
    band_dir: Path,
    rows: list[FileRow],
    threshold: float,
    show_files: bool,
) -> None:
    counts = {
        status: sum(1 for row in rows if row.status == status)
        for status in ("identical", "changed", "added", "missing")
    }
    base_total = counts["identical"] + counts["changed"] + counts["missing"]
    band_total = counts["identical"] + counts["changed"] + counts["added"]
    same_name_rows = [
        row for row in rows if row.status in {"identical", "changed"}
    ]
    changed_rows = [row for row in rows if row.status == "changed"]
    high_rows = [
        row
        for row in changed_rows
        if row.ratio is not None and row.ratio > threshold
    ]

    print(f"Band {label}: {band_dir}")
    print(f"  files: base={base_total} band={band_total}")
    print(
        f"  status: identical={counts['identical']} changed={counts['changed']} "
        f"added={counts['added']} missing={counts['missing']}"
    )
    if same_name_rows:
        ratios = [row.ratio or 0.0 for row in same_name_rows]
        mean_ratio = sum(ratios) / len(ratios)
        max_ratio = max(ratios)
        print(
            f"  changed-line ratio: mean={mean_ratio:.3f} max={max_ratio:.3f} "
            f"high(>{threshold:.2f})={len(high_rows)}"
        )
    else:
        print(
            f"  changed-line ratio: n/a "
            f"high(>{threshold:.2f})=0"
        )

    if show_files:
        print("  files:")
        for row in rows:
            if row.status in {"changed", "identical"}:
                ratio = row.ratio if row.ratio is not None else 0.0
                print(
                    f"    [{row.status}] {row.relpath} "
                    f"ratio={ratio:.3f} changed_lines={row.changed_lines} "
                    f"base_lines={row.base_lines} band_lines={row.band_lines}"
                )
            else:
                line_field = (
                    f"base_lines={row.base_lines}"
                    if row.status == "missing"
                    else f"band_lines={row.band_lines}"
                )
                print(f"    [{row.status}] {row.relpath} {line_field}")


def run_audit(root: Path, threshold: float, show_files: bool) -> int:
    base_dir = root / "common" / "src" / "main" / "java"
    print(f"Band diff audit: {root}")
    print(f"Canonical Java directory: {base_dir}")
    if not base_dir.is_dir():
        print("Canonical Java directory not found; skipping band diff audit.")
        return 0

    base_files = collect_java_files(base_dir)
    print(f"Base Java files: {len(base_files)}")

    found_band = False
    for label, band_rel in BAND_JAVA_DIRS:
        band_dir = root / band_rel
        if not band_dir.is_dir():
            print(f"Band {label}: directory not found ({band_dir}); skipping")
            continue
        found_band = True
        band_files = collect_java_files(band_dir)
        rows = compare_band(base_files, band_files)
        print_band_summary(label, band_dir, rows, threshold, show_files)

    if not found_band:
        print(
            "No band Java directories present "
            "(mc-1.20.1/common/src/main/java, mc-26.x/common/src/main/java)."
        )
    return 0


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(
        description=(
            "Compare same-name Java files between common/src/main/java and "
            "each version band's common/src/main/java tree."
        )
    )
    parser.add_argument(
        "--root",
        type=Path,
        default=Path(__file__).resolve().parent.parent,
        help="Molta root (default: parent of tools/)",
    )
    parser.add_argument(
        "--threshold",
        type=float,
        default=DEFAULT_THRESHOLD,
        help=(
            "Changed-line ratio threshold for the high-ratio count "
            f"(default: {DEFAULT_THRESHOLD})"
        ),
    )
    parser.add_argument(
        "--files",
        "--verbose",
        dest="show_files",
        action="store_true",
        help="Print per-file status and changed-line ratios",
    )
    args = parser.parse_args(argv)
    if not 0.0 <= args.threshold <= 1.0:
        parser.error("--threshold must be between 0.0 and 1.0")
    return run_audit(args.root.resolve(), args.threshold, args.show_files)


if __name__ == "__main__":
    sys.exit(main())
