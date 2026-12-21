#!/usr/bin/env python3
"""Verify the frozen 0.8 mapping and that ID-based lookup survives reordering."""
import json
from pathlib import Path
import re
import subprocess
import unittest

ROOT = Path(__file__).resolve().parents[1]
ASSETS = "app/src/main/assets"
SOURCES = "app/src/main/java/app/nextset/gym"


def previous(path):
    return subprocess.check_output(
        ["git", "show", f"82d3a74:{path}"], cwd=ROOT, text=True
    )


class ExerciseIdentityTest(unittest.TestCase):
    def test_complete_legacy_map(self):
        old_catalog = previous(f"{SOURCES}/Catalog.java")
        old_builtin = re.findall(r'^\s*\{"[^"]+".+},$', old_catalog, re.M)
        old_imports = json.loads(previous(f"{ASSETS}/free-exercise-db.json"))
        frozen = (ROOT / ASSETS / "legacy-exercise-ids-v0.8.txt").read_text().splitlines()
        expected = [f"builtin:{i}" for i in range(len(old_builtin))]
        expected += ["free:" + entry["id"] for entry in old_imports]
        self.assertEqual(len(expected), 929)
        self.assertEqual(frozen, expected)
        self.assertEqual(len(set(frozen)), len(frozen))
        for index, row in enumerate(old_builtin):
            old_fields = re.findall(r'"([^"]*)"', row)
            current = (ROOT / SOURCES / "Catalog.java").read_text()
            current_row = next(line for line in current.splitlines() if f'"builtin:{index}"' in line and "{" in line)
            self.assertEqual(re.findall(r'"([^"]*)"', current_row), old_fields + [expected[index]])
        # Legacy positions must map to the same source identity even after a reorder or insertion.
        reordered = [{"id": "new-unique-exercise"}] + list(reversed(old_imports))
        by_id = {"free:" + row["id"]: row for row in reordered}
        for index, old_entry in enumerate(old_imports, start=len(old_builtin)):
            self.assertEqual(by_id[frozen[index]]["name"], old_entry["name"])

    def test_shipped_plans_keep_all_original_exercises_and_parameters(self):
        old_plans = previous(f"{SOURCES}/Plans.java")
        new_plans = (ROOT / SOURCES / "Plans.java").read_text()
        old_rows = re.findall(r'\{(\d+), (\d+), (\d+), (\d+)\}', old_plans)
        new_rows = re.findall(r'\{"builtin:(\d+)", (\d+), (\d+), (\d+)\}', new_plans)
        self.assertEqual(len(old_rows), 57)
        self.assertEqual(new_rows, old_rows)


if __name__ == "__main__":
    unittest.main()
