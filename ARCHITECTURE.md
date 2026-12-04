# Architecture

## Rule

Cobblemon owns Poke Snacks. This mod does not add a custom snack block, spawner, spawn pool, item, recipe, texture, or client-authoritative queue.

## Modules

`config` loads, normalizes, migrates, saves, and recovers server JSON config under the mod-specific config subdirectory. The former root-level JSON file is moved automatically when the new path is empty. Bad files are backed up with collision-safe names before defaults are regenerated.

`snack` indexes loaded snacks by dimension and position. It stores the placement sequence, active/standby state, queue position, and the component used for bite routing and diagnostics. Registration repairs duplicated placement sequences. Runtime registrations and spawn history track the owning block entity by weak identity so a late removal cannot affect a replacement at the same position.

`effect` maps Cobblemon `SpawnBait.Effect` identifiers to supported categories and returns adjusted copies for the current native calculation. Category caps are enforced against aggregate adjusted totals where supported, with signed magnitude handling isolated to Cobblemon 1.8's Size effect.

`command` exposes queue, status, stats, debug nearest, and reload commands.

`compat.jade` uses Jade's optional `jade` entrypoint on Fabric and its `@WailaPlugin` annotation on NeoForge.

`client.PokeSnacksConfigScreen` builds the shared Cloth Config UI. Fabric exposes it through the optional Mod Menu entrypoint, while NeoForge registers its client-only config screen extension point. Dedicated-server entrypoints do not load Cloth Config classes.

## Mixins

`BlockEntityLifecycleMixin` targets vanilla `BlockEntity`. It uses explicit Mojmap and Fabric intermediary aliases for `setLevel` and `setRemoved`. Minecraft can attach the replacement before marking the previous entity removed.

`PokeSnackBlockMixin` targets Cobblemon `PokeSnackBlock`, registers placed snacks after native placement, and cancels native random ticks only when strict standby pausing is enabled and the snack is outside active capacity.

`PokeSnackBlockEntityMixin` persists placement sequence NBT, adjusts bait effects returned by Cobblemon, and intercepts the native `affectSpawn` callback. It cancels the original callback before forwarding a standby bite to a loaded, registered active snack in the same component. Selection ranks candidates by whole-block distance from the spawned entity and then by configured activation order. With no eligible candidate, the callback is cancelled. Candidate resolution reads existing block entities from already available chunks, so it cannot promote a pending entity or load another chunk.

Both mixin configurations use `defaultRequire = 1`. The Fabric configuration references `common-common-refmap.json`, and NeoForge uses the explicit Mojmap aliases.

## Lifecycle

Fabric uses `ServerLifecycleEvents.SERVER_STARTING`, and NeoForge uses `ServerAboutToStartEvent`. Both clear runtime snack state before initial chunk registration. NeoForge's later `ServerStartingEvent` fires after level loading and can erase snacks already registered by initial chunks. Runtime state is also cleared on server stopping.

Loaded block entities register when their level is attached, newly placed snacks register after placement, and tick access calls registration as a fallback. NBT applied to an attached snack is reconciled immediately, including copied placement sequences. Sequence changes discovered during chunk attachment are marked dirty after chunk loading, at the end of the tick or during shutdown. Unloaded snacks leave the queue and recover their sequence from NBT on reattachment.

Cobblemon emits the successful spawn event after the bite callback. The final bite can remove the originating snack before the event arrives. History records only a still-registered source, while rare alerts keep their original attribution, including a spawn on the final bite.

## Clusters

`NativeSnackArea` mirrors Cobblemon 1.8.2–1.8.4's inclusive cube with a radius of 8 on each axis. An axis gap of 16 links two areas and a gap of 17 separates them. This includes touching corners and negative coordinates. Transitive overlap can link endpoints whose areas do not touch. Removing a bridge snack can therefore split a component.

Each spatial cell spans 17 blocks per axis, so every snack in a cell overlaps all others in that cell. Rebuilding a dirty dimension visits each occupied cell and its adjacent cells. It connects two cells only after finding a pair with exact overlap. For `n` snacks and `c` occupied cells in the dimension, rebuilding costs `O(n log n + c + p)`, where `p` counts cross-cell pairs examined. Neighboring dense cells without a matching pair can still require a pairwise scan. Bite selection reads the `a` active entries of one component and sorts them in `O(a log a)`.

Cluster IDs are runtime-only hashes of dimension and component positions for display. Bite routing and statistics use the component itself.

## Validation

Run `sh ./gradlew :common:test :fabric:build :neoforge:build` with Java 21 on POSIX shells. On Windows, use `gradlew.bat`. The shared tests cover exact overlap in dense adjacent and diagonal cells, batched placements and bridge removals, unload and reattach, ownership replacement, late spawn history, and configuration reload.

The final 2.3 distribution JARs passed isolated dedicated-server checks on Fabric Loader 0.17.2 and NeoForge 21.1.238. Each loader ran Cobblemon 1.8.2, 1.8.3 and 1.8.4 with OSCL 1.6.0 and 1.7.1. All 12 production-JAR runs checked queue restoration, native bite routing, promotion and the post-spawn event after the final bite. A server-side test recipient confirmed one Shiny, Alpha or marked alert for the online placer, with no alert for an ordinary spawn, an offline or missing placer, or disabled alerts. The two loader minimum-stack checks also booted with OSCL 1.6.0 and without Jade or the test probe.

The complete build, compatibility metadata, artifact hashes and manual QA checklist are recorded in [QA 2.3](docs/qa/2.3.md). Synthetic operation timings and allocation measurements are in [benchmarks 2.3](docs/benchmarks/2.3.md); they are not server MSPT measurements.
