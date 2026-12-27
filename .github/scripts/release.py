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
    expected = {p.stem for p in Path("src/main/resources/data/neoenchants/enchantment").glob("*.json")}
    if mc == "1.21.1":
        expected -= {"air_reserves", "brace", "mooring", "short_grip"}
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


def verify_jar(path, build, root, props):
    with zipfile.ZipFile(path) as jar:
        files = set(jar.namelist())
        if jar.testzip() or any("/neoenchants/test/" in n or "neoenchants_test" in n for n in files):
            raise ValueError(f"Corrupt JAR or test content in {path}")
        if len(files) != len(jar.namelist()):
            raise ValueError(f"Duplicate entries in {path}")
        meta = tomllib.loads(jar.read("META-INF/neoforge.mods.toml").decode())
        mod, = meta["mods"]
        if mod["modId"] != root["mod_id"] or mod["version"] != root["mod_version"]:
            raise ValueError(f"Wrong mod or version in {path}")
        dependencies = {d["modId"]: d for d in meta["dependencies"][root["mod_id"]]}
        for name, key in (("minecraft", "mc_version_range"), ("neoforge", "neo_version_range")):
            dep = dependencies[name]
            if dep["versionRange"] != props[key] or dep["type"] != "required" or dep["side"] != "BOTH":
                raise ValueError(f"Wrong {name} dependency in {path}")
        header = jar.read("com/cyberday1/neoenchants/NeoEnchants.class")[:8]
        if header[:4] != bytes.fromhex("cafebabe") or int.from_bytes(header[6:8], "big") != int(build["java"]) + 44:
            raise ValueError(f"Wrong Java version in {path}")
        if not {mod["logoFile"], mod["iconFile"], "neoenchants.mixins.json"} <= files:
            raise ValueError(f"Missing branding or mixin configuration in {path}")
        verify_books(files, build["mc"])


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
