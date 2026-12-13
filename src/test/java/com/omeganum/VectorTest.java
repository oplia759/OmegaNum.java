package com.omeganum;

import java.io.IOException;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Compares this Java port against reference vectors produced by the original
 * OmegaNum.js (see reference/gen-vectors.js and reference/fuzz-vectors.js).
 *
 * <p>Exact matches are preferred. Because Java and V8 use different math
 * implementations, results that agree to a relative 1e-12 are reported as
 * "near" instead of hard failures.</p>
 *
 * Usage: java com.omeganum.VectorTest &lt;vectors.tsv&gt; [more.tsv ...]
 */
public final class VectorTest {

    private static final double NEAR_REL = 1e-12;
    private static final double NEAR_ABS = 1e-15;

    private static int total;
    private static int exact;
    private static int near;
    private static int skipped;
    private static final Map<String, int[]> perOp = new LinkedHashMap<>();
    private static final List<String> failures = new ArrayList<>();

    public static void main(String[] args) throws IOException {
        if (args.length == 0) {
            args = new String[]{"reference/vectors.tsv"};
        }
        for (String file : args) {
            for (String line : Files.readAllLines(Path.of(file), StandardCharsets.UTF_8)) {
                if (line.isEmpty()) {
                    continue;
                }
                process(line);
            }
        }
        System.out.println("exact " + exact + ", near " + near + ", failed " + (total - exact - near)
                + ", total " + total + " (skipped " + skipped + ")");
        for (Map.Entry<String, int[]> e : perOp.entrySet()) {
            int[] s = e.getValue();
            System.out.println("  " + e.getKey() + ": exact " + s[1] + ", near " + s[2] + " / " + s[0]);
        }
        if (!failures.isEmpty()) {
            System.out.println("Failures (first " + failures.size() + "):");
            failures.forEach(System.out::println);
        }
        if (total != exact + near) {
            System.exit(1);
        }
    }

    private static void process(String line) {
        String[] f = line.split("\t", -1);
        String op = f[0];
        String a = f[1];
        String b = f[2];
        int expSign = Integer.parseInt(f[3]);
        double[] expArray = parseArray(f[4]);
        String expStr = f[5];

        int[] stats = perOp.computeIfAbsent(op, k -> new int[3]);
        stats[0]++;
        total++;

        Outcome out;
        try {
            out = apply(op, a, b);
        } catch (RuntimeException e) {
            total--;
            stats[0]--;
            failures.add(op + "(" + a + (b.isEmpty() ? "" : ", " + b) + "): threw " + e);
            return;
        }
        if (out == null) {
            total--;
            stats[0]--;
            skipped++;
            return;
        }
        String expected = out.isNumber()
                ? expSign + " [" + f[4] + "] " + expStr
                : expStr;
        if (out.describe().equals(expected)) {
            exact++;
            stats[1]++;
        } else if (out.isNumber() && out.n != null
                && closeEnough(out.n, expSign, expArray)) {
            near++;
            stats[2]++;
        } else {
            failures.add(op + "(" + a + (b.isEmpty() ? "" : ", " + b) + "): expected <"
                    + expected + "> but was <" + out.describe() + ">");
        }
    }

    private static boolean closeEnough(OmegaNum actual, int expSign, double[] expArray) {
        if (actual.sign != expSign && expSign != 0) {
            return false;
        }
        if (actual.array.length != expArray.length) {
            return false;
        }
        for (int i = 0; i < expArray.length; i++) {
            double a = actual.array[i];
            double e = expArray[i];
            if (Double.isNaN(a) && Double.isNaN(e)) {
                continue;
            }
            if (Double.isInfinite(a) || Double.isInfinite(e)) {
                if (a != e) {
                    return false;
                }
                continue;
            }
            double diff = Math.abs(a - e);
            if (diff > NEAR_ABS + NEAR_REL * Math.max(Math.abs(a), Math.abs(e))) {
                return false;
            }
        }
        return true;
    }

    private static double[] parseArray(String s) {
        if (s.isEmpty()) {
            return new double[0];
        }
        String[] parts = s.split(",", -1);
        double[] out = new double[parts.length];
        for (int i = 0; i < parts.length; i++) {
            switch (parts[i]) {
                case "NaN": out[i] = Double.NaN; break;
                case "Infinity": out[i] = Double.POSITIVE_INFINITY; break;
                case "-Infinity": out[i] = Double.NEGATIVE_INFINITY; break;
                default: out[i] = Double.parseDouble(parts[i]);
            }
        }
        return out;
    }

    private static Outcome apply(String op, String a, String b) {
        switch (op) {
            case "parse": return num(new OmegaNum(a));
            case "hyperE": return num(OmegaNum.fromHyperE(a));
            case "bigint": return num(OmegaNum.fromBigInt(new BigInteger(a)));
            case "json": return num(OmegaNum.fromJSON(a));
            case "array": {
                int colon = a.indexOf(':');
                int sign = Integer.parseInt(a.substring(0, colon));
                return num(OmegaNum.fromArray(parseArray(a.substring(colon + 1)), sign));
            }
            default:
        }
        OmegaNum x = new OmegaNum(a);
        OmegaNum y = b.isEmpty() ? null : new OmegaNum(b);
        switch (op) {
            case "add": return num(x.add(y));
            case "sub": return num(x.sub(y));
            case "mul": return num(x.mul(y));
            case "div": return num(x.div(y));
            case "pow": return num(x.pow(y));
            case "root": return num(x.root(y));
            case "mod": return num(x.mod(y));
            case "cmp": return primitive(OmegaNum.jsNumber(x.cmp(y)));
            case "max": return num(x.max(y));
            case "min": return num(x.min(y));
            case "log10": return num(x.log10());
            case "ln": return num(x.ln());
            case "exp": return num(x.exp());
            case "rec": return num(x.rec());
            case "abs": return num(x.abs());
            case "neg": return num(x.neg());
            case "floor": return num(x.floor());
            case "ceil": return num(x.ceil());
            case "round": return num(x.round());
            case "isint": return primitive(String.valueOf(x.isInteger()));
            case "ispos": return primitive(String.valueOf(x.isPositive()));
            case "isneg": return primitive(String.valueOf(x.isNegative()));
            case "isnan": return primitive(String.valueOf(x.isNaN()));
            case "isfinite": return primitive(String.valueOf(x.isFinite()));
            case "isinf": return primitive(String.valueOf(x.isInfinite()));
            case "toNumber": return primitive(OmegaNum.jsNumber(x.toNumber()));
            case "tetr": return num(x.tetr(y));
            case "slog": return num(x.slog(y));
            case "iteratedexp": return num(x.iteratedexp(y, OmegaNum.ONE));
            case "iteratedlog": return num(x.iteratedlog(y, OmegaNum.ONE));
            case "layeradd": return num(x.layeradd(y, new OmegaNum(10)));
            case "ssqrt": return num(x.ssqrt());
            case "fact": return num(x.factorial());
            case "gamma": return num(x.gamma());
            case "lambertw": return num(x.lambertw());
            case "arrow3": return num(x.arrow(new OmegaNum(3)).apply(y));
            case "linear_sroot": return num(x.linearSroot(y));
            case "eq_tolerance": return primitive(String.valueOf(x.eqTolerance(y)));
            case "choose": return num(x.choose(y));
            case "hyper0": return num(OmegaNum.hyper(OmegaNum.ZERO).apply(x, y));
            case "hyper1": return num(OmegaNum.hyper(OmegaNum.ONE).apply(x, y));
            case "hyper3": return num(OmegaNum.hyper(new OmegaNum(3)).apply(x, y));
            case "hyper4": return num(OmegaNum.hyper(new OmegaNum(4)).apply(x, y));
            case "affordGeo": {
                String[] p = b.split(",");
                return num(OmegaNum.affordGeometricSeries(x, new OmegaNum(p[0]),
                        new OmegaNum(p[1]), new OmegaNum(p[2])));
            }
            case "affordArith": {
                String[] p = b.split(",");
                return num(OmegaNum.affordArithmeticSeries(x, new OmegaNum(p[0]),
                        new OmegaNum(p[1]), new OmegaNum(p[2])));
            }
            case "sumGeo": {
                String[] p = b.split(",");
                return num(OmegaNum.sumGeometricSeries(x, new OmegaNum(p[0]),
                        new OmegaNum(p[1]), new OmegaNum(p[2])));
            }
            case "sumArith": {
                String[] p = b.split(",");
                return num(OmegaNum.sumArithmeticSeries(x, new OmegaNum(p[0]),
                        new OmegaNum(p[1]), new OmegaNum(p[2])));
            }
            case "toHyperE": return primitive(x.toHyperE());
            case "dec3": return primitive(x.toStringWithDecimalPlaces(3, true));
            default:
                return null;
        }
    }

    private static Outcome num(OmegaNum n) {
        return new Outcome(n, null);
    }

    private static Outcome primitive(String s) {
        return new Outcome(null, s);
    }

    private static final class Outcome {
        final OmegaNum n;
        final String primitive;

        Outcome(OmegaNum n, String primitive) {
            this.n = n;
            this.primitive = primitive;
        }

        boolean isNumber() {
            return n != null;
        }

        String describe() {
            if (n == null) {
                return primitive;
            }
            StringBuilder b = new StringBuilder();
            b.append(n.sign).append(" [");
            for (int i = 0; i < n.array.length; i++) {
                if (i > 0) {
                    b.append(',');
                }
                b.append(OmegaNum.jsNumber(n.array[i]));
            }
            b.append("] ").append(n);
            return b.toString();
        }
    }
}
