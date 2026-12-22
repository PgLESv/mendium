# Mendium

[![build](https://github.com/PgLESv/mendium/actions/workflows/build.yml/badge.svg)](https://github.com/PgLESv/mendium/actions/workflows/build.yml)
[![release](https://img.shields.io/github/v/release/PgLESv/mendium)](https://github.com/PgLESv/mendium/releases/latest)
[![license](https://img.shields.io/github/license/PgLESv/mendium)](LICENSE)

Fixes and optimizations for modded Minecraft servers, without changing how other mods work.

Large modpacks often freeze because something makes the server thread wait for a chunk it did not need.
Mendium removes those waits at their source. Every fix comes from a real profiler report.

- **Server-side only.** Players do not need to install it.
- **Fabric, Forge and NeoForge**, from Minecraft 1.16.5 to 26.4.1.
- **Every fix can be turned off** on its own.

## Installation

1. Download the jar for your loader and Minecraft version from [Releases](https://github.com/PgLESv/mendium/releases/latest).
   Files are named `mendium-<loader>-<minecraft>-<version>.jar`.
2. Back up your world.
3. Put the jar in the server's `mods` folder and restart.

There are no other dependencies.

## Supported versions

| Loader | Minecraft |
|---|---|
| Fabric | 1.16.5, 1.17.1, 1.18.2, 1.19.2, 1.19.4, 1.20.1, 1.20.4, 1.20.6, 1.21.1, 1.21.4, 1.21.5, 1.21.8, 1.21.10, 1.21.11, 26.1.2, 26.2, 26.3, 26.4.1 |
| Forge | 1.16.5, 1.17.1, 1.18.2, 1.19.2, 1.19.4, 1.20.1, 1.20.4, 1.20.6, 1.21.1, 1.21.4, 1.21.5, 1.21.8, 1.21.10, 26.1.2, 26.2, 26.3, 26.4.1 |
| NeoForge | 1.20.4, 1.20.6, 1.21.1, 1.21.4, 1.21.5, 1.21.8, 1.21.10, 1.21.11, 26.1.2, 26.2, 26.3, 26.4.1 |

Each jar supports exactly the Minecraft version in its name.

## Fixes

| Option | What it fixes | Available on |
|---|---|---|
| `comparator_chunk_wait` | Spawners, vaults and containers notify nearby comparators on every change. Next to a chunk that was still loading, that froze the tick until the chunk was ready. | All versions |
| `zombie_reinforcements` | A zombie calling for help tries up to 50 positions as far as 40 blocks away, loading or generating every chunk it touches. | All versions |
| `ottyg_duplicate_ticks` | [Oh The Trees You'll Grow](https://github.com/CorgiTaco-MC/Oh-The-Trees-Youll-Grow/issues/41) can store the same random tick millions of times, growing chunks to hundreds of MB. Duplicates are removed on load and before saving. | 1.20.1 and newer |
| `structure_cache` | Structures saved in an old format are converted again every time they are loaded. The converted copy is kept in `cache/mendium/`. | 1.21.1 |
| `apoli_spawn_check` | Apoli (Origins) loaded the chunk of a player's bed whenever another mod asked for their spawn point, even for players with no power that changes it. | Fabric 1.21.1 |

Measured in the in-game tests on Fabric 1.21.1:

| Scenario | Without | With |
|---|---|---|
| Asking for a spawn point in an unloaded chunk | 134 ms | 1 ms |
| Chunks loaded by five hits on a zombie | 28 | 0 |
| Loading 376 structures after a restart | 5.5 s | 1.8 s |

## Configuration

`config/mendium.properties` is created on the first start and lists the fixes available in your version.
Restart the server after changing it.

```properties
comparator_chunk_wait=true
zombie_reinforcements=true
log=false
```

Set `log=true` to print duplicate ticks and structure conversions as they are handled.

## Behaviour changes

- Zombie reinforcements do not spawn in chunks that have not finished loading.
- A comparator in a chunk that is still loading misses that one update. Vanilla already does this for unloaded chunks.

Everything else returns the same result as before, only without the wait.

## Compatibility

- Injections use [MixinExtras](https://github.com/LlamaLad7/MixinExtras), so several mods can hook the same code.
- If another mod replaces the code a fix targets, that fix does nothing instead of crashing the server.
- Remove the standalone `ottyg-tick-fix` mod. Mendium already includes it.
- Mendium does not speed up terrain generation. Pre-generating the world, for example with
  [Chunky](https://modrinth.com/plugin/chunky), is still recommended.

## Building

Requires JDK 21 and 25, plus JDK 17 for `runAudit` on versions before 1.20.5.

```sh
./gradlew build -Ptarget=fabric-1.21.1   # one target
./gradlew build                          # every target (slow)
```

Jars are written to `targets/<target>/build/libs/`.

### Project layout

| Path | Contents |
|---|---|
| `src/main` | Code shared by every version |
| `src/<feature>-<version>` | A feature's code from that Minecraft version onwards |
| `targets/<loader>-<minecraft>` | One folder per jar, listing its loader version and source folders |

### Adding a Minecraft version

1. Copy the closest folder in `targets/`, then update its name and `loader_version`.
2. Run `./gradlew build runAudit -Ptarget=<target>`.
3. If a mixin no longer finds its target, add a `src/<feature>-<version>` folder with the new code and list it in `sources`.

CI and releases pick up the new folder automatically.

### Testing

- **`runAudit`** applies every mixin to the real game and fails if one cannot find its target. It runs for every target on every push.
- **In-game tests** (`src/gametest`) cover Fabric 1.20.1 and 1.21.1. Build them with
  `./gradlew gametestJar -Ptarget=fabric-1.21.1`, then start a server with that jar, Mendium, Fabric API,
  the `fabric-gametest-api-v1` module and `-Dfabric-api.gametest`.
  With a fix turned off, its test requires the stall to happen, which proves the test can detect it.

### Releasing

```sh
git tag v0.2.0
git push origin v0.2.0
```

The version comes from the tag. GitHub Actions builds and audits every target, then publishes one jar for each.

## Reporting a problem

Open an [issue](https://github.com/PgLESv/mendium/issues) with your loader, Minecraft version, mod list and the crash log or a
[spark](https://spark.lucko.me/) report. For freezes, `spark profiler start --only-ticks-over 150` captures the useful part.

## License

[MIT](LICENSE)
