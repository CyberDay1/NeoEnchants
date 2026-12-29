# Building and publishing NeoEnchants

[Build and release](https://github.com/CyberDay1/NeoEnchants/actions/workflows/release.yml) runs on pull requests and pushes to `main`. These runs and manual **preview** runs test all five versions without publishing. Download the `neoenchants-vX.Y.Z` artifact from a completed run to inspect the JARs.

## Preview locally

Run these commands from a clean checkout with JDK 25, JDK 21 and Python 3.11 or newer. On Windows, use `py -3` and `.\gradlew.bat` in place of `python3` and `./gradlew`.

```bash
python3 -B -m unittest discover -s .github/scripts
python3 .github/scripts/release.py plan
python3 -B .github/scripts/gametests.py default --build
python3 -B .github/scripts/gametests.py policy
python3 -B .github/scripts/gametests.py budget
python3 .github/scripts/release.py stage
```

The [GameTest runner](.github/scripts/gametests.py) starts each version and profile in a separate temporary directory. It leaves existing worlds and configs alone. Each run must report successful required tests and the expected policy or budget in all five server logs.

| Profile | Coverage |
|---|---|
| `default --build` | Runs `chiseledBuild`, `check` and the full GameTest suite with the shipped defaults. Omit `--build` to rerun the suite alone. |
| `policy` | Runs `policy_` tests with Smelter, Wayback, Retreat and Cavesight disabled, Vein Mine capped at VII and Intuition overlevels disabled. The test mod also applies Harvester and Cultivator limits. |
| `budget` | Runs `budget_` tests with 32 blocks and 2.5 ms per tick. |

The [release script](.github/scripts/release.py) checks metadata and loader ranges, every Java class header, both NeoForge entrypoints, common and client mixins, enchantment tags and translations. It follows each book's model and texture links and compares the PNG with its namesake in the checked-out source. All five JARs must pass before it copies any to `build/release/`. Builds that use a beta NeoForge version go to the beta channel on the mod platforms.

| JAR suffix | Supported Minecraft versions | Java |
|---|---|---|
| `1.21.1` | 1.21.1 | 21 |
| `26.1.2` | 26.1, 26.1.1, 26.1.2 | 25 |
| `26.2` | 26.2 | 25 |
| `26.3` | 26.3 | 25 |
| `26.4.1` | 26.4, 26.4.1 | 25 |

## Check packaged clients

After staging, use the following optional check on a machine with a graphical display. Supply your own accepted Minecraft server `eula.txt`. The runner refuses to start the server without explicit acceptance.

```bash
./gradlew --no-parallel --max-workers=2 exportSmokeLaunch
python3 -B .github/scripts/smoke.py --eula /path/to/eula.txt
```

To run one version, use a task such as `:26.2-neoforge:exportSmokeLaunch` and add `--minecraft 26.2` to the Python command. The Gradle task prepares launch files without starting a game. The [runner](.github/scripts/smoke.py) starts a temporary server bound to `127.0.0.1` with online authentication disabled for local test players. The server and preview client load the same staged JAR through `mods/`. Only the preview client receives the test mod.

The preview checks the initial live shape sync, outline visibility, Short Grip on 26.x, rendered books and logout. A second NeoForge client with an empty `mods/` directory and no test code must join and receive a server message. This checks a NeoForge client without NeoEnchants. Vanilla clients and minimum supported NeoForge builds need separate compatibility runs. In particular, test the 26.2 lower bound from [its Gradle properties](versions/26.2-neoforge/gradle.properties) before widening that range.

For a headless CI run, a maintainer who has accepted the Minecraft server EULA for the test environment can set the repository variable `NEOENCHANTS_SMOKE_EULA` to `eula=true`. Run **Build and release** manually with **preview** and leave the tag blank. Each version runs under Xvfb using the staged artifact from the build job. The graphical jobs stay off for pull requests, pushes, tagged previews, publishing and recovery. Remove the variable to disable them for future previews.

## Configure publishing

Set NeoEnchants project IDs in [Actions variables](https://github.com/CyberDay1/NeoEnchants/settings/variables/actions) and upload tokens in [Actions secrets](https://github.com/CyberDay1/NeoEnchants/settings/secrets/actions).

| Platform | Repository variable | Repository secret |
|---|---|---|
| CurseForge | `CURSEFORGE_PROJECT_ID` | `CURSEFORGE_TOKEN` |
| Modrinth | `MODRINTH_PROJECT_ID` | `MODRINTH_TOKEN` |

For Modrinth, the [publisher](https://github.com/Kir-Antipov/mc-publish/blob/c23376546a97f5ba7984e94445da359459b14419/src/platforms/modrinth/modrinth-uploader.ts#L60-L122) can resolve the `neoenchants` slug when the token can read the project. Update the variable if the slug changes, or use the permanent project ID.

The [workflow](.github/workflows/release.yml) skips each platform until both entries are set. A release can publish files publicly on those platforms while the repository is private. GitHub Releases uses the built-in GitHub token.

## Publish a version

If you already submitted files manually, leave that platform's token unset for the tag push. After the GitHub release exists, use the recovery steps below for any missing files.

1. Check `mod_version` in [gradle.properties](gradle.properties) and review the preview for the commit you intend to release.
2. From that commit, replace `vX.Y.Z` with the matching version and run `git tag -a vX.Y.Z --cleanup=verbatim -F notes.md`. The annotated tag supplies the release notes. Verify them with `git tag -l vX.Y.Z --format="%(contents)"`.
3. **Pushing the tag starts publication.** Run `git push origin refs/tags/vX.Y.Z` only when the release is approved. The workflow verifies the tag, runs the tests and attaches five JARs to one GitHub release. It then uploads each JAR once per configured platform.

## Recover a missing upload

Check the destination first. A failed run may have published some files. In **Actions → Build and release → Run workflow**, enter the existing tag and choose `curseforge` or `modrinth`. Select the missing JAR by suffix. Choose `all` only when all five are missing from that platform. Recovery uses the original GitHub release notes and JARs.

If the tag exists but the GitHub release is missing, choose `github` to create just the GitHub release or `release` to include configured platforms. The changelog field overrides the tag text for a new release. Lightweight tags require explicit notes.

## Preview the guide

With Ruby 3.3 and Bundler installed, run `bundle install` and `bundle exec jekyll serve` from `docs/`. Open the local URL printed by Jekyll.

[Publish the guide](.github/workflows/pages.yml) checks the site on changes to the guide or its workflow on `main`. It also runs manually. Deployment requires `main` and GitHub Actions as the source in [Pages settings](https://github.com/CyberDay1/NeoEnchants/settings/pages).
