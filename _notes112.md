## PersonalSpace 1.12.2 — v1.1.2

Personal, customizable dimensions for **Minecraft 1.12.2 (Forge)**, ported from
[eigenraven's PersonalSpace](https://github.com/GTNewHorizons/PersonalSpace) (1.7.10 / GT New Horizons).

> Unofficial port. Version numbers track the upstream mod so the port is easy to relate back to it.

### Fixed in this release

**Personal dimensions were lost when reloading a world** — the main fix in this build. Creating a dimension worked,
but after quitting and re-entering the world the portals stopped working, because the dimensions were never
re-registered. `DimensionManager.getCurrentSaveRootDirectory()` only answers once the overworld exists, and
`FMLServerAboutToStartEvent` fires before Forge creates it, so the lookup returned `null` and the load was skipped.
Asking the server for dimension 0 is not a workaround either — at that point it goes through
`DimensionManager.initDimension`, which throws `Cannot Hotload Dim: Overworld is not Loaded!`.

* The save directory lookup no longer forces a world to load
* `FMLServerStartedEvent` now retries the load when nothing was registered, which is when the directory is guaranteed
  to be available
* The client no longer logs a fatal error and throws an NPE when a personal dimension is entered before the server's
  dimension list arrives — it uses a provisional config until the real one syncs

**Also included (since v1.1.1):**

* The `utilityworlds` conflict guard from the original mod is restored, so a mismatched instance fails loudly instead
  of two mods fighting over dimension ids

### Installation

1. Install **Minecraft Forge 14.23.5.2864 (1.12.2)**.
2. Drop `PersonalSpace-1.12.2-1.1.2.jar` into your `mods/` folder.
3. No other mods are required — works on client and dedicated server.

### Features

* **Personal dimensions** — each portal can create its own dimension
* **Custom terrain** — layer stacks built from allowed blocks (void, superflat presets, or your own)
* **Water as a layer block** — flooded worlds are just a normal layer stack
* **Boundaries, roads and centre markers** with configurable blocks, spacing and markings
* **Visuals per dimension** — sky colour, star brightness, sky type, clouds, weather, daylight cycle
* **In-game editor** — scrollable GUI with a live map preview and block pickers
* **Migration** — existing UtilityWorlds saves and placed portals keep working

### Commands

```
/pspace give-portal <player> <dim> [X Y Z]
/pspace tpx <player> <dim> [X Y Z]
/pspace ls
/pspace where <player>
/pspace allow-worldgen-change <dim>
/pspace reload-config
```

### Optional integrations

Resolved reflectively at runtime — nothing is required, a missing mod is simply skipped:

* **Applied Energistics 2** — no meteorites inside personal dimensions
* **Thaumcraft** — dimension blacklist follows your tree/foliage settings
* **Natura** — worldgen overrides via IMC
* **GalaxySpace / Botania / Galacticraft** — extra sky renderers

### Notes

* No portal recipes — each portal can spawn a dimension, so handing them out is up to the pack maker.
* Worldgen settings lock after first use; unlock one change with `/pspace allow-worldgen-change <dim>`.
* English and Simplified Chinese included, switchable in the language menu.

### Files

| File | Purpose |
| --- | --- |
| `PersonalSpace-1.12.2-1.1.2.jar` | The mod — put this in `mods/` |
| `PersonalSpace-1.12.2-1.1.2-sources.jar` | Sources, for reference |

### Licence

**LGPL-3.0**, same as upstream. This is a modified version of eigenraven's mod; the licence ships inside the jar and is
in the repository. Port changes are documented in
[PORTING.md](https://github.com/lingxingmiao/PersonalSpace-1.12.2/blob/main/PORTING.md).

Credits: original mod by **eigenraven**.
