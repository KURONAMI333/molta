# Changelog

## 0.2.0-preview

Piping diagnostics, full factory automation polish, cross-mod recipe compatibility, and lighter dependencies across Minecraft 1.20.1, 1.21.1, and 26.1.2–26.3 (Forge, NeoForge, and Fabric).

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
