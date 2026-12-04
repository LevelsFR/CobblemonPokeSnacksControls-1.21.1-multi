# Cobblemon PokeSnacks Controls v2.3

## Changes

* Raises the minimum **OS Cobblemon Library** version to **1.6.0**.
* Large overlapping snack clusters update more efficiently while keeping the configured active limit and activation order.

## Fixes

* Snacks remain in the active queue after startup, chunk reloads, rapid replacement, and copied block data; stale block-entity cleanup no longer removes a replacement.
* Bite transfers select only an eligible loaded snack in the same cluster, and a last bite no longer leaves stale spawn history.
* Rare-spawn alerts reach the online placer exactly once, including on the last bite. Disabled alerts and ordinary spawns stay silent.
* Failed configuration reloads retain the working settings, and disabling the mod preserves Cobblemon's native bait effects.
* Restored optional **Jade** tooltips on Fabric and added the missing French configuration labels.

# Cobblemon PokeSnacks Controls v2.2.1

## Changes

* Updated **OS Cobblemon Library** to **1.5.2** for the latest-spawn display and rare Pokémon alerts.

# Cobblemon PokeSnacks Controls v2.2

## New

* Added each snack’s latest successful Pokémon spawn to **Jade**, including its form, Shiny or Alpha status, and marks.
* Added optional alerts when a snack attracts a **Shiny, Alpha, or marked Pokémon**. Alerts are disabled by default.
* Added the admin command `/psc snack give <item-id> [item-id ...]` to create a native Poké Snack from up to **eight bait ingredients** and give it to yourself.

## Changes

* Updated the supported **Cobblemon** range to **1.8.2–1.8.x**.
* Required **OS Cobblemon Library 1.3.0+** on Fabric and NeoForge for Pokémon identity details.
