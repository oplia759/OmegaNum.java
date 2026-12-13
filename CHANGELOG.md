# Changelog

## Unreleased

### Added

- NeoForge 1.21.1 support (`mc1.21.1-neoforge/`, NeoForge 21.1.x, ModDevGradle).
- Fabric 1.21.1 support (`mc1.21.1-fabric/`, Fabric Loader 0.20.x, Fabric API).
- Fabric 26.4 support (`mc26.4-fabric/`). Minecraft 26.4 is unobfuscated and
  needs Java 25, so this project uses a no-op Tiny mappings file with
  `noIntermediateMappings()` and a 26.4-specific `OmegaNumNbt` for the new
  Optional-based NBT API.
- `build-all.ps1` - builds every project and collects the jars in `build\dists`.

### Notes

- 1.21.1 now builds for Forge, NeoForge and Fabric from the same core sources.
- The 1.21.1 Forge jar is still versioned 1.1.0; the NeoForge/Fabric 1.21.1 and
  26.4 jars are 1.2.0.

## 1.2.0

### Changed

- `/omeganum op arrow|hyper` now accepts up to 50 arrows instead of 6.
- Command evaluations run with an internal operation budget, so a computation
  that would explode aborts with a message instead of freezing the game.
- Further speed work in the core arithmetic paths.

### Fixed

- Hyper-operations with very large arrow counts could lock the server thread.

## 1.1.0

### Added

- Minecraft 1.21.1 support (Forge 52.x, Java 21) as a separate project in `mc1.21.1/`.
- `/omeganum op arrow <arrows> <a> <b>` and `/omeganum op hyper <arrows> <a> <b>`
  for operations beyond pentation.

### Changed

- The `arrow`/`hyper` command forms now take an explicit arrow count.
- In-game arrow operations are capped at 6 arrows to protect the server thread.
- Fewer temporary allocations in `add`/`sub`.

### Fixed

- `/omeganum op hyper 10 1000` no longer freezes the game.

### Notes

- The 1.20.1 build stays on Java 17; 1.21.1 uses Java 21.

## 1.0.0

First public release of OmegaNum for Minecraft (Forge 1.20.1).

- A Java port of [OmegaNum.js](https://github.com/Naruyoko/OmegaNum.js): numbers
  far beyond `double`, e.g. `1e100`, `10^^100`, `10{3}5`.
- Representation and conversion: `fromNumber`, `fromBigInt`, `fromString`,
  `fromHyperE`, `fromArray`, `fromObject`, `fromJSON`, `toNumber`, `toString`,
  `toHyperE`, `toJSON`, `toExponential`, `toFixed`, `toPrecision`.
- Comparison, predicates, min/max and tolerance comparisons.
- Arithmetic: `add`, `sub`, `mul`, `div`, `mod`, `rec`, `pow`, `root`, `exp`,
  `sqrt`, `cbrt`, `log10`, `logBase`, `ln`.
- Advanced: `gamma`, `factorial`, `lambertw`, `tetr`, `slog`, `ssqrt`,
  `linearSroot`, `iteratedexp`, `iteratedlog`, `layeradd`, `pent`, `arrow`,
  `arrowBaseInverse`, `arrowHeightInverse`, `choose` and the series helpers.
- Static operation wrappers and JS-style aliases.
- `OmegaNumNbt` (`CompoundTag`) and `OmegaNumNetwork` (`FriendlyByteBuf`)
  helpers for Minecraft mods.
- `/omeganum parse <value>` and `/omeganum op <op> <a> [b]` commands.
- Verified against OmegaNum.js with ~41,000 differential test vectors and a
  JUnit suite.
