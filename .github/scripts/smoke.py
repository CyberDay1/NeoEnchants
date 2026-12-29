"""Opt-in loopback preview and NeoForge-only join against a staged NeoEnchants JAR."""
import argparse
from contextlib import contextmanager
import hashlib
import json
import os
from pathlib import Path
import shutil
import socket
import subprocess
import tempfile
import time
import tomllib
import uuid

import release


def accepted_eula(path):
    value = path.read_text(encoding="utf-8") if path else os.environ.get("NEOENCHANTS_SMOKE_EULA", "")
    settings = [s.strip() for s in value.splitlines() if s.strip() and not s.lstrip().startswith("#")]
    if settings != ["eula=true"]:
        raise ValueError("Supply your accepted Minecraft server eula.txt via --eula or the CI variable")
    return value


def load_launch(project, version):
    build = project.resolve() / "build"
    launch = json.loads((build / "smoke/launch.json").read_bytes())
    classes = build / "classes/java/gametest"
    resources = build / "resources/gametest"
    if {Path(p).resolve() for p in launch["test"]} != {classes, resources}:
        raise ValueError(f"Wrong test directories for {project}. Rerun exportSmokeLaunch")
    mod, = tomllib.loads((resources / "META-INF/neoforge.mods.toml").read_text(encoding="utf-8"))["mods"]
    if mod["modId"] != "neoenchants_test" or mod["version"] != version:
        raise ValueError(f"Stale test mod for {project}. Rerun exportSmokeLaunch")
    return launch


def command(launch, folder, mode, port):
    run = launch["server" if mode == "server" else "client"]
    cp = list(run["classpath"])
    vm = [a.replace("\\\\", "\\") if a.startswith("@") else a for a in run["vm"]]
    if any("fml.modFolders=" in arg for arg in vm) or any(
            p.replace("\\", "/").endswith(("/classes/java/main", "/resources/main", "/gametest"))
            or Path(p).name.startswith("neoenchants-neoforge-") for p in cp):
        raise ValueError("Development or duplicate mod classes on the smoke classpath")
    if mode == "preview":
        tests = launch["test"]
        cp = tests + cp
        vm.append("-Dfml.modFolders=" + os.pathsep.join(f"neoenchants_test%%{p}" for p in tests))
    # Java's argument files keep even the legacy classpath within Windows command length limits.
    classpath = os.pathsep.join(cp).replace("\\", "/")
    (folder / "classpath.txt").write_text(f'-cp\n"{classpath}"\n', encoding="utf-8")
    program, = run["program"]
    if not program.startswith("@"):
        raise ValueError("Expected a prepared ModDev program argument file")
    lines = Path(program[1:].replace("\\\\", "\\")).read_text(encoding="utf-8").splitlines()
    if mode != "server":
        lines[lines.index("--username") + 1] = "PreviewClient" if mode == "preview" else "BareClient"
        lines[lines.index("--quickPlayMultiplayer") + 1] = f"127.0.0.1:{port}"
        lines.extend(["--width", "1280", "--height", "800"])
        (folder / "config").mkdir()
        (folder / "config/fml.toml").write_text("earlyWindowControl = false\nearlyWindowMaximized = false\n")
        (folder / "options.txt").write_text(
            "version:3955\nfullscreen:false\npauseOnLostFocus:false\nrenderDistance:5\nsimulationDistance:5\n"
            "enableVsync:false\nmaxFps:30\nguiScale:2\ntutorialStep:none\nskipMultiplayerWarning:true\n"
            "joinedFirstServer:true\nonboardAccessibility:false\nsoundCategory_master:0.0\n")
    (folder / "program.txt").write_text("\n".join(lines) + "\n", encoding="utf-8")
    return [run["java"], "-Xmx2700m", "-XX:ActiveProcessorCount=3", "-Djava.net.preferIPv4Stack=true",
            "@classpath.txt", *vm, run["main"], "@program.txt"]


def log(folder):
    return (folder / "game.log").read_text(encoding="utf-8", errors="replace")


@contextmanager
def game(root, mode, launch, port, jar):
    folder = root / mode
    folder.mkdir(exist_ok=True)
    (folder / "mods").mkdir()
    if mode != "bare":
        shutil.copyfile(jar, folder / "mods" / jar.name)
    env = dict(os.environ, ALSOFT_DRIVERS="null", SDL_AUDIO_DRIVER="dummy")
    env.pop("MOD_CLASSES", None)
    args = command(launch, folder, mode, port)
    with (folder / "game.log").open("wb") as out, subprocess.Popen(
        args, cwd=folder, env=env, stdin=subprocess.PIPE if mode == "server" else subprocess.DEVNULL,
        stdout=out, stderr=subprocess.STDOUT, text=True, encoding="utf-8",
    ) as proc:
        try:
            yield proc
        except Exception:
            print(f"{mode} console tail\n{log(folder)[-4000:]}", flush=True)
            raise
        finally:
            if proc.poll() is None:
                proc.terminate()
                try:
                    proc.wait(timeout=15)
                except subprocess.TimeoutExpired:
                    proc.kill()


def wait_for(folder, marker, *processes, timeout=300):
    deadline = time.monotonic() + timeout
    while marker not in log(folder):
        if any(proc.poll() is not None for proc in processes):
            raise RuntimeError(f"A game exited before {marker}")
        if time.monotonic() >= deadline:
            raise TimeoutError(f"Timed out waiting for {marker}")
        time.sleep(0.5)


def console(server, *commands):
    server.stdin.write("\n".join(commands) + "\n")
    server.stdin.flush()


def check_preview(mc, folder):
    text = log(folder)
    markers = ["NEOENCHANTS_INITIAL_SYNC ready=true shape=TUNNEL negotiated=true", "NEOENCHANTS_VISIBILITY_PASS"]
    if mc != "1.21.1":
        markers.append("NEOENCHANTS_SHORT_GRIP_PASS")
    markers.extend(["NEOENCHANTS_BOOK_PASS " + ("20" if mc == "1.21.1" else "24") + " ", "NEOENCHANTS_PREVIEW_PASS"])
    remaining = text
    for marker in markers:
        _, found, remaining = remaining.partition(marker)
        if not found:
            raise ValueError(f"{mc} missing {marker}")
    frame = folder / "books.png"
    if "NEOENCHANTS_PREVIEW_FAIL" in text or not frame.is_file() or not frame.read_bytes().startswith(b"\x89PNG\r\n\x1a\n"):
        raise ValueError(f"{mc} preview failed or never captured book sprites")


def prepare_server(folder, port, eula):
    # Modern servers enable the allowlist by default. Match Minecraft's offline player UUIDs.
    players = []
    for name in ("PreviewClient", "BareClient"):
        offline = hashlib.md5(("OfflinePlayer:" + name).encode("utf-8"), usedforsecurity=False)
        players.append({"name": name, "uuid": str(uuid.UUID(bytes=offline.digest(), version=3))})
    (folder / "whitelist.json").write_text(json.dumps(players), encoding="utf-8")
    (folder / "eula.txt").write_text(eula, encoding="utf-8")
    (folder / "server.properties").write_text(
        f"server-ip=127.0.0.1\nserver-port={port}\nonline-mode=false\nenforce-secure-profile=false\n"
        "white-list=true\nenable-query=false\nenable-rcon=false\nenable-status=false\n"
        "level-type=minecraft:flat\ngenerate-structures=false\nview-distance=5\nsimulation-distance=5\n"
        'generator-settings={"layers":[{"block":"minecraft:bedrock","height":1},'
        '{"block":"minecraft:grass_block","height":1}],"biome":"minecraft:plains"}\n'
        "pause-when-empty-seconds=0\nspawn-protection=0\ndifficulty=peaceful\nallow-flight=true\n",
        encoding="utf-8",
    )


def smoke(build, source, eula):
    mc = build["mc"]
    project = Path("versions", mc + "-neoforge")
    jar = source / build["file"]
    props = release.properties(Path("gradle.properties"))
    release.verify_jar(jar, build, props, release.properties(project / "gradle.properties"))
    launch = load_launch(project, props["mod_version"])
    with tempfile.TemporaryDirectory(prefix=f"neoenchants-smoke-{mc}-") as tmp:
        root = Path(tmp)
        server_dir = root / "server"
        server_dir.mkdir()
        with socket.socket() as listener:
            listener.bind(("127.0.0.1", 0))
            port = listener.getsockname()[1]
        prepare_server(server_dir, port, eula)
        with game(root, "server", launch, port, jar) as server:
            wait_for(server_dir, ')! For help, type "help"', server)
            if not (server_dir / "config/neoenchants.json").is_file():
                raise ValueError(f"{mc} server did not load NeoEnchants")
            console(server, "forceload add 8 8")
            with game(root, "preview", launch, port, jar) as preview:
                wait_for(server_dir, "PreviewClient joined the game", server, preview)
                console(server, "fill 6 119 6 11 119 12 minecraft:stone", "fill 6 120 6 11 123 12 minecraft:air",
                        "fill 8 120 11 9 121 11 minecraft:stone", "gamemode survival PreviewClient",
                        "tp PreviewClient 8.5 120 8.5 0 0", "time set noon")
                if preview.wait(timeout=240) != 0:
                    raise RuntimeError(f"{mc} preview exited abnormally")
                check_preview(mc, root / "preview")
            # This second client has neither a NeoEnchants JAR nor dev/test classes.
            with game(root, "bare", launch, port, jar) as bare:
                wait_for(server_dir, "BareClient joined the game", server, bare)
                console(server, 'tellraw BareClient {"text":"NEOENCHANTS_BARE_JOIN_PASS"}')
                wait_for(root / "bare", "NEOENCHANTS_BARE_JOIN_PASS", server, bare, timeout=60)
                if list((root / "bare/config").glob("neoenchants*")):
                    raise ValueError("Server-only check unexpectedly loaded NeoEnchants on the client")
                console(server, "kick BareClient")
                wait_for(server_dir, "BareClient left the game", server, timeout=30)
            console(server, "stop")
            if server.wait(timeout=90) != 0:
                raise RuntimeError(f"{mc} server exited abnormally")
        print(f"{mc} packaged preview and NeoForge-only join passed", flush=True)


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--eula", type=Path, help="Path to your accepted Minecraft server eula.txt")
    parser.add_argument("--source", type=Path, default=release.OUTPUT)
    parser.add_argument("--minecraft", choices=release.TARGETS)
    args = parser.parse_args()
    acceptance = accepted_eula(args.eula)
    for target in release.builds():
        if args.minecraft is None or target["mc"] == args.minecraft:
            smoke(target, args.source, acceptance)
