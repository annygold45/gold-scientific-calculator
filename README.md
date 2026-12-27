# 🧮 Gold Scientific Calculator

A modern, Casio-style scientific calculator for Android — dark with gold
accents, **SHIFT** and **ALPHA** keys, exact **fractions**, a **graph mode**,
and 12 pages of maths tools in one tiny app.

> **A note from the creator:** I'm **ÃÑÑƳ ƓÕLƊ**, a vibe coder with a great
> attachment to coding. I build apps and websites on a **2GB RAM phone using
> Termux**, so this calculator is made to be light, fast and friendly to
> low-RAM phones: under **75 KB**, **no permissions**, no ads, no tracking,
> and it works on **Android 5.0 and above**.

## ⬇️ Download the APK

### [📱 Download Gold Scientific Calculator v2.0 (APK)](https://github.com/annygold45/gold-scientific-calculator/releases/download/v2.0.0/AnnyGold-Scientific-Calculator-v2.apk)

- 📦 All releases: https://github.com/annygold45/gold-scientific-calculator/releases
- 🗂️ Source code (zip): https://github.com/annygold45/gold-scientific-calculator/archive/refs/tags/v2.0.0.zip
- 🌐 Project page: https://github.com/annygold45/gold-scientific-calculator

## 📸 Screenshots

| Calculate | Graph | Mode menu |
| :---: | :---: | :---: |
| ![Calculate page with SHIFT, ALPHA and fractions](docs/screenshots/calculate.svg) | ![Graph page plotting f(x) and g(x)](docs/screenshots/graph.svg) | ![Mode menu with 12 pages](docs/screenshots/modes.svg) |

*UI previews of the app's pages.*

## ✨ Features

### Calculate
- Premium dark + gold keypad with a display card and live result preview
- **SHIFT** (gold) and **ALPHA** (red) keys with colored secondary labels
- Trig and inverse trig, hyperbolic functions, ln/log, √/∛, x²/x³, xʸ/ʸ√x,
  factorial and gamma, %, EXP, π, e, τ, implicit multiplication (`2π`, `2(3+4)`)
- **DEG / RAD / GRAD** angle modes, **ANS** at full precision
- History and variables that persist between launches

### Fractions and decimals
- Exact fraction arithmetic: `1 a/b 2 + 1 a/b 3 = 5/6` — exactly, not 0.8333…
- Mixed fractions: `1 a b/c 2 a/b 3 = 1 2/3`
- **S⇔D** switches any answer between fraction and decimal;
  **SHIFT + S⇔D** switches mixed ⇄ improper
- Choose fraction-first or decimal-first results in Setup
- Irrational results (like √2) fall back to decimal automatically

### Graph
- Plot **f(x)** in gold and **g(x)** in blue on the same axes
- Drag to pan, pinch or double-tap to zoom, zoom/reset buttons
- Trace slider with f(x)/g(x) readout, presets: sin(x), x², 1/x, tan(x), eˣ
- Clean breaks at asymptotes (1/x, tan)

### More pages
| Page | What it does |
| --- | --- |
| **Table** | f(x) value table with start / end / step |
| **Equation** | Quadratic (real + complex roots), cubic, 2×2 simultaneous equations |
| **Statistics** | Mean, median, mode, quartiles, population & sample SD/variance |
| **Matrix** | 2×2 and 3×3 determinant, inverse, transpose, A+B, A−B, A×B |
| **Base-N** | DEC / BIN / OCT / HEX conversion, AND / OR / XOR / NOT / shifts |
| **Converter** | Length, mass, temperature, time, data, speed, area, volume |
| **Complex** | a+bi arithmetic, modulus, argument, polar form |
| **Constants** | 15 physical constants — tap to insert into Calculate |
| **History** | Past calculations — tap to reuse a result |
| **Variables** | View, insert and clear A B C D X Y M and ANS |
| **Setup** | Angle unit, fraction/decimal preference, mixed/improper display |

## 🎹 SHIFT and ALPHA guide

- Press **SHIFT** (gold), then a key, to use the **gold label** above it:
  sin⁻¹, cos⁻¹, tan⁻¹, 10ˣ, eˣ, ∛, x³, %, mixed fractions, SETUP and more.
- Press **ALPHA** (red), then a key, to insert a **variable**:
  **A B C D X Y M** on the red-labelled keys.
- **STO** + a variable key stores the current answer into that variable.
  **RCL** opens the Variables page. Variables keep exact fractions.
- Example: store `5` into X, then `X² + 1 =` gives `26`.
- For graphing, insert X with **ALPHA + ln-key** (the red X), e.g. `sin(X)`.

## 📐 Fraction guide

| You type | You get |
| --- | --- |
| `1 a/b 2 + 1 a/b 3 =` | `5/6` exactly |
| then **S⇔D** | `0.8333333333` |
| `1 a b/c 2 a/b 3 =` (SHIFT + a/b) | `1 2/3` |
| `0.1 + 0.2 =` | `3/10` exactly |

## 📈 Graph guide

1. Open **MODE → Graph**.
2. Type a function of X, e.g. `sin(X)` or `X² − 3X + 2`, and press **Plot**.
3. Drag to pan, pinch to zoom, slide **Trace** to read values.
4. Add a second function g(x) to compare curves.

## 📲 Install instructions

1. Download the APK from the link above.
2. Open it. If Android asks, allow installs from your browser or files app.
3. Tap **Install**. The app asks for **no permissions** at all.
4. Requires **Android 5.0 or newer**; size is under **75 KB**, so it is
   friendly to low-storage, low-RAM phones.

> **Signing note:** this APK is debug-signed for direct download; it is not a
> Play Store build. If you previously installed a copy signed with a
> different key and Android refuses the update, uninstall the old copy first,
> then install this one.

## 🛠️ Build from source

No Gradle and no AndroidX — the build uses `aapt2 + javac + d8 + zipalign +
apksigner` directly, so it stays light.

You need a **JDK 17** and the **Android SDK (platform 34, build-tools 34.0.0)**:

```bash
git clone https://github.com/annygold45/gold-scientific-calculator.git
cd gold-scientific-calculator
./test.sh    # run the 159 JVM unit tests
./build.sh   # build + sign + verify the APK into build/
```

`JAVA_HOME` and `ANDROID_HOME` are respected if set. Every push to `main`
also builds the APK on GitHub Actions and publishes it to the
[v2.0.0 release](https://github.com/annygold45/gold-scientific-calculator/releases/tag/v2.0.0)
(see `.github/workflows/release.yml`).

**Termux note:** the Java source is plain and dependency-free, so it is easy
to read and hack on from a phone. Building the APK itself needs the Android
SDK tools, which are easiest on a computer or via GitHub Actions above.

## 🧪 Tests

`./test.sh` runs **159 tests** on the JVM: expression evaluation and
precedence, exact fractions and S⇔D values, variables, graph/table
evaluation, equation solvers, statistics, matrix operations, base-N
conversion and logic, unit conversion, and complex arithmetic.

## ℹ️ App info

| | |
| --- | --- |
| Version | 2.0 (versionCode 2) |
| Package | `com.annygold.scientificcalculator` |
| Min Android | 5.0 (API 21) |
| Target Android | 14 (API 34) |
| Size | Under 75 KB |
| Permissions | None |
| Author | ÃÑÑƳ ƓÕLƊ ([@annygold45](https://github.com/annygold45)) |

## 📄 License

License to be added by the author.
