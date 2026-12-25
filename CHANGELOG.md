# Changelog

## 0.4.0-preview

Steam Digester, pressure-band engineering, curated alternative recipes, cross-mod compat, and multiblock rendering fixes across Minecraft 1.20.1, 1.21.1, and 26.1.2–26.4.1 (Forge, NeoForge, and Fabric).

- **New Machine — Steam Digester (Era 2)**: A 2×2×1 horizontal autoclave with a panoramic amber sight glass, live pressure dial and rotating flywheel, and an end-of-cycle steam blowdown vent. Processes seeds into **Plant Oil** (`molta:plant_oil` / `#c:plantoil`), sawdust into paper, rotten flesh into leather, bone meal into slimeballs, and sulfur mixtures into gunpowder. Plant Oil can also be distilled into Catalyst Oil.
- **Pressure-Band Engineering**: Added recipe pressure windows (`min_bar` / `max_bar`) across Molta's steam machines with JEI, EMI, and Jade readouts. Machines vent steam jets and pause cleanly on overpressure rather than silently failing or spamming chat. Also fixed a Cycle 1 pressure flicker when steam pipes first fill a machine's internal tank.
- **Curated Vanilla Alternative Routes & Cross-Mod Compatibility**: Added molten-coating recipes for Golden Apples, Golden Carrots, Glistering Melons, and Lightning Rods, quenching recipes for Packed Ice, Blue Ice, and Crying Obsidian, plus 2-layer cross-mod integrations (tagged silicon and sulfur routes, plus Create casing and Andesite Alloy molten-coating recipes that appear only when Create is installed).
- **Multiblock Culling & Rendering Fixes**: Expanded render bounding boxes across all 40 machine renderers (covering all four facings) so multiblock machines no longer blink or vanish when the controller block leaves the screen edge.
- **Worldgen & Naming Polish**: Disabled new worldgen for the placeholder outpost structure (existing worlds remain fully compatible), and updated several display names to match Molta's steam-metallurgy theme without changing any registry IDs.

## 0.3.2-preview

Targeted rendering hotfix for Minecraft 26.1.2–26.4.1 (NeoForge and Fabric). Minecraft 1.20.1 and 1.21.1 are unaffected and remain on `0.3.1-preview`.

- **Fixed 26.x Entity and Machine Rendering Crash**: Unified GeckoLib render-state map reads and writes across Molta's custom entity and block entity render states on GeckoLib 5.x so all Molta entities (Steam Buggy, Steam Automaton, Scavenger Bot, Harvester Bot, Steam Drone) and GeckoLib machines render cleanly without `NullPointerException` in `AnimationProcessor.extractControllerStates`.

## 0.3.1-preview

Hotfix for Minecraft 26.x startup and world-join crashes, plus multiplayer protocol and dedicated-server hardening across all versions (1.20.1, 1.21.1, and 26.1.2–26.4.1).

- **Fixed 26.x Custom Packet Decode Crash on World Join**: Corrected mismatched network field serialization order in Crushing and Sawing recipes on Minecraft 26.1.2–26.4.1 (Fabric and NeoForge), which previously caused `Failed to decode packet 'clientbound/minecraft:custom_payload'` disconnects when loading a world or joining a multiplayer session.
- **Fixed NeoForge 26.4 / 26.4.1 Startup Crash**: Fixed client renderer, menu screen, particle provider, and placement preview registration order on NeoForge 26.4+ so Molta boots cleanly without `MoltaReg is not bound yet` errors during mod loading.
- **Multiplayer Version Guard & Dedicated Server Fixes**: Bumped network protocol version to `2` on NeoForge and Forge so mismatched client/server mod versions fail cleanly during handshake (for multiplayer, make sure host and all players are updated to `0.3.1-preview`), moved client-only GeckoLib item/armor mixins into the `client` block on Fabric 1.20.1 for dedicated server safety, and added negative-count bounds checking to Sonar Highlight packet decoding.

## 0.3.0-preview

Molten metallurgy expansion across Minecraft 1.20.1, 1.21.1, and 26.1.2–26.4.1 (Forge, NeoForge, and Fabric).

- **Molten Coating in Casting Stamper**: Added `consume_cast` support to casting recipes along with 10 in-line molten coating recipes across Eras 2–4 (Cast Iron, Bronze, and Tantalum Casings, Cast Iron → Bronze → Cinder Gold pipe upgrades, Copper-Trimmed Deepslate Bricks, and Moltanium Tiles & Core Pillars), saving 25–55% metal while skipping plate rolling and crafting grids. Full JEI and EMI consumption indicators included.
- **Redstone-Controlled Molten Trough Gates**: Hammer-placed gates on open Molten Troughs now lift automatically when powered by redstone (either trough on a shared joint opens both shutters), enabling automated foundry distribution and flow switching with dynamic capability checks and raised-gate visuals.
- **Molten Metal Spraying (Copper Pipe Nozzle & Handheld Nozzle)**: Both the placed Copper Pipe Nozzle and the Handheld Nozzle now accept hot molten metals for short-range high-damage splash attacks (fire + slowness, non-destructive, respects entity protection and solid wall occlusion). Jade tooltips now display the Molten Metal nozzle mode.

## 0.2.0-preview

Piping diagnostics, full factory automation polish, cross-mod recipe compatibility, and lighter dependencies across Minecraft 1.20.1, 1.21.1, and 26.1.2–26.4 (Forge, NeoForge, and Fabric).

- **Copper Valve Throttle & One-Way Mode**: Right-click or hammer-click to step valve opening (0% / 25% / 50% / 75% / 100%); Shift+right-click to toggle one-way check valve mode with animated handle and directional ring feedback.
- **Dwarven Goggles Pipe Diagnostics**: Subtle brass-toned flow direction indicators and concise one-line flow/bottleneck HUD diagnostics when looking at pipes and valves.
- **Fluid Pipe Levels & Steam Open-End Jet**: Windowed fluid pipes render live fluid levels; open steam pipe ends vent pressure-scaled steam jets with audio feedback.
- **Molten Spout Stream Polish**: Fixed molten falling streams and splash particles so they connect cleanly to the live liquid surface of troughs, tanks, mixers, and casting machines.
- **Logistics Automation**: Added Shift+Smithing Hammer round-robin toggle on item pipe extract arms, priority routing (High > Normal > Low > Excess), and Item Filter priority & stock limit controls (None / 1 / 4 / 16 / 64).
- **New Blocks — Steam Placer & Slag Drain**: Added 6-way GeckoLib Steam Placer with redstone pause and comparator output, and an initially disarmed Slag Drain excess-disposal grate (protects shulker boxes, crates, filled bundles, and `molta:slag_drain_protected` items).
- **Existing Machine Automation**: Added stonecutting output ghost-slot selection to Steam Saw, automated Smithing Transform recipes in the Great Forge Press, and expanded Steam Harvester Dock / Harvester Bot support (cocoa, sugar cane/bamboo root protection, and generic modded `age` crops).
- **Mod Compatibility & Exploit Fixes**: Added cross-mod processing recipes for 11 industrial metals plus Create, AE2, Mekanism, and Farmer's Delight integrations (auto-hidden in JEI/EMI when target mods are absent). Isolated molten metal fluid tags to `molta:molten_*` and removed external gear melting to prevent cross-mod duplication loops.
- **Removed Forge Config API Port Dependency**: Replaced `MoltaConfig` with zero-dependency JSON config (`config/molta.json`). All loaders now require only **GeckoLib** and **Kuronami's Guide**.

## 0.1.0-preview

Initial public Preview release for Minecraft 1.21.1 (NeoForge).

- Added four full progression eras: Steam, Alloy, Rare Metal, and Magma Core.
- Added steam generation and pressure piping (Cast Iron, Magma, Waste Heat, and multiblock High-Pressure Boilers, tiered fluid/item pipes, valves, gauges, relief valves, and regulators).
- Added molten metallurgy with Crucible Melters, Alloy Mixers, open Molten Troughs and Spouts, and Casting Stampers.
- Added factory automation and storage: Steam Crafter, Ore Washer, Steam Saw, Steam Breaker, Subterranean Bore, Cast Iron & Bronze Crates with 6-way hammer facing and automatic front item display, and multiblock Bronze Tanks & Vaults.
- Added autonomous bots and logistics: Harvester & Scavenger Bot Docks, short- and long-range Steam Drone Ports, Steam Golem with 18-slot satchel UI, upgradable Steam Buggy, and auto-opening Heavy Blast Doors.
- Added rare metal refining (Tantalum, Palladium), multiblock Magma Core, Great Forge Press, Moltanium tools/drills, and Dwarven / Overpressure Armor sets.
- Added in-game Engineer's Manual powered by Kuronami's Guide with four-era progression trees and interactive 3D multiblock scenes.
- Added optional integrations for JEI, EMI, Jade, and Curios API.
