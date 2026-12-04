# Cobblemon PokeSnacks Controls — project guide

Server-side capacity, queue and bait-effect controls for native Cobblemon Poké Snacks.

This guide describes the checked-out source release **2.3**. The download pages show the versions published on each platform.

## Status and official links

- [Source repository](https://github.com/LevelsFR/CobblemonPokeSnacksControls-1.21.1-multi).
- [CurseForge](https://www.curseforge.com/minecraft/mc-mods/pokesnacks-controls) — published project verified under LevelsFR.
- [Modrinth](https://modrinth.com/mod/pokesnacks-controls) — approved project in the LevelsFR profile.

## Features in the current source

- Transitive overlap clusters, deterministic active capacity and standby ordering.
- Optional standby pausing and safe bite transfer to an active snack.
- Configurable copied bait-effect values, multipliers and meaningful aggregate caps.
- Persistent placement ordering and runtime state rebuilt from loaded snacks.
- Native lure creation, queue diagnostics, Cloth Config and optional Jade integration.

## Compatibility and dependencies

| Component | Value |
| --- | --- |
| Source version | `2.3` |
| Minecraft baseline | `1.21.1` |
| JDK | `21` |

| Loader | Dependency | Declared constraint | Requirement |
| --- | --- | --- | --- |
| Fabric | `fabricloader` | `>=0.17.2` | required |
| Fabric | `fabric-api` | `>=0.116.6+1.21.1` | required |
| Fabric | `minecraft` | `1.21.1` | required |
| Fabric | `java` | `>=21` | required |
| Fabric | `cobblemon` | `>=1.8.2 <1.8.5` | required |
| Fabric | `os_cobblemon_library` | `>=1.6.0` | required |
| Fabric | `cloth-config` | `>=15.0.140` | recommends |
| Fabric | `modmenu` | `>=11.0.3` | recommends |
| Fabric | `jade` | `*` | suggests |
| NeoForge | `minecraft` | `[1.21.1,1.21.2)` | required; BOTH |
| NeoForge | `neoforge` | `[21.1.182,)` | required; BOTH |
| NeoForge | `cobblemon` | `[1.8.2,1.8.5)` | required; BOTH |
| NeoForge | `os_cobblemon_library` | `[1.6.0,)` | required; BOTH |
| NeoForge | `jade` | `[0,)` | optional; BOTH |
| NeoForge | `cloth_config` | `[15.0.140,)` | required; CLIENT |

The table gives the constraints declared by the two distribution JARs. Cobblemon 1.8.2, 1.8.3 and 1.8.4 fall within both ranges. The upper endpoint 1.8.5 is excluded. The OSCL ranges start at 1.6.0 with no upper bound in the metadata.

The 2.3 runtime matrix was exercised with OSCL 1.6.0 and 1.7.1. OSCL requires Minecraft 1.21.1; on NeoForge its declared minimum makes 21.1.195 the effective minimum for this dependency stack. Cobblemon also needs the [Kotlin for Forge distribution JAR](https://www.curseforge.com/minecraft/mc-mods/kotlin-for-forge/files/6994056), version 5.10 or later, on NeoForge. Fabric installations need Fabric Language Kotlin. See [gradle.properties](../gradle.properties) for build pins.

## Installation and first use

1. Choose the distribution JAR matching your loader and Minecraft version.
2. Install the dependency stack for that loader. Jade is optional, and the Cloth Config requirement on NeoForge applies to clients.
3. Use an isolated test instance for local builds.
4. Start the game/server once to create configuration, then use the project settings or documented commands.

### Command entry points

- `/pokesnackscontrols queue`
- `/pokesnackscontrols status`
- `/pokesnackscontrols stats`
- `/pokesnackscontrols reload`

Commands with arguments have contextual completion in game. Permission checks and the complete argument tree are defined in the linked command sources below.

## Command implementation reference

These are literal builder nodes found in each source file, not independent full command syntaxes. Read the builder tree for nesting, arguments and permissions.

| Source | Declared command nodes |
| --- | --- |
| [common/src/main/java/fr/levelsfr/cobblemonpokesnackscontrols/command/CommandRegistry.java](../common/src/main/java/fr/levelsfr/cobblemonpokesnackscontrols/command/CommandRegistry.java) | `queue`, `status`, `stats`, `debug`, `nearest`, `reload`, `snack`, `give` |

## Configuration and saved data

Configuration and persistence entry points are listed in the source map below and in the existing project documentation.

### Selected source defaults

These values are field initializers from the current configuration classes. Nested sections, validation, migrations and server synchronization can affect the final effective value.

[common/src/main/java/fr/levelsfr/cobblemonpokesnackscontrols/config/EffectRule.java](../common/src/main/java/fr/levelsfr/cobblemonpokesnackscontrols/config/EffectRule.java)

- `enabled = true`
- `valueMultiplier = 1.0D`
- `chanceMultiplier = 1.0D`

[common/src/main/java/fr/levelsfr/cobblemonpokesnackscontrols/config/SnackControlConfig.java](../common/src/main/java/fr/levelsfr/cobblemonpokesnackscontrols/config/SnackControlConfig.java)

- `CURRENT_SCHEMA_VERSION = 6`
- `schemaVersion = CURRENT_SCHEMA_VERSION`
- `general.enabled = true`
- `general.debugLogging = false`
- `general.notifyRareSpawns = false`
- `activity.maxActiveSnacksPerCluster = 2`
- `activity.pauseStandbySnacks = true`
- `jade.enabled = true`
- `jade.showStatus = true`
- `jade.showCapacity = true`
- `jade.showQueuePositionToOperators = true`
- `jade.showLastSpawn = true`

Keep world data and player data with the matching world backup. Use the mod-specific reload/configuration route documented in the main README; changing an arbitrary file does not imply live reloading. Do not copy development-world data into the source repository.

## Source map

| Directory | Responsibility |
| --- | --- |
| [common](../common) | Shared behavior and resources; loader-independent contracts where the architecture provides them. |
| [fabric](../fabric) | Fabric entrypoints, metadata and platform integration. |
| [neoforge](../neoforge) | NeoForge entrypoints, metadata and platform integration. |
| [gradle](../gradle) | Committed wrapper and build configuration. |

Metadata: [fabric/src/main/resources/fabric.mod.json](../fabric/src/main/resources/fabric.mod.json), [neoforge/src/main/resources/META-INF/neoforge.mods.toml](../neoforge/src/main/resources/META-INF/neoforge.mods.toml).

| Package | Entry points to inspect |
| --- | --- |
| `fr/levelsfr/cobblemonpokesnackscontrols/command` | [common/src/main/java/fr/levelsfr/cobblemonpokesnackscontrols/command/CommandRegistry.java](../common/src/main/java/fr/levelsfr/cobblemonpokesnackscontrols/command/CommandRegistry.java) |
| `fr/levelsfr/cobblemonpokesnackscontrols/compat` | [common/src/main/java/fr/levelsfr/cobblemonpokesnackscontrols/compat/SnackTooltipData.java](../common/src/main/java/fr/levelsfr/cobblemonpokesnackscontrols/compat/SnackTooltipData.java) |
| `fr/levelsfr/cobblemonpokesnackscontrols/compat/jade` | [common/src/main/java/fr/levelsfr/cobblemonpokesnackscontrols/compat/jade/PokeSnackJadeData.java](../common/src/main/java/fr/levelsfr/cobblemonpokesnackscontrols/compat/jade/PokeSnackJadeData.java), [common/src/main/java/fr/levelsfr/cobblemonpokesnackscontrols/compat/jade/PokeSnackJadeDataPolicy.java](../common/src/main/java/fr/levelsfr/cobblemonpokesnackscontrols/compat/jade/PokeSnackJadeDataPolicy.java), [common/src/main/java/fr/levelsfr/cobblemonpokesnackscontrols/compat/jade/PokeSnackJadePlugin.java](../common/src/main/java/fr/levelsfr/cobblemonpokesnackscontrols/compat/jade/PokeSnackJadePlugin.java), [common/src/main/java/fr/levelsfr/cobblemonpokesnackscontrols/compat/jade/PokeSnackJadeProvider.java](../common/src/main/java/fr/levelsfr/cobblemonpokesnackscontrols/compat/jade/PokeSnackJadeProvider.java) |
| `fr/levelsfr/cobblemonpokesnackscontrols/config` | [common/src/main/java/fr/levelsfr/cobblemonpokesnackscontrols/config/ConfigManager.java](../common/src/main/java/fr/levelsfr/cobblemonpokesnackscontrols/config/ConfigManager.java), [common/src/main/java/fr/levelsfr/cobblemonpokesnackscontrols/config/EffectRule.java](../common/src/main/java/fr/levelsfr/cobblemonpokesnackscontrols/config/EffectRule.java), [common/src/main/java/fr/levelsfr/cobblemonpokesnackscontrols/config/EffectRuleJsonAdapter.java](../common/src/main/java/fr/levelsfr/cobblemonpokesnackscontrols/config/EffectRuleJsonAdapter.java), [common/src/main/java/fr/levelsfr/cobblemonpokesnackscontrols/config/SnackControlConfig.java](../common/src/main/java/fr/levelsfr/cobblemonpokesnackscontrols/config/SnackControlConfig.java) |

## Build from source

Run from the repository root with Java 21 and the Gradle 8.14.7 wrapper.

```powershell
.\gradlew.bat :common:test :fabric:build :neoforge:build
```

Collect the two remapped distribution JARs listed in the [README](../README.md#build).

Gradle resolves OS Cobblemon Library 1.7.1 from [the OSCL 1.7.1 GitHub release](https://github.com/LevelsFR/OS-Cobblemon-Library/releases/tag/v1.7.1). Loom 1.11 emits a compatibility warning and still remaps the JAR; the final remapped artifacts were then boot-tested on dedicated servers.

The build keeps OSCL resolution in the exclusive Ivy release repository and pins compilation through `oscl_compile_version=1.7.1`. The separate `os_cobblemon_library_version=1.6.0` property describes the runtime metadata minimum; it does not select the compile artifact. The Loom warning is retained because the final remapped JARs pass both-loader dedicated-server startup checks. Runtime support above the tested 1.7.1 version is declared but has not been exercised here.

## Documentation index

- [ARCHITECTURE.md](../ARCHITECTURE.md)
- [CHANGELOG.md](../CHANGELOG.md)
- [README.md](../README.md)
- [QA 2.3](qa/2.3.md)
- [Benchmarks 2.3](benchmarks/2.3.md)

## Validation and reporting a problem

See [QA 2.3](qa/2.3.md) for the final dedicated-server matrix and remaining in-game checks, and [benchmarks 2.3](benchmarks/2.3.md) for performance measurements and their limits.

When reporting a problem, include:

- Exact mod version, Minecraft version, loader and dependency versions.
- Client, integrated server or dedicated-server context.
- Minimal reproduction steps and the relevant log/stack trace.
- Configuration or datapack excerpts required to reproduce it, with credentials and personal data removed.

Before a release, compile every affected loader and configured version, inspect packaged metadata/resources, and perform the relevant client and dedicated-server checks. Rendering, interactions, networking and persistence need real runtime validation.

## License and attribution

See [LICENSE](../LICENSE). Retain upstream notices and third-party asset attribution.
