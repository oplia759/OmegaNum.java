# OmegaNum for Minecraft

[CurseForge page](https://www.curseforge.com/minecraft/mc-mods/omeganum)

A Java port of [OmegaNum.js](https://github.com/Naruyoko/OmegaNum.js), packaged as a
Minecraft library mod for **Forge, NeoForge and Fabric** across multiple game
versions. It gives other mods an arbitrary-size number type that can
represent values far beyond the `double` range - the same kind of numbers used by
incremental games: `1e100`, `10^^100`, `10{3}5`, `E100#3`, and so on.

The port is verified against the original JavaScript implementation with
differential tests (see [Verification](#verification)).

## Requirements

All builds share the same core sources (`src/main/java/com/omeganum/OmegaNum.java`);
each version only adds its small loader/version wrapper.

| Minecraft | Loader | Java | Project |
|-----------|--------|------|---------|
| 1.20.1 | Forge 47.x | 17 | `.` (root) |
| 1.21.1 | Forge 52.x | 21 | `mc1.21.1/` |
| 1.21.1 | NeoForge 21.1.x | 21 | `mc1.21.1-neoforge/` |
| 1.21.1 | Fabric | 21 | `mc1.21.1-fabric/` |
| 26.4 | Fabric | 25 | `mc26.4-fabric/` |

Java is the game's requirement for that Minecraft version. Some Gradle/Loom
processes themselves need a newer JDK than the game (e.g. Loom on 1.21.1 needs
Java 25 to run Gradle while still compiling with the Java 21 toolchain).

## Using it from another mod

Add the jar as a dependency (for example with a flat-dir or local maven repo) and
declare OmegaNum as a dependency in your `mods.toml`:

```toml
[[dependencies.yourmod]]
    modId="omeganum"
    mandatory=true
    versionRange="[1.0.0,)"
    ordering="AFTER"
    side="BOTH"
```

Then use the API:

```java
import com.omeganum.OmegaNum;

OmegaNum coins = new OmegaNum("1e100");
coins = coins.mul(2).add("1e90");          // arithmetic accepts OmegaNum, double or String
OmegaNum layers = coins.slog(10);          // super-logarithm
OmegaNum tower = new OmegaNum(10).tetr(100); // 10^^100
String text = tower.toString();            // "10^^100"
if (coins.gt("10{3}5")) { /* ... */ }
```

Numbers are mutable in the same way as the JS original: operations return new
instances, while `normalize()` mutates in place. `array` and `sign` are public to
match OmegaNum.js.

### Ported API

Representation / conversion: `fromNumber`, `fromBigInt`, `fromString`, `fromHyperE`,
`fromArray`, `fromObject`, `fromJSON`, `toNumber`, `toString`, `toHyperE`,
`toStringWithDecimalPlaces`, `toExponential`, `toFixed`, `toPrecision`, `toJSON`.

Comparison / predicates: `cmp`, `gt`, `gte`, `lt`, `lte`, `eq`, `neq`, `min`, `max`,
`eqTolerance` (+ `gtTolerance`, `ltTolerance`, ...), `isPositive`, `isNegative`,
`isNaN`, `isFinite`, `isInfinite`, `isInteger`.

Arithmetic: `add`, `sub`, `mul`, `div`, `mod`, `rec`, `pow`, `root`, `exp`, `sqrt`,
`cbrt`, `log10`, `logBase`, `ln`.

Advanced: `gamma`, `factorial`, `lambertw`, `tetr`, `slog`, `ssqrt`, `linearSroot`,
`iteratedexp`, `iteratedlog`, `layeradd`, `layeradd10`, `pent`, `linearPentaRoot`,
`pentaLog`, `arrow`, `chain`, `arrowBaseInverse`, `arrowHeightInverse`, `choose`.

Static helpers mirror the JS `OmegaNum.*` functions: `hyper`, the
`affordGeometricSeries` / `affordArithmeticSeries` / `sumGeometricSeries` /
`sumArithmeticSeries` helpers, and operation wrappers.

JS-style aliases (`plus`, `minus`, `times`, `divide`, `toPower`, `tetrate`,
`generalLogarithm`, `isint`, ...) are provided to make porting JS code easier.

### NBT and networking

```java
// store in item / block entity / saved data
CompoundTag tag = OmegaNumNbt.toNbt(coins);
OmegaNum back = OmegaNumNbt.fromNbt(tag);

// sync to the client
OmegaNumNetwork.write(buf, coins);
OmegaNum received = OmegaNumNetwork.read(buf);
```

### Mutability and threading

OmegaNum is **mutable**, exactly like the JavaScript original: `array` and `sign`
are public, and `normalize()` changes them in place. Operations return new
instances, but the shared constants (`OmegaNum.ZERO`, `ONE`, `TEN`, ...) are
ordinary objects - do not mutate them. The class is **not thread-safe**: create
one instance per thread or synchronize externally. On a Minecraft server this
normally means keeping values on the server thread.

### KubeJS

There is no built-in KubeJS plugin yet. KubeJS can still use the classes through
`Java.loadClass("com.omeganum.OmegaNum")`, but automatic number conversion would
need a separate KubeJS integration addon.

## In-game commands

```
/omeganum parse <value>                        # parse and print a number
/omeganum op <op> <a> [b]                      # run an operation
/omeganum op arrow <arrows> <a> <b>            # a {arrows} b
/omeganum op hyper <arrows> <a> <b>            # hyperoperation
```

Ops for the two-operand form: `add sub mul div pow root mod tetr slog log10 ln
exp sqrt fact gamma rec choose ssqrt lambertw sroot pent`.

For anything beyond pentation, use the `arrow`/`hyper` form with an explicit
arrow count. Up to 50 arrows are accepted, and an internal operation budget
aborts a computation that would take too long instead of locking up the game.

Examples:

```
/omeganum parse 10{3}5
/omeganum op tetr 10 100
/omeganum op sroot 16 3
/omeganum op arrow 3 10 10
/omeganum op hyper 4 10 10
```

## Building

Build every project at once (recommended) - the jars are collected into
`build\dists`:

```powershell
powershell -File .\build-all.ps1
```

Or build one project (all use their own Gradle wrapper):

```bash
./gradlew build                      # 1.20.1 Forge (Java 17)
cd mc1.21.1           && ./gradlew build   # 1.21.1 Forge (Java 21)
cd mc1.21.1-neoforge  && ./gradlew build   # 1.21.1 NeoForge (Java 21)
cd mc1.21.1-fabric    && ./gradlew build   # 1.21.1 Fabric (Gradle on Java 25, toolchain 21)
cd mc26.4-fabric     && ./gradlew build   # 26.4 Fabric (Java 25)
```

The mod jars are written to each project's `build/libs/`. The first build
downloads Gradle, loader and Minecraft artifacts, so it needs internet access.

## Publishing

The jar is distributed on CurseForge only (no GitHub repository is required).
There is no publishing plugin in the Gradle build, so the mod itself stays on
Java 17.

Manual upload: CurseForge project page -> **Files** -> **Upload File**.

Or use the script:

```powershell
$env:CURSEFORGE_TOKEN = "your-api-token"
.\tools\publish-curseforge.ps1 -ProjectId 1234567
```

The project settings and the ready-to-paste description live in
[docs/CURSEFORGE.md](docs/CURSEFORGE.md).

## Verification

The port is checked against the original OmegaNum.js by running both
implementations on the same inputs and comparing the resulting `sign`/`array`/
string output.

- `reference/gen-vectors.js` - exhaustive vectors over a curated input set
- `reference/fuzz-vectors.js [seed]` - seeded random differential vectors
- `src/test/java/com/omeganum/VectorTest.java` - the Java comparison harness

Latest results:

| vector set | exact | near (1e-12) | failed |
|------------|-------|--------------|--------|
| curated    | 10,860 | 6 | 0 |
| fuzz seed 123456789 | 7,481 | 6 | 0 |
| fuzz seed 111 | 7,520 | 18 | 0 |
| fuzz seed 222 | 7,493 | 45 | 0 |
| fuzz seed 333 | 7,536 | 2 | 0 |

That is 40,890 exact matches out of 40,967 comparisons, with no hard failures.

"Near" means the values agree to a relative 1e-12; the remaining differences are
1-2 ulp deviations caused by V8 versus Java math implementations. There are no
hard failures.

`./gradlew test` also runs a JUnit suite with round-trip, arithmetic,
hyper-operation and normalization-invariant checks.

## Performance

Measured with `com.omeganum.Benchmark` on the development machine:

| operation | throughput |
|-----------|------------|
| mixed arithmetic (`add/mul/div/pow/log10/exp/rec/tetr/slog`) | ~30k ops/s |
| parsing | ~160-250k ops/s |
| formatting (`toString`) | ~1.0M ops/s |

## Project layout

```
src/main/java/com/omeganum/OmegaNum.java         the port (shared by every version)
src/main/java/com/omeganum/OmegaNumMod.java       Forge entry point + commands
src/main/java/com/omeganum/OmegaNumNbt.java       NBT serialization
src/main/java/com/omeganum/OmegaNumNetwork.java   packet serialization
src/test/java/com/omeganum/                     tests and benchmark
mc1.21.1/                                       Forge 1.21.1 project
mc1.21.1-neoforge/                              NeoForge 1.21.1 project
mc1.21.1-fabric/                                Fabric 1.21.1 project
mc26.4-fabric/                                  Fabric 26.4 project (unobfuscated MC)
build-all.ps1                                   builds every project into build\dists
docs/                                           CurseForge page content + roadmap
tools/                                          CurseForge upload script
reference/                                     original OmegaNum.js + vector generators
```

## License

MIT - see [LICENSE](LICENSE). OmegaNum.js is by Naruyoko; this port keeps the same
algorithm and structure.
