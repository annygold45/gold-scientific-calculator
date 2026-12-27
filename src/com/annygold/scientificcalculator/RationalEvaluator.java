package com.annygold.scientificcalculator;

import java.math.BigInteger;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;

/**
 * Exact rational evaluation of the same expression language as {@link Evaluator}.
 * Anything irrational / transcendental raises {@link NotRational}, and the caller
 * falls back to decimal evaluation. Genuine errors (division by zero, incomplete
 * expression) raise {@link Evaluator.CalcException} just like the decimal parser.
 */
public final class RationalEvaluator {

    public static final class NotRational extends Exception {
        public NotRational(String message) { super(message); }
    }

    private final String input;
    private final Fraction ans;
    private final boolean hasAns;
    private final Map<String, Fraction> vars;
    private int pos;

    private RationalEvaluator(String input, Fraction ans, boolean hasAns,
                              Map<String, Fraction> vars) {
        this.input = input == null ? "" : input;
        this.ans = ans;
        this.hasAns = hasAns;
        this.vars = vars == null ? Collections.<String, Fraction>emptyMap() : vars;
    }

    public static Fraction evaluate(String input, Fraction ans, boolean hasAns,
                                    Map<String, Fraction> vars)
            throws Evaluator.CalcException, NotRational {
        RationalEvaluator p = new RationalEvaluator(normalize(input), ans, hasAns, vars);
        p.skipSpaces();
        if (p.atEnd()) throw new Evaluator.CalcException("Empty expression");
        Fraction value = p.parseExpression();
        p.skipSpaces();
        if (!p.atEnd()) throw new Evaluator.CalcException("Unexpected '" + p.peek() + "'");
        return value;
    }

    private static String normalize(String s) {
        if (s == null) return "";
        return s.replace("sin⁻¹", "asin")
                .replace("cos⁻¹", "acos")
                .replace("tan⁻¹", "atan")
                .replace('×', '*')
                .replace('÷', '/')
                .replace('−', '-')
                .replace('–', '-')
                .replace("∛", "cbrt")
                .replace("√", "sqrt")
                .replace("π", "pi")
                .replace("τ", "tau");
    }

    private Fraction parseExpression() throws Evaluator.CalcException, NotRational {
        Fraction value = parseTerm();
        while (true) {
            skipSpaces();
            if (consume('+')) value = value.add(parseTerm());
            else if (consume('-')) value = value.subtract(parseTerm());
            else return value;
        }
    }

    private Fraction parseTerm() throws Evaluator.CalcException, NotRational {
        Fraction value = parseFactor();
        while (true) {
            skipSpaces();
            if (consume('*')) {
                value = value.multiply(parseFactor());
            } else if (consume('/')) {
                Fraction divisor = parseFactor();
                if (divisor.signum() == 0) {
                    throw new Evaluator.CalcException("Division by zero");
                }
                value = value.divide(divisor);
            } else if (startsPrimary()) {
                value = value.multiply(parseFactor());
            } else {
                return value;
            }
        }
    }

    private Fraction parseFactor() throws Evaluator.CalcException, NotRational {
        skipSpaces();
        if (consume('+')) return parseFactor();
        if (consume('-')) return parseFactor().negate();
        return parsePower();
    }

    private Fraction parsePower() throws Evaluator.CalcException, NotRational {
        Fraction base = parsePostfix();
        skipSpaces();
        if (consume('^')) {
            Fraction exp = parseFactor();
            return power(base, exp);
        }
        return base;
    }

    private Fraction power(Fraction base, Fraction exp)
            throws Evaluator.CalcException, NotRational {
        if (exp.isInteger()) {
            BigInteger e = exp.numerator();
            if (e.abs().compareTo(BigInteger.valueOf(1000)) > 0) {
                throw new NotRational("Exponent too large for exact fraction");
            }
            try {
                return base.powInt(e.intValue());
            } catch (ArithmeticException ex) {
                throw new Evaluator.CalcException("Division by zero");
            }
        }
        // Fractional exponent with denominator 2 or 3 can still be exact.
        if (exp.denominator().equals(BigInteger.valueOf(2))) {
            Fraction root = base.sqrtExact();
            if (root == null) throw new NotRational("Irrational square root");
            return power(root, Fraction.of(exp.numerator().longValue()));
        }
        if (exp.denominator().equals(BigInteger.valueOf(3))) {
            Fraction root = base.cbrtExact();
            if (root == null) throw new NotRational("Irrational cube root");
            return power(root, Fraction.of(exp.numerator().longValue()));
        }
        if (base.signum() < 0) throw new Evaluator.CalcException("Invalid power");
        throw new NotRational("Non-integer power");
    }

    private Fraction parsePostfix() throws Evaluator.CalcException, NotRational {
        Fraction value = parsePrimary();
        while (true) {
            skipSpaces();
            if (consume('!')) {
                value = factorial(value);
            } else if (consume('%')) {
                value = value.divide(Fraction.of(100));
            } else if (consume('²')) {
                value = value.multiply(value);
            } else if (consume('³')) {
                value = value.multiply(value).multiply(value);
            } else {
                return value;
            }
        }
    }

    private Fraction factorial(Fraction value) throws Evaluator.CalcException, NotRational {
        if (!value.isInteger()) throw new NotRational("Non-integer factorial");
        BigInteger n = value.numerator();
        if (n.signum() < 0) {
            throw new Evaluator.CalcException("Factorial of a negative integer");
        }
        if (n.compareTo(BigInteger.valueOf(100)) > 0) {
            throw new NotRational("Factorial too large for exact fraction");
        }
        BigInteger result = BigInteger.ONE;
        for (long i = 2; i <= n.longValue(); i++) {
            result = result.multiply(BigInteger.valueOf(i));
        }
        return new Fraction(result, BigInteger.ONE);
    }

    private Fraction parsePrimary() throws Evaluator.CalcException, NotRational {
        skipSpaces();
        if (atEnd()) throw new Evaluator.CalcException("Incomplete expression");
        char c = peek();

        if (c == '(') {
            pos++;
            Fraction value = parseExpression();
            skipSpaces();
            if (!consume(')')) {
                throw new Evaluator.CalcException("Missing closing parenthesis");
            }
            return maybeFraction(value);
        }
        if (Character.isDigit(c) || c == '.') {
            return maybeFraction(parseNumber());
        }
        if (Character.isLetter(c)) {
            String name = parseName();
            if ("pi".equals(name) || "tau".equals(name) || "e".equals(name)
                    || "phi".equals(name)) {
                throw new NotRational("Irrational constant");
            }
            if ("ans".equals(name)) {
                if (!hasAns) throw new Evaluator.CalcException("No previous answer");
                if (ans == null) throw new NotRational("ANS is not an exact fraction");
                return ans;
            }
            if (vars.containsKey(name)) {
                Fraction v = vars.get(name);
                if (v == null) throw new NotRational("Variable " + name + " is not exact");
                return v;
            }
            if (Evaluator.isVariableName(name)) return Fraction.ZERO;
            if (isFunction(name)) {
                skipSpaces();
                if (!consume('(')) {
                    throw new Evaluator.CalcException(name + " needs parentheses");
                }
                Fraction arg = parseExpression();
                skipSpaces();
                if (!consume(')')) {
                    throw new Evaluator.CalcException("Missing closing parenthesis");
                }
                return applyFunction(name, arg);
            }
            throw new Evaluator.CalcException("Unknown name '" + name + "'");
        }
        throw new Evaluator.CalcException("Unexpected '" + c + "'");
    }

    private Fraction applyFunction(String name, Fraction arg)
            throws Evaluator.CalcException, NotRational {
        if ("abs".equals(name)) return arg.abs();
        if ("sqrt".equals(name)) {
            if (arg.signum() < 0) {
                throw new Evaluator.CalcException("Square root of a negative number");
            }
            Fraction r = arg.sqrtExact();
            if (r == null) throw new NotRational("Irrational square root");
            return r;
        }
        if ("cbrt".equals(name)) {
            Fraction r = arg.cbrtExact();
            if (r == null) throw new NotRational("Irrational cube root");
            return r;
        }
        if ("floor".equals(name)) {
            return Fraction.of((long) Math.floor(arg.doubleValue()));
        }
        if ("ceil".equals(name)) {
            return Fraction.of((long) Math.ceil(arg.doubleValue()));
        }
        if ("ln".equals(name) || "log".equals(name) || "log10".equals(name)
                || "log2".equals(name)) {
            if (arg.signum() <= 0) throw new Evaluator.CalcException("log domain error");
            if (arg.equals(Fraction.ONE)) return Fraction.ZERO;
            throw new NotRational("Transcendental logarithm");
        }
        if ("sin".equals(name) || "cos".equals(name) || "tan".equals(name)
                || "asin".equals(name) || "acos".equals(name) || "atan".equals(name)
                || "sinh".equals(name) || "cosh".equals(name) || "tanh".equals(name)
                || "asinh".equals(name) || "acosh".equals(name) || "atanh".equals(name)
                || "exp".equals(name) || "gamma".equals(name)) {
            if (arg.signum() == 0 && ("sin".equals(name) || "tan".equals(name)
                    || "asin".equals(name) || "atan".equals(name)
                    || "sinh".equals(name) || "tanh".equals(name)
                    || "asinh".equals(name) || "atanh".equals(name))) {
                return Fraction.ZERO;
            }
            if (arg.signum() == 0 && ("cos".equals(name) || "cosh".equals(name)
                    || "exp".equals(name))) {
                return Fraction.ONE;
            }
            throw new NotRational("Transcendental function");
        }
        throw new Evaluator.CalcException("Unknown function '" + name + "'");
    }

    private boolean isFunction(String name) {
        return "sin".equals(name) || "cos".equals(name) || "tan".equals(name)
                || "asin".equals(name) || "acos".equals(name) || "atan".equals(name)
                || "ln".equals(name) || "log".equals(name) || "log10".equals(name)
                || "sqrt".equals(name) || "abs".equals(name)
                || "cbrt".equals(name) || "exp".equals(name)
                || "sinh".equals(name) || "cosh".equals(name) || "tanh".equals(name)
                || "asinh".equals(name) || "acosh".equals(name) || "atanh".equals(name)
                || "log2".equals(name) || "floor".equals(name) || "ceil".equals(name)
                || "gamma".equals(name);
    }

    private Fraction maybeFraction(Fraction first)
            throws Evaluator.CalcException, NotRational {
        skipSpaces();
        if (!consume('┘')) return first;
        Fraction second = parseFractionPart();
        skipSpaces();
        if (consume('┘')) {
            Fraction third = parseFractionPart();
            if (third.signum() == 0) {
                throw new Evaluator.CalcException("Division by zero");
            }
            Fraction part = second.divide(third).abs();
            return first.signum() < 0 ? first.subtract(part) : first.add(part);
        }
        if (second.signum() == 0) {
            throw new Evaluator.CalcException("Division by zero");
        }
        return first.divide(second);
    }

    private Fraction parseFractionPart() throws Evaluator.CalcException, NotRational {
        skipSpaces();
        if (consume('(')) {
            Fraction v = parseExpression();
            skipSpaces();
            if (!consume(')')) {
                throw new Evaluator.CalcException("Missing closing parenthesis");
            }
            return v;
        }
        if (consume('-')) return parseFractionPart().negate();
        if (consume('+')) return parseFractionPart();
        if (!atEnd() && (Character.isDigit(peek()) || peek() == '.')) {
            return parseNumber();
        }
        throw new Evaluator.CalcException("Incomplete fraction");
    }

    private Fraction parseNumber() throws Evaluator.CalcException {
        int start = pos;
        boolean seenDigit = false;
        boolean seenDot = false;
        while (!atEnd()) {
            char c = peek();
            if (Character.isDigit(c)) { seenDigit = true; pos++; }
            else if (c == '.' && !seenDot) { seenDot = true; pos++; }
            else break;
        }
        if (!seenDigit) throw new Evaluator.CalcException("Invalid number");
        if (!atEnd() && (peek() == 'e' || peek() == 'E')) {
            int look = pos + 1;
            if (look < input.length()
                    && (input.charAt(look) == '+' || input.charAt(look) == '-')) look++;
            if (look < input.length() && Character.isDigit(input.charAt(look))) {
                pos = look;
                while (!atEnd() && Character.isDigit(peek())) pos++;
            }
        }
        try {
            return Fraction.fromDecimalString(input.substring(start, pos));
        } catch (RuntimeException ex) {
            throw new Evaluator.CalcException("Invalid number");
        }
    }

    private String parseName() {
        int start = pos;
        while (!atEnd() && (Character.isLetter(peek()) || Character.isDigit(peek()))) pos++;
        return input.substring(start, pos).toLowerCase(Locale.US);
    }

    private boolean startsPrimary() {
        if (atEnd()) return false;
        char c = peek();
        return Character.isDigit(c) || c == '.' || c == '(' || Character.isLetter(c);
    }
    private boolean atEnd() { return pos >= input.length(); }
    private char peek() { return input.charAt(pos); }
    private boolean consume(char expected) {
        if (!atEnd() && input.charAt(pos) == expected) { pos++; return true; }
        return false;
    }
    private void skipSpaces() {
        while (!atEnd() && Character.isWhitespace(input.charAt(pos))) pos++;
    }
}
