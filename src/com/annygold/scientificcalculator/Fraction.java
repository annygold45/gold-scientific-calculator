package com.annygold.scientificcalculator;

import java.math.BigDecimal;
import java.math.BigInteger;

/** Exact rational number backed by BigInteger. Always stored reduced, den > 0. */
public final class Fraction implements Comparable<Fraction> {
    public static final Fraction ZERO = new Fraction(BigInteger.ZERO, BigInteger.ONE);
    public static final Fraction ONE = new Fraction(BigInteger.ONE, BigInteger.ONE);

    private final BigInteger num;
    private final BigInteger den;

    public Fraction(BigInteger num, BigInteger den) {
        if (den.signum() == 0) throw new ArithmeticException("Division by zero");
        if (den.signum() < 0) { num = num.negate(); den = den.negate(); }
        BigInteger g = num.gcd(den);
        if (g.compareTo(BigInteger.ONE) > 0) { num = num.divide(g); den = den.divide(g); }
        if (num.signum() == 0) den = BigInteger.ONE;
        this.num = num;
        this.den = den;
    }

    public Fraction(long num, long den) {
        this(BigInteger.valueOf(num), BigInteger.valueOf(den));
    }

    public static Fraction of(long value) { return new Fraction(value, 1); }

    /** Exact conversion of a decimal string such as "1.25", "-0.5", "1.5e3", ".75". */
    public static Fraction fromDecimalString(String s) {
        s = s.trim();
        BigDecimal bd = new BigDecimal(s);
        int scale = bd.scale();
        BigInteger unscaled = bd.unscaledValue();
        if (scale >= 0) {
            return new Fraction(unscaled, BigInteger.TEN.pow(scale));
        }
        return new Fraction(unscaled.multiply(BigInteger.TEN.pow(-scale)), BigInteger.ONE);
    }

    /** Best exact fraction for a double only if it is a short decimal; else null. */
    public static Fraction fromDoubleExact(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return null;
        try {
            Fraction f = fromDecimalString(BigDecimal.valueOf(v).toPlainString());
            // Reject long binary-float expansions masquerading as decimals.
            if (f.den.compareTo(BigInteger.TEN.pow(12)) > 0) return null;
            return f;
        } catch (RuntimeException e) {
            return null;
        }
    }

    public BigInteger numerator() { return num; }
    public BigInteger denominator() { return den; }
    public boolean isInteger() { return den.equals(BigInteger.ONE); }
    public int signum() { return num.signum(); }

    public Fraction add(Fraction o) {
        return new Fraction(num.multiply(o.den).add(o.num.multiply(den)), den.multiply(o.den));
    }
    public Fraction subtract(Fraction o) {
        return new Fraction(num.multiply(o.den).subtract(o.num.multiply(den)), den.multiply(o.den));
    }
    public Fraction multiply(Fraction o) {
        return new Fraction(num.multiply(o.num), den.multiply(o.den));
    }
    public Fraction divide(Fraction o) {
        if (o.num.signum() == 0) throw new ArithmeticException("Division by zero");
        return new Fraction(num.multiply(o.den), den.multiply(o.num));
    }
    public Fraction negate() { return new Fraction(num.negate(), den); }
    public Fraction abs() { return num.signum() < 0 ? negate() : this; }
    public Fraction reciprocal() {
        if (num.signum() == 0) throw new ArithmeticException("Division by zero");
        return new Fraction(den, num);
    }

    public Fraction powInt(int exp) {
        if (exp == 0) return ONE;
        if (exp > 0) return new Fraction(num.pow(exp), den.pow(exp));
        if (num.signum() == 0) throw new ArithmeticException("Division by zero");
        return new Fraction(den.pow(-exp), num.pow(-exp));
    }

    /** Exact square root if numerator and denominator are perfect squares, else null. */
    public Fraction sqrtExact() {
        if (num.signum() < 0) return null;
        BigInteger n = intSqrt(num);
        BigInteger d = intSqrt(den);
        if (n == null || d == null) return null;
        return new Fraction(n, d);
    }

    /** Exact cube root if numerator and denominator are perfect cubes, else null. */
    public Fraction cbrtExact() {
        BigInteger n = intCbrt(num);
        BigInteger d = intCbrt(den);
        if (n == null || d == null) return null;
        return new Fraction(n, d);
    }

    static BigInteger intSqrt(BigInteger v) {
        if (v.signum() < 0) return null;
        if (v.signum() == 0) return BigInteger.ZERO;
        BigInteger x = BigInteger.ONE.shiftLeft((v.bitLength() + 1) / 2);
        while (true) {
            BigInteger y = x.add(v.divide(x)).shiftRight(1);
            if (y.compareTo(x) >= 0) break;
            x = y;
        }
        return x.multiply(x).equals(v) ? x : null;
    }

    static BigInteger intCbrt(BigInteger v) {
        boolean neg = v.signum() < 0;
        BigInteger a = v.abs();
        if (a.signum() == 0) return BigInteger.ZERO;
        BigInteger x = BigInteger.ONE.shiftLeft((a.bitLength() + 2) / 3);
        while (true) {
            BigInteger y = x.shiftLeft(1).add(a.divide(x.multiply(x)))
                    .divide(BigInteger.valueOf(3));
            if (y.compareTo(x) >= 0) break;
            x = y;
        }
        for (long d = -2; d <= 2; d++) {
            BigInteger c = x.add(BigInteger.valueOf(d));
            if (c.signum() >= 0 && c.pow(3).equals(a)) {
                return neg ? c.negate() : c;
            }
        }
        return null;
    }

    public double doubleValue() {
        return num.doubleValue() / den.doubleValue();
    }

    /** "5/6", "-3", "7/2" */
    public String toImproperString() {
        if (isInteger()) return num.toString();
        return num + "/" + den;
    }

    /** "1 2/3", "-1 2/3", "5/6", "-3" */
    public String toMixedString() {
        if (isInteger()) return num.toString();
        BigInteger[] qr = num.abs().divideAndRemainder(den);
        if (qr[0].signum() == 0) return toImproperString();
        String sign = num.signum() < 0 ? "-" : "";
        return sign + qr[0] + " " + qr[1] + "/" + den;
    }

    @Override public String toString() { return toImproperString(); }

    @Override public int compareTo(Fraction o) {
        return num.multiply(o.den).compareTo(o.num.multiply(den));
    }
    @Override public boolean equals(Object o) {
        if (!(o instanceof Fraction)) return false;
        Fraction f = (Fraction) o;
        return num.equals(f.num) && den.equals(f.den);
    }
    @Override public int hashCode() { return num.hashCode() * 31 + den.hashCode(); }
}
