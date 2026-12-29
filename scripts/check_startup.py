#!/usr/bin/env python3
"""Fails when the median cold start in the macrobenchmark output is above the budget (spec 10).

usage: check_startup.py <folder with macrobenchmark JSON> [budget_ms]

The budget defaults to 1500 ms. The median of timeToInitialDisplayMs is read from every benchmarkData JSON file
found under the folder, so the check does not depend on the exact file layout.
"""
import json
import pathlib
import sys

DEFAULT_BUDGET_MS = 1500.0
METRIC = "timeToInitialDisplayMs"


def medians(node, found):
    """Collects every median of timeToInitialDisplayMs under node."""
    if isinstance(node, dict):
        for key, value in node.items():
            if key == METRIC and isinstance(value, dict) and "median" in value:
                found.append(float(value["median"]))
            else:
                medians(value, found)
    elif isinstance(node, list):
        for item in node:
            medians(item, found)
    return found


def main() -> int:
    if len(sys.argv) < 2:
        print("usage: check_startup.py <folder> [budget_ms]", file=sys.stderr)
        return 2
    folder = pathlib.Path(sys.argv[1])
    budget = float(sys.argv[2]) if len(sys.argv) > 2 else DEFAULT_BUDGET_MS
    # The library writes <module package>-benchmarkData.json, so the class name is not in the file name.
    files = [p for p in folder.rglob("*.json") if "benchmarkData" in p.name or "StartupBenchmark" in p.name]
    if not files:
        print(f"::error::No StartupBenchmark JSON found under {folder}.")
        return 1
    values = []
    for path in files:
        values += medians(json.loads(path.read_text(encoding="utf-8")), [])
    if not values:
        print(f"::error::No {METRIC} median found in the StartupBenchmark output.")
        return 1
    worst = max(values)
    print(f"Cold start medians (ms): {', '.join(f'{v:.0f}' for v in values)}; budget {budget:.0f} ms")
    if worst > budget:
        print(f"::error::Cold start median {worst:.0f} ms is above the {budget:.0f} ms budget (spec 10).")
        return 1
    print("Startup budget passed.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
