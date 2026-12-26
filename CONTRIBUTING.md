# Contributing

## Building

Requires JDK 21 and 25, plus JDK 17 for `runAudit` on versions before 1.20.5.

```sh
./gradlew build -Ptarget=fabric-1.21.1   # one target
./gradlew build                          # every target (slow)
```

Jars are written to `targets/<target>/build/libs/`.

If the first build of a Forge or NeoForge target fails with `Failed to setup Minecraft`, run it again. If untouched files
fail to compile, delete `~/.gradle/caches/fabric-loom` first: Loom sometimes writes a broken Minecraft jar there.

## Project layout

| Path | Contents |
|---|---|
| `src/main` | Code shared by every version |
| `src/<feature>-<version>` | A feature's code from that Minecraft version onwards |
| `targets/<loader>-<minecraft>` | One folder per jar, listing its loader version and source folders |

## Adding a Minecraft version

1. Copy the closest folder in `targets/`, then update its name and `loader_version`.
2. Run `./gradlew build runAudit -Ptarget=<target>`.
3. If a mixin no longer finds its target, add a `src/<feature>-<version>` folder with the new code and list it in `sources`.
4. Add the version to the table in the [README](README.md#supported-versions).
5. To build it in CI and include it in releases, add it to `VERSIONS` in [build.yml](.github/workflows/build.yml).

CI skips every version missing from `VERSIONS`. When a change affects those, run step 2 for them locally.

## Testing

- **`runAudit`** applies every mixin to the real game and fails if one cannot find its target. CI runs it for the versions in `VERSIONS`.
- **In-game tests** (`src/gametest`) cover Fabric 1.20.1 and 1.21.1, and do not run in CI. Build them with
  `./gradlew gametestJar -Ptarget=fabric-1.21.1`, then start a server with that jar, Mendium, Fabric API,
  the `fabric-gametest-api-v1` module and `-Dfabric-api.gametest`.
  With a fix turned off, its test requires the problem to happen, which proves the test can detect it.

## Releasing

```sh
git tag v0.2.0
git push origin v0.2.0
```

The version comes from the tag. GitHub Actions builds and audits each target of the versions in `VERSIONS` in its own job,
then publishes a release with one jar for each. If any of them fails, nothing is published.
