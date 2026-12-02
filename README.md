# Tinkers Fabric

An **unofficial**, community-made port of [Tinkers' Construct](https://github.com/SlimeKnights/TinkersConstruct) and its library [Mantle](https://github.com/SlimeKnights/Mantle) to the **Fabric** mod loader for **Minecraft 26.3**.

> [!IMPORTANT]
> This project is **not affiliated with, endorsed by or supported by SlimeKnights**. Please do not report bugs from this port to the official Tinkers' Construct issue tracker.

> [!NOTE]
> **About this project.** This is a personal project, made for fun. It is built mostly by AI ([Claude](https://claude.com/claude-code), by Anthropic): apart from basic testing, the code, documentation and porting decisions are mainly handled by the AI. It is not made for personal or financial gain: there are no donations, ads or paid builds. The only goal is to experience Tinkers' Construct on a modern Minecraft version with Fabric. Expect rough edges, and use it at your own risk.

> [!WARNING]
> Pre-alpha. There is no playable build yet. The port is being built milestone by milestone (see [PORTING.md](PORTING.md)).

## Current state

As of 2026-12-02: milestone 1 of 8 is done and merged into `main`. **Tinkers' Construct content (tools, smeltery, blocks, items) is not ported yet**, so there is nothing to play with in survival.

| Area | State |
|---|---|
| Build | Builds from source with Java 25 (`scripts\dev.bat build`); produces the `tconstruct` jar with Mantle inside |
| Game start | The client reaches the title screen and opens worlds with both mods loaded; the game test server starts too |
| Mantle library (M1) | Done: registration, data loading (loadables, reload listeners, data maps), config files, networking, commands, soulbound items, offhand attack cooldown |
| Usable in game now | `/mantle` commands: list tags (`tags view`, `tags for held/targeted/id`), dump tags to files, add or remove tag entries and disable recipes or structure sets through a generated data pack, find which pack provides a file (`sources data`), set hunger. Client side: `/mantle_client sources assets` for resource packs. Items in the `mantle:soulbound` item tag stay with you when you die (the tag is empty unless a data pack fills it) |
| Tinkers' Construct (M2-M8) | Not started. Next is M2: register every Tinkers block and item, tags, creative tabs. Tools, crafting stations, smeltery, combat, books and world generation follow in M3-M8 |
| Tests | 115 unit tests, 76 server game tests and client game tests, all passing. A client against a separate dedicated server is covered by a test that only runs once you accept the Minecraft EULA (`TF_ACCEPT_EULA=1`) |
| Known gaps | Mantle parts that need later systems (book, fluids, recipe conditions, loot) arrive with those milestones; each is listed with its reason in [PORTING.md](PORTING.md) |

## Features

The goal is feature parity with Tinkers' Construct 3.x (Forge 1.20.1), rewritten for Fabric:

- Mantle library: registries, helpers, config, networking, book system, and the `/mantle` debug and data pack commands (client-only ones under `/mantle_client`)
- Modular tools and armor: materials, parts, stats, modifiers
- Part builder, tinker station, patterns and casts
- Smeltery, foundry, melter, casting and tanks (Fabric Transfer API)
- World generation, guide books, advancements and recipe-viewer compatibility

Anything not yet ported, or left out on purpose, is listed with its reason in [PORTING.md](PORTING.md).

## Requirements

| Component | Version |
|---|---|
| Minecraft | 26.3 |
| Fabric Loader | 0.20.1 or newer (older 0.19.x is planned to be checked at T-24) |
| Fabric API | 0.165.0+26.3 or newer (the version it is built and tested with) |
| [Forge Config API Port](https://modrinth.com/mod/forge-config-api-port) | 26.3.1 or newer; a separate mod you install yourself, it is not bundled |
| Java | 25 |

Versions are confirmed against fabricmc.net during setup; see PORTING.md for the current pins.

## Install

No release exists yet. To build from source on Windows (needs a Java 25 JDK):

```powershell
git clone https://github.com/Sharishth/tinkers-fabric.git
cd tinkers-fabric
scripts\env\restore_env.bat
```

The jar to install is `tconstruct\build\libs\tconstruct-<version>.jar` (Mantle is bundled inside it). Put it in your `mods` folder together with Fabric API and Forge Config API Port.

## Development

Requirements are pinned in [gradle.properties](gradle.properties) (Java, Minecraft, Fabric versions) and the Gradle wrapper. The scripts read them from there.

| Task | Windows | Linux / macOS / Git Bash |
|---|---|---|
| Set up from nothing (finds the JDK, fetches Gradle, builds, tests) | `scripts\env\restore_env.bat` | `scripts/env/restore_env.sh` |
| Same, plus client test (opens a game window, saves screenshots) | `scripts\env\restore_env.bat -ClientTest` | `scripts/env/restore_env.sh --client-test` |
| See what a clean would remove | `scripts\env\clean_env.bat -DryRun` | `scripts/env/clean_env.sh --dry-run` |
| Clean (project + this Minecraft version's Loom cache; jars saved to `dist/`) | `scripts\env\clean_env.bat` | `scripts/env/clean_env.sh` |
| Daily commands: build, test, client-test, client, server | `scripts\dev.bat help` | `scripts/dev.sh help` |

- `clean_env` never touches other projects' caches unless you add `-Deep` / `--deep`.
- The dev server needs the Minecraft EULA; the scripts only accept it when you set `TF_ACCEPT_EULA=1`. The same switch lets `client-test` run its dedicated server test.
- Branch names: every branch except `main` ends with the versions it is built against, taken from `gradle.properties` when the branch is cut: `-m<minecraft>-fl<fabric loader>-fa<fabric api>-j<java>`, for example `feat/m1-mantle-core-m26.3-fl0.20.1-fa0.165.0-j25` (the Fabric API's `+26.3` part is dropped). A later port to newer Minecraft, Fabric or Java versions gets its own branches, so each name says what it targets.
- Agents and contributors: start with [AGENTS.md](AGENTS.md); porting status and rules are in [PORTING.md](PORTING.md).

## Mod id

The mod keeps the id `tconstruct` so data packs, recipes and tags written for Tinkers' Construct keep working. Fabric and NeoForge jars never load in the same game, so the ids cannot clash.

## Credits

- **SlimeKnights** ([Tinkers' Construct](https://github.com/SlimeKnights/TinkersConstruct), [Mantle](https://github.com/SlimeKnights/Mantle), MIT): the original mod, its design, art and behaviour. This port follows their code as the reference.
- **justduck25** (Tinker's Continuum and Continuum-Mantle, MIT): their NeoForge 26.1 ports were used to learn how the code moved to the 26.x Minecraft APIs. Approaches taken from them are credited where used.

## License

MIT. See [LICENSE](LICENSE). The original SlimeKnights copyright notice is kept.
