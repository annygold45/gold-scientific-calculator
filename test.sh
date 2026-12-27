#!/bin/bash
# Run the JVM unit tests (evaluator, fractions, solvers, stats, matrix, base-N).
set -euo pipefail
cd "$(dirname "$0")"
if [ -z "${JAVA_HOME:-}" ] && [ -x "$HOME/workspace/tools/jdk/bin/javac" ]; then
    JAVA_HOME="$HOME/workspace/tools/jdk"
fi
JAVAC="${JAVA_HOME:+$JAVA_HOME/bin/}javac"
JAVA="${JAVA_HOME:+$JAVA_HOME/bin/}java"
mkdir -p build/test-classes
"$JAVAC" -encoding UTF-8 -d build/test-classes \
    src/com/annygold/scientificcalculator/Evaluator.java \
    src/com/annygold/scientificcalculator/Fraction.java \
    src/com/annygold/scientificcalculator/RationalEvaluator.java \
    src/com/annygold/scientificcalculator/CalcMath.java \
    test/CalculatorTest.java
"$JAVA" -cp build/test-classes CalculatorTest
