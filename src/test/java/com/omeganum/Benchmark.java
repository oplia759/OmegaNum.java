package com.omeganum;

/**
 * Small throughput benchmark for the OmegaNum port.
 * Usage: java com.omeganum.Benchmark [rounds]
 */
public final class Benchmark {

    private static OmegaNum sink;

    public static void main(String[] args) {
        int rounds = args.length > 0 ? Integer.parseInt(args[0]) : 5;
        String[] raw = {"1e100", "10^^5", "10{3}5", "12345.678", "1e308", "-2.5", "10^^100", "ee15"};
        OmegaNum[] vals = new OmegaNum[raw.length];
        for (int i = 0; i < raw.length; i++) {
            vals[i] = new OmegaNum(raw[i]);
        }

        // warmup
        for (int r = 0; r < 3; r++) {
            work(vals);
        }

        long t0 = System.nanoTime();
        long ops = 0;
        for (int r = 0; r < rounds; r++) {
            ops += work(vals);
        }
        long elapsed = System.nanoTime() - t0;
        System.out.printf("arith: %d ops in %.1f ms -> %.0f ops/s%n",
                ops, elapsed / 1e6, ops * 1e9 / elapsed);

        t0 = System.nanoTime();
        long parses = 0;
        for (int r = 0; r < rounds; r++) {
            for (String s : raw) {
                for (int i = 0; i < 2000; i++) {
                    sink = new OmegaNum(s);
                    parses++;
                }
            }
        }
        elapsed = System.nanoTime() - t0;
        System.out.printf("parse: %d ops in %.1f ms -> %.0f ops/s%n",
                parses, elapsed / 1e6, parses * 1e9 / elapsed);

        t0 = System.nanoTime();
        long formats = 0;
        for (int r = 0; r < rounds; r++) {
            for (OmegaNum v : vals) {
                for (int i = 0; i < 5000; i++) {
                    if (v.toString().isEmpty()) {
                        throw new AssertionError();
                    }
                    formats++;
                }
            }
        }
        elapsed = System.nanoTime() - t0;
        System.out.printf("format: %d ops in %.1f ms -> %.0f ops/s%n",
                formats, elapsed / 1e6, formats * 1e9 / elapsed);

        if (sink == null) {
            throw new AssertionError();
        }
    }

    private static long work(OmegaNum[] vals) {
        long ops = 0;
        for (int i = 0; i < vals.length; i++) {
            OmegaNum x = vals[i];
            OmegaNum y = vals[(i + 3) % vals.length];
            sink = x.add(y);
            sink = x.sub(y);
            sink = x.mul(y);
            sink = x.div(y);
            sink = x.pow(y);
            sink = x.log10();
            sink = x.exp();
            sink = x.rec();
            sink = x.tetr(y);
            sink = x.slog(y);
            ops += 10;
        }
        return ops;
    }
}
