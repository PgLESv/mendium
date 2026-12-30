<div align="center">

# Mendium

**Stability and performance fixes for modded Minecraft servers.**

[![Build](https://github.com/PgLESv/mendium/actions/workflows/build.yml/badge.svg)](https://github.com/PgLESv/mendium/actions/workflows/build.yml)
[![Release](https://img.shields.io/github/v/release/PgLESv/mendium)](https://github.com/PgLESv/mendium/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/PgLESv/mendium/total)](https://github.com/PgLESv/mendium/releases)
[![License](https://img.shields.io/github/license/PgLESv/mendium)](LICENSE)

[Download](https://github.com/PgLESv/mendium/releases/latest) ·
[Fixes](#fixes) ·
[Configuration](#configuration) ·
[Report a problem](https://github.com/PgLESv/mendium/issues) ·
[Contributing](CONTRIBUTING.md)

</div>

Large modpacks freeze when something makes the server wait for a chunk it did not need, and crash when a mod reads a
chunk that does not exist yet. Mendium fixes these problems in the game code where they happen, so the mods involved
keep working as they are. Every fix started from a real profiler or crash report.

- **Server-side only.** Players do not need to install it.
- **No dependencies.** One jar in the `mods` folder is enough.
- **Configurable.** Each fix can be turned off on its own.

## Supported versions

| Minecraft | Fabric | Forge | NeoForge | Jar in new releases |
|---|:---:|:---:|:---:|:---:|
| 1.16.5, 1.18.2, 1.19.2, 1.20.1 | ✅ | ✅ | | ✅ |
| 1.21.1, 26.1.2, 26.2, 26.3, 26.4.1 | ✅ | ✅ | ✅ | ✅ |
| 1.17.1, 1.19.4 | ✅ | ✅ | | Source only |
| 1.20.4, 1.20.6, 1.21.4, 1.21.5, 1.21.8, 1.21.10 | ✅ | ✅ | ✅ | Source only |
| 1.21.11 | ✅ | | ✅ | Source only |

Each jar supports exactly the Minecraft version in its name.

"Source only" versions still receive every fix in the code, but [0.2.0](https://github.com/PgLESv/mendium/releases/tag/v0.2.0)
is the last release with jars for them. For anything newer, [build the jar yourself](CONTRIBUTING.md#building).

## Installation

1. Download `mendium-<loader>-<minecraft>-<version>.jar` from the [latest release](https://github.com/PgLESv/mendium/releases/latest).
2. Back up your world.
3. Put the jar in the server's `mods` folder and restart the server.

## Fixes

| Option | Problem solved | Available on |
|---|---|---|
| [`worldgen_missing_chunk`](#worldgen_missing_chunk) | Crash while generating chunks | All versions |
| [`entity_list_crash`](#entity_list_crash) | Crash when a mod adds or removes entities while a chunk loads or unloads | 1.17.1 and newer |
| [`comparator_chunk_wait`](#comparator_chunk_wait) | Freeze when a container changes next to a loading chunk | All versions |
| [`zombie_reinforcements`](#zombie_reinforcements) | Freeze when a zombie calls for help | All versions |
| [`ottyg_duplicate_ticks`](#ottyg_duplicate_ticks) | Chunks growing to hundreds of MB | 1.20.1 and newer |
| [`structure_cache`](#structure_cache) | Slow loading of structures saved in an old format | 1.21.1 |
| [`apoli_spawn_check`](#apoli_spawn_check) | Freeze when a mod asks for a player's spawn point | Fabric 1.21.1 |

### `worldgen_missing_chunk`

A mod that reads too far from the chunk being generated crashes the server with
`Requested chunk unavailable during world generation` or `We are asking a region for a chunk out of bound`.
With this fix, biomes there come from the world generator and blocks read as air.

### `entity_list_crash`

A mod that adds or removes an entity while the game is starting or stopping the entities of a chunk crashes the server
with a `ConcurrentModificationException` in `PersistentEntitySectionManager`. The game now reads a copy of the list, and
does not start an entity that was removed in the meantime.

### `comparator_chunk_wait`

Spawners, vaults and containers notify nearby comparators on every change. Next to a chunk that was still loading, that
froze the tick until the chunk was ready.

### `zombie_reinforcements`

A zombie calling for help tries up to 50 positions as far as 40 blocks away, and loaded or generated every chunk it touched.

### `ottyg_duplicate_ticks`

[Oh The Trees You'll Grow](https://github.com/CorgiTaco-MC/Oh-The-Trees-Youll-Grow/issues/41) can store the same random
tick millions of times. Duplicates are removed when a chunk loads and before it is saved.

### `structure_cache`

Structures saved in an old format were converted again every time they were loaded. The converted copy is now kept in
`cache/mendium/`.

### `apoli_spawn_check`

Apoli (Origins) loaded the chunk of a player's bed whenever another mod asked for their spawn point, even for players
with no power that changes it.

### Measured results

From the in-game tests on Fabric 1.21.1:

| Scenario | Without Mendium | With Mendium |
|---|---:|---:|
| Asking for a spawn point in an unloaded chunk | 134 ms | 1 ms |
| Chunks loaded by five hits on a zombie | 28 | 0 |
| Loading 376 structures after a restart | 5.5 s | 1.8 s |

## Configuration

`config/mendium.properties` is created on the first start and lists the fixes available in your version. Restart the
server after changing it.

```properties
comparator_chunk_wait=true
zombie_reinforcements=true
worldgen_missing_chunk=true
entity_list_crash=true
log=false
```

Set `log=true` to log every duplicate tick, structure conversion and distant world generation read as it is handled.

## Behaviour changes

Mendium returns the same results as the original code, with these exceptions:

- Zombie reinforcements do not spawn in chunks that have not finished loading.
- A comparator in a chunk that is still loading misses that one update. Vanilla already does this for unloaded chunks.
- World generation continues where it would have crashed. A feature that reads blocks too far away may be left
  incomplete there. The first time it happens, the log shows a warning whose stack trace names the mod, so that it can
  be reported to its author.

## Compatibility

- Several mods can hook the same code, because injections use [MixinExtras](https://github.com/LlamaLad7/MixinExtras).
- If another mod replaces the code a fix targets, that fix does nothing instead of crashing the server.
- Remove the standalone `ottyg-tick-fix` mod. Mendium already includes it.
- Mendium does not speed up terrain generation. Pre-generating the world, for example with
  [Chunky](https://modrinth.com/plugin/chunky), is still recommended.

## Support

Open an [issue](https://github.com/PgLESv/mendium/issues) with your loader, Minecraft version, mod list, and the crash
log or a [spark](https://spark.lucko.me/) report. For freezes, `spark profiler start --only-ticks-over 150` captures the
useful part.

To build Mendium or add a Minecraft version, see [CONTRIBUTING.md](CONTRIBUTING.md).

## License

Mendium is available under the [MIT License](LICENSE).
