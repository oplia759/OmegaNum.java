// Generates reference test vectors by running the original OmegaNum.js.
// Output format (tab separated):
//   op  a  b  expectedSign  expectedArray(comma separated)  expectedStringOrCompare
const OmegaNum = require('./OmegaNum.js');

const inputs = [
  '0', '1', '-1', '2', '3', '10', '100', '0.5', '-0.5', '1.5', '-2.5',
  '1e10', '1e100', '1e308', '1e-10', '1.7976931348623157e308',
  'e1000', 'ee15', 'eee10', '10^^5', '10^^100', '10{3}5', '10{4}3',
  '9007199254740991', 'e9007199254740991', '10^^9007199254740991',
  '1e1000', '2e308', '10^^^5', '10^^^100'
];

// Advanced functions are expensive, so use a smaller input set.
const advInputs = [
  '0', '1', '2', '3', '10', '100', '0.5', '-0.5', '1.5', '1e10', '1e100',
  '10^^5', '10^^100', '10{3}5', '9007199254740991', 'e9007199254740991'
];

const binary = ['add', 'sub', 'mul', 'div', 'pow', 'root', 'mod', 'cmp', 'max', 'min'];
const unary = ['log10', 'ln', 'exp', 'rec', 'abs', 'neg', 'floor', 'ceil', 'round',
  'isint', 'ispos', 'isneg', 'isnan', 'isfinite', 'isinf', 'toNumber'];

const advBinary = ['tetr', 'slog', 'iteratedexp', 'iteratedlog', 'layeradd'];
const advUnary = ['ssqrt', 'fact', 'gamma', 'lambertw'];

function apply(op, a, b) {
  const x = new OmegaNum(a);
  switch (op) {
    case 'add': return x.add(b);
    case 'sub': return x.sub(b);
    case 'mul': return x.mul(b);
    case 'div': return x.div(b);
    case 'pow': return x.pow(b);
    case 'root': return x.root(b);
    case 'mod': return x.mod(b);
    case 'cmp': return x.cmp(b);
    case 'max': return x.max(b);
    case 'min': return x.min(b);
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
    case 'tetr': return x.tetr(b);
    case 'slog': return x.slog(b);
    case 'iteratedexp': return x.iteratedexp(b);
    case 'iteratedlog': return x.iteratedlog(b);
    case 'layeradd': return x.layeradd(b);
    case 'ssqrt': return x.ssqrt();
    case 'fact': return x.factorial();
    case 'gamma': return x.gamma();
    case 'lambertw': return x.lambertw();
    case 'arrow3': return x.arrow(3)(b);
  }
  throw new Error('unknown op ' + op);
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

function safe(op, a, b) {
  try {
    addLine(op, a, b, apply(op, a, b));
  } catch (e) {
    // Skip values where the original throws (e.g. Lambert W not converging).
  }
}

for (const a of inputs) {
  for (const op of unary) safe(op, a, '');
  for (const b of inputs) {
    for (const op of binary) safe(op, a, b);
  }
}
for (const a of advInputs) {
  for (const op of advUnary) safe(op, a, '');
  for (const b of advInputs) {
    for (const op of advBinary) safe(op, a, b);
  }
}
for (const a of ['0', '1', '2', '3', '10', '0.5', '-1']) {
  for (const b of ['0', '1', '2', '3', '0.5', '-1']) {
    safe('arrow3', a, b);
  }
}
process.stdout.write(lines.join('\n') + '\n');
