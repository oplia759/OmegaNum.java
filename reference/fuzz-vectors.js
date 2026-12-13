// Randomized differential test vectors: runs the original OmegaNum.js on
// random values and prints TSV lines consumed by com.omeganum.VectorTest.
const OmegaNum = require('./OmegaNum.js');

// ---- seeded PRNG (mulberry32) ----
function rngFactory(seed) {
  return function () {
    seed |= 0;
    seed = (seed + 0x6D2B79F5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const rng = rngFactory(Number(process.argv[2] || 123456789));

function randomValue() {
  if (rng() < 0.25) {
    return new OmegaNum(Math.floor(rng() * 2001) - 1000);
  }
  const sign = rng() < 0.2 ? -1 : 1;
  const len = 1 + Math.floor(rng() * 4);
  const arr = [];
  for (let i = 0; i < len; i++) {
    if (i === 0) arr.push(Math.pow(10, rng() * 18));
    else if (i === 1) arr.push(Math.floor(rng() * 120));
    else arr.push(Math.floor(rng() * 6));
  }
  return OmegaNum.fromArray(arr, sign);
}

function num(v) {
  if (Number.isNaN(v)) return 'NaN';
  if (v === Infinity) return 'Infinity';
  if (v === -Infinity) return '-Infinity';
  return String(v);
}

const lines = [];
function addLine(op, a, b, r) {
  if (r instanceof OmegaNum) {
    lines.push([op, a, b, r.sign, r.array.map(num).join(','), r.toString().replace(/\t/g, ' ')].join('\t'));
  } else {
    lines.push([op, a, b, 0, '', num(r).replace(/\t/g, ' ')].join('\t'));
  }
}

function safe(op, a, b, fn) {
  try {
    addLine(op, a, b, fn());
  } catch (e) {
    // skip values where the original throws (e.g. Lambert W not converging)
  }
}

const basicBinary = ['add', 'sub', 'mul', 'div', 'pow', 'root', 'mod', 'cmp', 'max', 'min'];
const basicUnary = ['log10', 'ln', 'exp', 'rec', 'abs', 'neg', 'floor', 'ceil', 'round',
  'isint', 'ispos', 'isneg', 'isnan', 'isfinite', 'isinf', 'toNumber',
  'ssqrt', 'fact', 'gamma', 'lambertw', 'toHyperE', 'dec3'];
const advBinary = ['tetr', 'slog', 'iteratedexp', 'iteratedlog', 'layeradd'];

function unary(op, x) {
  switch (op) {
    case 'log10': return x.log10();
    case 'ln': return x.ln();
    case 'exp': return x.exp();
    case 'rec': return x.rec();
    case 'abs': return x.abs();
    case 'neg': return x.neg();
    case 'floor': return x.floor();
    case 'ceil': return x.ceil();
    case 'round': return x.round();
    case 'isint': return x.isint();
    case 'ispos': return x.ispos();
    case 'isneg': return x.isneg();
    case 'isnan': return x.isNaN();
    case 'isfinite': return x.isFinite();
    case 'isinf': return x.isInfinite();
    case 'toNumber': return x.toNumber();
    case 'ssqrt': return x.ssqrt();
    case 'fact': return x.factorial();
    case 'gamma': return x.gamma();
    case 'lambertw': return x.lambertw();
    case 'toHyperE': return x.toHyperE();
    case 'dec3': return x.toStringWithDecimalPlaces(3, true);
  }
  throw new Error('unknown unary ' + op);
}

function binary(op, x, y) {
  switch (op) {
    case 'add': return x.add(y);
    case 'sub': return x.sub(y);
    case 'mul': return x.mul(y);
    case 'div': return x.div(y);
    case 'pow': return x.pow(y);
    case 'root': return x.root(y);
    case 'mod': return x.mod(y);
    case 'cmp': return x.cmp(y);
    case 'max': return x.max(y);
    case 'min': return x.min(y);
    case 'tetr': return x.tetr(y);
    case 'slog': return x.slog(y);
    case 'iteratedexp': return x.iteratedexp(y);
    case 'iteratedlog': return x.iteratedlog(y);
    case 'layeradd': return x.layeradd(y);
    case 'eq_tolerance': return x.eq_tolerance(y);
    case 'choose': return x.choose(y);
    case 'hyper0': return OmegaNum.hyper(0)(x, y);
    case 'hyper1': return OmegaNum.hyper(1)(x, y);
    case 'hyper3': return OmegaNum.hyper(3)(x, y);
    case 'hyper4': return OmegaNum.hyper(4)(x, y);
  }
  throw new Error('unknown binary ' + op);
}

// ---- random differential vectors ----
const values = [];
for (let i = 0; i < 120; i++) values.push(randomValue());

for (const x of values) {
  const a = x.toString();
  for (const op of basicUnary) safe(op, a, '', () => unary(op, x));
}

for (let i = 0; i < values.length; i++) {
  const x = values[i];
  const a = x.toString();
  for (let k = 0; k < 3; k++) {
    const y = values[Math.floor(rng() * values.length)];
    const b = y.toString();
    for (const op of basicBinary) safe(op, a, b, () => binary(op, x, y));
  }
}

// Advanced functions on a smaller, tamer subset.
const advValues = values.filter(v => v.abs().lt('10^^10')).slice(0, 25);
for (let i = 0; i < advValues.length; i++) {
  const x = advValues[i];
  const a = x.toString();
  for (let k = 0; k < 3; k++) {
    const y = advValues[Math.floor(rng() * advValues.length)];
    const b = y.toString();
    for (const op of advBinary) safe(op, a, b, () => binary(op, x, y));
    safe('choose', a, b, () => binary('choose', x, y));
    for (const h of ['hyper0', 'hyper1', 'hyper3', 'hyper4']) {
      safe(h, a, b, () => binary(h, x, y));
    }
    safe('affordGeo', a, b + ',2,3', () => OmegaNum.affordGeometricSeries(x, y, new OmegaNum(2), new OmegaNum(3)));
    safe('affordArith', a, b + ',5,2', () => OmegaNum.affordArithmeticSeries(x, y, new OmegaNum(5), new OmegaNum(2)));
    safe('sumGeo', a, b + ',2,3', () => OmegaNum.sumGeometricSeries(x, y, new OmegaNum(2), new OmegaNum(3)));
    safe('sumArith', a, b + ',5,2', () => OmegaNum.sumArithmeticSeries(x, y, new OmegaNum(5), new OmegaNum(2)));
  }
}

// Arrow operations only on small values (they get expensive fast).
const small = values.filter(v => v.abs().lt(1000) && v.gt(-100)).slice(0, 10);
for (const x of small) {
  for (const y of small) {
    safe('arrow3', x.toString(), y.toString(), () => x.arrow(3)(y));
  }
}

// Super-roots: a few degrees, moderate values.
const srootValues = values.filter(v => v.gt(0) && v.lt('1e50')).slice(0, 5);
for (const x of srootValues) {
  for (const d of ['2', '3', '4', '2.5']) {
    safe('linear_sroot', x.toString(), d, () => x.linear_sroot(d));
  }
}

// Parsing / serialization round trips.
const parseInputs = [
  '0', '-0', '1', '-1', '1e10', '-1e10', '1.5e-10', 'e100', 'ee15', 'eee10',
  '10^^5', '10^^100', '(10^^)^5 10', '10{3}5', '10{4}3', '10^10^10', '+++5', '---5',
  '9007199254740991', 'e9007199254740991', '10^^9007199254740991', 'NaN', 'Infinity',
  '-Infinity', '1e308', '2e308', '1e1000', '10^^^5'
];
for (const s of parseInputs) {
  safe('parse', s, '', () => new OmegaNum(s));
  safe('hyperE', s, '', () => OmegaNum.fromHyperE(s));
}
const hyperEInputs = ['0', 'E10', 'E100#2', 'E10#3#2', '-E10', 'Infinity', 'NaN'];
for (const s of hyperEInputs) {
  safe('hyperE', s, '', () => OmegaNum.fromHyperE(s));
}
for (const s of ['0', '1', '-1', '9007199254740991', '9007199254740992',
  '123456789012345678901234567890', '-98765432109876543210']) {
  safe('bigint', s, '', () => OmegaNum.fromBigInt(BigInt(s)));
}
for (const x of values.slice(0, 30)) {
  safe('json', JSON.stringify(x.toJSON()), '', () => OmegaNum.fromJSON(JSON.stringify(x.toJSON())));
  safe('array', String(x.sign) + ':' + x.array.join(','), '', () => x);
}

process.stdout.write(lines.join('\n') + '\n');
