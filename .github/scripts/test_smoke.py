import json
import os
from pathlib import Path
import tempfile
import unittest
from unittest.mock import Mock, patch

import smoke


class SmokeTests(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)

    def test_loopback_server_allows_both_clients(self):
        smoke.prepare_server(self.root, 41752, "eula=true")
        entries = json.loads((self.root / "whitelist.json").read_text())
        self.assertEqual({"PreviewClient": "666e5024-5dd9-3425-824d-1bcbca86c8b4",
                          "BareClient": "91715f90-cac0-3fe2-bbca-147e69ff14ed"},
                         {item["name"]: item["uuid"] for item in entries})
        properties = (self.root / "server.properties").read_text().splitlines()
        for line in ["server-ip=127.0.0.1", "server-port=41752", "white-list=true", "enable-rcon=false"]:
            self.assertIn(line, properties)

    def test_user_supplied_eula_required(self):
        with patch.dict(os.environ, {}, clear=True), self.assertRaises(ValueError):
            smoke.accepted_eula(None)
        path = self.root / "eula.txt"
        for value in ("# eula=true", "eula=false", "eula=true\neula=false"):
            path.write_text(value)
            with self.subTest(value=value), self.assertRaises(ValueError):
                smoke.accepted_eula(path)
        path.write_text("# accepted\neula=true\n")
        self.assertEqual(smoke.accepted_eula(path), path.read_text())

    def test_separate_client_classpaths_and_loopback(self):
        program = self.root / "generated args.txt"
        program.write_text("loader.Main\n--username\nPlayer\n--quickPlayMultiplayer\nexample.invalid:25565\n")
        run = {"java": "java", "classpath": ["loader.jar"], "main": "launch.Main",
               "vm": ["@vm.txt"], "program": ["@" + str(program)]}
        launch = {"client": run, "server": run, "test": ["classes/java/gametest", "resources/gametest"]}
        for mode in ("preview", "bare", "server"):
            folder = self.root / mode
            folder.mkdir()
            args = smoke.command(launch, folder, mode, 12345)
            self.assertEqual("neoenchants_test%%" in str(args), mode == "preview")
            self.assertEqual("gametest" in (folder / "classpath.txt").read_text(), mode == "preview")
            if mode != "server":
                text = (folder / "program.txt").read_text()
                self.assertIn("127.0.0.1:12345", text)
                self.assertNotIn("example.invalid", text)
                self.assertIn("PreviewClient" if mode == "preview" else "BareClient", text)
        run["classpath"].append("build/classes/java/main")
        with self.assertRaisesRegex(ValueError, "Development"):
            smoke.command(launch, self.root, "bare", 12345)

    def test_stale_or_cross_target_test_mod_is_rejected(self):
        build = self.root.resolve() / "build"
        launch = build / "smoke/launch.json"
        launch.parent.mkdir(parents=True)
        launch.write_text(json.dumps({"test": ["other/build/classes/java/gametest"]}))
        with self.assertRaisesRegex(ValueError, "Wrong test directories"):
            smoke.load_launch(self.root, "1.0.1")
        resources = build / "resources/gametest"
        launch.write_text(json.dumps({"test": [str(build / "classes/java/gametest"), str(resources)]}))
        toml = resources / "META-INF/neoforge.mods.toml"
        toml.parent.mkdir(parents=True)
        toml.write_text('[[mods]]\nmodId="neoenchants_test"\nversion="1.0.0"\n')
        with self.assertRaisesRegex(ValueError, "Stale test mod"):
            smoke.load_launch(self.root, "1.0.1")

    def test_requires_real_sync_and_all_target_markers_in_order(self):
        markers = ["NEOENCHANTS_INITIAL_SYNC ready=true shape=TUNNEL negotiated=true",
                   "NEOENCHANTS_VISIBILITY_PASS", "NEOENCHANTS_SHORT_GRIP_PASS",
                   "NEOENCHANTS_BOOK_PASS 24 distinct books", "NEOENCHANTS_PREVIEW_PASS"]
        log = self.root / "game.log"
        log.write_text("\n".join(markers))
        with self.assertRaisesRegex(ValueError, "sprites"):
            smoke.check_preview("26.2", self.root)
        (self.root / "books.png").write_bytes(b"\x89PNG\r\n\x1a\n")
        smoke.check_preview("26.2", self.root)
        for missing in markers:
            log.write_text("\n".join(m for m in markers if m != missing))
            with self.subTest(missing=missing), self.assertRaises(ValueError):
                smoke.check_preview("26.2", self.root)
        log.write_text("\n".join(reversed(markers)))
        with self.assertRaises(ValueError):
            smoke.check_preview("26.2", self.root)
        log.write_text("\n".join(m for m in markers if "SHORT_GRIP" not in m).replace("24 distinct", "20 distinct"))
        smoke.check_preview("1.21.1", self.root)

    def test_timeout_and_early_exit_are_failures(self):
        (self.root / "game.log").write_text("")
        process = Mock()
        process.poll.return_value = None
        with self.assertRaises(TimeoutError):
            smoke.wait_for(self.root, "joined", process, timeout=0)
        process.poll.return_value = 0
        with self.assertRaises(RuntimeError):
            smoke.wait_for(self.root, "joined", process)
