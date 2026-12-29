import argparse
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import tomllib
import zipfile


TARGETS = {
    "1.21.1": ["1.21.1"],
    "26.1.2": ["26.1", "26.1.1", "26.1.2"],
    "26.2": ["26.2"],
    "26.3": ["26.3"],
    "26.4.1": ["26.4", "26.4.1"],
}
PLATFORMS = ("curseforge", "modrinth")
OUTPUT = Path("build/release")
RESOURCES = Path("src/main/resources")
PACKAGE = "com/cyberday1/neoenchants"
MIXINS = "neoenchants.mixins.json"
ABSENT_ON_1211 = {
    "air_reserves": "AirReservesMixin", "brace": "BraceMixin",
    "mooring": "HappyGhastMixin", "short_grip": "ShortGripMixin",
}


def properties(path):
    values = {}
    for line in path.read_text(encoding="utf-8").splitlines():
        key, sep, value = line.partition("=")
        if sep and not key.lstrip().startswith("#"):
            values[key.strip()] = value.strip()
    return values


def git(*args):
    return subprocess.check_output(["git", *args], text=True, encoding="utf-8").strip()


def release_tag(version, requested, preview):
    tag = f"v{version}"
    if not re.fullmatch(r"v[0-9]+\.[0-9]+\.[0-9]+", tag):
        raise ValueError(f"Invalid mod_version {version}")
    if not requested and preview:
        return tag
    if requested != tag:
        raise ValueError(f"Expected tag {tag} for mod_version {version}, got {requested!r}")
    if git("rev-parse", f"refs/tags/{tag}^{{commit}}") != git("rev-parse", "HEAD"):
        raise ValueError(f"The checkout does not match {tag}")
    return tag


def changelog(tag, supplied):
    if supplied.strip():
        return supplied.strip()
    ref = f"refs/tags/{tag}"
    if git("cat-file", "-t", ref) != "tag":
        raise ValueError("Use an annotated tag or provide release notes in the manual workflow")
    text = git("for-each-ref", "--format=%(contents)", ref)
    notes = re.split(r"(?m)^-----BEGIN (?:PGP|SSH) SIGNATURE-----", text)[0].strip()
    if not notes:
        raise ValueError("Release notes are empty")
    return notes


def builds():
    root = properties(Path("gradle.properties"))
    folders = {p.parent.name for p in Path("versions").glob("*-neoforge/gradle.properties")}
    if folders != {f"{v}-neoforge" for v in TARGETS}:
        raise ValueError("Release targets and NeoForge projects disagree")
    for mc, games in TARGETS.items():
        project = Path("versions", f"{mc}-neoforge")
        props = properties(project / "gradle.properties")
        if props["mc_version"] != mc or props["mod_loader"] != "neoforge":
            raise ValueError(f"Unexpected Minecraft version or loader in {project}")
        yield {
            "mc": mc,
            "games": "\n".join(games),
            "line": games[0],
            "java": props["java_version"],
            "channel": "beta" if "beta" in props["neo_version"] else "release",
            "file": f"{root['mod_id']}-neoforge-{root['mod_version']}+{mc}.jar",
        }


def uploads(operation, selected, configured, targets):
    if operation in PLATFORMS:
        if selected == "automatic":
            raise ValueError("Choose a Minecraft version or explicitly select all for this platform")
        if operation not in configured:
            raise ValueError(f"Check {operation.upper()}_PROJECT_ID and {operation.upper()}_TOKEN in GitHub Actions")
        platforms = [operation]
    else:
        if selected not in ("automatic", "all"):
            raise ValueError("Choose a single platform to retry an individual JAR")
        selected = "all"
        platforms = configured if operation == "release" else []
    if selected != "all" and selected not in TARGETS:
        raise ValueError(f"Unknown Minecraft target {selected}")
    return [
        dict(build, platform=platform)
        for build in targets if selected in ("all", build["mc"])
        for platform in platforms
    ]


def plan():
    operation = os.environ.get("OPERATION", "preview")
    if operation not in ("preview", "release", "github", *PLATFORMS):
        raise ValueError("Unknown publishing operation")
    preview = operation == "preview"
    recovery = operation in PLATFORMS
    ref = os.environ.get("GITHUB_REF", "")
    pushed_tag = ref.removeprefix("refs/tags/") if ref.startswith("refs/tags/") else ""
    requested = os.environ.get("INPUT_TAG") or pushed_tag
    version = properties(Path("gradle.properties"))["mod_version"]
    tag = release_tag(version, requested, preview)
    targets = list(builds())
    configured = [p for p in PLATFORMS if os.environ.get(f"{p.upper()}_PROJECT_ID", "").strip()]
    matrix = uploads(operation, os.environ.get("MINECRAFT") or "automatic", configured, targets)
    supplied = os.environ.get("INPUT_CHANGELOG", "")
    if recovery and supplied.strip():
        raise ValueError("Platform recovery uses the existing GitHub release notes")
    if not recovery and (requested or supplied.strip()):
        notes = changelog(tag, supplied)
        OUTPUT.mkdir(parents=True, exist_ok=True)
        (OUTPUT / "CHANGELOG.md").write_text(notes + "\n", encoding="utf-8")
    for build in targets:
        print(build["file"], build["channel"], ", ".join(build["games"].splitlines()))
    print(f"{operation} {tag} - {len(matrix)} platform uploads")
    if "GITHUB_OUTPUT" in os.environ:
        with open(os.environ["GITHUB_OUTPUT"], "a", encoding="utf-8") as out:
            print(f"tag={tag}", file=out)
            if requested:
                print("tag_object=" + git("rev-parse", f"refs/tags/{tag}"), file=out)
            print(f"recovery={str(recovery).lower()}", file=out)
            print(f"github={str(operation in ('github', 'release')).lower()}", file=out)
            print("matrix=" + (json.dumps({"include": matrix}) if matrix else ""), file=out)


def verify_books(files, mc):
    expected = {p.stem for p in (RESOURCES / "data/neoenchants/enchantment").glob("*.json")}
    if mc == "1.21.1":
        expected -= ABSENT_ON_1211.keys()
    if not expected:
        raise ValueError("Missing enchantment definitions")
    for folder, ext in (
        ("data/neoenchants/enchantment/", ".json"),
        ("assets/neoenchants/textures/item/book/", ".png"),
        ("assets/neoenchants/models/item/book/", ".json"),
        ("assets/neoenchants/items/book/", ".json"),
    ):
        # Minecraft 1.21.1 uses models directly, without the newer item definitions.
        ids = set() if mc == "1.21.1" and folder.endswith("/items/book/") else expected
        names = {n for n in files if n.startswith(folder) and n.endswith(ext)}
        diff = names ^ {f"{folder}{key}{ext}" for key in ids}
        if diff:
            raise ValueError(f"Missing or unexpected files for {mc}: {sorted(diff)}")
    return expected


def read_json(jar, name):
    try:
        value = json.loads(jar.read(name))
    except (KeyError, ValueError) as error:
        raise ValueError(f"Missing or invalid JSON in {name}") from error
    if not isinstance(value, dict):
        raise ValueError(f"Expected a JSON object in {name}")
    return value


def verify_classes(jar, files, java):
    required = {f"{PACKAGE}/{name}.class" for name in (
        "NeoEnchants", "neoforge/NeoEnchantsNeoForge", "neoforge/NeoEnchantsNeoForgeClient",
    )}
    if missing := required - files:
        raise ValueError(f"Missing entry classes: {sorted(missing)}")
    # Minor 65535 would require --enable-preview even on the correct JVM.
    header = bytes.fromhex("cafebabe0000") + (int(java) + 44).to_bytes(2, "big")
    for name in files:
        if not name.endswith(".class"):
            continue
        data = jar.read(name)
        if not data.startswith(header) or len(data) < 10:
            raise ValueError(f"Invalid Java {java} class header in {name}")
        # Check a complete CONSTANT_Utf8 entry. The client's name starts with the common entry name.
        internal = name.removesuffix(".class").encode()
        if b"\x01" + len(internal).to_bytes(2, "big") + internal not in data:
            raise ValueError(f"Wrong class name in {name}")
        if name in required and "/neoforge/" in name and b"Lnet/neoforged/fml/common/Mod;" not in data:
            raise ValueError(f"Missing NeoForge @Mod in {name}")


def verify_mixins(jar, files, meta, mc):
    if [entry.get("config") for entry in meta.get("mixins", [])] != [MIXINS]:
        raise ValueError(f"Expected NeoForge to load {MIXINS}")
    config = read_json(jar, MIXINS)
    package = f"{PACKAGE}/mixin"
    if config.get("package") != package.replace("/", ".") or config.get("required") is not True:
        raise ValueError(f"Wrong package or optional configuration in {MIXINS}")
    source = json.loads((RESOURCES / MIXINS).read_bytes())
    absent = {*ABSENT_ON_1211.values(), "ShortGripClientMixin"} if mc == "1.21.1" else set()
    seen = set()
    for group in ("mixins", "client", "server"):
        names = config.get(group, [])
        expected = [n for n in source.get(group, []) if n not in absent]
        if names != expected:
            raise ValueError(f"Unexpected {group} declarations in {MIXINS} for {mc}")
        for name in names:
            path = f"{package}/{name.replace('.', '/')}.class"
            if path in seen or path not in files:
                raise ValueError(f"Duplicate or missing {group} class: {path}")
            seen.add(path)


def verify_resources(jar, files, mc):
    ids = verify_books(files, mc)
    lang = read_json(jar, "assets/neoenchants/lang/en_us.json")
    translations = {f"enchantment.neoenchants.{key}" for key in ids}
    if {key for key in lang if key.startswith("enchantment.neoenchants.")} != translations:
        raise ValueError(f"Wrong enchantment translations for {mc}")
    expected = {f"neoenchants:{key}" for key in ids}
    for tag in ("in_enchanting_table", "on_random_loot", "tradeable"):
        path = f"data/minecraft/tags/enchantment/{tag}.json"
        entry = read_json(jar, path)
        values = entry.get("values")
        if (entry.get("replace", False) is not False or not isinstance(values, list)
                or not all(isinstance(v, str) for v in values)
                or len(values) != len(expected) or set(values) != expected):
            raise ValueError(f"Wrong acquisition tag in {path}")
    # Nested tags such as tools_and_weapons -> digging must also survive packaging.
    for source in (RESOURCES / "data/neoenchants/tags").rglob("*.json"):
        path = source.relative_to(RESOURCES).as_posix()
        if read_json(jar, path) != json.loads(source.read_bytes()):
            raise ValueError(f"Wrong tag contents in {path}")
    textures = set()
    for key in sorted(ids):
        path = f"data/neoenchants/enchantment/{key}.json"
        definition = read_json(jar, path)
        description = definition.get("description")
        if not isinstance(description, dict) or description.get("translate") != f"enchantment.neoenchants.{key}":
            raise ValueError(f"Wrong enchantment translation in {path}")
        if definition != json.loads((RESOURCES / path).read_bytes()):
            raise ValueError(f"Wrong enchantment definition in {path}")
        model = f"neoenchants:item/book/{key}"
        if mc != "1.21.1":
            path = f"assets/neoenchants/items/book/{key}.json"
            if read_json(jar, path).get("model") != {"type": "minecraft:model", "model": model}:
                raise ValueError(f"Wrong book model in {path}")
        path = f"assets/neoenchants/models/item/book/{key}.json"
        data = read_json(jar, path)
        if data.get("parent") != "minecraft:item/generated" or data.get("textures") != {"layer0": model}:
            raise ValueError(f"Wrong book texture link in {path}")
        # Match the artwork to this ID in the tagged checkout, even when all PNGs are distinct.
        path = f"assets/neoenchants/textures/item/book/{key}.png"
        png = jar.read(path)
        if png in textures or not png.startswith(b"\x89PNG\r\n\x1a\n") or png != (RESOURCES / path).read_bytes():
            raise ValueError(f"Wrong or duplicate book texture in {path}")
        textures.add(png)


def verify_jar(path, build, root, props):
    with zipfile.ZipFile(path) as jar:
        files = set(jar.namelist())
        if jar.testzip() or any("/neoenchants/test/" in n or "neoenchants_test" in n for n in files):
            raise ValueError(f"Corrupt JAR or test content in {path}")
        if len(files) != len(jar.namelist()):
            raise ValueError(f"Duplicate entries in {path}")
        meta = tomllib.loads(jar.read("META-INF/neoforge.mods.toml").decode())
        mod, = meta["mods"]
        if (mod["modId"] != root["mod_id"] or mod["version"] != root["mod_version"]
                or meta.get("modLoader") != "javafml" or meta.get("loaderVersion") != props["loader_version_range"]):
            raise ValueError(f"Wrong mod or version in {path}")
        dependencies = {d["modId"]: d for d in meta["dependencies"][root["mod_id"]]}
        for name, key in (("minecraft", "mc_version_range"), ("neoforge", "neo_version_range")):
            dep = dependencies[name]
            if dep["versionRange"] != props[key] or dep["type"] != "required" or dep["side"] != "BOTH":
                raise ValueError(f"Wrong {name} dependency in {path}")
        if not {mod["logoFile"], mod["iconFile"]} <= files:
            raise ValueError(f"Missing branding in {path}")
        verify_classes(jar, files, build["java"])
        verify_mixins(jar, files, meta, build["mc"])
        verify_resources(jar, files, build["mc"])


def stage(source=None):
    root = properties(Path("gradle.properties"))
    verified = []
    for build in builds():
        project = Path("versions", build["mc"] + "-neoforge")
        jar = (source or project / "build/libs") / build["file"]
        verify_jar(jar, build, root, properties(project / "gradle.properties"))
        verified.append(jar)
    if {p.name for p in OUTPUT.glob("*.jar")} - {p.name for p in verified}:
        raise ValueError(f"Remove stale JARs from {OUTPUT} before staging")
    OUTPUT.mkdir(parents=True, exist_ok=True)
    for jar in verified:
        shutil.copyfile(jar, OUTPUT / jar.name)
    print(f"Verified {len(verified)} JARs in {OUTPUT}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("step", choices=("plan", "stage"))
    parser.add_argument("--source", type=Path)
    args = parser.parse_args()
    if args.step == "plan":
        plan()
    else:
        stage(args.source)
