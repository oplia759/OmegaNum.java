# OmegaNum Roadmap

Long-term plans (not commitments):

## Libraries
- **ExpantaNum** - port ExpantaNum.js as well. Same author as OmegaNum.js
  (Naruyoko), so the patterns, test vectors and differential harness can be
  reused.

## Platforms
- **Fabric** support, in addition to Forge.
- **NeoForge** for 1.21.1 and newer.

## Version coverage
- **Forge:** 1.12.2 through 26.3.
- **NeoForge:** 1.21.1+.
- **Fabric:** 1.14+ through 26.4.
- Practical approach: keep one shared core (`OmegaNum.java`) and small
  per-loader/per-version wrappers, rather than porting the whole mod per
  version.

## OmegaInt (exact-first hybrid)
- Idea: a number type whose leading significant digits are stored exactly.
  Once a value needs more precision than the exact store can hold, it falls
  back to the normal OmegaNum representation.
- Natural implementation: keep the mantissa in a `BigDecimal` (fixed
  `MathContext`) while the exponent stays within an exact range; convert to
  `OmegaNum` as soon as the exponent overflows that range or a layer above 0
  is needed.
- Needs clear coercion rules when mixing `OmegaInt` and `OmegaNum` in one
  operation (exact wins while it can, otherwise demote).

## Add-ons
- **OmegaNum: Power** - energy integration (FE/RF and more).
- **OmegaNum: KubeJS** - full KubeJS support.

## Accuracy and speed
- Exact digits where possible (e.g. an exact path for values that fit
  BigDecimal/BigInteger).
- Keep improving speed.

## Priority order (planned)
1. 1.21.1 Forge (current blocker)
2. Other Minecraft versions (the platform/version matrix above)
3. Update OmegaNum (newer OmegaNum.js features, exact digits, speed)
4. ExpantaNum

## Current status
- 1.20.1 Forge: released (V1.0-V1.2).
- 1.21.1 Forge: builds successfully (`mc1.21.1/`, Forge 52.1.21).
- 1.21.1 NeoForge: builds successfully (`mc1.21.1-neoforge/`, NeoForge
  21.1.268, ModDevGradle) and is installed in the OmegaNum 1.21.1 instance.
- 1.21.1 Fabric: builds successfully (`mc1.21.1-fabric/`, Loom 1.20.2,
  Loader 0.20.1).
- 26.4 Fabric: builds successfully (`mc26.4-fabric/`). Minecraft 26.4 is
  unobfuscated (no mappings published), Java 25, built with a no-op Tiny
  mappings file plus `noIntermediateMappings()`.
- Community on CurseForge is already asking for more versions, which matches
  the plan.
