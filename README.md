# Personal Space (1.12.2)

<img src="./logo.png" width="128" height="128" alt="Logo of the mod - an open book floating above an obsidian pedestal">

Personal, customizable dimensions for **Minecraft 1.12.2 (Forge)**.

This is a port of [PersonalSpace](https://github.com/GTNewHorizons/PersonalSpace) by eigenraven, originally written
for Minecraft 1.7.10 for the [GregTech New Horizons](https://github.com/GTNewHorizons/GT-New-Horizons-Modpack)
modpack. All gameplay features of the original are preserved; see [PORTING.md](./PORTING.md) for the full list of
1.7.10 → 1.12.2 changes and the reasoning behind each one.

There are no recipes for the portal block - that is up to the pack maker, since each portal can create a new
dimension and could cause server lag if misused.

## Features

* Customizable personal utility world:
  * Set the sky colour and star brightness, and change them later if you're not happy with the original choice.
  * Custom generation: choose a void, short or tall superflat preset, or build your own layer stack. A list of allowed
    blocks is in the config, so players can't create diamond-block worlds on your server.
  * Choose whether foliage and trees spawn. (Some modded trees may need extra compatibility code.)
  * Boundaries, road gaps with markings, and a centre marker.
  * Water can be used as an ordinary layer block, so flooded worlds are just a normal layer stack.
* Custom sky renderers, clouds, weather and daylight cycle per dimension.
* Mined portals keep their link and can be placed back.
* Worldgen settings are locked after first use, but can be unlocked for one change with
  `/pspace allow-worldgen-change DIM-ID`.

![Customization options available in the mod](customization.png)

## Commands

| Command | Description |
| --- | --- |
| `/pspace give-portal <player> <dim> [X Y Z]` | Gives a portal prefilled with a dimension and coordinates (dimension spawn point when omitted) |
| `/pspace tpx <player> <dim> [X Y Z]` | Teleports a player to a dimension's spawn point, or to the given coordinates |
| `/pspace ls` | Lists all personal dimension IDs |
| `/pspace where <player>` | Prints which dimension a player is in |
| `/pspace allow-worldgen-change <dim>` | Temporarily unlocks worldgen editing for a dimension |
| `/pspace reload-config` | Reloads the config and syncs it to all clients |

Visual settings (and worldgen settings, when unlocked) can also be changed on an active portal by right-clicking it
while sneaking.

## Building

Requires JDK 8+ to run Gradle; the toolchain is provisioned automatically.

```bash
# First time only - downloads and decompiles Minecraft (needs network, takes a few minutes)
gradlew setupDecompWorkspace

gradlew build
# Output: build/libs/PersonalSpace-1.12.2-1.1.1.jar
```

Running from a development environment:

```bash
gradlew runClient
gradlew runServer
```

| Component | Version |
| --- | --- |
| Minecraft | 1.12.2 |
| Forge | 14.23.5.2864 |
| Build plugin | RetroFuturaGradle 1.4.9 |
| Gradle | 8.9 |
| MCP mappings | stable / 39 |

## Optional integrations

Everything below is resolved reflectively at runtime, so the mod has **no hard dependencies** - a missing mod is
simply skipped:

* **Applied Energistics 2** - disables meteorite worldgen inside personal dimensions
* **Thaumcraft** - maintains its dimension blacklist according to the tree/foliage settings
* **Natura** - receives worldgen overrides via IMC
* **GalaxySpace / Botania / Galacticraft** - additional sky renderers, when present

## Localisation

English (`en_us`) and Simplified Chinese (`zh_cn`) are included and kept in sync. Note that 1.12.2 silently drops
asset paths containing uppercase letters, so language files must be named in lowercase.

## Licence

This project is a **modified version** of PersonalSpace by eigenraven, and is distributed under the same
**GNU Lesser General Public License v3.0** (LGPL-3.0). The full licence text is in [LICENSE](./LICENSE) and is
also shipped inside the built jar.

### LGPL-3.0 compliance notes

* **Origin** - the original work is
  [GTNewHorizons/PersonalSpace](https://github.com/GTNewHorizons/PersonalSpace), written for Minecraft 1.7.10.
* **Modifications** - switched the target Minecraft version from 1.7.10 to 1.12.2 and rewrote the affected code
  accordingly; the complete list of functional and API changes is in [PORTING.md](./PORTING.md). Per LGPL-3.0 §2 the
  modified library continues to function on its own without any application supplying extra functions or data.
* **Corresponding source** - this repository *is* the corresponding source for the published jar; it builds with the
  unmodified Gradle wrapper included here (see [Building](#building)). No functionality has been removed from the
  source distribution.
* **Relinking** - Minecraft mods are linked against Minecraft and Forge at build time, not against a bundled library,
  so end users can substitute a modified build of this mod without restrictions. Nothing here prevents replacing or
  reverse-engineering the mod for debugging your own modifications.
* **No warranty** - as per LGPL-3.0 §15/§16, the software is provided without warranty and the authors are not liable
  for damages.

If you redistribute a modified jar, keep the `LICENSE` file next to it and state what you changed.

## Credits

* **eigenraven** - original PersonalSpace mod for 1.7.10, whose code this port is derived from
* The 1.12.2 port rewrites are documented in [PORTING.md](./PORTING.md)

