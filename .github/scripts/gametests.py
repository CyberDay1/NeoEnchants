"""Run all five NeoForge GameTest servers in fresh, independent directories."""
import argparse
import json
import os
from pathlib import Path
import re
import subprocess
import tempfile

import release


PROFILES = {
    "default": None,
    "policy": {"enchantments": {
        "smelter": {"enabled": False},
        "wayback": {"enabled": False},
        "retreat": {"enabled": False},
        "cavesight": {"enabled": False},
        "vein_mine": {"maxLevel": 7},
        "intuition": {"allowOverlevels": False},
    }},
    "budget": {"workBudget": {"blocksPerTick": 32, "timeBudgetMs": 2.5}},
}


def environment(profile):
    env = os.environ.copy()
    env.pop("NEOENCHANTS_TESTS", None)
    env.pop("NEOENCHANTS_CUSTOM_BUDGET", None)
    if profile != "default":
        env["NEOENCHANTS_TESTS"] = profile + "_"
    if profile == "budget":
        env["NEOENCHANTS_CUSTOM_BUDGET"] = "true"
    return env


def verify_log(profile, mc, log):
    # A legacy launcher can exit zero on a startup error. Require the server's own result.
    passed = re.search(r"All ([1-9]\d*) required tests passed", log)
    if not passed:
        raise ValueError(f"{mc} {profile}: missing GameTest success summary")
    if profile != "budget":
        restricted = str(profile == "policy").lower()
        if f"NEOENCHANTS_POLICY_PASS restricted={restricted}" not in log:
            raise ValueError(f"{mc} {profile}: missing policy verification")
    if profile != "policy":
        budget = "32 blocks, 2500000 ns" if profile == "budget" else "96 blocks, 3000000 ns"
        if f"NeoEnchants shared budget: {budget}" not in log:
            raise ValueError(f"{mc} {profile}: missing work budget verification")
    print(f"{mc} {profile} passed {passed[1]} required tests", flush=True)


def run(profile, build=False):
    wrapper = "gradlew.bat" if os.name == "nt" else "gradlew"
    with tempfile.TemporaryDirectory(prefix=f"neoenchants-{profile}-") as tmp:
        root = Path(tmp).resolve()
        if config := PROFILES[profile]:
            for mc in release.TARGETS:
                path = root / mc / "config/neoenchants.json"
                path.parent.mkdir(parents=True)
                path.write_text(json.dumps(config), encoding="utf-8")
        tasks = ["chiseledBuild", "check"] if build else []
        subprocess.run(
            [str(Path(wrapper).resolve()), "--no-parallel", "--max-workers=2",
             f"-PgameTestRoot={root}", *tasks, "runGameTestServer"],
            env=environment(profile), check=True,
        )
        for mc in release.TARGETS:
            log = root / mc / "logs/latest.log"
            verify_log(profile, mc, log.read_text(encoding="utf-8", errors="replace"))


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("profile", choices=PROFILES)
    parser.add_argument("--build", action="store_true", help="Also run chiseledBuild and check")
    args = parser.parse_args()
    run(args.profile, args.build)
