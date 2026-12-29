"""Exercise the complete JAR verifier before Gradle runs or a release is downloaded."""
import io
import json
from pathlib import Path
from string import Template
import unittest
import zipfile

import release


def jar_entries(build, root, props):
    # A fresh checkout has resources but no compiled classes. Supply just the class
    # headers and names probed by release.py. Do not read or modify a build output.
    source = release.RESOURCES
    files = {f.relative_to(source).as_posix(): f.read_bytes() for f in source.rglob("*") if f.is_file()}
    toml = "META-INF/neoforge.mods.toml"
    files[toml] = Template(files[toml].decode()).substitute(root | props)
    manifest = json.loads(files[release.MIXINS])
    if build["mc"] == "1.21.1":
        excluded = {"air_reserves", "brace", "mooring", "short_grip"}
        files = {k: v for k, v in files.items()
                 if not k.startswith("assets/neoenchants/items/book/") and Path(k).stem not in excluded}
        manifest["mixins"] = [x for x in manifest["mixins"] if x not in release.ABSENT_ON_1211.values()]
        manifest["client"] = [x for x in manifest.get("client", []) if x != "ShortGripClientMixin"]
        files[release.MIXINS] = json.dumps(manifest)
        lang = "assets/neoenchants/lang/en_us.json"
        entries = json.loads(files[lang])
        for key in excluded:
            del entries[f"enchantment.neoenchants.{key}"]
        files[lang] = json.dumps(entries)
        for name in files:
            if name.startswith("data/minecraft/tags/enchantment/"):
                tag = json.loads(files[name])
                tag["values"] = [v for v in tag["values"] if v.partition(":")[2] not in excluded]
                files[name] = json.dumps(tag)
    classes = ["NeoEnchants", "neoforge/NeoEnchantsNeoForge", "neoforge/NeoEnchantsNeoForgeClient",
               "common/AreaQueue", "common/AreaQueue$Job"]
    for group in ("mixins", "client", "server"):
        classes.extend("mixin/" + name.replace(".", "/") for name in manifest.get(group, []))
    header = bytes.fromhex("cafebabe00000041" if build["java"] == "21" else "cafebabe00000045")
    for name in classes:
        path = f"{release.PACKAGE}/{name}"
        data = header + b"\0\2\1" + len(path).to_bytes(2, "big") + path.encode()
        if name.startswith("neoforge/"):
            data += b"Lnet/neoforged/fml/common/Mod;"
        files[path + ".class"] = data
    return files


class ArtifactTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.root = release.properties(Path("gradle.properties"))
        cls.builds = {b["mc"]: b for b in release.builds()}
        cls.props = {mc: release.properties(Path("versions", mc + "-neoforge/gradle.properties"))
                     for mc in cls.builds}
        cls.entries = {mc: jar_entries(b, cls.root, cls.props[mc]) for mc, b in cls.builds.items()}

    def verify(self, changes, mc="26.2"):
        archive = io.BytesIO()
        with zipfile.ZipFile(archive, "w") as jar:
            for name, data in (self.entries[mc] | changes).items():
                if data is not None:
                    jar.writestr(name, data)
        release.verify_jar(archive, self.builds[mc], self.root, self.props[mc])

    def test_all_targets_including_legacy_filter(self):
        for mc in self.builds:
            with self.subTest(mc=mc):
                self.verify({}, mc)

    def test_missing_entrypoint(self):
        for suffix in ("", "Client"):
            with self.subTest(suffix=suffix), self.assertRaisesRegex(ValueError, "Missing entry classes"):
                self.verify({f"{release.PACKAGE}/neoforge/NeoEnchantsNeoForge{suffix}.class": None})

    def test_entrypoint_substitution_and_missing_mod_annotation(self):
        entry = f"{release.PACKAGE}/neoforge/NeoEnchantsNeoForge"
        files = self.entries["26.2"]
        with self.assertRaisesRegex(ValueError, "Wrong class name"):
            self.verify({entry + ".class": files[entry + "Client.class"]})
        with self.assertRaisesRegex(ValueError, "@Mod"):
            self.verify({entry + ".class": files[entry + ".class"].replace(b"common/Mod;", b"common/Bad;")})

    def test_wrong_or_truncated_header_in_any_class(self):
        for suffix, header in (("", "cafebabe00000046"), ("$Job", "0000000000000045"),
                               ("", "cafebabeffff0045"), ("$Job", "cafebabe")):
            with self.subTest(suffix=suffix, header=header), self.assertRaisesRegex(ValueError, "AreaQueue"):
                self.verify({f"{release.PACKAGE}/common/AreaQueue{suffix}.class": bytes.fromhex(header) + b"\0\1"})

    def test_mixin_config_must_be_loaded(self):
        toml = "META-INF/neoforge.mods.toml"
        with self.assertRaisesRegex(ValueError, "Expected NeoForge"):
            self.verify({toml: self.entries["26.2"][toml].replace(release.MIXINS, "other.mixins.json")})

    def test_wrong_loader_floor(self):
        toml = "META-INF/neoforge.mods.toml"
        expected = self.props["26.2"]["neo_version_range"]
        with self.assertRaisesRegex(ValueError, "Wrong neoforge dependency"):
            self.verify({toml: self.entries["26.2"][toml].replace(expected, "[0,)")})

    def test_missing_class_or_wrong_mixin_group(self):
        for mc in ("1.21.1", "26.2"):
            manifest = json.loads(self.entries[mc][release.MIXINS])
            for group in ("mixins", "client"):
                for name in manifest.get(group, [])[:1]:
                    path = f"{release.PACKAGE}/mixin/{name.replace('.', '/')}.class"
                    with self.subTest(mc=mc, group=group), self.assertRaisesRegex(ValueError, "missing .* class"):
                        self.verify({path: None}, mc)
            manifest.setdefault("client", []).append(manifest["mixins"].pop())
            with self.assertRaisesRegex(ValueError, "declarations"):
                self.verify({release.MIXINS: json.dumps(manifest)}, mc)

    def test_swapped_model_texture_and_artwork(self):
        for folder, ext, message in (("items/book", "json", "book model"),
                                     ("models/item/book", "json", "texture link"),
                                     ("textures/item/book", "png", "book texture")):
            a, b = [f"assets/neoenchants/{folder}/{key}.{ext}" for key in ("vein_mine", "lumberjack")]
            files = self.entries["26.2"]
            with self.subTest(folder=folder), self.assertRaisesRegex(ValueError, message):
                self.verify({a: files[b], b: files[a]})

    def test_missing_or_wrong_enchantment_references(self):
        path = "data/neoenchants/enchantment/vein_mine.json"
        with self.assertRaisesRegex(ValueError, "translation"):
            self.verify({path: self.entries["26.2"][path].replace(b"enchantment.neoenchants.vein_mine", b"wrong")})
        for tag in ("smelter", "digging"):
            with self.assertRaisesRegex(ValueError, tag + ".json"):
                self.verify({f"data/neoenchants/tags/item/enchantable/{tag}.json": None})
        with self.assertRaisesRegex(ValueError, "invalid JSON"):
            self.verify({"assets/neoenchants/models/item/book/wayback.json": "{"})

    def test_acquisition_tags_are_complete_and_additive(self):
        for name in ("tradeable", "on_random_loot", "in_enchanting_table"):
            path = f"data/minecraft/tags/enchantment/{name}.json"
            tag = json.loads(self.entries["1.21.1"][path])
            for changes in ({"replace": True}, {"values": tag["values"][1:]},
                            {"values": tag["values"] + ["neoenchants:brace"]},
                            {"values": tag["values"] + tag["values"][:1]}):
                with self.subTest(name=name, changes=changes), self.assertRaisesRegex(ValueError, "acquisition tag"):
                    self.verify({path: json.dumps(tag | changes)}, "1.21.1")
