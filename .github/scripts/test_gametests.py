import json
import os
from pathlib import Path
import unittest
from unittest.mock import patch

import gametests
import release


class GameTestChecks(unittest.TestCase):
    @patch.dict(os.environ, {"NEOENCHANTS_CUSTOM_BUDGET": "true", "NEOENCHANTS_TESTS": "stale"})
    def test_fresh_settings_for_each_target_and_profile(self):
        roots = set()
        for profile in gametests.PROFILES:
            def gradle(cmd, *, env, check):
                self.assertTrue(check)
                self.assertEqual(cmd[-1], "runGameTestServer")
                self.assertEqual("chiseledBuild" in cmd, profile == "default")
                self.assertEqual(env.get("NEOENCHANTS_TESTS"), None if profile == "default" else profile + "_")
                self.assertEqual(env.get("NEOENCHANTS_CUSTOM_BUDGET"), "true" if profile == "budget" else None)
                root = Path(next(a.split("=", 1)[1] for a in cmd if a.startswith("-PgameTestRoot=")))
                self.assertNotIn(root, roots)
                roots.add(root)
                for mc in release.TARGETS:
                    path = root / mc / "config/neoenchants.json"
                    if profile == "default":
                        self.assertFalse(path.exists())
                    elif profile == "policy":
                        rules = json.loads(path.read_text())["enchantments"]
                        self.assertEqual({k for k, v in rules.items() if v.get("enabled") is False},
                                         {"cavesight", "smelter", "wayback", "retreat"})
                        self.assertEqual(rules["vein_mine"]["maxLevel"], 7)
                        self.assertFalse(rules["intuition"]["allowOverlevels"])
                    else:
                        self.assertEqual(json.loads(path.read_text())["workBudget"],
                                         {"blocksPerTick": 32, "timeBudgetMs": 2.5})
                    log = root / mc / "logs/latest.log"
                    log.parent.mkdir(parents=True)
                    budget = "32 blocks, 2500000 ns" if profile == "budget" else "96 blocks, 3000000 ns"
                    log.write_text(f"NEOENCHANTS_POLICY_PASS restricted={str(profile == 'policy').lower()}\n"
                                   f"NeoEnchants shared budget: {budget}\nAll 7 required tests passed :)\n")

            with self.subTest(profile=profile), patch("gametests.subprocess.run", side_effect=gradle), patch("builtins.print"):
                gametests.run(profile, build=profile == "default")
        self.assertEqual(len(roots), 3)
        self.assertFalse(any(root.exists() for root in roots))

    def test_no_zero_exit_false_positive_or_wrong_profile(self):
        for profile, log in (("default", "BUILD SUCCESSFUL"),
                             ("policy", "All 0 required tests passed"),
                             ("policy", "All 7 required tests passed\nNEOENCHANTS_POLICY_PASS restricted=false"),
                             ("budget", "All 15 required tests passed\nNeoEnchants shared budget: 96 blocks, 3000000 ns")):
            with self.subTest(profile=profile, log=log), self.assertRaises(ValueError):
                gametests.verify_log(profile, "1.21.1", log)
