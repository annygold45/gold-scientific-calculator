import com.annygold.scientificcalculator.CalcMath;
import com.annygold.scientificcalculator.Evaluator;
import com.annygold.scientificcalculator.Fraction;
import com.annygold.scientificcalculator.RationalEvaluator;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** JVM tests for the expression evaluator. Run via ./test.sh */
public class CalculatorTest {
    private static int passed = 0;
    private static int failed = 0;

    private static void expect(String expr, boolean deg, double expected) {
        expect(expr, deg, 0.0, false, expected);
    }

    private static void expect(String expr, boolean deg, double ans, boolean hasAns, double expected) {
        try {
            double got = Evaluator.evaluate(expr, deg, ans, hasAns);
            double tol = Math.max(1e-9, Math.abs(expected) * 1e-9);
            if (Math.abs(got - expected) <= tol) {
                passed++;
                System.out.println("PASS  " + expr + " = " + Evaluator.format(got));
            } else {
                failed++;
                System.out.println("FAIL  " + expr + " = " + got + " (expected " + expected + ")");
            }
        } catch (Exception e) {
            failed++;
            System.out.println("FAIL  " + expr + " threw " + e.getMessage() + " (expected " + expected + ")");
        }
    }

    private static void expectError(String expr, boolean deg) {
        try {
            double got = Evaluator.evaluate(expr, deg, 0.0, false);
            failed++;
            System.out.println("FAIL  " + expr + " = " + got + " (expected an error)");
        } catch (Evaluator.CalcException e) {
            passed++;
            System.out.println("PASS  " + expr + " -> error: " + e.getMessage());
        }
    }

    public static void main(String[] args) {
        // Precedence and associativity
        expect("2+3*4", true, 14);
        expect("(2+3)*4", true, 20);
        expect("2^3^2", true, 512);          // right-associative
        expect("-2^2", true, -4);
        expect("(-2)^2", true, 4);
        expect("2^-2", true, 0.25);
        expect("10-4-3", true, 3);
        expect("100/10/2", true, 5);
        expect("2+3^2*2", true, 20);

        // Implicit multiplication
        expect("2π", true, 2 * Math.PI);
        expect("2(3+4)", true, 14);
        expect("(2)(3)", true, 6);
        expect("3sin(30)", true, 1.5);
        expect("2e", true, 2 * Math.E);
        expect("(1+1)(2+2)", true, 8);

        // Trig DEG / RAD and inverses
        expect("sin(30)", true, 0.5);
        expect("cos(60)", true, 0.5);
        expect("tan(45)", true, 1.0);
        expect("sin(180)", true, 0.0);
        expect("sin(π/2)", false, 1.0);
        expect("cos(π)", false, -1.0);
        expect("asin(0.5)", true, 30.0);
        expect("acos(0.5)", true, 60.0);
        expect("atan(1)", true, 45.0);
        expect("asin(1)", false, Math.PI / 2);
        expect("sin⁻¹(0.5)", true, 30.0);

        // Logs, roots, powers
        expect("ln(e)", true, 1.0);
        expect("log(1000)", true, 3.0);
        expect("log10(100)", true, 2.0);
        expect("sqrt(144)", true, 12.0);
        expect("√(9)", true, 3.0);
        expect("5²", true, 25.0);
        expect("(2+3)²", true, 25.0);
        expect("2^10", true, 1024.0);
        expect("9^(1/2)", true, 3.0);

        // Factorial and percent
        expect("5!", true, 120.0);
        expect("0!", true, 1.0);
        expect("3!+1", true, 7.0);
        expect("2^3!", true, 64.0);
        expect("50%", true, 0.5);
        expect("200*10%", true, 20.0);

        // Constants, ANS, scientific notation, display symbols
        expect("π", true, Math.PI);
        expect("e", true, Math.E);
        expect("ANS*2", true, 21.0, true, 42.0);
        expect("1.5e3", true, 1500.0);
        expect("6×7", true, 42.0);
        expect("84÷2", true, 42.0);
        expect("5−8", true, -3.0);
        expect(".5+.5", true, 1.0);
        expect("1/3", true, 1.0 / 3.0);

        // Errors must be graceful, never a crash
        expectError("1/0", true);
        expectError("0/0", true);
        expectError("2+", true);
        expectError("(2+3", true);
        expectError("2+*3", true);
        expectError("sqrt(-1)", true);
        expectError("ln(0)", true);
        expectError("log(-5)", true);
        expectError("asin(2)", true);
        expectError("(-1)!", true);
        expectError("171!", true);
        expectError("", true);
        expectError("ANS", true);            // no previous answer yet
        expectError("tan(90)", true);
        expectError("foo(2)", true);

        v2Tests();

        // Formatting
        checkFormat(42.0, "42");
        checkFormat(0.5, "0.5");
        checkFormat(-0.0, "0");
        checkFormat(1.0 / 3.0, "0.333333333333");
        checkFormat(123456789.0, "123456789");

        System.out.println();
        System.out.println(passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }


    // ------------------------------------------------------------ v2 helpers

    private static void check(String name, boolean ok, String detail) {
        if (ok) { passed++; System.out.println("PASS  " + name + " " + detail); }
        else { failed++; System.out.println("FAIL  " + name + " " + detail); }
    }

    private static void expectFraction(String expr, String expectedImproper) {
        expectFraction(expr, null, false, null, expectedImproper);
    }

    private static void expectFraction(String expr, Fraction ans, boolean hasAns,
                                       Map<String, Fraction> vars, String expected) {
        try {
            Fraction got = RationalEvaluator.evaluate(expr, ans, hasAns, vars);
            check("fraction " + expr, expected.equals(got.toImproperString()),
                    "= " + got.toImproperString() + " (expected " + expected + ")");
        } catch (Exception e) {
            failed++;
            System.out.println("FAIL  fraction " + expr + " threw " + e.getMessage());
        }
    }

    private static void expectNotRational(String expr) {
        try {
            Fraction got = RationalEvaluator.evaluate(expr, null, false, null);
            failed++;
            System.out.println("FAIL  fraction " + expr + " = " + got
                    + " (expected decimal fallback)");
        } catch (RationalEvaluator.NotRational e) {
            passed++;
            System.out.println("PASS  fraction " + expr + " -> decimal fallback");
        } catch (Exception e) {
            failed++;
            System.out.println("FAIL  fraction " + expr + " threw " + e.getMessage());
        }
    }

    private static void expectWithVars(String expr, Map<String, Double> vars, double expected) {
        try {
            double got = Evaluator.evaluate(expr, Evaluator.ANGLE_DEG, 0, false, vars);
            check("vars " + expr, Math.abs(got - expected) < 1e-9,
                    "= " + got + " (expected " + expected + ")");
        } catch (Exception e) {
            failed++;
            System.out.println("FAIL  vars " + expr + " threw " + e.getMessage());
        }
    }

    private static void v2Tests() {
        // Exact fraction arithmetic (S⇔D source values)
        expectFraction("1/2+1/3", "5/6");
        expectFraction("1┘2+1┘3", "5/6");
        expectFraction("2/3*3/4", "1/2");
        expectFraction("5/6-1/6", "2/3");
        expectFraction("(1/2)/(3/4)", "2/3");
        expectFraction("0.1+0.2", "3/10");            // decimals are exact
        expectFraction("1.25*4", "5");
        expectFraction("(2/3)^2", "4/9");
        expectFraction("(2/3)^-1", "3/2");
        expectFraction("2^-3", "1/8");
        expectFraction("sqrt(9/16)", "3/4");
        expectFraction("∛(27/8)", "3/2");
        expectFraction("5!", "120");
        expectFraction("50%", "1/2");
        expectFraction("200*10%", "20");
        expectFraction("2(1/4)", "1/2");              // implicit multiplication
        expectFraction("1┘2┘3", "5/3");               // mixed fraction entry
        expectFraction("2┘1┘2+1┘1┘2", "4");
        expectFraction("-1┘1┘2", "-3/2");
        expectFraction("(1+2)┘(3+4)", "3/7");
        expectFraction("1.5e2", "150");
        expectFraction("10/4", "5/2");                // always reduced

        // Mixed / improper display (S⇔D and d/c)
        Fraction fiveThirds = new Fraction(5, 3);
        check("mixed 5/3", "1 2/3".equals(fiveThirds.toMixedString()),
                "= " + fiveThirds.toMixedString());
        check("improper 5/3", "5/3".equals(fiveThirds.toImproperString()), "");
        check("mixed -5/3", "-1 2/3".equals(new Fraction(-5, 3).toMixedString()), "");
        check("mixed 5/6", "5/6".equals(new Fraction(5, 6).toMixedString()), "");
        check("fraction decimal", Math.abs(new Fraction(1, 3).doubleValue() - 1.0/3.0) < 1e-15, "");

        // Irrational results fall back to decimal gracefully
        expectNotRational("sin(30)");
        expectNotRational("π");
        expectNotRational("sqrt(2)");
        expectNotRational("ln(2)");
        expectNotRational("2^(1/2)");

        // Variables: storage, recall, exactness
        Map<String, Double> vars = new HashMap<String, Double>();
        vars.put("a", 3.0);
        vars.put("x", 4.0);
        vars.put("m", 10.0);
        expectWithVars("A+2", vars, 5);
        expectWithVars("x²", vars, 16);
        expectWithVars("2x+1", vars, 9);
        expectWithVars("A×M", vars, 30);
        expectWithVars("B+1", vars, 1);               // unset variable defaults to 0
        Map<String, Fraction> fvars = new HashMap<String, Fraction>();
        fvars.put("a", new Fraction(1, 3));
        expectFraction("A+A", null, false, fvars, "2/3");
        expectFraction("ANS+1/6", new Fraction(2, 3), true, null, "5/6");

        // Graph / table evaluation with x
        Map<String, Double> gx = new HashMap<String, Double>();
        gx.put("x", 3.0);
        expectWithVars("x²-2x+1", gx, 4);
        gx.put("x", 30.0);
        expectWithVars("sin(x)", gx, 0.5);
        gx.put("x", 0.5);
        expectWithVars("1/x", gx, 2);

        // SHIFT functions and GRAD
        expect("∛(27)", true, 3);
        expect("2³", true, 8);
        expect("10^3", true, 1000);
        expect("e^0", true, 1);
        expect("sinh(0)", true, 0);
        expect("cosh(0)", true, 1);
        expect("abs(-7)", true, 7);
        expect("gamma(5)", true, 24);
        expect("1┘2", true, 0.5);
        expect("1┘2┘3", true, 5.0 / 3.0);
        try {
            double grad = Evaluator.evaluate("sin(100)", Evaluator.ANGLE_GRAD, 0, false, null);
            check("GRAD sin(100)", Math.abs(grad - 1) < 1e-12, "= " + grad);
            double gradInv = Evaluator.evaluate("asin(1)", Evaluator.ANGLE_GRAD, 0, false, null);
            check("GRAD asin(1)", Math.abs(gradInv - 100) < 1e-9, "= " + gradInv);
        } catch (Exception e) {
            failed++; System.out.println("FAIL  GRAD threw " + e.getMessage());
        }

        // Equation solvers
        CalcMath.QuadraticResult q = CalcMath.solveQuadratic(1, -5, 6);
        check("quadratic x^2-5x+6", !q.complex
                && Math.abs(q.x1Real - 3) < 1e-12 && Math.abs(q.x2Real - 2) < 1e-12,
                "roots " + q.x1Real + ", " + q.x2Real);
        CalcMath.QuadraticResult qc = CalcMath.solveQuadratic(1, 0, 1);
        check("quadratic x^2+1 complex", qc.complex
                && Math.abs(qc.x1Imag - 1) < 1e-12, "imag " + qc.x1Imag);
        List<Double> cubic = CalcMath.solveCubicReal(1, -6, 11, -6);
        check("cubic roots 1,2,3", cubic.size() == 3
                && Math.abs(cubic.get(0) - 1) < 1e-9
                && Math.abs(cubic.get(1) - 2) < 1e-9
                && Math.abs(cubic.get(2) - 3) < 1e-9, "= " + cubic);
        List<Double> cubic1 = CalcMath.solveCubicReal(1, 0, 0, -8);
        check("cubic x^3-8 one real root", cubic1.size() == 1
                && Math.abs(cubic1.get(0) - 2) < 1e-9, "= " + cubic1);
        double[] lin = CalcMath.solveLinear2(2, 3, 8, 1, -1, 1);
        check("linear 2x2", Math.abs(lin[0] - 2.2) < 1e-12
                && Math.abs(lin[1] - 1.2) < 1e-12,
                "x=" + lin[0] + " y=" + lin[1]);

        // Statistics
        CalcMath.Stats st = CalcMath.statistics(
                CalcMath.parseNumberList("2, 4, 4, 4, 5, 5, 7, 9"));
        check("stats count", st.count == 8, "= " + st.count);
        check("stats mean", Math.abs(st.mean - 5) < 1e-12, "= " + st.mean);
        check("stats median", Math.abs(st.median - 4.5) < 1e-12, "= " + st.median);
        check("stats mode", st.modes.size() == 1 && st.modes.get(0) == 4.0,
                "= " + st.modes);
        check("stats pop SD", Math.abs(st.popSd - 2) < 1e-12, "= " + st.popSd);
        check("stats sample SD", Math.abs(st.sampleSd - Math.sqrt(32.0/7.0)) < 1e-12,
                "= " + st.sampleSd);
        check("stats range", Math.abs(st.range - 7) < 1e-12, "= " + st.range);
        check("stats Q1/Q3", Math.abs(st.q1 - 4) < 1e-12
                && Math.abs(st.q3 - 5.5) < 1e-12, st.q1 + "/" + st.q3);

        // Matrix
        double[][] a2 = {{1, 2}, {3, 4}};
        double[][] b2 = {{5, 6}, {7, 8}};
        check("matrix det 2x2", Math.abs(CalcMath.determinant(a2) - (-2)) < 1e-12,
                "= " + CalcMath.determinant(a2));
        double[][] inv = CalcMath.inverse(a2);
        check("matrix inverse 2x2", Math.abs(inv[0][0] - (-2)) < 1e-12
                && Math.abs(inv[0][1] - 1) < 1e-12
                && Math.abs(inv[1][0] - 1.5) < 1e-12
                && Math.abs(inv[1][1] - (-0.5)) < 1e-12, CalcMath.formatMatrix(inv));
        double[][] prod = CalcMath.multiply(a2, b2);
        check("matrix multiply", prod[0][0] == 19 && prod[0][1] == 22
                && prod[1][0] == 43 && prod[1][1] == 50, CalcMath.formatMatrix(prod));
        double[][] sum = CalcMath.add(a2, b2);
        check("matrix add", sum[0][0] == 6 && sum[1][1] == 12, "");
        double[][] tr = CalcMath.transpose(a2);
        check("matrix transpose", tr[0][1] == 3 && tr[1][0] == 2, "");
        double[][] a3 = {{1, 2, 3}, {0, 1, 4}, {5, 6, 0}};
        check("matrix det 3x3", Math.abs(CalcMath.determinant(a3) - 1) < 1e-9,
                "= " + CalcMath.determinant(a3));
        double[][] inv3 = CalcMath.inverse(a3);
        double[][] ident = CalcMath.multiply(a3, inv3);
        check("matrix A*A^-1 = I", Math.abs(ident[0][0] - 1) < 1e-9
                && Math.abs(ident[1][1] - 1) < 1e-9
                && Math.abs(ident[0][1]) < 1e-9, CalcMath.formatMatrix(ident));

        // Base-N and logic
        check("base DEC->HEX", "FF".equals(CalcMath.toBase(255, 16)), "");
        check("base DEC->BIN", "11111111".equals(CalcMath.toBase(255, 2)), "");
        check("base HEX->DEC", CalcMath.parseInBase("FF", 16) == 255, "");
        check("base BIN->DEC", CalcMath.parseInBase("1010", 2) == 10, "");
        check("base OCT->DEC", CalcMath.parseInBase("17", 8) == 15, "");
        check("logic AND", (12 & 10) == 8 && "1000".equals(CalcMath.toBase(12 & 10, 2)), "");
        check("logic XOR", (12 ^ 10) == 6, "");

        // Units
        check("unit km->m", Math.abs(CalcMath.convertUnit(0, 3, 2, 1) - 1000) < 1e-9, "");
        check("unit inch->cm", Math.abs(CalcMath.convertUnit(0, 4, 1, 1) - 2.54) < 1e-9, "");
        check("unit C->F", Math.abs(CalcMath.convertUnit(2, 0, 1, 100) - 212) < 1e-9, "");
        check("unit kg->lb", Math.abs(CalcMath.convertUnit(1, 2, 5, 1) - 2.2046226) < 1e-6, "");
        check("unit GB->MB", Math.abs(CalcMath.convertUnit(4, 4, 3, 1) - 1024) < 1e-9, "");

        // Complex
        CalcMath.Complex z1 = new CalcMath.Complex(3, 4);
        CalcMath.Complex z2 = new CalcMath.Complex(1, -2);
        check("complex multiply", "11 − 2i".equals(z1.multiply(z2).format()),
                "= " + z1.multiply(z2).format());
        check("complex modulus", Math.abs(z1.modulus() - 5) < 1e-12, "");
        check("complex divide", Math.abs(z1.divide(z1).re - 1) < 1e-12
                && Math.abs(z1.divide(z1).im) < 1e-12, "");
    }

    private static void checkFormat(double value, String expected) {
        String got = Evaluator.format(value);
        if (expected.equals(got)) {
            passed++;
            System.out.println("PASS  format(" + value + ") = " + got);
        } else {
            failed++;
            System.out.println("FAIL  format(" + value + ") = " + got + " (expected " + expected + ")");
        }
    }
}
