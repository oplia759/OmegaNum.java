# Changelog

## 1.1.0

### Added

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
