package com.omeganum;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * A Java port of <a href="https://github.com/Naruyoko/OmegaNum.js">OmegaNum.js</a>.
 *
 * <p>OmegaNum represents numbers in the form
 * {@code sign * 10^10^...^array[0]} where the number of {@code 10^} is given by the
 * length of {@link #array}:</p>
 *
 * <ul>
 *   <li>{@code array = [x]}           -&gt; {@code x}</li>
 *   <li>{@code array = [x, y]}        -&gt; {@code 10^y * x} (i.e. {@code x e y})</li>
 *   <li>{@code array = [x, y, z]}     -&gt; {@code 10^^z (x e y)} - a power tower of height z</li>
 *   <li>and so on for higher hyper-operations.</li>
 * </ul>
 *
 * <p>This class is mutable in the same way the JavaScript original is: operations return
 * new instances, but {@link #normalize()} mutates {@link #array} and {@link #sign} in place.</p>
 */
public final class OmegaNum implements Comparable<OmegaNum> {

    // ------------------------------------------------------------------
    // Numeric constants (primitives)
    // ------------------------------------------------------------------

    /** Largest integer that can be represented exactly by a {@code double}. */
    public static final double MAX_SAFE_INTEGER = 9007199254740991d;

    /** log10(MAX_SAFE_INTEGER); the largest exponent that is still "safe". */
    public static final double MAX_E = Math.log10(MAX_SAFE_INTEGER);

    private static final double E_1_OVER_E = StrictMath.exp(1 / Math.E);
    private static final double E_NEG_1_OVER_E = StrictMath.exp(-1 / Math.E);

    private static final int LONG_STRING_MIN_LENGTH = 17;

    // ------------------------------------------------------------------
    // Global configuration (mirrors OmegaNum.js' editable defaults)
    // ------------------------------------------------------------------

    /** Maximum number of arrows accepted in an operation. */
    public static double maxArrow = 1e3;

    /**
     * Per-thread operation budget. When set (see {@link #withOperationBudget}),
     * long-running loops abort with an {@link ArithmeticException} instead of
     * freezing the game. No budget is set by default, so library behaviour is
     * unchanged for other mods.
     */
    private static final ThreadLocal<long[]> OPERATION_BUDGET = new ThreadLocal<>();

    /**
     * Runs {@code action} with a limit on the number of OmegaNum internal
     * operations. Used by the /omeganum command so a huge input like
     * "hyper 10 1000" cannot lock the server thread.
     */
    public static <T> T withOperationBudget(long budget, java.util.function.Supplier<T> action) {
        long[] previous = OPERATION_BUDGET.get();
        OPERATION_BUDGET.set(new long[]{budget});
        try {
            return action.get();
        } finally {
            if (previous == null) {
                OPERATION_BUDGET.remove();
            } else {
                OPERATION_BUDGET.set(previous);
            }
        }
    }

    /** Consumes one unit of the current operation budget, if any. */
    static void tick() {
        long[] budget = OPERATION_BUDGET.get();
        if (budget != null && --budget[0] < 0) {
            throw new ArithmeticException("OmegaNum operation limit exceeded");
        }
    }

    /** 0 = JSON object, 1 = String. Used by {@link #toJSON()}. */
    public static int serializeMode = 0;

    /** 0 = none, 1 = normal, 2 = all. */
    public static int debug = 0;

    public static final int JSON = 0;
    public static final int STRING = 1;

    public static final int NONE = 0;
    public static final int NORMAL = 1;
    public static final int ALL = 2;

    // ------------------------------------------------------------------
    // Regexes from OmegaNum.js (declared before the constants below,
    // because constant construction parses strings)
    // ------------------------------------------------------------------

    private static final Pattern IS_OMEGANUM = Pattern.compile(
            "^[-+]*(Infinity|NaN|(10(\\^+|\\{[1-9]\\d*\\})|\\(10(\\^+|\\{[1-9]\\d*\\})\\)\\^[1-9]\\d* )*"
                    + "((\\d+(\\.\\d*)?|\\d*\\.\\d+)?([Ee][-+]*))*(0|\\d+(\\.\\d*)?|\\d*\\.\\d+))$");

    private static final Pattern IS_HYPER_E = Pattern.compile(
            "^[-+]*(0|[1-9]\\d*(\\.\\d*)?|Infinity|NaN|E[1-9]\\d*(\\.\\d*)?(#[1-9]\\d*)*)$");

    private static final Pattern OMEGA_HEAD = Pattern.compile("^\\(?10[\\^\\{]");

    private static final Pattern PLAIN_NUMBER = Pattern.compile("^[+-]?(\\d+(\\.\\d*)?|\\.\\d+)$");

    private static final String OMEGA_NUM_ERROR = "[OmegaNumError] ";
    private static final String INVALID_ARGUMENT = OMEGA_NUM_ERROR + "Invalid argument: ";

    // ------------------------------------------------------------------
    // OmegaNum constants
    // ------------------------------------------------------------------

    public static final OmegaNum ZERO = new OmegaNum(0);
    public static final OmegaNum ONE = new OmegaNum(1);
    public static final OmegaNum E = new OmegaNum(Math.E);
    public static final OmegaNum LN2 = new OmegaNum(StrictMath.log(2));
    public static final OmegaNum LN10 = new OmegaNum(StrictMath.log(10));
    public static final OmegaNum LOG2E = new OmegaNum(1 / StrictMath.log(2));
    public static final OmegaNum LOG10E = new OmegaNum(1 / StrictMath.log(10));
    public static final OmegaNum PI = new OmegaNum(Math.PI);
    public static final OmegaNum SQRT1_2 = new OmegaNum(Math.sqrt(0.5));
    public static final OmegaNum SQRT2 = new OmegaNum(Math.sqrt(2));
    public static final OmegaNum MAX_SAFE_INTEGER_NUM = new OmegaNum(MAX_SAFE_INTEGER);
    public static final OmegaNum MIN_SAFE_INTEGER_NUM = new OmegaNum(-MAX_SAFE_INTEGER);
    public static final OmegaNum NaN = new OmegaNum(Double.NaN);
    public static final OmegaNum NEGATIVE_INFINITY = new OmegaNum(Double.NEGATIVE_INFINITY);
    public static final OmegaNum POSITIVE_INFINITY = new OmegaNum(Double.POSITIVE_INFINITY);
    public static final OmegaNum E_MAX_SAFE_INTEGER = new OmegaNum("e" + (long) MAX_SAFE_INTEGER);
    public static final OmegaNum EE_MAX_SAFE_INTEGER = new OmegaNum("ee" + (long) MAX_SAFE_INTEGER);
    public static final OmegaNum TETRATED_MAX_SAFE_INTEGER = new OmegaNum("10^^" + (long) MAX_SAFE_INTEGER);

    /** The number ten, used constantly by the hyper-operation code. */
    public static final OmegaNum TEN = new OmegaNum(10);

    /** Above this magnitude, reciprocals are flushed to zero (as in OmegaNum.js). */
    private static final OmegaNum REC_LIMIT = new OmegaNum("2e323");

    // ------------------------------------------------------------------
    // State
    // ------------------------------------------------------------------

    /**
     * The magnitude array. Never contains trailing zeroes after normalization.
     * See the class documentation for its meaning.
     */
    public double[] array;

    /** 1 for positive, -1 for negative. */
    public int sign;

    // ------------------------------------------------------------------
    // Construction
    // ------------------------------------------------------------------

    /** Creates zero. */
    public OmegaNum() {
        this.array = new double[]{0};
        this.sign = 1;
    }

    /** Copy constructor. */
    public OmegaNum(OmegaNum other) {
        this.array = other.array.clone();
        this.sign = other.sign;
    }

    /** Creates a number from a Java {@code double}. */
    public OmegaNum(double input) {
        this.array = new double[]{Math.abs(input)};
        this.sign = input < 0 ? -1 : 1;
        normalize();
    }

    /** Creates a number from a Java {@code long}. */
    public OmegaNum(long input) {
        this((double) input);
    }

    /** Parses a number written in OmegaNum's string format (see {@link #fromString}). */
    public OmegaNum(String input) {
        OmegaNum x = fromString(input);
        this.array = x.array.clone();
        this.sign = x.sign;
    }

    /** Creates a number from a {@link BigInteger}. */
    public OmegaNum(BigInteger input) {
        OmegaNum x = fromBigInt(input);
        this.array = x.array.clone();
        this.sign = x.sign;
    }

    /** Creates a number from a raw magnitude array with a positive sign. */
    public OmegaNum(double[] input) {
        this(input, 1);
    }

    /** Creates a number from a raw magnitude array and a sign. */
    public OmegaNum(double[] input, int inputSign) {
        this.array = input == null ? new double[]{0} : input.clone();
        this.sign = inputSign;
        normalize();
    }

    // ------------------------------------------------------------------
    // Factory methods
    // ------------------------------------------------------------------

    public static OmegaNum fromNumber(double input) {
        OmegaNum x = new OmegaNum();
        x.array = new double[]{Math.abs(input)};
        x.sign = input < 0 ? -1 : 1;
        x.normalize();
        return x;
    }

    public static OmegaNum fromBigInt(BigInteger input) {
        if (input == null) {
            throw new IllegalArgumentException(INVALID_ARGUMENT + "Expected BigInt");
        }
        OmegaNum x = new OmegaNum();
        BigInteger abs = input.signum() < 0 ? input.negate() : input;
        x.sign = input.signum() < 0 ? -1 : 1;
        if (abs.compareTo(BigInteger.valueOf((long) MAX_SAFE_INTEGER)) <= 0) {
            x.array[0] = abs.doubleValue();
        } else {
            x.array = new double[]{log10PosBigInt(abs), 1};
        }
        x.normalize();
        return x;
    }

    private static double log10PosBigInt(BigInteger input) {
        int exp = 64;
        while (input.compareTo(BigInteger.ONE.shiftLeft(exp)) >= 0) {
            exp *= 2;
        }
        int expdel = exp / 2;
        while (expdel > 0) {
            if (input.compareTo(BigInteger.ONE.shiftLeft(exp)) >= 0) {
                exp += expdel;
            } else {
                exp -= expdel;
            }
            expdel /= 2;
        }
        int cutbits = exp - 54;
        BigInteger firstbits = input.shiftRight(cutbits);
        return Math.log10(firstbits.doubleValue()) + Math.log10(2) * cutbits;
    }

    private static double jsNumberParse(String s) {
        if (s == null || s.isEmpty()) {
            return 0;
        }
        try {
            return Double.parseDouble(s);
        } catch (NumberFormatException e) {
            return Double.NaN;
        }
    }

    private static double log10LongString(String str) {
        return Math.log10(Double.parseDouble(str.substring(0, LONG_STRING_MIN_LENGTH)))
                + (str.length() - LONG_STRING_MIN_LENGTH);
    }

    /**
     * Fast path for plain decimal strings. For these the general parser reduces
     * to a single multiplication by the parsed coefficient, i.e. exactly
     * {@code Double.parseDouble}. "-0" is excluded because OmegaNum keeps its sign.
     */
    private static boolean isPlainNumberFast(String s) {
        if (!PLAIN_NUMBER.matcher(s).matches()) {
            return false;
        }
        int i = (s.charAt(0) == '-' || s.charAt(0) == '+') ? 1 : 0;
        int digits = 0;
        while (i < s.length() && s.charAt(i) != '.') {
            digits++;
            i++;
        }
        if (digits >= LONG_STRING_MIN_LENGTH) {
            return false;
        }
        return !(s.charAt(0) == '-' && Double.parseDouble(s) == 0);
    }

    /** Parses OmegaNum's textual format, e.g. {@code "1e100"}, {@code "10^^5"}, {@code "10{3}7"}. */
    public static OmegaNum fromString(String input) {
        if (input == null) {
            throw new IllegalArgumentException(INVALID_ARGUMENT + "Expected String");
        }
        if (!input.isEmpty() && (input.charAt(0) == '[' || input.charAt(0) == '{')) {
            return fromJSON(input);
        }
        if (isPlainNumberFast(input)) {
            return fromNumber(Double.parseDouble(input));
        }
        String in = input;
        OmegaNum x = new OmegaNum();
        x.array = new double[]{0};
        if (!IS_OMEGANUM.matcher(in).matches()) {
            x.array = new double[]{Double.NaN};
            return x;
        }
        boolean negateIt = false;
        if (in.charAt(0) == '-' || in.charAt(0) == '+') {
            int numSigns = 0;
            while (numSigns < in.length() && (in.charAt(numSigns) == '-' || in.charAt(numSigns) == '+')) {
                numSigns++;
            }
            String signs = in.substring(0, numSigns);
            negateIt = countChar(signs, '-') % 2 == 1;
            in = in.substring(numSigns);
        }
        if (in.equals("NaN")) {
            x.array = new double[]{Double.NaN};
        } else if (in.equals("Infinity")) {
            x.array = new double[]{Double.POSITIVE_INFINITY};
        } else {
            parse : {
                while (!in.isEmpty()) {
                    if (!OMEGA_HEAD.matcher(in).find()) {
                        break;
                    }
                    if (in.charAt(0) == '(') {
                        in = in.substring(1);
                    }
                    double arrows;
                    int b;
                    if (in.charAt(2) == '^') {
                        int carets = 0;
                        while (2 + carets < in.length() && in.charAt(2 + carets) == '^') {
                            carets++;
                        }
                        arrows = carets;
                        b = carets + 2;
                    } else {
                        int a = in.indexOf('}');
                        arrows = Double.parseDouble(in.substring(3, a));
                        b = a + 1;
                    }
                    if (arrows >= maxArrow) {
                        x.array = new double[]{Double.POSITIVE_INFINITY};
                        break parse;
                    }
                    int arrowsInt = (int) arrows;
                    in = in.substring(b);
                    int c;
                    if (!in.isEmpty() && in.charAt(0) == ')') {
                        int a = in.indexOf(' ');
                        c = Integer.parseInt(in.substring(2, a));
                        in = in.substring(a + 1);
                    } else {
                        c = 1;
                    }
                    if (arrowsInt == 1) {
                        x.array = set(x.array, 1, get(x.array, 1) + c);
                    } else if (arrowsInt == 2) {
                        double a = get(x.array, 1);
                        double bv = get(x.array, 0);
                        if (bv >= 1e10) {
                            ++a;
                        }
                        if (bv >= 10) {
                            ++a;
                        }
                        x.array[0] = a;
                        x.array = set(x.array, 1, 0);
                        x.array = set(x.array, 2, get(x.array, 2) + c);
                    } else {
                        double a = get(x.array, arrowsInt - 1);
                        double bv = get(x.array, arrowsInt - 2);
                        if (bv >= 10) {
                            ++a;
                        }
                        for (int i = 1; i < arrowsInt; ++i) {
                            x.array = set(x.array, i, 0);
                        }
                        x.array[0] = a;
                        x.array = set(x.array, arrowsInt, get(x.array, arrowsInt) + c);
                    }
                }

                String[] a = in.split("[Ee]", -1);
                double[] b = new double[]{get(x.array, 0), 0};
                int c = 1;
                for (int i = a.length - 1; i >= 0; --i) {
                    // The things that are already there
                    if (b[0] < MAX_E && b[1] == 0) {
                        b[0] = Math.pow(10, c * b[0]);
                    } else if (c == -1) {
                        if (b[1] == 0) {
                            b[0] = Math.pow(10, c * b[0]);
                        } else if (b[1] == 1 && b[0] <= Math.log10(Double.MAX_VALUE)) {
                            b[0] = Math.pow(10, c * Math.pow(10, b[0]));
                        } else {
                            b[0] = 0;
                        }
                        b[1] = 0;
                    } else {
                        b[1]++;
                    }
                    // Multiplying coefficient
                    int decimalPointPos = a[i].indexOf('.');
                    int intPartLen = decimalPointPos == -1 ? a[i].length() : decimalPointPos;
                    if (b[1] == 0) {
                        if (intPartLen >= LONG_STRING_MIN_LENGTH) {
                            b[0] = Math.log10(b[0]) + log10LongString(a[i].substring(0, intPartLen));
                            b[1] = 1;
                        } else if (!a[i].isEmpty()) {
                            b[0] *= jsNumberParse(a[i]);
                        }
                    } else {
                        double d = intPartLen >= LONG_STRING_MIN_LENGTH
                                ? log10LongString(a[i].substring(0, intPartLen))
                                : !a[i].isEmpty() ? Math.log10(jsNumberParse(a[i])) : 0;
                        if (b[1] == 1) {
                            b[0] += d;
                        } else if (b[1] == 2 && b[0] < MAX_E + Math.log10(d)) {
                            b[0] += Math.log10(1 + Math.pow(10, Math.log10(d) - b[0]));
                        }
                    }
                    // Carrying
                    if (b[0] < MAX_E && b[1] != 0) {
                        b[0] = Math.pow(10, b[0]);
                        b[1]--;
                    } else if (b[0] > MAX_SAFE_INTEGER) {
                        b[0] = Math.log10(b[0]);
                        b[1]++;
                    }
                }
                x.array[0] = b[0];
                x.array = set(x.array, 1, get(x.array, 1) + b[1]);
            }
        }
        if (negateIt) {
            x.sign *= -1;
        }
        x.normalize();
        return x;
    }

    /** Parses Hyper-E notation, e.g. {@code "E100#2"}. */
    public static OmegaNum fromHyperE(String input) {
        if (input == null) {
            throw new IllegalArgumentException(INVALID_ARGUMENT + "Expected String");
        }
        OmegaNum x = new OmegaNum();
        x.array = new double[]{0};
        if (!IS_HYPER_E.matcher(input).matches()) {
            x.array = new double[]{Double.NaN};
            return x;
        }
        String in = input;
        boolean negateIt = false;
        if (in.charAt(0) == '-' || in.charAt(0) == '+') {
            int numSigns = 0;
            while (numSigns < in.length() && (in.charAt(numSigns) == '-' || in.charAt(numSigns) == '+')) {
                numSigns++;
            }
            String signs = in.substring(0, numSigns);
            // Faithful to OmegaNum.js, which uses === 0 here (unlike fromString).
            negateIt = countChar(signs, '-') % 2 == 0;
            in = in.substring(numSigns);
        }
        if (in.equals("NaN")) {
            x.array = new double[]{Double.NaN};
        } else if (in.equals("Infinity")) {
            x.array = new double[]{Double.POSITIVE_INFINITY};
        } else if (in.charAt(0) != 'E') {
            x.array[0] = Double.parseDouble(in);
        } else if (in.indexOf('#') == -1) {
            x.array[0] = Double.parseDouble(in.substring(1));
            x.array = set(x.array, 1, 1);
        } else {
            String[] arr = in.substring(1).split("#", -1);
            for (int i = 0; i < arr.length; ++i) {
                double t = Double.parseDouble(arr[i]);
                if (i >= 2) {
                    --t;
                }
                x.array = set(x.array, i, t);
            }
        }
        if (negateIt) {
            x.sign *= -1;
        }
        x.normalize();
        return x;
    }

    /** Creates a number from a magnitude array (positive sign). */
    public static OmegaNum fromArray(double[] input) {
        return fromArray(input, 1);
    }

    /** Creates a number from a magnitude array and a sign. */
    public static OmegaNum fromArray(double[] input, int inputSign) {
        if (input == null) {
            throw new IllegalArgumentException(INVALID_ARGUMENT + "Expected an Array [and Boolean]");
        }
        OmegaNum x = new OmegaNum();
        x.array = input.clone();
        x.sign = inputSign == 0 ? 1 : inputSign;
        x.normalize();
        return x;
    }

    /** Creates a number from a {@link List} of numbers. */
    public static OmegaNum fromArray(List<?> input) {
        if (input == null) {
            throw new IllegalArgumentException(INVALID_ARGUMENT + "Expected an Array [and Boolean]");
        }
        double[] arr = new double[input.size()];
        for (int i = 0; i < arr.length; i++) {
            Object o = input.get(i);
            if (!(o instanceof Number)) {
                throw new IllegalArgumentException(INVALID_ARGUMENT + "Expected numbers in array");
            }
            arr[i] = ((Number) o).doubleValue();
        }
        return fromArray(arr);
    }

    /**
     * Creates a number from a map/object with {@code array} and optional {@code sign}
     * properties, or from a {@link List}, {@link OmegaNum} or {@code null}.
     */
    public static OmegaNum fromObject(Object input) {
        if (!(input instanceof OmegaNum) && !(input instanceof Map)
                && !(input instanceof List) && input != null) {
            throw new IllegalArgumentException(INVALID_ARGUMENT + "Expected Object");
        }
        if (input == null) {
            return ZERO.clone();
        }
        if (input instanceof List) {
            return fromArray((List<?>) input);
        }
        if (input instanceof OmegaNum) {
            return new OmegaNum((OmegaNum) input);
        }
        Map<?, ?> map = (Map<?, ?>) input;
        Object arrayObj = map.get("array");
        if (!(arrayObj instanceof List) && !(arrayObj instanceof double[])) {
            throw new IllegalArgumentException(INVALID_ARGUMENT + "Expected that property 'array' exists");
        }
        Object signObj = map.get("sign");
        if (map.containsKey("sign") && !(signObj instanceof Number)) {
            throw new IllegalArgumentException(INVALID_ARGUMENT + "Expected that property 'sign' is Number");
        }
        OmegaNum x = new OmegaNum();
        x.array = arrayObj instanceof double[]
                ? ((double[]) arrayObj).clone()
                : listToArray((List<?>) arrayObj);
        double s = signObj == null ? 0 : ((Number) signObj).doubleValue();
        x.sign = s == 0 ? 1 : (s < 0 ? -1 : 1);
        x.normalize();
        return x;
    }

    /** Parses JSON produced by {@link #toJSON()} (or a plain {@code [array, sign]} object). */
    public static OmegaNum fromJSON(String input) {
        if (input == null) {
            throw new IllegalArgumentException(INVALID_ARGUMENT + "Expected String");
        }
        Object parsed = parseJson(input);
        return fromObject(parsed);
    }

    /** Accepts an already-parsed JSON value (map, list, string, number or null). */
    public static OmegaNum fromJSON(Object input) {
        if (input instanceof String) {
            return fromJSON((String) input);
        }
        return fromObject(input);
    }

    private static double[] listToArray(List<?> list) {
        double[] arr = new double[list.size()];
        for (int i = 0; i < arr.length; i++) {
            Object o = list.get(i);
            if (!(o instanceof Number)) {
                throw new IllegalArgumentException(INVALID_ARGUMENT + "Expected numbers in 'array'");
            }
            arr[i] = ((Number) o).doubleValue();
        }
        return arr;
    }

    // ------------------------------------------------------------------
    // Internal array helpers
    // ------------------------------------------------------------------

    /** Reads index {@code i}, returning 0 when out of range (like JS {@code undefined} in arithmetic). */
    public static double get(double[] arr, int i) {
        return arr != null && i >= 0 && i < arr.length ? arr[i] : 0;
    }

    /** Writes index {@code i}, growing the array if needed, and returns the (possibly new) array. */
    public static double[] set(double[] arr, int i, double value) {
        if (arr == null) {
            arr = new double[]{0};
        }
        if (i >= arr.length) {
            arr = Arrays.copyOf(arr, i + 1);
        }
        arr[i] = value;
        return arr;
    }

    private static int countChar(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) == c) {
                n++;
            }
        }
        return n;
    }

    // ------------------------------------------------------------------
    // Normalization
    // ------------------------------------------------------------------

    /**
     * Canonicalizes {@link #array} and {@link #sign} in place, exactly like
     * {@code normalize()} in OmegaNum.js.
     */
    public OmegaNum normalize() {
        double[] arr = this.array;
        if (arr == null || arr.length == 0) {
            arr = new double[]{0};
        }
        if (this.sign != 1 && this.sign != -1) {
            this.sign = this.sign < 0 ? -1 : 1;
        }
        for (int i = 0; i < arr.length; i++) {
            double e = arr[i];
            if (Double.isNaN(e)) {
                this.array = new double[]{Double.NaN};
                return this;
            }
            if (Double.isInfinite(e)) {
                this.array = new double[]{Double.POSITIVE_INFINITY};
                return this;
            }
            if (i != 0 && e != Math.floor(e)) {
                arr[i] = Math.floor(e);
            }
        }
        boolean b;
        do {
            b = false;
            int len = arr.length;
            while (len > 0 && arr[len - 1] == 0) {
                len--;
                b = true;
            }
            if (len != arr.length) {
                arr = Arrays.copyOf(arr, len);
            }
            if (arr.length > 0 && arr[0] > MAX_SAFE_INTEGER) {
                arr = set(arr, 1, get(arr, 1) + 1);
                arr[0] = Math.log10(arr[0]);
                b = true;
            }
            while (arr.length > 0 && arr[0] < MAX_E && get(arr, 1) != 0) {
                arr[0] = Math.pow(10, arr[0]);
                arr[1] = arr[1] - 1;
                b = true;
            }
            if (arr.length > 2 && get(arr, 1) == 0) {
                int i = 2;
                while (i < arr.length && arr[i] == 0) {
                    i++;
                }
                arr[i - 1] = Math.floor(arr[0]);
                arr[0] = Math.pow(10, arr[0] - Math.floor(arr[0]));
                arr[i] = arr[i] - 1;
                b = true;
            }
            int l = arr.length;
            for (int i = 1; i < l; ++i) {
                if (get(arr, i) > MAX_SAFE_INTEGER) {
                    arr = set(arr, i + 1, get(arr, i + 1) + 1);
                    arr[0] = arr[i] + 1;
                    for (int j = 1; j <= i; ++j) {
                        arr[j] = 0;
                    }
                    b = true;
                }
            }
        } while (b);
        if (arr.length == 0) {
            arr = new double[]{0};
        }
        this.array = arr;
        return this;
    }

    // ------------------------------------------------------------------
    // Basic helpers / predicates
    // ------------------------------------------------------------------

    @Override
    public OmegaNum clone() {
        return new OmegaNum(this);
    }

    public OmegaNum abs() {
        OmegaNum x = clone();
        x.sign = 1;
        return x;
    }

    public OmegaNum neg() {
        OmegaNum x = clone();
        x.sign = x.sign * -1;
        return x;
    }

    /** Three-way comparison. Returns {@link Double#NaN} when either operand is NaN. */
    public double cmp(OmegaNum other) {
        if (array.length == 1 && other.array.length == 1) {
            double a = sign * array[0];
            double b = other.sign * other.array[0];
            if (Double.isNaN(a) || Double.isNaN(b)) {
                return Double.NaN;
            }
            return a < b ? -1 : a > b ? 1 : 0;
        }
        if (Double.isNaN(get(array, 0)) || Double.isNaN(get(other.array, 0))) {
            return Double.NaN;
        }
        if (get(array, 0) == Double.POSITIVE_INFINITY
                && get(other.array, 0) != Double.POSITIVE_INFINITY) {
            return sign;
        }
        if (get(array, 0) != Double.POSITIVE_INFINITY
                && get(other.array, 0) == Double.POSITIVE_INFINITY) {
            return -other.sign;
        }
        if (array.length == 1 && array[0] == 0
                && other.array.length == 1 && other.array[0] == 0) {
            return 0;
        }
        if (sign != other.sign) {
            return sign;
        }
        double m = sign;
        double r = 0;
        if (array.length > other.array.length) {
            r = 1;
        } else if (array.length < other.array.length) {
            r = -1;
        } else {
            for (int i = array.length - 1; i >= 0; --i) {
                if (array[i] > other.array[i]) {
                    r = 1;
                    break;
                } else if (array[i] < other.array[i]) {
                    r = -1;
                    break;
                }
            }
        }
        return r * m;
    }

    public double cmp(double other) {
        return cmp(new OmegaNum(other));
    }

    public double cmp(String other) {
        return cmp(new OmegaNum(other));
    }

    @Override
    public int compareTo(OmegaNum other) {
        double c = cmp(other);
        return c > 0 ? 1 : c < 0 ? -1 : 0;
    }

    public boolean gt(OmegaNum other) {
        return cmp(other) > 0;
    }

    public boolean gt(double other) {
        return gt(new OmegaNum(other));
    }

    public boolean gt(String other) {
        return gt(new OmegaNum(other));
    }

    public boolean gte(OmegaNum other) {
        return cmp(other) >= 0;
    }

    public boolean gte(double other) {
        return gte(new OmegaNum(other));
    }

    public boolean lt(OmegaNum other) {
        return cmp(other) < 0;
    }

    public boolean lt(double other) {
        return lt(new OmegaNum(other));
    }

    public boolean lt(String other) {
        return lt(new OmegaNum(other));
    }

    public boolean lte(OmegaNum other) {
        return cmp(other) <= 0;
    }

    public boolean lte(double other) {
        return lte(new OmegaNum(other));
    }

    public boolean eq(OmegaNum other) {
        return cmp(other) == 0;
    }

    public boolean eq(double other) {
        return eq(new OmegaNum(other));
    }

    public boolean eq(String other) {
        return eq(new OmegaNum(other));
    }

    public boolean neq(OmegaNum other) {
        return cmp(other) != 0;
    }

    public boolean neq(double other) {
        return neq(new OmegaNum(other));
    }

    public OmegaNum min(OmegaNum other) {
        return lt(other) ? clone() : new OmegaNum(other);
    }

    public OmegaNum min(double other) {
        return min(new OmegaNum(other));
    }

    public OmegaNum max(OmegaNum other) {
        return gt(other) ? clone() : new OmegaNum(other);
    }

    public OmegaNum max(double other) {
        return max(new OmegaNum(other));
    }

    // ---- tolerance comparisons (ported from break_eternity.js via OmegaNum.js) ----

    public boolean eqTolerance(OmegaNum other, double tolerance) {
        if (isNaN() || other.isNaN() || isFinite() != other.isFinite()) {
            return false;
        }
        if (sign != other.sign) {
            return false;
        }
        if (Math.abs(array.length - other.array.length) > 1) {
            return false;
        }
        double a = 0;
        double b = 0;
        for (int i = Math.max(array.length, other.array.length) - 1; i >= 0; --i) {
            double e = get(array, i);
            double f = get(other.array, i);
            if (i == 0) {
                a = e;
                b = f;
                break;
            }
            if (Math.abs(e - f) > 1) {
                return false;
            }
            if (e != f) {
                OmegaNum x;
                OmegaNum y;
                if (e > f) {
                    x = this;
                    y = other;
                } else {
                    x = other;
                    y = this;
                }
                for (int j = i; --j > 1; ) {
                    if (get(x.array, j) > 0) {
                        return false;
                    }
                }
                if (i > 1 && get(x.array, 1) > 1) {
                    return false;
                }
                a = x.array[0];
                if (i == 1) {
                    b = Math.log10(get(y.array, 0));
                } else if (i == 2 && get(y.array, 0) >= 1e10) {
                    b = Math.log10(get(y.array, 1) + 2);
                } else if (get(y.array, i - 2) >= 10) {
                    b = Math.log10(get(y.array, i - 1) + 1);
                } else {
                    b = Math.log10(get(y.array, i - 1));
                }
                break;
            }
        }
        return Math.abs(a - b) <= tolerance * Math.max(Math.abs(a), Math.abs(b));
    }

    public boolean eqTolerance(OmegaNum other) {
        return eqTolerance(other, 1e-7);
    }

    public boolean neqTolerance(OmegaNum other, double tolerance) {
        return !eqTolerance(other, tolerance);
    }

    public boolean neqTolerance(OmegaNum other) {
        return !eqTolerance(other, 1e-7);
    }

    public boolean gtTolerance(OmegaNum other, double tolerance) {
        return !eqTolerance(other, tolerance) && gt(other);
    }

    public boolean gteTolerance(OmegaNum other, double tolerance) {
        return eqTolerance(other, tolerance) || gt(other);
    }

    public boolean ltTolerance(OmegaNum other, double tolerance) {
        return !eqTolerance(other, tolerance) && lt(other);
    }

    public boolean lteTolerance(OmegaNum other, double tolerance) {
        return eqTolerance(other, tolerance) || lt(other);
    }

    public boolean isPositive() {
        return gt(ZERO);
    }

    public boolean isNegative() {
        return lt(ZERO);
    }

    public boolean isNaN() {
        return Double.isNaN(get(array, 0));
    }

    public boolean isFinite() {
        return Double.isFinite(get(array, 0));
    }

    public boolean isInfinite() {
        return get(array, 0) == Double.POSITIVE_INFINITY;
    }

    public boolean isInteger() {
        if (sign == -1) {
            return abs().isInteger();
        }
        if (gt(MAX_SAFE_INTEGER_NUM)) {
            return true;
        }
        double n = toNumber();
        return !Double.isNaN(n) && !Double.isInfinite(n) && n == Math.floor(n);
    }

    public OmegaNum floor() {
        if (isInteger()) {
            return clone();
        }
        return new OmegaNum(Math.floor(this.toNumber()));
    }

    public OmegaNum ceil() {
        if (isInteger()) {
            return clone();
        }
        return new OmegaNum(Math.ceil(this.toNumber()));
    }

    public OmegaNum round() {
        if (isInteger()) {
            return clone();
        }
        return new OmegaNum(Math.round(this.toNumber()));
    }

    // ------------------------------------------------------------------
    // Arithmetic
    // ------------------------------------------------------------------

    public OmegaNum add(OmegaNum other) {
        OmegaNum x = this.clone();
        if (x.sign == -1) {
            return x.neg().add(other.neg()).neg();
        }
        if (other.sign == -1) {
            return x.sub(other.neg());
        }
        if (x.eq(ZERO)) {
            return new OmegaNum(other);
        }
        if (other.eq(ZERO)) {
            return x;
        }
        if (x.isNaN() || other.isNaN()
                || x.isInfinite() && other.isInfinite() && x.eq(other.neg())) {
            return NaN.clone();
        }
        if (x.isInfinite()) {
            return x;
        }
        if (other.isInfinite()) {
            return new OmegaNum(other);
        }
        OmegaNum p = x.lt(other) ? x : other;
        OmegaNum q = x.max(other);
        OmegaNum t;
        if (q.gt(E_MAX_SAFE_INTEGER) || q.div(p).gt(MAX_SAFE_INTEGER_NUM)) {
            t = q;
        } else if (get(q.array, 1) == 0) {
            t = new OmegaNum(x.toNumber() + other.toNumber());
        } else if (get(q.array, 1) == 1) {
            double a = get(p.array, 1) != 0 ? p.array[0] : Math.log10(p.array[0]);
            t = new OmegaNum(new double[]{a + Math.log10(Math.pow(10, q.array[0] - a) + 1), 1});
        } else {
            t = q;
        }
        return t;
    }

    public OmegaNum add(double other) {
        return add(new OmegaNum(other));
    }

    public OmegaNum add(String other) {
        return add(new OmegaNum(other));
    }

    public OmegaNum sub(OmegaNum other) {
        OmegaNum x = this.clone();
        if (x.sign == -1) {
            return x.neg().sub(other.neg()).neg();
        }
        if (other.sign == -1) {
            return x.add(other.neg());
        }
        if (x.eq(other)) {
            return ZERO.clone();
        }
        if (other.eq(ZERO)) {
            return x;
        }
        if (x.isNaN() || other.isNaN() || x.isInfinite() && other.isInfinite()) {
            return NaN.clone();
        }
        if (x.isInfinite()) {
            return x;
        }
        if (other.isInfinite()) {
            return other.neg();
        }
        OmegaNum p = x.lt(other) ? x : other;
        OmegaNum q = x.max(other);
        boolean n = other.gt(x);
        OmegaNum t;
        if (q.gt(E_MAX_SAFE_INTEGER) || q.div(p).gt(MAX_SAFE_INTEGER_NUM)) {
            t = q;
            t = n ? t.neg() : t;
        } else if (get(q.array, 1) == 0) {
            t = new OmegaNum(x.toNumber() - other.toNumber());
        } else if (get(q.array, 1) == 1) {
            double a = get(p.array, 1) != 0 ? p.array[0] : Math.log10(p.array[0]);
            t = new OmegaNum(new double[]{a + Math.log10(Math.pow(10, q.array[0] - a) - 1), 1});
            t = n ? t.neg() : t;
        } else {
            t = q;
        }
        return t;
    }

    public OmegaNum sub(double other) {
        return sub(new OmegaNum(other));
    }

    public OmegaNum sub(String other) {
        return sub(new OmegaNum(other));
    }

    public OmegaNum mul(OmegaNum other) {
        OmegaNum x = this.clone();
        if (x.sign * other.sign == -1) {
            return x.abs().mul(other.abs()).neg();
        }
        if (x.sign == -1) {
            return x.abs().mul(other.abs());
        }
        if (x.isNaN() || other.isNaN()
                || x.eq(ZERO) && other.isInfinite()
                || x.isInfinite() && other.abs().eq(ZERO)) {
            return NaN.clone();
        }
        if (other.eq(ZERO)) {
            return ZERO.clone();
        }
        if (other.eq(ONE)) {
            return x.clone();
        }
        if (x.isInfinite()) {
            return x;
        }
        if (other.isInfinite()) {
            return new OmegaNum(other);
        }
        if (x.max(other).gt(EE_MAX_SAFE_INTEGER)) {
            return x.max(other);
        }
        double n = x.toNumber() * other.toNumber();
        if (n <= MAX_SAFE_INTEGER) {
            return new OmegaNum(n);
        }
        return pow(10, x.log10().add(other.log10()));
    }

    public OmegaNum mul(double other) {
        return mul(new OmegaNum(other));
    }

    public OmegaNum mul(String other) {
        return mul(new OmegaNum(other));
    }

    public OmegaNum div(OmegaNum other) {
        OmegaNum x = this.clone();
        if (x.sign * other.sign == -1) {
            return x.abs().div(other.abs()).neg();
        }
        if (x.sign == -1) {
            return x.abs().div(other.abs());
        }
        if (x.isNaN() || other.isNaN()
                || x.isInfinite() && other.isInfinite()
                || x.eq(ZERO) && other.eq(ZERO)) {
            return NaN.clone();
        }
        if (other.eq(ZERO)) {
            return POSITIVE_INFINITY.clone();
        }
        if (other.eq(ONE)) {
            return x.clone();
        }
        if (x.eq(other)) {
            return ONE.clone();
        }
        if (x.isInfinite()) {
            return x;
        }
        if (other.isInfinite()) {
            return ZERO.clone();
        }
        if (x.max(other).gt(EE_MAX_SAFE_INTEGER)) {
            return x.gt(other) ? x.clone() : ZERO.clone();
        }
        double n = x.toNumber() / other.toNumber();
        if (n <= MAX_SAFE_INTEGER) {
            return new OmegaNum(n);
        }
        OmegaNum pw = pow(10, x.log10().sub(other.log10()));
        OmegaNum fp = pw.floor();
        if (pw.sub(fp).lt(new OmegaNum(1e-9))) {
            return fp;
        }
        return pw;
    }

    public OmegaNum div(double other) {
        return div(new OmegaNum(other));
    }

    public OmegaNum div(String other) {
        return div(new OmegaNum(other));
    }

    public OmegaNum rec() {
        if (isNaN() || eq(ZERO)) {
            return NaN.clone();
        }
        if (abs().gt(REC_LIMIT)) {
            return ZERO.clone();
        }
        // Faithful to JS: `1/this` stringifies via valueOf()->toString(), then parses.
        double n;
        try {
            n = Double.parseDouble(toString());
        } catch (NumberFormatException e) {
            n = Double.NaN;
        }
        return new OmegaNum(1 / n);
    }

    public OmegaNum mod(OmegaNum other) {
        if (other.eq(ZERO)) {
            return ZERO.clone();
        }
        if (sign * other.sign == -1) {
            return abs().mod(other.abs()).neg();
        }
        if (sign == -1) {
            return abs().mod(other.abs());
        }
        return sub(div(other).floor().mul(other));
    }

    public OmegaNum mod(double other) {
        return mod(new OmegaNum(other));
    }

    public OmegaNum pow(OmegaNum other) {
        OmegaNum o = new OmegaNum(other);
        if (o.eq(ZERO)) {
            return ONE.clone();
        }
        if (o.eq(ONE)) {
            return clone();
        }
        if (o.lt(ZERO)) {
            return pow(o.neg()).rec();
        }
        if (lt(ZERO) && o.isInteger()) {
            if (o.mod(2).lt(ONE)) {
                return abs().pow(o);
            }
            return abs().pow(o).neg();
        }
        if (lt(ZERO)) {
            return NaN.clone();
        }
        if (eq(ONE)) {
            return ONE.clone();
        }
        if (eq(ZERO)) {
            return ZERO.clone();
        }
        if (max(o).gt(TETRATED_MAX_SAFE_INTEGER)) {
            return max(o);
        }
        if (eq(TEN)) {
            if (o.gt(ZERO)) {
                o.array = set(o.array, 1, get(o.array, 1) + 1);
                o.normalize();
                return o;
            }
            return new OmegaNum(Math.pow(10, o.toNumber()));
        }
        if (o.lt(ONE)) {
            return root(o.rec());
        }
        double n = Math.pow(this.toNumber(), o.toNumber());
        if (n <= MAX_SAFE_INTEGER) {
            return new OmegaNum(n);
        }
        return pow(10, this.log10().mul(o));
    }

    public OmegaNum pow(double other) {
        return pow(new OmegaNum(other));
    }

    public OmegaNum exp() {
        return new OmegaNum(Math.E).pow(this);
    }

    public OmegaNum sqrt() {
        return root(2);
    }

    public OmegaNum cbrt() {
        return root(3);
    }

    public OmegaNum root(OmegaNum other) {
        OmegaNum o = new OmegaNum(other);
        if (o.eq(ONE)) {
            return clone();
        }
        if (o.lt(ZERO)) {
            return root(o.neg()).rec();
        }
        if (o.lt(ONE)) {
            return pow(o.rec());
        }
        if (lt(ZERO) && o.isInteger() && o.mod(2).eq(ONE)) {
            return neg().root(o).neg();
        }
        if (lt(ZERO)) {
            return NaN.clone();
        }
        if (eq(ONE)) {
            return ONE.clone();
        }
        if (eq(ZERO)) {
            return ZERO.clone();
        }
        if (max(o).gt(TETRATED_MAX_SAFE_INTEGER)) {
            return gt(o) ? clone() : ZERO.clone();
        }
        return pow(10, this.log10().div(o));
    }

    public OmegaNum root(double other) {
        return root(new OmegaNum(other));
    }

    public OmegaNum log10() {
        OmegaNum x = this.clone();
        if (x.lt(ZERO)) {
            return NaN.clone();
        }
        if (x.eq(ZERO)) {
            return NEGATIVE_INFINITY.clone();
        }
        if (x.lte(MAX_SAFE_INTEGER_NUM)) {
            return new OmegaNum(Math.log10(x.toNumber()));
        }
        if (!x.isFinite()) {
            return x;
        }
        if (x.gt(TETRATED_MAX_SAFE_INTEGER)) {
            return x;
        }
        x.array = set(x.array, 1, get(x.array, 1) - 1);
        return x.normalize();
    }

    public OmegaNum logBase(OmegaNum base) {
        if (base == null) {
            base = new OmegaNum(Math.E);
        }
        return this.log10().div(base.log10());
    }

    public OmegaNum logBase(double base) {
        return logBase(new OmegaNum(base));
    }

    public OmegaNum ln() {
        return logBase(new OmegaNum(Math.E));
    }

    // ------------------------------------------------------------------
    // Advanced functions (part 2 of the OmegaNum.js port)
    // ------------------------------------------------------------------

    /** Functional interface for operations returned by arrow()/arrowBaseInverse()/arrowHeightInverse(). */
    @FunctionalInterface
    public interface UnaryOperation {
        OmegaNum apply(OmegaNum x);
    }

    /** Functional interface for operations returned by arrow(). */
    @FunctionalInterface
    public interface ArrowOperation {
        OmegaNum apply(OmegaNum other, OmegaNum payload);

        default OmegaNum apply(OmegaNum other) {
            return apply(other, ONE);
        }
    }

    /** Functional interface for the function returned by hyper(). */
    @FunctionalInterface
    public interface HyperOperation {
        OmegaNum apply(OmegaNum x, OmegaNum y, OmegaNum payload);

        default OmegaNum apply(OmegaNum x, OmegaNum y) {
            return apply(x, y, ONE);
        }
    }

    private static double trunc(double v) {
        return v < 0 ? Math.ceil(v) : Math.floor(v);
    }

    // ---- gamma ----

    private static double fGamma(double n) {
        if (!Double.isFinite(n)) {
            return n;
        }
        if (n < -50) {
            if (n == trunc(n)) {
                return Double.NEGATIVE_INFINITY;
            }
            return 0;
        }
        double scal1 = 1;
        while (n < 10) {
            scal1 = scal1 * n;
            ++n;
        }
        n -= 1;
        double l = 0.9189385332046727; // 0.5*StrictMath.log(2*Math.PI)
        l += (n + 0.5) * StrictMath.log(n);
        l -= n;
        double n2 = n * n;
        double np = n;
        l += 1 / (12 * np);
        np *= n2;
        l -= 1 / (360 * np);
        np *= n2;
        l += 1 / (1260 * np);
        np *= n2;
        l -= 1 / (1680 * np);
        np *= n2;
        l += 1 / (1188 * np);
        np *= n2;
        l -= 691 / (360360 * np);
        np *= n2;
        l += 7 / (1092 * np);
        np *= n2;
        l -= 3617 / (122400 * np);
        return StrictMath.exp(l) / scal1;
    }

    public OmegaNum gamma() {
        OmegaNum x = this.clone();
        if (x.gt(TETRATED_MAX_SAFE_INTEGER)) {
            return x;
        }
        if (x.gt(E_MAX_SAFE_INTEGER)) {
            return exp(x);
        }
        if (x.gt(MAX_SAFE_INTEGER_NUM)) {
            return exp(mul(x, ln(x).sub(1)));
        }
        double n = get(x.array, 0);
        if (n > 1) {
            if (n < 24) {
                return new OmegaNum(fGamma(x.sign * n));
            }
            double t = n - 1;
            double l = 0.9189385332046727;
            l += ((t + 0.5) * StrictMath.log(t));
            l -= t;
            double n2 = t * t;
            double np = t;
            double lm = 12 * np;
            double adj = 1 / lm;
            double l2 = l + adj;
            if (l2 == l) {
                return new OmegaNum(Math.E).pow(l);
            }
            l = l2;
            np *= n2;
            lm = 360 * np;
            adj = 1 / lm;
            l2 = l - adj;
            if (l2 == l) {
                return new OmegaNum(Math.E).pow(l);
            }
            l = l2;
            np *= n2;
            lm = 1260 * np;
            double lt = 1 / lm;
            l += lt;
            np *= n2;
            lm = 1680 * np;
            lt = 1 / lm;
            l -= lt;
            return new OmegaNum(Math.E).pow(l);
        }
        return this.rec();
    }

    // ---- factorial ----

    private static final double[] FACTORIALS = buildFactorials();

    private static double[] buildFactorials() {
        double[] f = new double[171];
        f[0] = 1;
        for (int i = 1; i <= 170; i++) {
            f[i] = f[i - 1] * i;
        }
        return f;
    }

    public OmegaNum factorial() {
        OmegaNum x = this.clone();
        if (x.lt(ZERO) || !x.isInteger()) {
            return x.add(1).gamma();
        }
        if (x.lte(new OmegaNum(170))) {
            return new OmegaNum(FACTORIALS[(int) x.toNumber()]);
        }
        double errorFixer = 1;
        double e = x.toNumber();
        if (e < 500) {
            e += 163879.0 / 209018880 * Math.pow(e, 5);
        }
        if (e < 1000) {
            e += -571.0 / 2488320 * Math.pow(e, 4);
        }
        if (e < 50000) {
            e += -139.0 / 51840 * Math.pow(e, 3);
        }
        if (e < 1e7) {
            e += 1.0 / 288 * Math.pow(e, 2);
        }
        if (e < 1e20) {
            e += 1.0 / 12 * e;
        }
        return x.div(E).pow(x).mul(x.mul(PI).mul(2).sqrt()).mul(errorFixer);
    }

    // ---- Lambert W ----

    private static final double OMEGA = 0.56714329040978387299997; // W(1,0)

    private static double fLambertw(double z, double tol, boolean principal) {
        if (!Double.isFinite(z)) {
            return z;
        }
        double w;
        if (principal) {
            if (z == 0) {
                return z;
            }
            if (z == 1) {
                return OMEGA;
            }
            if (z < 10) {
                w = 0;
            } else {
                w = StrictMath.log(z) - StrictMath.log(StrictMath.log(z));
            }
        } else {
            if (z == 0) {
                return Double.NEGATIVE_INFINITY;
            }
            if (z <= -0.1) {
                w = -2;
            } else {
                w = StrictMath.log(-z) - StrictMath.log(-StrictMath.log(-z));
            }
        }
        for (int i = 0; i < 100; ++i) {
            double wn = (z * StrictMath.exp(-w) + w * w) / (w + 1);
            if (Math.abs(wn - w) < tol * Math.abs(wn)) {
                return wn;
            }
            w = wn;
        }
        throw new ArithmeticException("Iteration failed to converge: " + z);
    }

    private static OmegaNum dLambertw(OmegaNum zIn, double tol, boolean principal) {
        OmegaNum z = new OmegaNum(zIn);
        if (!z.isFinite()) {
            return z;
        }
        OmegaNum w;
        if (principal) {
            if (z.eq(ZERO)) {
                return z;
            }
            if (z.eq(ONE)) {
                return new OmegaNum(OMEGA);
            }
            w = ln(z);
        } else {
            if (z.eq(ZERO)) {
                return NEGATIVE_INFINITY.clone();
            }
            w = ln(z.neg());
        }
        for (int i = 0; i < 100; ++i) {
            OmegaNum ew = w.neg().exp();
            OmegaNum wewz = w.sub(z.mul(ew));
            OmegaNum dd = w.add(ONE).sub(w.add(2).mul(wewz).div(mul(new OmegaNum(2), w).add(2)));
            if (dd.eq(ZERO)) {
                return w;
            }
            OmegaNum wn = w.sub(wewz.div(dd));
            if (abs(wn.sub(w)).lt(abs(wn).mul(tol))) {
                return wn;
            }
            w = wn;
        }
        throw new ArithmeticException("Iteration failed to converge: " + z);
    }

    public OmegaNum lambertw(boolean principal) {
        OmegaNum x = this.clone();
        if (x.isNaN()) {
            return x;
        }
        if (x.lt(-0.3678794411710499)) {
            return NaN.clone();
        }
        if (principal) {
            if (x.gt(TETRATED_MAX_SAFE_INTEGER)) {
                return x;
            }
            if (x.gt(EE_MAX_SAFE_INTEGER)) {
                x.array = set(x.array, 1, get(x.array, 1) - 1);
                return x;
            }
            if (x.gt(MAX_SAFE_INTEGER_NUM)) {
                return dLambertw(x, 1e-10, true);
            }
            return new OmegaNum(fLambertw(x.sign * x.array[0], 1e-10, true));
        } else {
            if (x.isPositive()) {
                return NaN.clone();
            }
            if (x.abs().gt(EE_MAX_SAFE_INTEGER)) {
                return x.neg().rec().lambertw().neg();
            }
            if (x.abs().gt(MAX_SAFE_INTEGER_NUM)) {
                return dLambertw(x, 1e-10, false);
            }
            return new OmegaNum(fLambertw(x.sign * x.array[0], 1e-10, false));
        }
    }

    public OmegaNum lambertw() {
        return lambertw(true);
    }

    // ---- tetration ----

    public OmegaNum tetr(OmegaNum otherIn, OmegaNum payloadIn) {
        OmegaNum t = this.clone();
        OmegaNum other = otherIn == null ? ZERO.clone() : new OmegaNum(otherIn);
        OmegaNum payload = payloadIn == null ? ONE.clone() : new OmegaNum(payloadIn);
        if (t.isNaN() || other.isNaN() || payload.isNaN()) {
            return NaN.clone();
        }
        if (payload.neq(ONE)) {
            other = other.add(payload.slog(t));
        }
        OmegaNum negln;
        if (other.isInfinite() && other.sign > 0) {
            if (t.gte(new OmegaNum(E_1_OVER_E))) {
                return POSITIVE_INFINITY.clone();
            }
            // Formula for infinite height power tower.
            negln = t.ln().neg();
            return negln.lambertw().div(negln);
        }
        if (other.lte(-2)) {
            return NaN.clone();
        }
        if (t.eq(ZERO)) {
            if (other.eq(ZERO)) {
                return NaN.clone();
            }
            if (other.mod(2).eq(ZERO)) {
                return ZERO.clone();
            }
            return ONE.clone();
        }
        if (t.eq(ONE)) {
            if (other.eq(ONE.neg())) {
                return NaN.clone();
            }
            return ONE.clone();
        }
        if (other.eq(ONE.neg())) {
            return ZERO.clone();
        }
        if (other.eq(ZERO)) {
            return ONE.clone();
        }
        if (other.eq(ONE)) {
            return t;
        }
        if (other.eq(new OmegaNum(2))) {
            return t.pow(t);
        }
        if (t.eq(new OmegaNum(2))) {
            if (other.eq(new OmegaNum(3))) {
                return new OmegaNum(16);
            }
            if (other.eq(new OmegaNum(4))) {
                return new OmegaNum(65536);
            }
        }
        OmegaNum m = t.max(other);
        if (m.gt("10^^^" + (long) MAX_SAFE_INTEGER)) {
            return m;
        }
        if (m.gt(TETRATED_MAX_SAFE_INTEGER) || other.gt(MAX_SAFE_INTEGER_NUM)) {
            if (this.lt(E_1_OVER_E)) {
                negln = t.ln().neg();
                return negln.lambertw().div(negln);
            }
            OmegaNum j = t.slog(TEN).add(other);
            j.array = set(j.array, 2, get(j.array, 2) + 1);
            j.normalize();
            return j;
        }
        double y = other.toNumber();
        double f = Math.floor(y);
        OmegaNum r = t.pow(y - f);
        OmegaNum l = NaN;
        int i = 0;
        OmegaNum limit = E_MAX_SAFE_INTEGER;
        for (; f != 0 && r.lt(limit) && i < 100; ++i) {
            tick();
            if (f > 0) {
                r = t.pow(r);
                if (l.eq(r)) {
                    f = 0;
                    break;
                }
                l = r;
                --f;
            } else {
                r = r.logBase(t);
                if (l.eq(r)) {
                    f = 0;
                    break;
                }
                l = r;
                ++f;
            }
        }
        if (i == 100 || this.lt(E_1_OVER_E)) {
            f = 0;
        }
        double s = get(r.array, 1) + f;
        r.array = set(r.array, 1, s != 0 ? s : f);
        r.normalize();
        return r;
    }

    public OmegaNum tetr(OmegaNum other) {
        return tetr(other, ONE);
    }

    public OmegaNum tetr(double other) {
        return tetr(new OmegaNum(other), ONE);
    }

    public OmegaNum iteratedexp(OmegaNum other, OmegaNum payload) {
        return tetr(other, payload);
    }

    public OmegaNum iteratedlog(OmegaNum baseIn, OmegaNum otherIn) {
        OmegaNum base = baseIn == null ? TEN : baseIn;
        OmegaNum other = otherIn == null ? ONE.clone() : otherIn;
        OmegaNum t = this.clone();
        if (other.eq(ZERO)) {
            return t;
        }
        if (other.eq(ONE)) {
            return t.logBase(base);
        }
        return base.tetr(t.slog(base).sub(other));
    }

    public OmegaNum iteratedlog(OmegaNum base) {
        return iteratedlog(base, ONE);
    }

    public OmegaNum layeradd(OmegaNum otherIn, OmegaNum baseIn) {
        OmegaNum base = baseIn == null ? TEN : baseIn;
        OmegaNum other = otherIn == null ? ONE.clone() : otherIn;
        OmegaNum t = this.clone();
        return base.tetr(t.slog(base).add(other));
    }

    public OmegaNum layeradd(OmegaNum other) {
        return layeradd(other, TEN);
    }

    public OmegaNum layeradd10(OmegaNum other) {
        return layeradd(other);
    }

    // ---- super square root ----

    public OmegaNum ssqrt() {
        OmegaNum x = this.clone();
        if (x.lt(E_NEG_1_OVER_E)) {
            return NaN.clone();
        }
        if (!x.isFinite()) {
            return x;
        }
        if (x.gt(TETRATED_MAX_SAFE_INTEGER)) {
            return x;
        }
        if (x.gt(EE_MAX_SAFE_INTEGER)) {
            x.array = set(x.array, 1, get(x.array, 1) - 1);
            return x;
        }
        OmegaNum l = x.ln();
        return l.div(l.lambertw());
    }

    // ---- super logarithm ----

    public OmegaNum slog(OmegaNum baseIn) {
        OmegaNum base = baseIn == null ? TEN : new OmegaNum(baseIn);
        OmegaNum x = this.clone();
        if (x.isNaN() || base.isNaN() || x.isInfinite() && base.isInfinite()) {
            return NaN.clone();
        }
        if (x.isInfinite()) {
            return x;
        }
        if (base.isInfinite()) {
            return ZERO.clone();
        }
        if (x.eq(ZERO)) {
            return ONE.neg();
        }
        if (x.eq(ONE)) {
            return ZERO.clone();
        }
        if (x.eq(base)) {
            return ONE.clone();
        }
        if (base.lt(E_1_OVER_E)) {
            OmegaNum a = base.tetr(POSITIVE_INFINITY);
            if (x.eq(a)) {
                return POSITIVE_INFINITY.clone();
            }
            if (x.gt(a)) {
                return NaN.clone();
            }
        }
        if (x.max(base).gt("10^^^" + (long) MAX_SAFE_INTEGER)) {
            if (x.gt(base)) {
                return x;
            }
            return ZERO.clone();
        }
        if (x.max(base).gt(TETRATED_MAX_SAFE_INTEGER)) {
            if (x.gt(base)) {
                x.array = set(x.array, 2, get(x.array, 2) - 1);
                x.normalize();
                return x.sub(get(x.array, 1));
            }
            return ZERO.clone();
        }
        if (x.lt(ZERO)) {
            // Inversion of x^^y=log_x(2+y) for -2<y<=-1
            return base.pow(x).sub(2);
        }
        double r = 0;
        double t = get(x.array, 1) - get(base.array, 1);
        if (t > 3) {
            double l = t - 3;
            r += l;
            x.array = set(x.array, 1, get(x.array, 1) - l);
        }
        for (int i = 0; i < 100; ++i) {
            if (x.lte(ONE)) {
                return new OmegaNum(r + x.toNumber() - 1);
            }
            ++r;
            x = logBase(x, base);
        }
        return NaN.clone(); // Failed to converge
    }

    public OmegaNum slog() {
        return slog(TEN);
    }

    public OmegaNum slog(double base) {
        return slog(new OmegaNum(base));
    }

    // ---- convenience overloads for String/double operands ----

    public OmegaNum max(String other) {
        return max(new OmegaNum(other));
    }

    public OmegaNum min(String other) {
        return min(new OmegaNum(other));
    }

    public OmegaNum tetr(String other) {
        return tetr(new OmegaNum(other));
    }

    public OmegaNum mod(String other) {
        return mod(new OmegaNum(other));
    }

    public OmegaNum pow(String other) {
        return pow(new OmegaNum(other));
    }

    public OmegaNum root(String other) {
        return root(new OmegaNum(other));
    }

    public OmegaNum logBase(String base) {
        return logBase(new OmegaNum(base));
    }

    public OmegaNum choose(double k) {
        return choose(new OmegaNum(k));
    }

    public OmegaNum choose(String k) {
        return choose(new OmegaNum(k));
    }

    public ArrowOperation arrow(double arrows) {
        return arrow(new OmegaNum(arrows));
    }

    public ArrowOperation arrow(String arrows) {
        return arrow(new OmegaNum(arrows));
    }

    public boolean gte(String other) {
        return gte(new OmegaNum(other));
    }

    public boolean lte(String other) {
        return lte(new OmegaNum(other));
    }

    public boolean neq(String other) {
        return neq(new OmegaNum(other));
    }

    // ---- pentation ----

    public OmegaNum pent(OmegaNum other) {
        return arrow(new OmegaNum(3)).apply(other);
    }

    public OmegaNum linearPentaRoot(OmegaNum degree) {
        return arrowBaseInverse(new OmegaNum(3)).apply(degree);
    }

    public OmegaNum pentaLog(OmegaNum other) {
        return arrowHeightInverse(new OmegaNum(3)).apply(other);
    }

    // ---- arrow family (hyper-operations) ----

    public ArrowOperation arrow(OmegaNum arrowsIn) {
        final OmegaNum t = this.clone();
        final OmegaNum arrows = new OmegaNum(arrowsIn);
        if (!arrows.isInteger() || arrows.lt(ZERO)) {
            return (other, payload) -> NaN.clone();
        }
        if (arrows.eq(ZERO)) {
            return (other, payload) -> t.mul(other);
        }
        if (arrows.eq(ONE)) {
            return (other, payload) -> t.pow(other);
        }
        if (arrows.eq(new OmegaNum(2))) {
            return (other, payload) -> t.tetr(other, payload);
        }
        return (otherIn, payloadIn) -> {
            tick();
            OmegaNum other = new OmegaNum(otherIn);
            OmegaNum payload = payloadIn == null ? ONE.clone() : new OmegaNum(payloadIn);
            if (t.isNaN() || other.isNaN() || payload.isNaN()) {
                return NaN.clone();
            }
            if (payload.neq(ONE)) {
                other = other.add(payload.arrowHeightInverse(arrows).apply(t));
            }
            if (t.eq(ZERO)) {
                if (other.eq(ONE)) {
                    return ZERO.clone();
                }
                return NaN.clone();
            }
            if (t.eq(ONE)) {
                return ONE.clone();
            }
            if (other.eq(ZERO)) {
                return ONE.clone();
            }
            if (other.eq(ONE)) {
                return t;
            }
            if (arrows.gte(new OmegaNum(maxArrow))) {
                return POSITIVE_INFINITY.clone();
            }
            double arrowsNum = arrows.toNumber();
            int an = (int) arrowsNum;
            if (other.eq(new OmegaNum(2))) {
                return t.arrow(arrows.sub(ONE)).apply(t);
            }
            if (t.max(other).gt("10{" + (an + 1) + "}" + (long) MAX_SAFE_INTEGER)) {
                return t.max(other);
            }
            OmegaNum r;
            if (t.gt("10{" + an + "}" + (long) MAX_SAFE_INTEGER) || other.gt(MAX_SAFE_INTEGER_NUM)) {
                if (t.gt("10{" + an + "}" + (long) MAX_SAFE_INTEGER)) {
                    r = t.clone();
                    r.array = set(r.array, an, get(r.array, an) - 1);
                    r.normalize();
                } else if (t.gt("10{" + (an - 1) + "}" + (long) MAX_SAFE_INTEGER)) {
                    r = new OmegaNum(get(t.array, an - 1));
                } else {
                    r = ZERO.clone();
                }
                OmegaNum j = r.add(other);
                j.array = set(j.array, an, get(j.array, an) + 1);
                j.normalize();
                return j;
            }
            double y = other.toNumber();
            double f = Math.floor(y);
            OmegaNum arrowsM1 = arrows.sub(ONE);
            r = t.arrow(arrowsM1).apply(new OmegaNum(y - f));
            OmegaNum l = NaN;
            int i = 0;
            OmegaNum limit = new OmegaNum("10{" + (an - 1) + "}" + (long) MAX_SAFE_INTEGER);
            for (; f != 0 && r.lt(limit) && i < 100; ++i) {
                if (f > 0) {
                    r = t.arrow(arrowsM1).apply(r);
                    if (l.eq(r)) {
                        f = 0;
                        break;
                    }
                    l = r;
                    --f;
                } else {
                    r = r.arrowHeightInverse(arrowsM1).apply(t);
                    if (l.eq(r)) {
                        f = 0;
                        break;
                    }
                    l = r;
                    ++f;
                }
            }
            if (i == 100) {
                f = 0;
            }
            double s = get(r.array, an - 1) + f;
            r.array = set(r.array, an - 1, s != 0 ? s : f);
            r.normalize();
            return r;
        };
    }

    public OmegaNum chain(OmegaNum other, OmegaNum arrows) {
        return arrow(arrows).apply(other);
    }

    public UnaryOperation arrowBaseInverse(OmegaNum arrowsIn) {
        final OmegaNum x = this.clone();
        final OmegaNum arrows = new OmegaNum(arrowsIn);
        if (!arrows.isInteger() || arrows.lt(ONE)) {
            return other -> NaN.clone();
        }
        if (arrows.eq(ONE)) {
            return base -> x.root(base);
        }
        if (arrows.eq(new OmegaNum(2))) {
            return base -> x.linearSroot(base);
        }
        return degreeIn -> {
            OmegaNum degree = new OmegaNum(degreeIn);
            if (x.isNaN() || degree.isNaN() || x.isInfinite() && degree.isInfinite()) {
                return NaN.clone();
            }
            double degreeNum = degree.toNumber();
            if (degreeNum == 1) {
                return x;
            }
            if (x.eq(POSITIVE_INFINITY)) {
                return POSITIVE_INFINITY.clone();
            }
            if (!x.isFinite()) {
                return NaN.clone();
            }
            if (degreeNum > 0 && degreeNum < 1) {
                return x.root(degree);
            }
            if (degreeNum <= 0) {
                return NaN.clone();
            }
            double arrowsNum = arrows.toNumber();
            int an = (int) arrowsNum;
            if (degree.gt(MAX_SAFE_INTEGER_NUM)) {
                if (x.gt("10{" + an + "}" + (long) MAX_SAFE_INTEGER)) {
                    return TEN.arrow(arrows)
                            .apply(x.arrowHeightInverse(arrows).apply(TEN).sub(degree));
                }
                return NaN.clone();
            }
            if (x.eq(ONE)) {
                return ONE.clone();
            }
            if (x.lt(ZERO)) {
                return NaN.clone();
            }
            if (x.lt(ONE)) {
                return x.linearSroot(degree);
            }
            if (x.max(degree).gt("10{" + (an + 1) + "}" + (long) MAX_SAFE_INTEGER)) {
                if (x.gt(degree)) {
                    return x;
                }
                return ZERO.clone();
            }
            if (x.arrow(arrows).apply(degree).lte(x)) {
                return x;
            }
            double[] mina = ONE.array.clone();
            double[] maxa = x.array.clone();
            while (true) {
                if (maxa.length >= 2 && maxa[0] <= MAX_E) {
                    maxa[0] = MAX_SAFE_INTEGER + 1;
                    maxa[1]--;
                    if (maxa[1] == 0) {
                        int i = 1;
                        if (maxa.length > 2) {
                            while (get(maxa, i) == 0) {
                                maxa[i++] = MAX_SAFE_INTEGER;
                            }
                            maxa[i]--;
                        }
                        if (get(maxa, i) == 0 && i == maxa.length - 1) {
                            maxa = Arrays.copyOf(maxa, maxa.length - 1);
                        }
                    }
                }
                double[] mida;
                if (mina.length > maxa.length) {
                    break;
                }
                if (mina.length < maxa.length) {
                    mida = new double[(int) Math.ceil((mina.length + maxa.length) / 2.0)];
                    mida[0] = MAX_E;
                    mida[1] = 1;
                    mida[mida.length - 1] = 1;
                } else {
                    int i = maxa.length - 1;
                    while (i >= 0 && mina[i] == maxa[i]) {
                        i--;
                    }
                    if (i < 0 || mina[i] > maxa[i]) {
                        break;
                    }
                    double mide;
                    if (i > 0) {
                        mide = Math.floor((mina[i] + maxa[i]) / 2);
                    } else {
                        mide = (mina[i] + maxa[i]) / 2;
                        if (mide == mina[i] || mide == maxa[i]) {
                            break;
                        }
                    }
                    mida = maxa.clone();
                    mida[i] = mide;
                }
                OmegaNum mid = fromArray(mida);
                if (mid.arrow(arrows).apply(degree).lte(x)) {
                    mina = mid.array;
                } else {
                    maxa = mida;
                }
            }
            return fromArray(mina);
        };
    }

    public UnaryOperation arrowHeightInverse(OmegaNum arrowsIn) {
        final OmegaNum start = this.clone();
        final OmegaNum arrows = new OmegaNum(arrowsIn);
        if (!arrows.isInteger() || arrows.lt(ONE)) {
            return other -> NaN.clone();
        }
        if (arrows.eq(ONE)) {
            return base -> start.logBase(base);
        }
        if (arrows.eq(new OmegaNum(2))) {
            return base -> start.slog(base);
        }
        return baseIn -> {
            tick();
            OmegaNum x = new OmegaNum(start);
            OmegaNum base = baseIn == null ? TEN : new OmegaNum(baseIn);
            if (x.isNaN() || base.isNaN() || x.isInfinite() && base.isInfinite()) {
                return NaN.clone();
            }
            if (base.lte(ONE)) {
                return NaN.clone();
            }
            if (x.isInfinite()) {
                return x;
            }
            if (base.isInfinite()) {
                return ZERO.clone();
            }
            if (x.eq(ZERO)) {
                return ONE.neg();
            }
            if (x.eq(ONE)) {
                return ZERO.clone();
            }
            if (x.eq(base)) {
                return ONE.clone();
            }
            int an = (int) arrows.toNumber();
            if (x.max(base).gt("10{" + (an + 1) + "}" + (long) MAX_SAFE_INTEGER)) {
                return x.gt(base) ? x : ZERO.clone();
            }
            if (x.max(base).gt("10{" + an + "}" + (long) MAX_SAFE_INTEGER)) {
                if (x.gt(base)) {
                    OmegaNum v = x.clone();
                    v.array = set(v.array, an, get(v.array, an) - 1);
                    v.normalize();
                    return v.sub(get(v.array, an - 1) + 1);
                }
                return ZERO.clone();
            }
            if (x.gt(ONE)) {
                double r = 0;
                double tt = get(x.array, an - 1) - get(base.array, an - 1);
                if (tt > 3) {
                    double l = tt - 3;
                    r += l;
                    x.array = set(x.array, an - 1, get(x.array, an - 1) - l);
                }
                for (int i = 0; i < 100; ++i) {
                    if (x.lte(ONE)) {
                        return new OmegaNum(r + x.toNumber() - 1);
                    }
                    ++r;
                    x = arrowHeightInverse(arrows.sub(ONE)).apply(base);
                }
                return NaN.clone();
            }
            double r = 0;
            OmegaNum y = ONE.clone();
            while (y.gt(x)) {
                r--;
                y = y.slog(base);
                if (r < -100) {
                    return NaN.clone();
                }
            }
            double s = 1;
            for (int i = 0; i < 100; ++i) {
                if (r == r + s) {
                    break;
                }
                OmegaNum w = base.arrow(arrows).apply(new OmegaNum(r + s));
                if (!w.gt(x)) {
                    r += s;
                    if (w.eq(x)) {
                        break;
                    }
                }
                s /= 2;
            }
            return new OmegaNum(r);
        };
    }

    /** Super-root using linear approximation (full OmegaNum.js algorithm). */
    public OmegaNum linearSroot(OmegaNum degreeIn) {
        OmegaNum x = new OmegaNum(this);
        OmegaNum degree = new OmegaNum(degreeIn);
        if (degree.isNaN()) {
            return NaN.clone();
        }
        double degreeNum = degree.toNumber();
        if (degreeNum == 1) {
            return x;
        }
        if (x.eq(POSITIVE_INFINITY)) {
            return POSITIVE_INFINITY.clone();
        }
        if (!x.isFinite()) {
            return NaN.clone();
        }
        if (degreeNum > 0 && degreeNum < 1) {
            return x.root(degree);
        }
        if (degreeNum > -2 && degreeNum < -1) {
            return degree.add(2).pow(x.rec());
        }
        if (degreeNum <= 0) {
            return NaN.clone();
        }
        if (degree.gt(MAX_SAFE_INTEGER_NUM)) {
            double xNum = x.toNumber();
            if (xNum < Math.E && xNum > 1 / Math.E) {
                return x.pow(x.rec());
            }
            if (x.gt(TETRATED_MAX_SAFE_INTEGER)) {
                OmegaNum nh = x.slog(TEN).sub(degree);
                if (nh.lte(ZERO)) {
                    return new OmegaNum(E_1_OVER_E);
                }
                return TEN.tetr(nh);
            }
            return NaN.clone();
        }
        if (x.eq(ONE)) {
            return ONE.clone();
        }
        if (x.lt(ZERO)) {
            return NaN.clone();
        }
        if (x.eq(ZERO)) {
            return ZERO.clone();
        }
        if (x.gt(ONE)) {
            OmegaNum upperBound;
            if (degreeNum <= 1) {
                upperBound = x.root(degree);
            } else if (x.gte(TEN.tetr(degree))) {
                upperBound = x.iteratedlog(TEN, new OmegaNum(degreeNum - 1));
            } else {
                upperBound = TEN;
            }
            OmegaNum lower = ZERO;
            double layer = get(upperBound.array, 2);
            OmegaNum upper = upperBound.iteratedlog(TEN, new OmegaNum(layer));
            OmegaNum guess = upper.div(2);
            while (true) {
                if (TEN.tetr(new OmegaNum(layer), guess).tetr(degree).gt(x)) {
                    upper = guess;
                } else {
                    lower = guess;
                }
                OmegaNum newguess = lower.add(upper).div(2);
                if (newguess.eq(guess)) {
                    break;
                }
                guess = newguess;
            }
            return TEN.tetr(new OmegaNum(layer), guess);
        } else {
            OmegaNum BIG = new OmegaNum("10^^10");
            int stage = 1;
            OmegaNum minimum = BIG;
            OmegaNum maximum = BIG;
            OmegaNum lower = BIG;
            OmegaNum upper = new OmegaNum(1e-16);
            OmegaNum prevspan = ZERO;
            OmegaNum difference = BIG;
            OmegaNum upperBound = pow(10, upper).rec();
            OmegaNum distance = ZERO;
            OmegaNum prevPoint = upperBound;
            OmegaNum nextPoint = upperBound;
            boolean evenDegree = Math.ceil(degreeNum) % 2 == 0;
            int range = 0;
            OmegaNum lastValid = BIG;
            boolean infLoopDetector = false;
            OmegaNum previousUpper = ZERO;
            boolean decreasingFound = false;
            while (stage < 4) {
                if (stage == 2) {
                    if (evenDegree) {
                        break;
                    }
                    lower = BIG;
                    upper = minimum;
                    stage = 3;
                    difference = BIG;
                    lastValid = BIG;
                }
                infLoopDetector = false;
                while (upper.neq(lower)) {
                    previousUpper = upper;
                    OmegaNum up10r = pow(10, upper).rec();
                    OmegaNum up10rtd = up10r.tetr(degree);
                    if (up10rtd.eq(ONE) && up10r.lt(0.4)) {
                        upperBound = up10r;
                        prevPoint = up10r;
                        nextPoint = up10r;
                        distance = ZERO;
                        range = -1;
                        if (stage == 3) {
                            lastValid = upper;
                        }
                    } else if (up10rtd.eq(up10r) && !evenDegree && up10r.lt(0.4)) {
                        upperBound = up10r;
                        prevPoint = up10r;
                        nextPoint = up10r;
                        distance = ZERO;
                        range = 0;
                    } else if (up10rtd.eq(up10r.mul(2).tetr(degree))) {
                        upperBound = up10r;
                        prevPoint = ZERO;
                        nextPoint = upperBound.mul(2);
                        distance = upperBound;
                        if (evenDegree) {
                            range = -1;
                        } else {
                            range = 0;
                        }
                    } else {
                        OmegaNum pptd = null;
                        OmegaNum nptd = null;
                        prevspan = upper.mul(1.2e-16);
                        upperBound = up10r;
                        prevPoint = pow(10, upper.add(prevspan)).rec();
                        distance = upperBound.sub(prevPoint);
                        nextPoint = upperBound.add(distance);
                        OmegaNum ubtd = upperBound.tetr(degree); // upperBound does not change during lifetime
                        while (prevPoint.gte(upperBound) || nextPoint.lte(upperBound)
                                || (pptd = prevPoint.tetr(degree)).eq(ubtd)
                                || (nptd = nextPoint.tetr(degree)).eq(ubtd)) {
                            prevspan = prevspan.mul(2);
                            prevPoint = pow(10, upper.add(prevspan)).rec();
                            distance = upperBound.sub(prevPoint);
                            nextPoint = upperBound.add(distance);
                        }
                        // pptd and nptd are up-to-date
                        if (stage == 1 && nptd.gt(ubtd) && pptd.gt(ubtd)
                                || stage == 3 && nptd.lt(ubtd) && pptd.lt(ubtd)) {
                            lastValid = upper;
                        }
                        if (nptd.lt(ubtd)) {
                            range = -1;
                        } else if (evenDegree) {
                            range = 1;
                        } else if (stage == 3 && upper.gtTolerance(minimum, 1e-8)) {
                            range = 0;
                        } else {
                            while (prevPoint.gte(upperBound) || nextPoint.lte(upperBound)
                                    || (pptd = prevPoint.tetr(degree)).eqTolerance(ubtd, 1e-8)
                                    || (nptd = nextPoint.tetr(degree)).eqTolerance(ubtd, 1e-8)) {
                                prevspan = prevspan.mul(2);
                                prevPoint = pow(10, upper.add(prevspan)).rec();
                                distance = upperBound.sub(prevPoint);
                                nextPoint = upperBound.add(distance);
                            }
                            // pptd and nptd are up-to-date
                            if (nptd.sub(ubtd).lt(ubtd.sub(pptd))) {
                                range = 0;
                            } else {
                                range = 1;
                            }
                        }
                    }
                    if (range == -1) {
                        decreasingFound = true;
                    }
                    if (stage == 1 && range == 1 || stage == 3 && range != 0) {
                        if (lower.eq(BIG)) {
                            upper = upper.mul(2);
                        } else {
                            upper = upper.add(lower).div(2);
                            if (infLoopDetector && (range == 1 && stage == 1 || range == -1 && stage == 3)) {
                                break;
                            }
                        }
                    } else {
                        if (lower.eq(BIG)) {
                            lower = upper;
                            upper = upper.div(2);
                        } else {
                            lower = lower.sub(difference);
                            upper = upper.sub(difference);
                            if (infLoopDetector && (range == 1 && stage == 1 || range == -1 && stage == 3)) {
                                break;
                            }
                        }
                    }
                    OmegaNum newDifference = lower.sub(upper).div(2).abs();
                    if (newDifference.gt(difference.mul(1.5))) {
                        infLoopDetector = true;
                    }
                    difference = newDifference;
                    if (upper.gt(1e18) || upper.eq(previousUpper)) {
                        break;
                    }
                }
                if (upper.gt(1e18)) {
                    break;
                }
                if (!decreasingFound) {
                    break;
                }
                if (lastValid.eq(BIG)) {
                    break;
                }
                if (stage == 1) {
                    minimum = lastValid;
                } else if (stage == 3) {
                    maximum = lastValid;
                }
                stage++;
            }
            lower = minimum;
            upper = new OmegaNum(1e-18);
            OmegaNum previous = upper;
            OmegaNum guess = ZERO;
            boolean loopGoing = true;
            while (loopGoing) {
                if (lower.eq(BIG)) {
                    guess = upper.mul(2);
                } else {
                    guess = lower.add(upper).div(2);
                }
                if (pow(10, guess).rec().tetr(degree).gt(x)) {
                    upper = guess;
                } else {
                    lower = guess;
                }
                if (guess.eq(previous)) {
                    loopGoing = false;
                } else {
                    previous = guess;
                }
                if (upper.gt(1e18)) {
                    return NaN.clone();
                }
            }
            if (guess.neqTolerance(minimum, 1e-15)) {
                return pow(10, guess).rec();
            } else {
                if (maximum.eq(BIG)) {
                    return NaN.clone();
                }
                lower = BIG;
                upper = maximum;
                previous = upper;
                guess = ZERO;
                loopGoing = true;
                while (loopGoing) {
                    if (lower.eq(BIG)) {
                        guess = upper.mul(2);
                    } else {
                        guess = lower.add(upper).div(2);
                    }
                    if (pow(10, guess).rec().tetr(degree).gt(x)) {
                        upper = guess;
                    } else {
                        lower = guess;
                    }
                    if (guess.eq(previous)) {
                        loopGoing = false;
                    } else {
                        previous = guess;
                    }
                    if (upper.gt(1e18)) {
                        return NaN.clone();
                    }
                }
                return pow(10, guess).rec();
            }
        }
    }

    /** Binomial coefficient: how many ways to choose {@code k} out of {@code this}. */
    public OmegaNum choose(OmegaNum k) {
        return choose(this, k);
    }

    public static OmegaNum choose(OmegaNum n, OmegaNum k) {
        return n.factorial().div(k.factorial().mul(n.sub(k).factorial()));
    }

    /** Deprecated OmegaNum.js alias for {@link #normalize()}. */
    public OmegaNum standardize() {
        return normalize();
    }

    /**
     * Returns a hyper-operation function, mirroring {@code OmegaNum.hyper(z)}.
     * z=0 is successor, z=1 is addition, z=2 is multiplication, z=3 is
     * exponentiation, z=4 tetration, and so on.
     */
    public static HyperOperation hyper(OmegaNum zIn) {
        OmegaNum z = new OmegaNum(zIn);
        if (z.eq(ZERO)) {
            return (x, y, payload) -> new OmegaNum(y).eq(ZERO) ? new OmegaNum(x) : new OmegaNum(x).add(ONE);
        }
        if (z.eq(ONE)) {
            return (x, y, payload) -> add(x, y);
        }
        return (x, y, payload) -> new OmegaNum(x).arrow(z.sub(2)).apply(y, payload);
    }

    // ---- break_eternity.js series helpers ----

    /**
     * How many items you can buy if you have {@code resourcesAvailable}, the price
     * starts at {@code priceStart} and grows by {@code priceRatio} per purchase,
     * and you already own {@code currentOwned}.
     */
    public static OmegaNum affordGeometricSeries(OmegaNum resourcesAvailable, OmegaNum priceStart,
                                                OmegaNum priceRatio, OmegaNum currentOwned) {
        OmegaNum actualStart = priceStart.mul(priceRatio.pow(currentOwned));
        return resourcesAvailable.div(actualStart).mul(priceRatio.sub(ONE)).add(ONE)
                .log10().div(priceRatio.log10()).floor();
    }

    /** Like {@link #affordGeometricSeries} but the price grows by addition. */
    public static OmegaNum affordArithmeticSeries(OmegaNum resourcesAvailable, OmegaNum priceStart,
                                                 OmegaNum priceAdd, OmegaNum currentOwned) {
        OmegaNum actualStart = priceStart.add(currentOwned.mul(priceAdd));
        OmegaNum b = actualStart.sub(priceAdd.div(2));
        OmegaNum b2 = b.pow(2);
        return b.neg().add(b2.add(priceAdd.mul(resourcesAvailable).mul(2)).sqrt())
                .div(priceAdd).floor();
    }

    /** Total price of {@code numItems} purchases with a geometric price growth. */
    public static OmegaNum sumGeometricSeries(OmegaNum numItems, OmegaNum priceStart,
                                              OmegaNum priceRatio, OmegaNum currentOwned) {
        return priceStart.mul(priceRatio.pow(currentOwned))
                .mul(sub(ONE, priceRatio.pow(numItems)))
                .div(sub(ONE, priceRatio));
    }

    /** Total price of {@code numItems} purchases with an arithmetic price growth. */
    public static OmegaNum sumArithmeticSeries(OmegaNum numItems, OmegaNum priceStart,
                                               OmegaNum priceAdd, OmegaNum currentOwned) {
        OmegaNum actualStart = priceStart.add(currentOwned.mul(priceAdd));
        return numItems.div(2).mul(actualStart.mul(2).add(numItems.sub(ONE).mul(priceAdd)));
    }

    // ------------------------------------------------------------------
    // Static operation wrappers
    // ------------------------------------------------------------------

    public static OmegaNum add(OmegaNum x, OmegaNum y) {
        return x.add(y);
    }

    public static OmegaNum sub(OmegaNum x, OmegaNum y) {
        return x.sub(y);
    }

    public static OmegaNum mul(OmegaNum x, OmegaNum y) {
        return x.mul(y);
    }

    public static OmegaNum div(OmegaNum x, OmegaNum y) {
        return x.div(y);
    }

    public static OmegaNum pow(OmegaNum x, OmegaNum y) {
        return x.pow(y);
    }

    public static OmegaNum pow(double x, OmegaNum y) {
        return new OmegaNum(x).pow(y);
    }

    public static OmegaNum root(OmegaNum x, OmegaNum y) {
        return x.root(y);
    }

    public static OmegaNum log10(OmegaNum x) {
        return x.log10();
    }

    public static OmegaNum logBase(OmegaNum x, OmegaNum base) {
        return x.logBase(base);
    }

    public static OmegaNum ln(OmegaNum x) {
        return x.ln();
    }

    public static OmegaNum exp(OmegaNum x) {
        return x.exp();
    }

    public static OmegaNum abs(OmegaNum x) {
        return x.abs();
    }

    public static OmegaNum neg(OmegaNum x) {
        return x.neg();
    }

    public static OmegaNum min(OmegaNum x, OmegaNum y) {
        return x.min(y);
    }

    public static OmegaNum max(OmegaNum x, OmegaNum y) {
        return x.max(y);
    }

    public static OmegaNum mod(OmegaNum x, OmegaNum y) {
        return x.mod(y);
    }

    public static OmegaNum rec(OmegaNum x) {
        return x.rec();
    }

    public static OmegaNum gamma(OmegaNum x) {
        return x.gamma();
    }

    public static OmegaNum factorial(OmegaNum x) {
        return x.factorial();
    }

    public static OmegaNum iteratedexp(OmegaNum x, OmegaNum y, OmegaNum payload) {
        return x.iteratedexp(y, payload);
    }

    public static OmegaNum iteratedlog(OmegaNum x, OmegaNum base, OmegaNum other) {
        return x.iteratedlog(base, other);
    }

    public static OmegaNum layeradd(OmegaNum x, OmegaNum other, OmegaNum base) {
        return x.layeradd(other, base);
    }

    public static OmegaNum layeradd10(OmegaNum x, OmegaNum other) {
        return x.layeradd10(other);
    }

    public static OmegaNum ssqrt(OmegaNum x) {
        return x.ssqrt();
    }

    public static OmegaNum linearSroot(OmegaNum x, OmegaNum degree) {
        return x.linearSroot(degree);
    }

    public static OmegaNum slog(OmegaNum x, OmegaNum base) {
        return x.slog(base);
    }

    public static OmegaNum pent(OmegaNum x, OmegaNum y) {
        return x.pent(y);
    }

    public static OmegaNum linearPentaRoot(OmegaNum x, OmegaNum degree) {
        return x.linearPentaRoot(degree);
    }

    public static OmegaNum pentaLog(OmegaNum x, OmegaNum y) {
        return x.pentaLog(y);
    }

    public static OmegaNum lambertw(OmegaNum x) {
        return x.lambertw();
    }

    public static OmegaNum lambertw(OmegaNum x, boolean principal) {
        return x.lambertw(principal);
    }

    public static OmegaNum arrow(OmegaNum x, OmegaNum arrows, OmegaNum y) {
        return x.arrow(arrows).apply(y);
    }

    public static OmegaNum arrow(OmegaNum x, OmegaNum arrows, OmegaNum y, OmegaNum payload) {
        return x.arrow(arrows).apply(y, payload);
    }

    public static OmegaNum chain(OmegaNum x, OmegaNum y, OmegaNum arrows) {
        return x.arrow(arrows).apply(y);
    }

    public static OmegaNum arrowBaseInverse(OmegaNum x, OmegaNum arrows, OmegaNum degree) {
        return x.arrowBaseInverse(arrows).apply(degree);
    }

    public static OmegaNum arrowHeightInverse(OmegaNum x, OmegaNum arrows, OmegaNum base) {
        return x.arrowHeightInverse(arrows).apply(base);
    }

    public static OmegaNum floor(OmegaNum x) {
        return x.floor();
    }

    public static OmegaNum ceil(OmegaNum x) {
        return x.ceil();
    }

    public static OmegaNum round(OmegaNum x) {
        return x.round();
    }

    // ------------------------------------------------------------------
    // JS-style aliases (ease porting code written against OmegaNum.js)
    // ------------------------------------------------------------------

    public OmegaNum plus(OmegaNum other) {
        return add(other);
    }

    public OmegaNum minus(OmegaNum other) {
        return sub(other);
    }

    public OmegaNum times(OmegaNum other) {
        return mul(other);
    }

    public OmegaNum divide(OmegaNum other) {
        return div(other);
    }

    public OmegaNum toPower(OmegaNum other) {
        return pow(other);
    }

    public OmegaNum exponential() {
        return exp();
    }

    public OmegaNum squareRoot() {
        return sqrt();
    }

    public OmegaNum cubeRoot() {
        return cbrt();
    }

    public OmegaNum generalLogarithm() {
        return log10();
    }

    public OmegaNum logarithm(OmegaNum base) {
        return logBase(base);
    }

    public OmegaNum naturalLogarithm() {
        return ln();
    }

    public OmegaNum tetrate(OmegaNum other, OmegaNum payload) {
        return tetr(other, payload);
    }

    public OmegaNum tetrate(OmegaNum other) {
        return tetr(other);
    }

    public boolean isint() {
        return isInteger();
    }

    public boolean ispos() {
        return isPositive();
    }

    public boolean isneg() {
        return isNegative();
    }

    // ------------------------------------------------------------------
    // Conversion / formatting
    // ------------------------------------------------------------------

    /** Converts to a {@code double} (may be infinite). */
    public double toNumber() {
        if (sign == -1) {
            // Faithful to JS: `-1 * this.abs()` stringifies the OmegaNum first.
            double v;
            try {
                v = Double.parseDouble(abs().toString());
            } catch (NumberFormatException e) {
                v = Double.NaN;
            }
            return -1 * v;
        }
        if (array.length >= 2 && (get(array, 1) >= 2
                || get(array, 1) == 1 && array[0] > Math.log10(Double.MAX_VALUE))) {
            return Double.POSITIVE_INFINITY;
        }
        if (get(array, 1) == 1) {
            return Math.pow(10, array[0]);
        }
        return get(array, 0);
    }

    @Override
    public String toString() {
        if (sign == -1) {
            return "-" + abs();
        }
        if (Double.isNaN(get(array, 0))) {
            return "NaN";
        }
        if (!Double.isFinite(get(array, 0))) {
            return "Infinity";
        }
        StringBuilder s = new StringBuilder();
        if (array.length >= 2) {
            for (int i = array.length - 1; i >= 2; --i) {
                String q = i >= 5 ? "{" + i + "}" : "^".repeat(i);
                if (array[i] > 1) {
                    s.append("(10").append(q).append(")^").append(jsNumber(array[i])).append(" ");
                } else if (array[i] == 1) {
                    s.append("10").append(q);
                }
            }
        }
        if (get(array, 1) == 0) {
            s.append(jsNumber(toNumber()));
        } else if (array[1] < 3) {
            s.append("e".repeat((int) array[1] - 1))
                    .append(jsNumber(Math.pow(10, array[0] - Math.floor(array[0]))))
                    .append("e").append(jsNumber(Math.floor(array[0])));
        } else if (array[1] < 8) {
            s.append("e".repeat((int) array[1])).append(jsNumber(array[0]));
        } else {
            s.append("(10^)^").append(jsNumber(array[1])).append(" ").append(jsNumber(array[0]));
        }
        return s.toString();
    }

    private static double decimalPlaces(double value, int places) {
        int len = places + 1;
        int numDigits = (int) Math.ceil(Math.log10(Math.abs(value)));
        if (numDigits < 100) {
            numDigits = 0;
        }
        double rounded = Math.round(value * Math.pow(10, len - numDigits)) * Math.pow(10, numDigits - len);
        return Double.parseDouble(new BigDecimal(rounded)
                .setScale(Math.max(len - numDigits, 0), java.math.RoundingMode.HALF_UP).toPlainString());
    }

    /** Like {@link #toString()} but with a limited number of decimal places. */
    public String toStringWithDecimalPlaces(int places, boolean applyToOpNums) {
        if (sign == -1) {
            return "-" + abs();
        }
        if (Double.isNaN(get(array, 0))) {
            return "NaN";
        }
        if (!Double.isFinite(get(array, 0))) {
            return "Infinity";
        }
        double b = 0;
        StringBuilder s = new StringBuilder();
        double m = Math.pow(10, places);
        if (array.length >= 2) {
            for (int i = array.length - 1; b == 0 && i >= 2; --i) {
                double x = array[i];
                if (applyToOpNums && x >= m) {
                    ++i;
                    b = x;
                    x = 1;
                } else if (applyToOpNums && get(array, i - 1) >= m) {
                    ++x;
                    b = get(array, i - 1);
                }
                String q = i >= 5 ? "{" + i + "}" : "^".repeat(i);
                if (x > 1) {
                    s.append("(10").append(q).append(")^").append(jsNumber(x)).append(" ");
                } else if (x == 1) {
                    s.append("10").append(q);
                }
            }
        }
        double k = array[0];
        double l = get(array, 1);
        if (k > m) {
            k = Math.log10(k);
            ++l;
        }
        if (b != 0) {
            s.append(jsNumber(decimalPlaces(b, places)));
        } else if (l == 0) {
            s.append(jsNumber(decimalPlaces(k, places)));
        } else if (l < 3) {
            s.append("e".repeat((int) l - 1))
                    .append(jsNumber(decimalPlaces(Math.pow(10, k - Math.floor(k)), places)))
                    .append("e").append(jsNumber(decimalPlaces(Math.floor(k), places)));
        } else if (l < 8) {
            s.append("e".repeat((int) l)).append(jsNumber(decimalPlaces(k, places)));
        } else if (applyToOpNums) {
            s.append("(10^)^").append(jsNumber(decimalPlaces(l, places))).append(" ")
                    .append(jsNumber(decimalPlaces(k, places)));
        } else {
            s.append("(10^)^").append(jsNumber(l)).append(" ").append(jsNumber(decimalPlaces(k, places)));
        }
        return s.toString();
    }

    public String toExponential(int places, boolean applyToOpNums) {
        if (array.length == 1) {
            return jsToExponential(sign * array[0], places);
        }
        return toStringWithDecimalPlaces(places, applyToOpNums);
    }

    public String toFixed(int places, boolean applyToOpNums) {
        if (array.length == 1) {
            return String.format(Locale.ROOT, "%." + places + "f", sign * array[0]);
        }
        return toStringWithDecimalPlaces(places, applyToOpNums);
    }

    public String toPrecision(int places, boolean applyToOpNums) {
        if (array[0] == 0) {
            return String.format(Locale.ROOT, "%." + Math.max(places - 1, 0) + "f", sign * array[0]);
        }
        if (array.length == 1 && array[0] < 1e-6) {
            return toExponential(places - 1, applyToOpNums);
        }
        if (array.length == 1 && places > Math.log10(array[0])) {
            return toFixed(places - (int) Math.floor(Math.log10(array[0])) - 1, applyToOpNums);
        }
        return toExponential(places - 1, applyToOpNums);
    }

    private static String jsToExponential(double v, int places) {
        String s = String.format(Locale.ROOT, "%." + places + "e", v);
        int e = s.indexOf('e');
        String mantissa = s.substring(0, e);
        int exp = Integer.parseInt(s.substring(e + 1));
        return mantissa + "e" + (exp >= 0 ? "+" : "") + exp;
    }

    /** Hyper-E notation, e.g. {@code "E100#2"}. */
    public String toHyperE() {
        if (sign == -1) {
            return "-" + abs().toHyperE();
        }
        if (Double.isNaN(get(array, 0))) {
            return "NaN";
        }
        if (!Double.isFinite(get(array, 0))) {
            return "Infinity";
        }
        if (lt(MAX_SAFE_INTEGER_NUM)) {
            return jsNumber(array[0]);
        }
        if (lt(E_MAX_SAFE_INTEGER)) {
            return "E" + jsNumber(array[0]);
        }
        StringBuilder r = new StringBuilder("E").append(jsNumber(array[0])).append("#").append(jsNumber(array[1]));
        for (int i = 2; i < array.length; ++i) {
            r.append("#").append(jsNumber(array[i] + 1));
        }
        return r.toString();
    }

    /** Serializes according to {@link #serializeMode}. */
    public Object toJSON() {
        if (serializeMode == JSON) {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("array", array.clone());
            map.put("sign", sign);
            return map;
        }
        if (serializeMode == STRING) {
            return toString();
        }
        return null;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof OmegaNum)) {
            return false;
        }
        OmegaNum other = (OmegaNum) o;
        if (isNaN() || other.isNaN()) {
            return false; // like JS: NaN is not equal to anything
        }
        return cmp(other) == 0; // treats -0 and +0 as equal
    }

    @Override
    public int hashCode() {
        if (array.length == 1 && array[0] == 0) {
            return 0; // -0 and +0 hash the same
        }
        return 31 * Arrays.hashCode(array) + sign;
    }

    // ------------------------------------------------------------------
    // JS-compatible number printing
    // ------------------------------------------------------------------

    /**
     * Formats a double the way JavaScript's {@code String(number)} does:
     * plain decimal for 1e-6 &lt;= |x| &lt; 1e21, exponential otherwise.
     */
    public static String jsNumber(double d) {
        if (Double.isNaN(d)) {
            return "NaN";
        }
        if (d == Double.POSITIVE_INFINITY) {
            return "Infinity";
        }
        if (d == Double.NEGATIVE_INFINITY) {
            return "-Infinity";
        }
        if (d == 0) {
            return "0";
        }
        double abs = Math.abs(d);
        if (d == Math.rint(d)) {
            if (abs <= MAX_SAFE_INTEGER) {
                return Long.toString((long) d);
            }
            if (abs < 1e21) {
                return BigDecimal.valueOf(d).stripTrailingZeros().toPlainString();
            }
        }
        String s = Double.toString(d);
        int e = s.indexOf('E');
        if (e < 0) {
            return s;
        }
        BigDecimal bd = new BigDecimal(s);
        if (abs >= 1e-6 && abs < 1e21) {
            return bd.stripTrailingZeros().toPlainString();
        }
        String mantissa = s.substring(0, e);
        int exp = Integer.parseInt(s.substring(e + 1));
        if (mantissa.endsWith(".0")) {
            mantissa = mantissa.substring(0, mantissa.length() - 2);
        }
        return mantissa + "e" + (exp >= 0 ? "+" : "") + exp;
    }

    // ------------------------------------------------------------------
    // Minimal JSON parser (used by fromJSON when Gson is not available)
    // ------------------------------------------------------------------

    static Object parseJson(String s) {
        JsonParser p = new JsonParser(s);
        Object v = p.parseValue();
        p.skipWhitespace();
        if (!p.atEnd()) {
            throw new IllegalArgumentException("Unexpected trailing JSON content at " + p.pos);
        }
        return v;
    }

    private static final class JsonParser {
        private final String s;
        private int pos;

        JsonParser(String s) {
            this.s = s;
        }

        boolean atEnd() {
            return pos >= s.length();
        }

        void skipWhitespace() {
            while (pos < s.length() && Character.isWhitespace(s.charAt(pos))) {
                pos++;
            }
        }

        char peek() {
            if (atEnd()) {
                throw new IllegalArgumentException("Unexpected end of JSON");
            }
            return s.charAt(pos);
        }

        char next() {
            char c = peek();
            pos++;
            return c;
        }

        void expect(char c) {
            if (next() != c) {
                throw new IllegalArgumentException("Expected '" + c + "' at " + (pos - 1));
            }
        }

        Object parseValue() {
            skipWhitespace();
            char c = peek();
            switch (c) {
                case '{':
                    return parseObject();
                case '[':
                    return parseArray();
                case '"':
                    return parseString();
                case 't':
                    expectWord("true");
                    return Boolean.TRUE;
                case 'f':
                    expectWord("false");
                    return Boolean.FALSE;
                case 'n':
                    expectWord("null");
                    return null;
                default:
                    return parseNumber();
            }
        }

        void expectWord(String w) {
            if (!s.startsWith(w, pos)) {
                throw new IllegalArgumentException("Invalid JSON literal at " + pos);
            }
            pos += w.length();
        }

        Map<String, Object> parseObject() {
            expect('{');
            Map<String, Object> map = new LinkedHashMap<>();
            skipWhitespace();
            if (!atEnd() && peek() == '}') {
                next();
                return map;
            }
            while (true) {
                skipWhitespace();
                String key = parseString();
                skipWhitespace();
                expect(':');
                map.put(key, parseValue());
                skipWhitespace();
                char c = next();
                if (c == '}') {
                    return map;
                }
                if (c != ',') {
                    throw new IllegalArgumentException("Expected ',' or '}' at " + (pos - 1));
                }
            }
        }

        List<Object> parseArray() {
            expect('[');
            List<Object> list = new ArrayList<>();
            skipWhitespace();
            if (!atEnd() && peek() == ']') {
                next();
                return list;
            }
            while (true) {
                list.add(parseValue());
                skipWhitespace();
                char c = next();
                if (c == ']') {
                    return list;
                }
                if (c != ',') {
                    throw new IllegalArgumentException("Expected ',' or ']' at " + (pos - 1));
                }
            }
        }

        String parseString() {
            expect('"');
            StringBuilder b = new StringBuilder();
            while (true) {
                char c = next();
                if (c == '"') {
                    return b.toString();
                }
                if (c == '\\') {
                    char e = next();
                    switch (e) {
                        case '"': b.append('"'); break;
                        case '\\': b.append('\\'); break;
                        case '/': b.append('/'); break;
                        case 'b': b.append('\b'); break;
                        case 'f': b.append('\f'); break;
                        case 'n': b.append('\n'); break;
                        case 'r': b.append('\r'); break;
                        case 't': b.append('\t'); break;
                        case 'u':
                            if (pos + 4 > s.length()) {
                                throw new IllegalArgumentException("Invalid unicode escape");
                            }
                            b.append((char) Integer.parseInt(s.substring(pos, pos + 4), 16));
                            pos += 4;
                            break;
                        default:
                            throw new IllegalArgumentException("Invalid escape \\" + e);
                    }
                } else {
                    b.append(c);
                }
            }
        }

        Double parseNumber() {
            int start = pos;
            if (!atEnd() && (peek() == '-' || peek() == '+')) {
                pos++;
            }
            while (!atEnd() && (Character.isDigit(peek()) || peek() == '.'
                    || peek() == 'e' || peek() == 'E' || peek() == '+' || peek() == '-')) {
                pos++;
            }
            if (start == pos) {
                throw new IllegalArgumentException("Invalid JSON value at " + pos);
            }
            return Double.parseDouble(s.substring(start, pos));
        }
    }
}
