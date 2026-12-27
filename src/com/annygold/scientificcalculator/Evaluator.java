package com.annygold.scientificcalculator;

import java.util.Collections;
import java.util.Locale;
import java.util.Map;

/**
 * Small, dependency-free scientific expression evaluator.
 *
 * Grammar (highest precedence last in this list):
 *   expression := term (('+' | '-') term)*
 *   term       := factor (('*' | '/' | implicit) factor)*
 *   factor     := ('+' | '-') factor | power
 *   power      := postfix ('^' factor)?          // right-associative
 *   postfix    := primary ('!' | '%' | '²')*
 *   primary    := number | constant | function '(' expression ')'
 *                 | '(' expression ')'
 *
 * Percent is a postfix operator: 50% = 0.5, so 200*10% = 20.
 */
public final class Evaluator {

    public static final class CalcException extends Exception {
        public CalcException(String message) {
            super(message);
        }
    }

    public static final int ANGLE_DEG = 0;
    public static final int ANGLE_RAD = 1;
    public static final int ANGLE_GRAD = 2;

    private final String input;
    private final boolean degreeMode;
    private final int angleMode;
    private final double ans;
    private final boolean hasAns;
    private final Map<String, Double> vars;
    private int pos;

    private Evaluator(String input, int angleMode, double ans, boolean hasAns,
                      Map<String, Double> vars) {
        this.input = input == null ? "" : input;
        this.angleMode = angleMode;
        this.degreeMode = angleMode == ANGLE_DEG;
        this.ans = ans;
        this.hasAns = hasAns;
        this.vars = vars == null ? Collections.<String, Double>emptyMap() : vars;
    }

    public static double evaluate(String input, boolean degreeMode, double ans, boolean hasAns)
            throws CalcException {
        return evaluate(input, degreeMode ? ANGLE_DEG : ANGLE_RAD, ans, hasAns, null);
    }

    public static double evaluate(String input, int angleMode, double ans, boolean hasAns,
                                  Map<String, Double> vars) throws CalcException {
        Evaluator parser = new Evaluator(normalize(input), angleMode, ans, hasAns, vars);
        parser.skipSpaces();
        if (parser.atEnd()) {
            throw new CalcException("Empty expression");
        }
        double value = parser.parseExpression();
        parser.skipSpaces();
        if (!parser.atEnd()) {
            throw new CalcException("Unexpected '" + parser.peek() + "'");
        }
        return requireFinite(value);
    }

    /** Accept the display symbols used by the keypad as well as plain ASCII. */
    private static String normalize(String s) {
        if (s == null) return "";
        return s.replace("sin⁻¹", "asin")
                .replace("cos⁻¹", "acos")
                .replace("tan⁻¹", "atan")
                .replace('×', '*')
                .replace('÷', '/')
                .replace('−', '-')
                .replace('–', '-')
                .replace("sinh⁻¹", "asinh")
                .replace("cosh⁻¹", "acosh")
                .replace("tanh⁻¹", "atanh")
                .replace("∛", "cbrt")
                .replace("√", "sqrt")
                .replace("π", "pi")
                .replace("τ", "tau");
    }

    // ------------------------------------------------------------------ grammar

    private double parseExpression() throws CalcException {
        double value = parseTerm();
        while (true) {
            skipSpaces();
            if (consume('+')) {
                value += parseTerm();
            } else if (consume('-')) {
                value -= parseTerm();
            } else {
                return requireFinite(value);
            }
        }
    }

    private double parseTerm() throws CalcException {
        double value = parseFactor();
        while (true) {
            skipSpaces();
            if (consume('*')) {
                value *= parseFactor();
            } else if (consume('/')) {
                double divisor = parseFactor();
                if (divisor == 0.0) {
                    throw new CalcException("Division by zero");
                }
                value /= divisor;
            } else if (startsPrimary()) {
                // Implicit multiplication: 2pi, 2(3+4), (2)(3), 3sin(30), 2ANS
                value *= parseFactor();
            } else {
                return requireFinite(value);
            }
        }
    }

    private double parseFactor() throws CalcException {
        skipSpaces();
        if (consume('+')) {
            return parseFactor();
        }
        if (consume('-')) {
            // Unary minus binds looser than power: -2^2 = -(2^2) = -4.
            return -parseFactor();
        }
        return parsePower();
    }

    private double parsePower() throws CalcException {
        double base = parsePostfix();
        skipSpaces();
        if (consume('^')) {
            // parseFactor on the right gives right-associativity (2^3^2 = 512)
            // and allows negative exponents (2^-2 = 0.25).
            double exponent = parseFactor();
            if (base == 0.0 && exponent < 0.0) {
                throw new CalcException("Division by zero");
            }
            if (base < 0.0 && exponent != Math.floor(exponent)) {
                throw new CalcException("Invalid power");
            }
            return requireFinite(Math.pow(base, exponent));
        }
        return base;
    }

    private double parsePostfix() throws CalcException {
        double value = parsePrimary();
        while (true) {
            skipSpaces();
            if (consume('!')) {
                value = factorial(value);
            } else if (consume('%')) {
                value = value / 100.0;
            } else if (consume('²')) {
                value = requireFinite(value * value);
            } else if (consume('³')) {
                value = requireFinite(value * value * value);
            } else {
                return value;
            }
        }
    }

    private double parsePrimary() throws CalcException {
        skipSpaces();
        if (atEnd()) {
            throw new CalcException("Incomplete expression");
        }

        char c = peek();

        if (c == '(') {
            pos++;
            double value = parseExpression();
            skipSpaces();
            if (!consume(')')) {
                throw new CalcException("Missing closing parenthesis");
            }
            return maybeFraction(value);
        }

        if (Character.isDigit(c) || c == '.') {
            return maybeFraction(parseNumber());
        }

        if (Character.isLetter(c)) {
            String name = parseName();
            if ("pi".equals(name)) return Math.PI;
            if ("tau".equals(name)) return Math.PI * 2.0;
            if ("e".equals(name)) return Math.E;
            if ("ans".equals(name)) {
                if (!hasAns) throw new CalcException("No previous answer");
                return ans;
            }
            if ("phi".equals(name)) return (1.0 + Math.sqrt(5.0)) / 2.0;
            if (vars.containsKey(name)) {
                Double v = vars.get(name);
                return v == null ? 0.0 : requireFinite(v);
            }
            if (isVariableName(name)) {
                return 0.0; // Casio-style variables default to 0
            }
            if (isFunction(name)) {
                skipSpaces();
                if (!consume('(')) {
                    throw new CalcException(name + " needs parentheses");
                }
                double arg = parseExpression();
                skipSpaces();
                if (!consume(')')) {
                    throw new CalcException("Missing closing parenthesis");
                }
                return applyFunction(name, arg);
            }
            throw new CalcException("Unknown name '" + name + "'");
        }

        throw new CalcException("Unexpected '" + c + "'");
    }

    // ------------------------------------------------------------------ helpers

    public static boolean isVariableName(String name) {
        return "a".equals(name) || "b".equals(name) || "c".equals(name)
                || "d".equals(name) || "x".equals(name) || "y".equals(name)
                || "m".equals(name);
    }

    /**
     * Fraction template entry with the ┘ separator:
     *   1┘2     = 1/2        (simple fraction)
     *   1┘2┘3   = 1 + 2/3    (mixed fraction)
     * Parts may be parenthesised expressions: (1+2)┘(3+4).
     */
    private double maybeFraction(double first) throws CalcException {
        skipSpaces();
        if (!consume('┘')) return first;
        double second = parseFractionPart();
        skipSpaces();
        if (consume('┘')) {
            double third = parseFractionPart();
            if (third == 0.0) throw new CalcException("Division by zero");
            double sign = first < 0 ? -1.0 : 1.0;
            return requireFinite(first + sign * Math.abs(second / third));
        }
        if (second == 0.0) throw new CalcException("Division by zero");
        return requireFinite(first / second);
    }

    private double parseFractionPart() throws CalcException {
        skipSpaces();
        if (consume('(')) {
            double v = parseExpression();
            skipSpaces();
            if (!consume(')')) throw new CalcException("Missing closing parenthesis");
            return v;
        }
        if (consume('-')) return -parseFractionPart();
        if (consume('+')) return parseFractionPart();
        if (!atEnd() && (Character.isDigit(peek()) || peek() == '.')) {
            return parseNumber();
        }
        throw new CalcException("Incomplete fraction");
    }

    private double angleToRadians(double arg) {
        if (angleMode == ANGLE_DEG) return Math.toRadians(arg);
        if (angleMode == ANGLE_GRAD) return arg * Math.PI / 200.0;
        return arg;
    }

    private double radiansToAngle(double rad) {
        if (angleMode == ANGLE_DEG) return Math.toDegrees(rad);
        if (angleMode == ANGLE_GRAD) return rad * 200.0 / Math.PI;
        return rad;
    }

    private double parseNumber() throws CalcException {
        int start = pos;
        boolean seenDigit = false;
        boolean seenDot = false;
        while (!atEnd()) {
            char c = peek();
            if (Character.isDigit(c)) {
                seenDigit = true;
                pos++;
            } else if (c == '.' && !seenDot) {
                seenDot = true;
                pos++;
            } else {
                break;
            }
        }
        if (!seenDigit) {
            throw new CalcException("Invalid number");
        }
        // Scientific notation, e.g. 1.5e3 or 2E-4. A bare 'e' with no digits
        // after it is Euler's number instead (2e = 2 * e).
        if (!atEnd() && (peek() == 'e' || peek() == 'E')) {
            int look = pos + 1;
            if (look < input.length() && (input.charAt(look) == '+' || input.charAt(look) == '-')) {
                look++;
            }
            if (look < input.length() && Character.isDigit(input.charAt(look))) {
                pos = look;
                while (!atEnd() && Character.isDigit(peek())) pos++;
            }
        }
        try {
            return requireFinite(Double.parseDouble(input.substring(start, pos)));
        } catch (NumberFormatException ex) {
            throw new CalcException("Invalid number");
        }
    }

    private String parseName() {
        int start = pos;
        while (!atEnd() && (Character.isLetter(peek()) || Character.isDigit(peek()))) {
            pos++;
        }
        return input.substring(start, pos).toLowerCase(Locale.US);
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

    private double applyFunction(String name, double arg) throws CalcException {
        double result;
        if ("sin".equals(name)) {
            result = Math.sin(angleToRadians(arg));
        } else if ("cos".equals(name)) {
            result = Math.cos(angleToRadians(arg));
        } else if ("tan".equals(name)) {
            double radians = angleToRadians(arg);
            if (Math.abs(Math.cos(radians)) < 1e-15) {
                throw new CalcException("tan is undefined here");
            }
            result = Math.tan(radians);
        } else if ("asin".equals(name)) {
            if (arg < -1.0 || arg > 1.0) throw new CalcException("asin domain error");
            result = radiansToAngle(Math.asin(arg));
        } else if ("acos".equals(name)) {
            if (arg < -1.0 || arg > 1.0) throw new CalcException("acos domain error");
            result = radiansToAngle(Math.acos(arg));
        } else if ("atan".equals(name)) {
            result = radiansToAngle(Math.atan(arg));
        } else if ("ln".equals(name)) {
            if (arg <= 0.0) throw new CalcException("ln domain error");
            result = Math.log(arg);
        } else if ("log".equals(name) || "log10".equals(name)) {
            if (arg <= 0.0) throw new CalcException("log domain error");
            result = Math.log10(arg);
        } else if ("sqrt".equals(name)) {
            if (arg < 0.0) throw new CalcException("Square root of a negative number");
            result = Math.sqrt(arg);
        } else if ("abs".equals(name)) {
            result = Math.abs(arg);
        } else if ("cbrt".equals(name)) {
            result = Math.cbrt(arg);
        } else if ("exp".equals(name)) {
            result = Math.exp(arg);
        } else if ("sinh".equals(name)) {
            result = Math.sinh(arg);
        } else if ("cosh".equals(name)) {
            result = Math.cosh(arg);
        } else if ("tanh".equals(name)) {
            result = Math.tanh(arg);
        } else if ("asinh".equals(name)) {
            result = Math.log(arg + Math.sqrt(arg * arg + 1.0));
        } else if ("acosh".equals(name)) {
            if (arg < 1.0) throw new CalcException("acosh domain error");
            result = Math.log(arg + Math.sqrt(arg * arg - 1.0));
        } else if ("atanh".equals(name)) {
            if (arg <= -1.0 || arg >= 1.0) throw new CalcException("atanh domain error");
            result = 0.5 * Math.log((1.0 + arg) / (1.0 - arg));
        } else if ("log2".equals(name)) {
            if (arg <= 0.0) throw new CalcException("log domain error");
            result = Math.log(arg) / Math.log(2.0);
        } else if ("floor".equals(name)) {
            result = Math.floor(arg);
        } else if ("ceil".equals(name)) {
            result = Math.ceil(arg);
        } else if ("gamma".equals(name)) {
            if (arg <= 0 && arg == Math.floor(arg)) {
                throw new CalcException("Gamma domain error");
            }
            if (arg > 171) throw new CalcException("Result too large");
            result = gamma(arg);
        } else {
            throw new CalcException("Unknown function '" + name + "'");
        }
        // Snap tiny trig residues (sin(180) in DEG) to a clean zero.
        if (Math.abs(result) < 1e-15) result = 0.0;
        return requireFinite(result);
    }

    private double factorial(double value) throws CalcException {
        if (value < 0.0 && value == Math.floor(value)) {
            throw new CalcException("Factorial of a negative integer");
        }
        if (value > 170.0) {
            throw new CalcException("Factorial too large");
        }
        double result;
        if (value == Math.floor(value)) {
            result = 1.0;
            for (int i = 2; i <= (int) value; i++) {
                result *= i;
            }
        } else {
            result = gamma(value + 1.0);
        }
        return requireFinite(result);
    }

    /** Lanczos approximation, so 0.5! also works. */
    private static double gamma(double x) {
        double[] p = {
                676.5203681218851, -1259.1392167224028, 771.32342877765313,
                -176.61502916214059, 12.507343278686905, -0.13857109526572012,
                9.9843695780195716e-6, 1.5056327351493116e-7
        };
        if (x < 0.5) {
            return Math.PI / (Math.sin(Math.PI * x) * gamma(1.0 - x));
        }
        x -= 1.0;
        double a = 0.99999999999980993;
        double t = x + 7.5;
        for (int i = 0; i < p.length; i++) {
            a += p[i] / (x + i + 1.0);
        }
        return Math.sqrt(2.0 * Math.PI) * Math.pow(t, x + 0.5) * Math.exp(-t) * a;
    }

    private static double requireFinite(double value) throws CalcException {
        if (Double.isNaN(value)) {
            throw new CalcException("Invalid calculation");
        }
        if (Double.isInfinite(value)) {
            throw new CalcException("Result too large");
        }
        return value;
    }

    private boolean startsPrimary() {
        if (atEnd()) return false;
        char c = peek();
        return Character.isDigit(c) || c == '.' || c == '(' || Character.isLetter(c);
    }

    private boolean atEnd() {
        return pos >= input.length();
    }

    private char peek() {
        return input.charAt(pos);
    }

    private boolean consume(char expected) {
        if (!atEnd() && input.charAt(pos) == expected) {
            pos++;
            return true;
        }
        return false;
    }

    private void skipSpaces() {
        while (!atEnd() && Character.isWhitespace(input.charAt(pos))) {
            pos++;
        }
    }

    // ------------------------------------------------------------------ display

    /** Clean display formatting: integers without ".0", otherwise up to 12 sig. digits. */
    public static String format(double value) {
        if (value == 0.0) return "0";
        double rounded = Math.rint(value);
        if (Math.abs(value - rounded) < 1e-10 && Math.abs(rounded) < 1e15) {
            return String.format(Locale.US, "%.0f", rounded);
        }
        String s = String.format(Locale.US, "%.12g", value);
        if (s.contains("e") || s.contains("E")) {
            int eIndex = Math.max(s.indexOf('e'), s.indexOf('E'));
            String mantissa = trimZeros(s.substring(0, eIndex));
            String exponent = s.substring(eIndex + 1);
            // Drop a leading '+' and leading zeros in the exponent: 1e+07 -> 1e7
            int exp = Integer.parseInt(exponent);
            return mantissa + "e" + exp;
        }
        return trimZeros(s);
    }

    private static String trimZeros(String s) {
        if (!s.contains(".")) return s;
        int end = s.length();
        while (end > 0 && s.charAt(end - 1) == '0') end--;
        if (end > 0 && s.charAt(end - 1) == '.') end--;
        return s.substring(0, end);
    }
}
