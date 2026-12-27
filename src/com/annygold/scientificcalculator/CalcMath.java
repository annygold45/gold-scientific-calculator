package com.annygold.scientificcalculator;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Pure-Java solvers used by the Equation / Statistics / Matrix / Base-N /
 *  Converter / Complex pages. No Android dependencies, so it is JVM-testable. */
public final class CalcMath {
    private CalcMath() {}

    // ------------------------------------------------------------- equations

    public static final class QuadraticResult {
        public final double discriminant;
        public final boolean complex;
        public final double x1Real, x1Imag, x2Real, x2Imag;
        QuadraticResult(double d, boolean complex, double a, double b, double c, double e) {
            discriminant = d; this.complex = complex;
            x1Real = a; x1Imag = b; x2Real = c; x2Imag = e;
        }
    }

    public static QuadraticResult solveQuadratic(double a, double b, double c) {
        if (a == 0.0) throw new IllegalArgumentException("a must not be 0 for a quadratic");
        double d = b * b - 4 * a * c;
        if (d >= 0) {
            double s = Math.sqrt(d);
            return new QuadraticResult(d, false,
                    (-b + s) / (2 * a), 0, (-b - s) / (2 * a), 0);
        }
        double real = -b / (2 * a);
        double imag = Math.sqrt(-d) / (2 * a);
        return new QuadraticResult(d, true, real, imag, real, -imag);
    }

    /** All real roots of a x^3 + b x^2 + c x + d = 0, sorted ascending. */
    public static List<Double> solveCubicReal(double a, double b, double c, double d) {
        if (a == 0.0) throw new IllegalArgumentException("a must not be 0 for a cubic");
        double A = b / a, B = c / a, C = d / a;
        double p = B - A * A / 3.0;
        double q = 2 * A * A * A / 27.0 - A * B / 3.0 + C;
        double disc = q * q / 4.0 + p * p * p / 27.0;
        List<Double> roots = new ArrayList<Double>();
        double shift = -A / 3.0;
        if (disc > 1e-12) {
            double s = Math.sqrt(disc);
            roots.add(Math.cbrt(-q / 2 + s) + Math.cbrt(-q / 2 - s) + shift);
        } else if (p < 0) {
            double m = 2 * Math.sqrt(-p / 3.0);
            double arg = (3 * q) / (p * m);
            arg = Math.max(-1.0, Math.min(1.0, arg));
            double theta = Math.acos(arg) / 3.0;
            for (int k = 0; k < 3; k++) {
                roots.add(m * Math.cos(theta - 2 * Math.PI * k / 3.0) + shift);
            }
        } else {
            roots.add(Math.cbrt(-q) + shift);
        }
        // De-duplicate near-identical roots (double/triple root cases).
        Collections.sort(roots);
        List<Double> out = new ArrayList<Double>();
        for (Double r : roots) {
            double v = Math.abs(r) < 1e-12 ? 0.0 : r;
            if (out.isEmpty() || Math.abs(out.get(out.size() - 1) - v) > 1e-9) out.add(v);
        }
        return out;
    }

    /** Solve a1 x + b1 y = c1, a2 x + b2 y = c2. Returns {x, y}. */
    public static double[] solveLinear2(double a1, double b1, double c1,
                                        double a2, double b2, double c2) {
        double det = a1 * b2 - a2 * b1;
        if (Math.abs(det) < 1e-15) {
            throw new IllegalArgumentException("No unique solution (determinant is 0)");
        }
        return new double[]{(c1 * b2 - c2 * b1) / det, (a1 * c2 - a2 * c1) / det};
    }

    // ------------------------------------------------------------- statistics

    public static final class Stats {
        public int count;
        public double sum, mean, median, min, max, range;
        public double popVariance, popSd, sampleVariance, sampleSd;
        public double q1, q3;
        public List<Double> modes = new ArrayList<Double>();
    }

    public static Stats statistics(List<Double> data) {
        if (data == null || data.isEmpty()) {
            throw new IllegalArgumentException("Enter at least one number");
        }
        List<Double> sorted = new ArrayList<Double>(data);
        Collections.sort(sorted);
        Stats st = new Stats();
        st.count = sorted.size();
        st.min = sorted.get(0);
        st.max = sorted.get(sorted.size() - 1);
        st.range = st.max - st.min;
        double sum = 0;
        for (double v : sorted) sum += v;
        st.sum = sum;
        st.mean = sum / st.count;
        st.median = percentile(sorted, 50);
        st.q1 = percentile(sorted, 25);
        st.q3 = percentile(sorted, 75);
        double sq = 0;
        for (double v : sorted) sq += (v - st.mean) * (v - st.mean);
        st.popVariance = sq / st.count;
        st.popSd = Math.sqrt(st.popVariance);
        if (st.count > 1) {
            st.sampleVariance = sq / (st.count - 1);
            st.sampleSd = Math.sqrt(st.sampleVariance);
        } else {
            st.sampleVariance = Double.NaN;
            st.sampleSd = Double.NaN;
        }
        // Modes: values with the highest frequency (only if repeated).
        int best = 1;
        int i = 0;
        while (i < sorted.size()) {
            int j = i;
            while (j < sorted.size() && sorted.get(j).equals(sorted.get(i))) j++;
            int freq = j - i;
            if (freq > best) {
                best = freq;
                st.modes.clear();
                st.modes.add(sorted.get(i));
            } else if (freq == best && best > 1) {
                st.modes.add(sorted.get(i));
            }
            i = j;
        }
        if (best <= 1) st.modes.clear();
        return st;
    }

    private static double percentile(List<Double> sorted, double pct) {
        if (sorted.size() == 1) return sorted.get(0);
        double rank = pct / 100.0 * (sorted.size() - 1);
        int lo = (int) Math.floor(rank);
        int hi = (int) Math.ceil(rank);
        if (lo == hi) return sorted.get(lo);
        double frac = rank - lo;
        return sorted.get(lo) * (1 - frac) + sorted.get(hi) * frac;
    }

    public static List<Double> parseNumberList(String text) {
        List<Double> out = new ArrayList<Double>();
        if (text == null) return out;
        String cleaned = text.replace(';', ',').replace('\n', ',');
        for (String part : cleaned.split("[,\\s]+")) {
            String t = part.trim();
            if (t.isEmpty()) continue;
            try {
                out.add(Double.parseDouble(t));
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Not a number: " + t);
            }
        }
        return out;
    }

    // ---------------------------------------------------------------- matrix

    public static double determinant(double[][] m) {
        int n = m.length;
        if (n == 1) return m[0][0];
        if (n == 2) return m[0][0] * m[1][1] - m[0][1] * m[1][0];
        double det = 0;
        for (int j = 0; j < n; j++) {
            double[][] minor = new double[n - 1][n - 1];
            for (int r = 1; r < n; r++) {
                int cIdx = 0;
                for (int c = 0; c < n; c++) {
                    if (c == j) continue;
                    minor[r - 1][cIdx++] = m[r][c];
                }
            }
            det += ((j % 2 == 0) ? 1 : -1) * m[0][j] * determinant(minor);
        }
        return det;
    }

    public static double[][] transpose(double[][] m) {
        double[][] t = new double[m[0].length][m.length];
        for (int i = 0; i < m.length; i++)
            for (int j = 0; j < m[0].length; j++) t[j][i] = m[i][j];
        return t;
    }

    public static double[][] inverse(double[][] m) {
        int n = m.length;
        double det = determinant(m);
        if (Math.abs(det) < 1e-15) {
            throw new IllegalArgumentException("Matrix is singular — no inverse");
        }
        double[][] inv = new double[n][n];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                double[][] minor = new double[n - 1][n - 1];
                int ri = 0;
                for (int r = 0; r < n; r++) {
                    if (r == i) continue;
                    int ci = 0;
                    for (int c = 0; c < n; c++) {
                        if (c == j) continue;
                        minor[ri][ci++] = m[r][c];
                    }
                    ri++;
                }
                double cofactor = (((i + j) % 2 == 0) ? 1 : -1) * determinant(minor);
                inv[j][i] = cofactor / det; // adjugate = transpose of cofactors
            }
        }
        return inv;
    }

    public static double[][] add(double[][] a, double[][] b) {
        checkSameShape(a, b);
        double[][] r = new double[a.length][a[0].length];
        for (int i = 0; i < a.length; i++)
            for (int j = 0; j < a[0].length; j++) r[i][j] = a[i][j] + b[i][j];
        return r;
    }

    public static double[][] subtract(double[][] a, double[][] b) {
        checkSameShape(a, b);
        double[][] r = new double[a.length][a[0].length];
        for (int i = 0; i < a.length; i++)
            for (int j = 0; j < a[0].length; j++) r[i][j] = a[i][j] - b[i][j];
        return r;
    }

    public static double[][] multiply(double[][] a, double[][] b) {
        if (a[0].length != b.length) {
            throw new IllegalArgumentException("Matrix sizes do not match for multiplication");
        }
        double[][] r = new double[a.length][b[0].length];
        for (int i = 0; i < a.length; i++) {
            for (int j = 0; j < b[0].length; j++) {
                double sum = 0;
                for (int k = 0; k < a[0].length; k++) sum += a[i][k] * b[k][j];
                r[i][j] = sum;
            }
        }
        return r;
    }

    private static void checkSameShape(double[][] a, double[][] b) {
        if (a.length != b.length || a[0].length != b[0].length) {
            throw new IllegalArgumentException("Matrices must be the same size");
        }
    }

    public static String formatMatrix(double[][] m) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < m.length; i++) {
            sb.append("[ ");
            for (int j = 0; j < m[i].length; j++) {
                if (j > 0) sb.append("   ");
                sb.append(Evaluator.format(clean(m[i][j])));
            }
            sb.append(" ]");
            if (i < m.length - 1) sb.append('\n');
        }
        return sb.toString();
    }

    static double clean(double v) {
        return Math.abs(v) < 1e-12 ? 0.0 : v;
    }

    // ----------------------------------------------------------------- base-N

    public static long parseInBase(String text, int base) {
        String t = text.trim().toUpperCase(Locale.US).replace("_", "").replace(" ", "");
        if (t.startsWith("0X")) t = t.substring(2);
        else if (t.startsWith("0B")) t = t.substring(2);
        else if (t.startsWith("0O")) t = t.substring(2);
        if (t.isEmpty()) throw new IllegalArgumentException("Enter a value");
        try {
            return Long.parseLong(t, base);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid base-" + base + " number: " + text.trim());
        }
    }

    public static String toBase(long value, int base) {
        if (base == 10) return Long.toString(value);
        String s = Long.toString(Math.abs(value), base).toUpperCase(Locale.US);
        return (value < 0 ? "-" : "") + s;
    }

    // ---------------------------------------------------------------- complex

    public static final class Complex {
        public final double re, im;
        public Complex(double re, double im) { this.re = re; this.im = im; }
        public Complex add(Complex o) { return new Complex(re + o.re, im + o.im); }
        public Complex subtract(Complex o) { return new Complex(re - o.re, im - o.im); }
        public Complex multiply(Complex o) {
            return new Complex(re * o.re - im * o.im, re * o.im + im * o.re);
        }
        public Complex divide(Complex o) {
            double d = o.re * o.re + o.im * o.im;
            if (d == 0) throw new IllegalArgumentException("Division by zero");
            return new Complex((re * o.re + im * o.im) / d,
                    (im * o.re - re * o.im) / d);
        }
        public double modulus() { return Math.hypot(re, im); }
        public double argumentDeg() { return Math.toDegrees(Math.atan2(im, re)); }
        public String format() {
            double r = clean(re), i = clean(im);
            if (i == 0) return Evaluator.format(r);
            String imag = Math.abs(i) == 1.0 ? "i" : Evaluator.format(Math.abs(i)) + "i";
            if (r == 0) return (i < 0 ? "-" : "") + imag;
            return Evaluator.format(r) + (i < 0 ? " − " : " + ") + imag;
        }
    }

    // ------------------------------------------------------------------ units

    public static final String[] UNIT_CATEGORIES = {
            "Length", "Mass", "Temperature", "Time", "Data", "Speed", "Area", "Volume"
    };

    private static final String[][] UNIT_NAMES = {
            {"mm", "cm", "m", "km", "inch", "ft", "yard", "mile"},
            {"mg", "g", "kg", "tonne", "oz", "lb"},
            {"°C", "°F", "K"},
            {"ms", "s", "min", "hour", "day", "week"},
            {"bit", "byte", "KB", "MB", "GB", "TB"},
            {"m/s", "km/h", "mph", "knot"},
            {"cm²", "m²", "km²", "hectare", "acre", "ft²"},
            {"ml", "litre", "m³", "gallon (US)", "cup (US)"}
    };

    /** Factor to the category base unit (temperature handled separately). */
    private static final double[][] UNIT_FACTORS = {
            {0.001, 0.01, 1, 1000, 0.0254, 0.3048, 0.9144, 1609.344},
            {0.000001, 0.001, 1, 1000, 0.028349523125, 0.45359237},
            {1, 1, 1},
            {0.001, 1, 60, 3600, 86400, 604800},
            {0.125, 1, 1024, 1048576, 1073741824.0, 1099511627776.0},
            {1, 1.0 / 3.6, 0.44704, 0.5144444444444445},
            {0.0001, 1, 1e6, 10000, 4046.8564224, 0.09290304},
            {0.001, 1, 1000, 3.785411784, 0.2365882365}
    };

    public static String[] unitNames(int category) { return UNIT_NAMES[category]; }

    public static double convertUnit(int category, int from, int to, double value) {
        if (category == 2) { // temperature via Celsius
            double celsius;
            if (from == 0) celsius = value;
            else if (from == 1) celsius = (value - 32) * 5.0 / 9.0;
            else celsius = value - 273.15;
            if (to == 0) return celsius;
            if (to == 1) return celsius * 9.0 / 5.0 + 32;
            return celsius + 273.15;
        }
        return value * UNIT_FACTORS[category][from] / UNIT_FACTORS[category][to];
    }

    // -------------------------------------------------------------- constants

    public static final String[][] CONSTANTS = {
            {"π  pi", "3.14159265358979"},
            {"e  Euler's number", "2.71828182845905"},
            {"φ  golden ratio", "1.61803398874989"},
            {"√2", "1.41421356237310"},
            {"c  speed of light (m/s)", "299792458"},
            {"g  gravity (m/s²)", "9.80665"},
            {"h  Planck (J·s)", "6.62607015e-34"},
            {"k  Boltzmann (J/K)", "1.380649e-23"},
            {"Nₐ  Avogadro (/mol)", "6.02214076e23"},
            {"R  gas constant (J/mol·K)", "8.314462618"},
            {"e⁻  electron charge (C)", "1.602176634e-19"},
            {"mₑ  electron mass (kg)", "9.1093837015e-31"},
            {"G  gravitation (SI)", "6.67430e-11"},
            {"atm  atmosphere (Pa)", "101325"},
            {"cal  calorie (J)", "4.184"},
    };

    public static List<Double> asList(double... values) {
        List<Double> out = new ArrayList<Double>();
        for (double v : values) out.add(v);
        return out;
    }

    public static double[] toArray(List<Double> values) {
        double[] out = new double[values.size()];
        for (int i = 0; i < values.size(); i++) out[i] = values.get(i);
        return out;
    }

    public static String joinDoubles(List<Double> values, String sep) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) sb.append(sep);
            sb.append(Evaluator.format(clean(values.get(i))));
        }
        return sb.toString();
    }

    public static boolean approxEqual(double a, double b, double eps) {
        return Math.abs(a - b) <= eps;
    }

    public static double[] sortedCopy(double[] values) {
        double[] copy = Arrays.copyOf(values, values.length);
        Arrays.sort(copy);
        return copy;
    }
}
