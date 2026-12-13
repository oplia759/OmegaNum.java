package com.omeganum;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigInteger;
import org.junit.jupiter.api.Test;

/** Unit tests for the core OmegaNum behaviour. */
class OmegaNumTest {

    private static OmegaNum n(String s) {
        return new OmegaNum(s);
    }

    private static OmegaNum n(double d) {
        return new OmegaNum(d);
    }

    @Test
    void parsesSimpleValues() {
        assertEquals("0", n("0").toString());
        assertEquals("1", n("1").toString());
        assertEquals("-1", n("-1").toString());
        assertEquals("1e100", n("1e100").toString());
        assertEquals("12345.678", n("12345.678").toString());
    }

    @Test
    void keepsNegativeZeroLikeOmegaNumJs() {
        OmegaNum z = n("-0");
        assertEquals(-1, z.sign);
        assertEquals("-0", z.toString());
    }

    @Test
    void stringRoundTrips() {
        String[] values = {"0", "1", "-1", "1e100", "-2.5", "e1000", "10^^5",
            "10{3}5", "9007199254740991", "e9007199254740991"};
        for (String v : values) {
            OmegaNum x = n(v);
            assertEquals(x.toString(), n(x.toString()).toString(), "round trip of " + v);
        }
    }

    @Test
    void basicArithmetic() {
        assertEquals("1024", n(1000).add(24).toString());
        assertEquals("976", n(1000).sub(24).toString());
        assertEquals("1e200", n("1e100").mul("1e100").toString());
        assertEquals("0.25", n(1).div(4).toString());
        assertEquals("2", n(17).mod(5).toString());
        assertEquals("1e100", n(10).pow(100).toString());
        assertEquals("8", n(2).pow(3).toString());
        assertEquals("100", n(10000).sqrt().toString());
    }

    @Test
    void comparisons() {
        assertTrue(n("1e100").gt(n("1e99")));
        assertTrue(n("10^^5").gt(n("1e1000")));
        assertTrue(n(-5).lt(3));
        assertTrue(n(5).eq(5));
        assertTrue(n("10{3}5").gt(n("10{3}4")));
        assertEquals(0.0, n(7).cmp(7), 0.0);
    }

    @Test
    void tetrationAndSlog() {
        assertEquals("16", n(2).tetr(3).toString());
        assertEquals("10000000000", n(10).tetr(2).toString());
        assertEquals("1", n(10).slog(10).toString());
        assertEquals("1.3010299956639813", n(100).slog(10).toString());
    }

    @Test
    void factorialsGammaAndChoose() {
        assertEquals("120", n(5).factorial().toString());
        assertEquals(120, n(6).gamma().toNumber(), 1e-9);
        assertEquals("10", OmegaNum.choose(n(5), n(2)).toString());
    }

    @Test
    void lambertW() {
        double w = n(1).lambertw().toNumber();
        assertEquals(0.5671432904097838, w, 1e-9);
    }

    @Test
    void seriesHelpers() {
        assertEquals("6", OmegaNum.affordGeometricSeries(n(1000), n(10), n(2), n(0)).toString());
        assertEquals("75", OmegaNum.sumArithmeticSeries(n(3), n(10), n(5), n(2)).toString());
    }

    @Test
    void hyperOperations() {
        assertEquals("11", OmegaNum.hyper(n(0)).apply(n(10), n(10)).toString());
        assertEquals("20", OmegaNum.hyper(n(1)).apply(n(10), n(10)).toString());
        assertEquals("100", OmegaNum.hyper(n(2)).apply(n(10), n(10)).toString());
        assertEquals("10000000000", OmegaNum.hyper(n(3)).apply(n(10), n(10)).toString());
        assertEquals("16", n(2).arrow(n(2)).apply(n(3)).toString());
    }

    @Test
    void bigIntegerAndJson() {
        BigInteger big = new BigInteger("123456789012345678901234567890");
        OmegaNum x = OmegaNum.fromBigInt(big);
        assertTrue(x.gt("1e29"));
        assertTrue(x.lt("1e30"));

        OmegaNum y = n("10^^5");
        OmegaNum back = OmegaNum.fromObject(y.toJSON());
        assertEquals(y.toString(), back.toString());
    }

    @Test
    void malformedInputsDoNotThrow() {
        assertEquals("NaN", n("").toString());
        assertTrue(n("1e+").isNaN());
        assertTrue(n("e+").isNaN());
        assertTrue(n("").isNaN());
    }

    @Test
    void negativeZeroEquality() {
        OmegaNum a = n("-0");
        OmegaNum b = n("0");
        assertTrue(a.eq(b));
        assertTrue(a.equals(b));
        assertEquals(a.hashCode(), b.hashCode());
        assertFalse(n("NaN").equals(n("NaN")));
    }

    @Test
    void normalizationInvariants() {
        String[] values = {"1e1000", "ee15", "10{3}5", "-1e-10", "10^^100"};
        for (String v : values) {
            OmegaNum x = n(v);
            double[] a = x.array;
            assertTrue(a.length >= 1);
            if (a.length > 1) {
                assertFalse(a[a.length - 1] == 0, "trailing zero in " + v);
            }
            for (int i = 1; i < a.length; i++) {
                assertEquals(Math.floor(a[i]), a[i], "layer " + i + " of " + v + " must be integral");
            }
        }
    }
}
