# CurseForge project page

Live page: https://www.curseforge.com/minecraft/mc-mods/omeganum

Ready-to-paste content for the OmegaNum CurseForge page.

## Project settings

| field | value |
|-------|-------|
| Project name | `OmegaNum` |
| Summary | `Big-number library for Forge mods: values beyond double (1e100, 10^^100, 10{3}5) with NBT and network helpers.` |
| Primary category | `API and Library` |
| Additional categories | `Server Utility` (optional) |
| Game / loader / version | Minecraft / Forge / 1.20.1 |
| Environment | Client and Server |
| License | MIT |
| Logo | your own 512x512 image (`src/main/resources/icon.png` in the project) |

## Description

**OmegaNum** is a big-number library for Forge mods, ported from OmegaNum.js.

If you've played an incremental game, you've seen numbers like `1e100` or `10^^100`. A normal `double` can't hold those, so this mod adds an `OmegaNum` type that can: power towers, huge exponents, the whole ladder. Other mods can use it for currencies, storage, damage, or anything else that needs to keep growing past the usual limit.

This is a library mod. It doesn't add items or blocks by itself; it's meant to be installed next to mods that use it, or as a dependency in a modpack.

What's inside:

- The full OmegaNum number type: parsing, formatting, comparison, arithmetic, logarithms, tetration, super-roots, arrow notation and more
- Helpers for saving numbers to NBT and syncing them over the network
- A `/omeganum` command so you can try it in game, e.g. `/omeganum parse 10{3}5` or `/omeganum op tetr 10 100`

Built for Minecraft 1.20.1, Forge 47.x, Java 17.

License: MIT

## Uploading a file

Manual: CurseForge project page -> **Files** -> **Upload File**.

Or with the script:

```powershell
$env:CURSEFORGE_TOKEN = "your-api-token"
.\tools\publish-curseforge.ps1 -ProjectId 1234567
```

Game versions for the upload: `1.20.1`, `Forge`, `Java 17`. Release type: `release`.
