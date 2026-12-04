# Cobblemon PokeSnacks Controls

Current source release: **2.3**.

Server-side sidemod for Minecraft 1.21.1 and Cobblemon 1.8.2–1.8.4 on Fabric and NeoForge.

Cobblemon owns the native Poke Snack block, block entity, bait effects, and spawning behavior. This mod only manages how many loaded native Poke Snacks may progress in an overlapping area and optionally adjusts native bait-effect inputs from server config.

## Requirements

- Java 21
- Minecraft 1.21.1
- Cobblemon 1.8.2 up to, but not including, 1.8.5
- [OS Cobblemon Library](https://github.com/LevelsFR/OS-Cobblemon-Library) 1.6.0+
- Fabric Loader 0.17.2+ with Fabric API 0.116.6+1.21.1 and Fabric Language Kotlin
- NeoForge 21.1.195+ for the full dependency stack, with Kotlin for Forge 5.10+
- Cloth Config 15.0.140+ is recommended on Fabric and required on NeoForge clients for the configuration screen
- Mod Menu 11.0.3+ on Fabric to expose the configuration button
- Jade is optional

The Cobblemon upper bound is exclusive at 1.8.5. OS Cobblemon Library supplies Pokémon identity snapshots for Jade and rare-spawn alerts. The [project guide](docs/PROJECT_GUIDE.md#compatibility-and-dependencies) lists the exact loader constraints and the versions exercised on dedicated servers.

## Active Capacity

Cobblemon 1.8 Poke Snacks use a native area with horizontal radius 8 and vertical radius 8. Two snacks overlap when their native areas touch: 16 blocks overlaps, 17 blocks does not. Clusters are transitive, and dimensions are always independent.

By default, only two snacks in the same cluster are active. Extra loaded snacks remain native blocks and enter the queue. `activity.activationOrder` chooses `OLDEST_FIRST` or `NEWEST_FIRST`.

When `activity.pauseStandbySnacks` is `true`, queued snacks do not advance their native random tick. When it is `false`, over-capacity snacks continue running and appear as running over the configured limit. In both modes, a native bite aimed at a queued snack is transferred to the nearest eligible loaded active snack in the same cluster. If none is eligible, the callback spends no bite.

## Persistence

Each snack stores `CobblemonPokeSnacksControlsPlacementSequence` in block entity NBT. The mod repairs invalid or duplicated copied-NBT sequences during registration, writes the corrected sequence back to the block entity, and keeps ordering deterministic with dimension and position tie-breakers.

Runtime queue state is rebuilt from loaded snacks on server startup. The runtime registry is cleared at the early server-starting lifecycle event and again on server stop.

## Commands

- `/pokesnackscontrols queue`
- `/pokesnackscontrols status` requires permission level 2
- `/pokesnackscontrols stats` requires permission level 2
- `/pokesnackscontrols reload` requires permission level 2
- `/pokesnackscontrols snack give <item-id> [item-id ...]` requires permission level 2 and gives the executing player a native Poké Snack lure made from up to eight ingredients.

The snack command combines the Cobblemon bait-effect entries registered for each ingredient by the active datapacks. Use namespaced item IDs; tab completion suggests registry items. Items without registered bait effects cannot be used. The resulting lure keeps the native Cobblemon effects, which still pass through this mod's configured balancing rules.

Reload re-reads and saves the normalized server JSON config before refreshing tracked queue state. A failed write keeps the previously loaded server configuration and queue rules.

## Configuration

The config is stored at `config/cobblemon_pokesnacks_controls/cobblemon_pokesnacks_controls.json`. On first v2 launch, the previous `config/cobblemon_pokesnacks_controls.json` file is moved there automatically. Existing v1.1-style configs are normalized where possible. Legacy `multiplier` migrates to both `valueMultiplier` and `chanceMultiplier`.

On NeoForge, open the mod list and select the Config button. On Fabric, the same button is provided through Mod Menu. Saving the Cloth Config screen writes the JSON file and immediately refreshes active/standby arbitration. On a remote dedicated server, its authoritative config must still be changed on the server itself.

Malformed JSON or wrong value types are logged, moved aside with a unique `.broken-<timestamp>-<uuid>` suffix, and replaced with defaults. The broken file is not overwritten silently.

## Effects

Known Cobblemon `SpawnBait.Effect` categories are adjusted as copied values for the current native calculation. Unknown datapack effects pass through unchanged. The admin snack command creates an item stack with Cobblemon's native bait-effects component; ordinary balancing does not rewrite stored snack item or block-entity components.

Multipliers are applied first. Where a configured final chance/value cap is meaningful for the native effect category, the mod caps the aggregate category total so stacked effects cannot exceed the configured maximum after Cobblemon merges them. Size uses a signed value: its multiplier and maximum magnitude preserve both positive and negative native effects. The mod does not mutate Cobblemon registries, item stack components, or block entity components.

Cobblemon 1.8 Alpha Chance, Mark Chance, and Size effects are available through the same neutral-by-default rule system. Adjusted effects flow through `PokeSnackBlockEntity.getBaitEffects()` into Cobblemon's native `PokeSnackSpawnerFactory`; the mod does not duplicate the native spawner or rarity buckets.

Reloaded effect rules apply the next time Cobblemon asks the block entity for bait effects, including the next Bite Time calculation. On Cobblemon 1.8.2–1.8.4, an already initialized snack spawner retains the effects captured at its creation until its block entity is recreated, for example after its chunk fully unloads and reloads.

## Jade

Jade is optional. When present, Jade can show status, capacity, operator queue position, bait effects, and the last successful Pokémon spawn for a loaded snack using data from the server. History is discarded when the snack unloads or is removed, or when the server stops.

Rare-spawn alerts are disabled by default. Enable `general.notifyRareSpawns` to notify the online player who placed the snack when it attracts a Shiny, Alpha, or marked Pokémon, including on the last bite. The alert is independent of the Jade integration.

Nature bait tooltips report the boosted stat Cobblemon exposes instead of inventing a full Pokemon nature.

## Build

Use Java 21 and the Gradle 8.14.7 wrapper. Gradle resolves OS Cobblemon Library 1.7.1 from [the OSCL 1.7.1 GitHub release](https://github.com/LevelsFR/OS-Cobblemon-Library/releases/tag/v1.7.1).

```bash
sh ./gradlew :common:test :fabric:build :neoforge:build
```

Final remapped 2.3 jars:

- `fabric/build/libs/cobblemon-pokesnacks-controls-fabric-2.3.jar`
- `neoforge/build/libs/cobblemon-pokesnacks-controls-neoforge-2.3.jar`

## License

PokéSnacks Controls is licensed under the Mozilla Public License 2.0.

## Validation

Release-specific automated checks, dedicated-server matrices, synthetic benchmarks, and the remaining manual QA steps are documented separately in [QA 2.3](docs/qa/2.3.md) and [benchmarks 2.3](docs/benchmarks/2.3.md). They distinguish production-JAR server checks from visual or representative live-gameplay validation.

## Project guide and verified downloads

[Complete project guide](docs/PROJECT_GUIDE.md) — features, dependency metadata, commands, configuration, source map and build instructions.

- [Source repository](https://github.com/LevelsFR/CobblemonPokeSnacksControls-1.21.1-multi).
- [CurseForge](https://www.curseforge.com/minecraft/mc-mods/pokesnacks-controls) — published project verified under LevelsFR.
- [Modrinth](https://modrinth.com/mod/pokesnacks-controls) — approved project in the LevelsFR profile.
