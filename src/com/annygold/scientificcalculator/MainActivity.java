package com.annygold.scientificcalculator;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Gold Scientific Calculator v2 — Casio-style SHIFT/ALPHA keypad, exact
 * fractions with S⇔D, graph/table/equation/statistics/matrix/base-N/unit/
 * complex pages, history and variables. Native Java, programmatic UI,
 * no AndroidX, no permissions.
 */
public class MainActivity extends Activity {

    static final int BG = Color.rgb(11, 11, 16);
    static final int CARD = Color.rgb(24, 24, 33);
    static final int CARD2 = Color.rgb(31, 31, 43);
    static final int GOLD = Color.rgb(212, 175, 55);
    static final int GOLD_LIGHT = Color.rgb(240, 214, 130);
    static final int GOLD_DARK = Color.rgb(146, 118, 32);
    static final int TEXT = Color.rgb(245, 242, 235);
    static final int MUTED = Color.rgb(168, 164, 155);
    static final int RED = Color.rgb(255, 105, 140);
    static final int BLUE = Color.rgb(96, 200, 250);
    static final int KEY_FN = Color.rgb(38, 38, 52);
    static final int KEY_DIGIT = Color.rgb(52, 52, 70);
    static final int KEY_OP = Color.rgb(66, 55, 28);

    static final String[] VAR_NAMES = {"A", "B", "C", "D", "X", "Y", "M"};

    private String expression = "";
    private String historyLine = "";
    private boolean justEvaluated = false;
    private boolean shiftOn = false;
    private boolean alphaOn = false;
    private boolean stoPending = false;
    private int angleMode = Evaluator.ANGLE_DEG;
    private boolean fractionPref = true;
    private boolean mixedPref = true;
    private boolean showFraction = true;

    private double ans = 0;
    private boolean hasAns = false;
    private Fraction ansFraction = null;

    private final Map<String, Double> vars = new HashMap<String, Double>();
    private final Map<String, Fraction> varFractions = new HashMap<String, Fraction>();
    private final List<String[]> history = new ArrayList<String[]>();

    private String graphF = "sin(x)";
    private String graphG = "";
    private String currentPage = "calc";

    private FrameLayout content;
    private TextView pageTitle;
    private LinearLayout tabRow;
    private final Map<String, View> pageCache = new HashMap<String, View>();

    private TextView exprView;
    private TextView resultView;
    private TextView historyView;
    private TextView shiftChip;
    private TextView alphaChip;
    private TextView angleChip;
    private TextView fracChip;
    private TextView stoChip;
    private final List<Button> keyButtons = new ArrayList<Button>();
    private final List<Key> keyDefs = new ArrayList<Key>();

    private static final class Key {
        final String label, shiftLabel, alphaLabel;
        final String action, shiftAction, alphaAction;
        final int style;
        Key(String label, String shiftLabel, String alphaLabel,
            String action, String shiftAction, String alphaAction, int style) {
            this.label = label; this.shiftLabel = shiftLabel; this.alphaLabel = alphaLabel;
            this.action = action; this.shiftAction = shiftAction;
            this.alphaAction = alphaAction; this.style = style;
        }
    }

    private interface OnSelect { void select(int index); }
    private interface SimpleAction { void run(); }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        loadState();
        buildRoot();
        showPage("calc");
    }

    @Override
    protected void onPause() {
        super.onPause();
        saveState();
    }

    @Override
    public void onBackPressed() {
        if (!"calc".equals(currentPage)) showPage("calc");
        else super.onBackPressed();
    }

    private void loadState() {
        SharedPreferences p = getSharedPreferences("goldcalc", Context.MODE_PRIVATE);
        angleMode = p.getInt("angleMode", Evaluator.ANGLE_DEG);
        fractionPref = p.getBoolean("fractionPref", true);
        mixedPref = p.getBoolean("mixedPref", true);
        hasAns = p.getBoolean("hasAns", false);
        ans = Double.longBitsToDouble(p.getLong("ans", 0L));
        ansFraction = parseFraction(p.getString("ansFraction", ""));
        graphF = p.getString("graphF", "sin(x)");
        graphG = p.getString("graphG", "");
        for (String v : VAR_NAMES) {
            String key = v.toLowerCase(Locale.US);
            if (p.contains("var_" + key)) {
                vars.put(key, Double.longBitsToDouble(p.getLong("var_" + key, 0L)));
                varFractions.put(key, parseFraction(p.getString("varf_" + key, "")));
            }
        }
        String hist = p.getString("history", "");
        if (hist != null && !hist.isEmpty()) {
            for (String line : hist.split("\n")) {
                String[] parts = line.split("\t", -1);
                if (parts.length == 2) history.add(parts);
            }
        }
    }

    private void saveState() {
        SharedPreferences.Editor e =
                getSharedPreferences("goldcalc", Context.MODE_PRIVATE).edit();
        e.putInt("angleMode", angleMode);
        e.putBoolean("fractionPref", fractionPref);
        e.putBoolean("mixedPref", mixedPref);
        e.putBoolean("hasAns", hasAns);
        e.putLong("ans", Double.doubleToLongBits(ans));
        e.putString("ansFraction", fractionToStore(ansFraction));
        e.putString("graphF", graphF);
        e.putString("graphG", graphG);
        for (String v : VAR_NAMES) {
            String key = v.toLowerCase(Locale.US);
            if (vars.containsKey(key)) {
                e.putLong("var_" + key, Double.doubleToLongBits(vars.get(key)));
                e.putString("varf_" + key, fractionToStore(varFractions.get(key)));
            } else {
                e.remove("var_" + key);
                e.remove("varf_" + key);
            }
        }
        StringBuilder sb = new StringBuilder();
        int from = Math.max(0, history.size() - 60);
        for (int i = from; i < history.size(); i++) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(history.get(i)[0].replace('\t', ' '))
              .append('\t')
              .append(history.get(i)[1].replace('\t', ' '));
        }
        e.putString("history", sb.toString());
        e.apply();
    }

    private static String fractionToStore(Fraction f) {
        return f == null ? "" : f.numerator() + "/" + f.denominator();
    }

    private static Fraction parseFraction(String s) {
        if (s == null || s.isEmpty()) return null;
        try {
            String[] parts = s.split("/");
            if (parts.length == 1) return new Fraction(new BigInteger(parts[0]), BigInteger.ONE);
            return new Fraction(new BigInteger(parts[0]), new BigInteger(parts[1]));
        } catch (RuntimeException ex) {
            return null;
        }
    }

    private int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                getResources().getDisplayMetrics());
    }

    private GradientDrawable rounded(int color, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    private GradientDrawable roundedStroke(int color, float radiusDp, int stroke, int strokeDp) {
        GradientDrawable d = rounded(color, radiusDp);
        d.setStroke(dp(strokeDp), stroke);
        return d;
    }

    private GradientDrawable gradient(int top, int bottom, float radiusDp) {
        GradientDrawable d = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM, new int[]{top, bottom});
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    private StateListDrawable pressable(int normal, int pressed, float radiusDp) {
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_pressed}, rounded(pressed, radiusDp));
        s.addState(new int[]{}, gradient(lighten(normal, 14), normal, radiusDp));
        return s;
    }

    private static int lighten(int color, int amount) {
        return Color.rgb(
                Math.min(255, Color.red(color) + amount),
                Math.min(255, Color.green(color) + amount),
                Math.min(255, Color.blue(color) + amount));
    }

    private TextView text(String value, float sizeSp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(sizeSp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private LinearLayout vertical() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout horizontal() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    private LinearLayout.LayoutParams lp(int w, int h, float weight) {
        return new LinearLayout.LayoutParams(w, h, weight);
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private void setMargins(View v, int l, int t, int r, int b) {
        ViewGroup.LayoutParams p = v.getLayoutParams();
        if (p instanceof ViewGroup.MarginLayoutParams) {
            ((ViewGroup.MarginLayoutParams) p).setMargins(dp(l), dp(t), dp(r), dp(b));
            v.setLayoutParams(p);
        }
    }

    private LinearLayout card() {
        LinearLayout c = vertical();
        c.setBackground(roundedStroke(CARD, 16, Color.argb(70, 212, 175, 55), 1));
        c.setPadding(dp(14), dp(12), dp(14), dp(12));
        c.setLayoutParams(matchWrap());
        setMargins(c, 0, 0, 0, 10);
        return c;
    }

    private Button actionButton(String label, boolean primary, final SimpleAction action) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(14);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(primary ? Color.rgb(26, 20, 4) : GOLD_LIGHT);
        b.setBackground(primary ? pressable(GOLD, GOLD_DARK, 12)
                : pressable(KEY_FN, KEY_DIGIT, 12));
        b.setPadding(dp(10), dp(8), dp(10), dp(8));
        b.setMinHeight(dp(44));
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { action.run(); }
        });
        return b;
    }

    private EditText input(String hint, String value, boolean numeric) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setText(value);
        e.setTextColor(TEXT);
        e.setHintTextColor(MUTED);
        e.setTextSize(16);
        e.setSingleLine(true);
        e.setBackground(roundedStroke(CARD2, 10, Color.argb(90, 212, 175, 55), 1));
        e.setPadding(dp(12), dp(10), dp(12), dp(10));
        e.setInputType(numeric
                ? InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL
                        | InputType.TYPE_NUMBER_FLAG_SIGNED
                : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        e.setLayoutParams(matchWrap());
        setMargins(e, 0, 4, 0, 8);
        return e;
    }

    private TextView outputView() {
        TextView t = text("", 16, TEXT, false);
        t.setBackground(rounded(CARD2, 10));
        t.setPadding(dp(12), dp(10), dp(12), dp(10));
        t.setTextIsSelectable(true);
        t.setLayoutParams(matchWrap());
        setMargins(t, 0, 8, 0, 0);
        return t;
    }

    private int[] chipSelector(LinearLayout parent, String[] labels, int initial,
                               final OnSelect onSelect) {
        final int[] selected = {initial};
        final List<Button> chips = new ArrayList<Button>();
        LinearLayout row = horizontal();
        row.setLayoutParams(matchWrap());
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            Button chip = new Button(this);
            chip.setText(labels[i]);
            chip.setAllCaps(false);
            chip.setTextSize(13);
            chip.setTypeface(Typeface.DEFAULT_BOLD);
            chip.setMinHeight(dp(40));
            chip.setPadding(dp(6), dp(4), dp(6), dp(4));
            chip.setLayoutParams(lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            setMargins(chip, 2, 2, 2, 6);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    selected[0] = index;
                    styleChips(chips, selected[0]);
                    if (onSelect != null) onSelect.select(index);
                }
            });
            chips.add(chip);
            row.addView(chip);
        }
        styleChips(chips, selected[0]);
        parent.addView(row);
        return selected;
    }

    private void styleChips(List<Button> chips, int selected) {
        for (int i = 0; i < chips.size(); i++) {
            Button c = chips.get(i);
            if (i == selected) {
                c.setBackground(pressable(GOLD, GOLD_DARK, 10));
                c.setTextColor(Color.rgb(26, 20, 4));
            } else {
                c.setBackground(pressable(KEY_FN, KEY_DIGIT, 10));
                c.setTextColor(MUTED);
            }
        }
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    private double parseInput(EditText e, String what) {
        String s = e.getText().toString().trim().replace('−', '-');
        if (s.isEmpty()) throw new IllegalArgumentException("Enter " + what);
        try {
            return Evaluator.evaluate(s, angleMode, ans, hasAns, vars);
        } catch (Evaluator.CalcException ex) {
            throw new IllegalArgumentException(what + ": " + ex.getMessage());
        }
    }

    private static final String[][] PAGES = {
            {"calc", "Calculate"}, {"mode", "Mode"}, {"graph", "Graph"},
            {"table", "Table"}, {"equation", "Equation"}, {"stats", "Statistics"},
            {"matrix", "Matrix"}, {"base", "Base-N"}, {"units", "Converter"},
            {"complex", "Complex"}, {"history", "History"}, {"vars", "Variables"},
    };

    private void buildRoot() {
        LinearLayout root = vertical();
        root.setBackground(gradient(Color.rgb(20, 18, 28), BG, 0));
        root.setPadding(dp(10), dp(8), dp(10), dp(8));

        LinearLayout top = horizontal();
        top.setLayoutParams(matchWrap());
        top.addView(text("✦ GOLD", 17, GOLD, true));
        pageTitle = text("  ·  Calculate", 15, MUTED, false);
        top.addView(pageTitle);
        View spacer = new View(this);
        spacer.setLayoutParams(lp(0, 1, 1));
        top.addView(spacer);
        Button modeBtn = actionButton("☰ MODE", true, new SimpleAction() {
            @Override public void run() { showPage("mode"); }
        });
        modeBtn.setMinHeight(dp(40));
        top.addView(modeBtn);
        root.addView(top);

        HorizontalScrollView tabScroll = new HorizontalScrollView(this);
        tabScroll.setHorizontalScrollBarEnabled(false);
        tabScroll.setLayoutParams(matchWrap());
        tabRow = horizontal();
        tabRow.setPadding(0, dp(6), 0, dp(6));
        for (final String[] page : PAGES) {
            Button tab = new Button(this);
            tab.setText(page[1]);
            tab.setAllCaps(false);
            tab.setTextSize(13);
            tab.setTypeface(Typeface.DEFAULT_BOLD);
            tab.setMinHeight(dp(36));
            tab.setPadding(dp(12), dp(4), dp(12), dp(4));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            p.setMargins(dp(2), 0, dp(2), 0);
            tab.setLayoutParams(p);
            tab.setTag(page[0]);
            tab.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { showPage(page[0]); }
            });
            tabRow.addView(tab);
        }
        tabScroll.addView(tabRow);
        root.addView(tabScroll);

        content = new FrameLayout(this);
        content.setLayoutParams(lp(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(content);
        setContentView(root);
    }

    private void showPage(String page) {
        currentPage = page;
        if ("history".equals(page) || "vars".equals(page) || "mode".equals(page)) {
            pageCache.remove(page);
        }
        View view = pageCache.get(page);
        if (view == null) {
            view = buildPage(page);
            pageCache.put(page, view);
        }
        content.removeAllViews();
        content.addView(view);
        for (String[] p : PAGES) {
            if (p[0].equals(page)) pageTitle.setText("  ·  " + p[1]);
        }
        for (int i = 0; i < tabRow.getChildCount(); i++) {
            Button tab = (Button) tabRow.getChildAt(i);
            boolean active = page.equals(tab.getTag());
            tab.setBackground(active ? pressable(GOLD, GOLD_DARK, 18)
                    : pressable(KEY_FN, KEY_DIGIT, 18));
            tab.setTextColor(active ? Color.rgb(26, 20, 4) : MUTED);
        }
        if ("calc".equals(page)) updateDisplay();
    }

    private View buildPage(String page) {
        if ("calc".equals(page)) return buildCalcPage();
        if ("mode".equals(page)) return buildModePage();
        if ("graph".equals(page)) return buildGraphPage();
        if ("table".equals(page)) return buildTablePage();
        if ("equation".equals(page)) return buildEquationPage();
        if ("stats".equals(page)) return buildStatsPage();
        if ("matrix".equals(page)) return buildMatrixPage();
        if ("base".equals(page)) return buildBasePage();
        if ("units".equals(page)) return buildUnitsPage();
        if ("complex".equals(page)) return buildComplexPage();
        if ("history".equals(page)) return buildHistoryPage();
        if ("vars".equals(page)) return buildVarsPage();
        return buildCalcPage();
    }

    private ScrollView pageScroll(LinearLayout body) {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        body.setPadding(dp(2), dp(4), dp(2), dp(16));
        scroll.addView(body);
        return scroll;
    }

    private void pageHeader(LinearLayout body, String title, String subtitle) {
        body.addView(text(title, 22, TEXT, true));
        TextView s = text(subtitle, 13, MUTED, false);
        s.setPadding(0, dp(2), 0, dp(12));
        body.addView(s);
    }

    // ---------------------------------------------------------- calculate page

    private TextView indicatorChip(String label, int color) {
        TextView t = text(label, 11, color, true);
        t.setBackground(roundedStroke(CARD2, 8, color, 1));
        t.setPadding(dp(7), dp(2), dp(7), dp(2));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(dp(2), 0, dp(2), 0);
        t.setLayoutParams(p);
        return t;
    }

    private View buildCalcPage() {
        LinearLayout page = vertical();
        page.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Display card
        LinearLayout display = vertical();
        display.setBackground(gradient(Color.rgb(30, 30, 44), CARD, 20));
        display.setPadding(dp(16), dp(10), dp(16), dp(12));
        display.setLayoutParams(matchWrap());
        setMargins(display, 0, 2, 0, 8);

        LinearLayout indicators = horizontal();
        indicators.setLayoutParams(matchWrap());
        shiftChip = indicatorChip("SHIFT", GOLD);
        alphaChip = indicatorChip("ALPHA", RED);
        angleChip = indicatorChip("DEG", BLUE);
        fracChip = indicatorChip("FRAC", GOLD_LIGHT);
        stoChip = indicatorChip("STO→VAR", RED);
        indicators.addView(shiftChip);
        indicators.addView(alphaChip);
        indicators.addView(angleChip);
        indicators.addView(fracChip);
        indicators.addView(stoChip);
        display.addView(indicators);

        historyView = text("", 13, MUTED, false);
        historyView.setSingleLine(true);
        historyView.setEllipsize(TextUtils.TruncateAt.START);
        historyView.setGravity(Gravity.END);
        historyView.setPadding(0, dp(6), 0, 0);
        display.addView(historyView);

        exprView = text("0", 30, TEXT, true);
        exprView.setSingleLine(true);
        exprView.setEllipsize(TextUtils.TruncateAt.START);
        exprView.setGravity(Gravity.END);
        display.addView(exprView);

        resultView = text("", 22, GOLD_LIGHT, true);
        resultView.setSingleLine(true);
        resultView.setEllipsize(TextUtils.TruncateAt.START);
        resultView.setGravity(Gravity.END);
        display.addView(resultView);
        page.addView(display);

        // Keypad
        LinearLayout keypad = vertical();
        keypad.setLayoutParams(lp(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        Key[][] rows = keyRows();
        keyButtons.clear();
        keyDefs.clear();
        for (Key[] row : rows) {
            LinearLayout rowView = horizontal();
            rowView.setLayoutParams(lp(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
            for (final Key key : row) {
                rowView.addView(keyCell(key));
            }
            keypad.addView(rowView);
        }
        page.addView(keypad);
        updateDisplay();
        return page;
    }

    private View keyCell(final Key key) {
        LinearLayout cell = vertical();
        cell.setLayoutParams(lp(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        cell.setPadding(dp(2), dp(1), dp(2), dp(1));

        LinearLayout labels = horizontal();
        labels.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(13)));
        TextView shiftLabel = text(key.shiftLabel == null ? "" : key.shiftLabel, 9, GOLD, true);
        shiftLabel.setSingleLine(true);
        shiftLabel.setLayoutParams(lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView alphaLabel = text(key.alphaLabel == null ? "" : key.alphaLabel, 9, RED, true);
        alphaLabel.setSingleLine(true);
        alphaLabel.setGravity(Gravity.END);
        alphaLabel.setLayoutParams(lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        labels.addView(shiftLabel);
        labels.addView(alphaLabel);
        cell.addView(labels);

        final Button b = new Button(this);
        b.setText(key.label);
        b.setAllCaps(false);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextSize(key.label.length() > 3 ? 13 : (key.label.length() > 1 ? 15 : 19));
        b.setPadding(0, 0, 0, 0);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setLayoutParams(lp(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        styleKey(b, key, false);
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { pressKey(key); }
        });
        b.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                if ("del".equals(key.action)) {
                    expression = "";
                    justEvaluated = false;
                    updateDisplay();
                    return true;
                }
                if ("ac".equals(key.action)) {
                    expression = "";
                    historyLine = "";
                    justEvaluated = false;
                    updateDisplay();
                    return true;
                }
                return false;
            }
        });
        keyButtons.add(b);
        keyDefs.add(key);
        cell.addView(b);
        return cell;
    }

    private void styleKey(Button b, Key key, boolean active) {
        int normal;
        int textColor = TEXT;
        switch (key.style) {
            case 1: normal = KEY_FN; textColor = Color.rgb(225, 222, 235); break;
            case 2: normal = KEY_DIGIT; break;
            case 3: normal = KEY_OP; textColor = GOLD_LIGHT; break;
            case 4: normal = GOLD; textColor = Color.rgb(26, 20, 4); break;
            case 5: normal = active ? GOLD : Color.rgb(84, 68, 24);
                    textColor = active ? Color.rgb(26, 20, 4) : GOLD_LIGHT; break;
            case 6: normal = active ? RED : Color.rgb(84, 36, 50);
                    textColor = active ? Color.rgb(30, 6, 14) : Color.rgb(255, 190, 205); break;
            case 7: normal = Color.rgb(92, 40, 44); textColor = Color.rgb(255, 200, 200); break;
            default: normal = KEY_FN; break;
        }
        b.setBackground(pressable(normal, lighten(normal, 36), 14));
        b.setTextColor(textColor);
    }

    private Key k(String label, String shift, String alpha,
                  String action, String shiftAction, String alphaAction, int style) {
        return new Key(label, shift, alpha, action, shiftAction, alphaAction, style);
    }

    private Key[][] keyRows() {
        return new Key[][]{
            {k("SHIFT", "", "", "shift", null, null, 5),
             k("ALPHA", "", "", "alpha", null, null, 6),
             k("MODE", "SETUP", "", "mode", "setup", null, 1),
             k("S⇔D", "d/c", "", "sd", "mixed", null, 1),
             k("DEG", "GRAD", "", "angle", "angle", null, 1)},
            {k("a/b", "a b/c", "", "ins:┘", "ins:┘", null, 1),
             k("√", "∛", "", "ins:√(", "ins:∛(", null, 1),
             k("x²", "x³", "", "ins:²", "ins:³", null, 1),
             k("x^y", "y√x", "", "ins:^", "ins:^(1÷", null, 1),
             k("1/x", "%", "", "ins:^(-1)", "ins:%", null, 1)},
            {k("sin", "sin⁻¹", "A", "ins:sin(", "ins:sin⁻¹(", "var:A", 1),
             k("cos", "cos⁻¹", "B", "ins:cos(", "ins:cos⁻¹(", "var:B", 1),
             k("tan", "tan⁻¹", "C", "ins:tan(", "ins:tan⁻¹(", "var:C", 1),
             k("log", "10^x", "D", "ins:log(", "ins:10^(", "var:D", 1),
             k("ln", "e^x", "X", "ins:ln(", "ins:e^(", "var:X", 1)},
            {k("(", "|x|", "Y", "ins:(", "ins:abs(", "var:Y", 1),
             k(")", "", "M", "ins:)", null, "var:M", 1),
             k("π", "τ", "", "ins:π", "ins:τ", null, 1),
             k("e", "EXP", "", "ins:e", "ins:E", null, 1),
             k("x!", "Γ", "", "ins:!", "ins:gamma(", null, 1)},
            {k("7", "CONST", "", "ins:7", "const", null, 2),
             k("8", "sinh", "", "ins:8", "ins:sinh(", null, 2),
             k("9", "cosh", "", "ins:9", "ins:cosh(", null, 2),
             k("DEL", "CLR", "", "del", "clr", null, 7),
             k("AC", "", "", "ac", null, null, 7)},
            {k("4", "", "", "ins:4", null, null, 2),
             k("5", "", "", "ins:5", null, null, 2),
             k("6", "", "", "ins:6", null, null, 2),
             k("×", "", "", "ins:×", null, null, 3),
             k("÷", "┘", "", "ins:÷", "ins:┘", null, 3)},
            {k("1", "", "", "ins:1", null, null, 2),
             k("2", "", "", "ins:2", null, null, 2),
             k("3", "", "", "ins:3", null, null, 2),
             k("+", "", "", "ins:+", null, null, 3),
             k("−", "", "", "ins:−", null, null, 3)},
            {k("0", "Rnd", "", "ins:0", "rnd", null, 2),
             k(".", "", "", "ins:.", null, null, 2),
             k("EXP", "×10^x", "", "ins:E", "ins:×10^(", null, 1),
             k("ANS", "STO", "", "ins:ANS", "sto", null, 1),
             k("=", "", "", "eq", null, null, 4)},
            {k("%", "", "", "ins:%", null, null, 1),
             k("±", "°→rad", "", "negate", "ins:×(π÷180)", null, 1),
             k("STO", "", "", "sto", null, null, 1),
             k("RCL", "STO", "", "rcl", "sto", null, 1),
             k("HIST", "", "", "hist", null, null, 1)},
        };
    }

    private void pressKey(Key key) {
        // STO pending: the next variable key stores, with or without ALPHA.
        if (stoPending && key.alphaAction != null && key.alphaAction.startsWith("var:")) {
            storeVariable(key.alphaAction.substring(4));
            return;
        }
        String action = key.action;
        if (shiftOn && key.shiftAction != null) action = key.shiftAction;
        else if (alphaOn && key.alphaAction != null) action = key.alphaAction;

        if ("shift".equals(action)) {
            shiftOn = !shiftOn;
            if (shiftOn) alphaOn = false;
            updateDisplay();
            return;
        }
        if ("alpha".equals(action)) {
            alphaOn = !alphaOn;
            if (alphaOn) shiftOn = false;
            updateDisplay();
            return;
        }
        boolean wasShift = shiftOn;
        shiftOn = false;
        alphaOn = false;
        handleAction(action, wasShift);
        updateDisplay();
    }

    private void handleAction(String action, boolean wasShift) {
        if (action == null) return;
        if (action.startsWith("ins:")) {
            insert(action.substring(4));
        } else if (action.startsWith("var:")) {
            insert(action.substring(4));
        } else if ("mode".equals(action)) {
            showPage("mode");
        } else if ("setup".equals(action)) {
            showPage("vars");
        } else if ("const".equals(action)) {
            showPage("complex");
        } else if ("hist".equals(action)) {
            showPage("history");
        } else if ("rcl".equals(action)) {
            showPage("vars");
        } else if ("sd".equals(action)) {
            toggleSD();
        } else if ("mixed".equals(action)) {
            mixedPref = !mixedPref;
            toast(mixedPref ? "Mixed fractions (1 2/3)" : "Improper fractions (5/3)");
            saveState();
        } else if ("angle".equals(action)) {
            angleMode = (angleMode + 1) % 3;
            toast("Angle: " + angleName());
            saveState();
        } else if ("del".equals(action)) {
            backspace();
        } else if ("clr".equals(action) || "ac".equals(action)) {
            expression = "";
            if ("ac".equals(action)) historyLine = "";
            justEvaluated = false;
            stoPending = false;
        } else if ("eq".equals(action)) {
            equals();
        } else if ("sto".equals(action)) {
            stoPending = true;
            toast("STO: press A, B, C, D, X, Y or M key");
        } else if ("negate".equals(action)) {
            negateExpression();
        } else if ("rnd".equals(action)) {
            insert(Evaluator.format(Math.random()));
        }
    }

    private String angleName() {
        return angleMode == Evaluator.ANGLE_DEG ? "DEG"
                : angleMode == Evaluator.ANGLE_RAD ? "RAD" : "GRAD";
    }

    private void insert(String token) {
        if (justEvaluated) {
            char first = token.charAt(0);
            boolean continues = "+−×÷^%!²³┘".indexOf(first) >= 0;
            if (continues && hasAns) {
                expression = "ANS" + token;
            } else {
                expression = token;
            }
            justEvaluated = false;
        } else {
            expression += token;
        }
    }

    private void insertConstant(String value) {
        if (!justEvaluated && !expression.isEmpty()) {
            char last = expression.charAt(expression.length() - 1);
            if (Character.isDigit(last) || last == '.' || last == ')'
                    || last == '%' || last == '!' || last == '²' || last == '³'
                    || Character.isLetter(last)) {
                expression += "×";
            }
        }
        insert(value);
    }

    private void backspace() {
        if (expression.isEmpty()) return;
        justEvaluated = false;
        String[] tokens = {"sin⁻¹(", "cos⁻¹(", "tan⁻¹(", "sinh(", "cosh(", "tanh(",
                "gamma(", "abs(", "sin(", "cos(", "tan(", "log(", "ln(", "√(", "∛(",
                "ANS", "×10^(", "^(-1)", "^(1÷", "10^(", "e^("};
        for (String t : tokens) {
            if (expression.endsWith(t)) {
                expression = expression.substring(0, expression.length() - t.length());
                return;
            }
        }
        expression = expression.substring(0, expression.length() - 1);
    }

    private void negateExpression() {
        if (expression.isEmpty()) {
            expression = "−";
        } else if (expression.startsWith("−(") && expression.endsWith(")")) {
            expression = expression.substring(2, expression.length() - 1);
        } else if (justEvaluated && hasAns) {
            expression = "−ANS";
            justEvaluated = false;
        } else {
            expression = "−(" + expression + ")";
        }
    }

    private String autoClosed(String expr) {
        int open = 0;
        for (int i = 0; i < expr.length(); i++) {
            if (expr.charAt(i) == '(') open++;
            else if (expr.charAt(i) == ')' && open > 0) open--;
        }
        StringBuilder sb = new StringBuilder(expr);
        while (open-- > 0) sb.append(')');
        return sb.toString();
    }

    private Fraction tryRational(String expr) {
        try {
            return RationalEvaluator.evaluate(expr, ansFraction, hasAns, varFractions);
        } catch (Exception e) {
            return null;
        }
    }

    private String formatFraction(Fraction f) {
        return mixedPref ? f.toMixedString() : f.toImproperString();
    }

    private void equals() {
        if (expression.trim().isEmpty()) return;
        String expr = autoClosed(expression);
        try {
            double value = Evaluator.evaluate(expr, angleMode, ans, hasAns, vars);
            Fraction exact = tryRational(expr);
            ans = value;
            hasAns = true;
            ansFraction = exact;
            showFraction = fractionPref && exact != null;
            String result = displayResult();
            historyLine = expr + " =";
            history.add(new String[]{expr, result});
            if (history.size() > 100) history.remove(0);
            expression = expr;
            justEvaluated = true;
            saveState();
        } catch (Evaluator.CalcException e) {
            resultView.setText("Error: " + e.getMessage());
            resultView.setTextColor(RED);
            toast(e.getMessage());
        }
    }

    private String displayResult() {
        if (showFraction && ansFraction != null) return formatFraction(ansFraction);
        return Evaluator.format(ans);
    }

    private void toggleSD() {
        if (!hasAns) {
            toast("Calculate something first");
            return;
        }
        if (ansFraction == null) {
            toast("No exact fraction for this result — it is decimal only");
            showFraction = false;
            return;
        }
        showFraction = !showFraction;
        justEvaluated = true;
    }

    private void storeVariable(String name) {
        String key = name.toLowerCase(Locale.US);
        try {
            double value;
            Fraction exact;
            if (!expression.trim().isEmpty() && !justEvaluated) {
                String expr = autoClosed(expression);
                value = Evaluator.evaluate(expr, angleMode, ans, hasAns, vars);
                exact = tryRational(expr);
            } else if (hasAns) {
                value = ans;
                exact = ansFraction;
            } else {
                toast("Nothing to store yet");
                stoPending = false;
                return;
            }
            vars.put(key, value);
            varFractions.put(key, exact);
            stoPending = false;
            shiftOn = false;
            alphaOn = false;
            toast("Stored in " + name + " = "
                    + (exact != null ? formatFraction(exact) : Evaluator.format(value)));
            saveState();
        } catch (Evaluator.CalcException e) {
            stoPending = false;
            toast(e.getMessage());
        }
        updateDisplay();
    }

    private void updateDisplay() {
        if (exprView == null) return;
        shiftChip.setVisibility(shiftOn ? View.VISIBLE : View.GONE);
        alphaChip.setVisibility(alphaOn ? View.VISIBLE : View.GONE);
        stoChip.setVisibility(stoPending ? View.VISIBLE : View.GONE);
        angleChip.setText(angleName());
        fracChip.setText(fractionPref ? "FRAC" : "DEC");
        historyView.setText(historyLine);
        exprView.setText(expression.isEmpty() ? "0" : expression);

        for (int i = 0; i < keyButtons.size(); i++) {
            Key key = keyDefs.get(i);
            boolean active = ("shift".equals(key.action) && shiftOn)
                    || ("alpha".equals(key.action) && alphaOn);
            styleKey(keyButtons.get(i), key, active);
        }

        resultView.setTextColor(GOLD_LIGHT);
        if (justEvaluated && hasAns) {
            resultView.setText("= " + displayResult());
            return;
        }
        if (expression.trim().isEmpty()) {
            resultView.setText(hasAns ? "ANS = " + displayResult() : "");
            return;
        }
        // Live preview
        String expr = autoClosed(expression);
        try {
            if (fractionPref) {
                Fraction exact = tryRational(expr);
                if (exact != null) {
                    resultView.setText("= " + formatFraction(exact));
                    return;
                }
                double value = Evaluator.evaluate(expr, angleMode, ans, hasAns, vars);
                resultView.setText("≈ " + Evaluator.format(value));
            } else {
                double value = Evaluator.evaluate(expr, angleMode, ans, hasAns, vars);
                resultView.setText("= " + Evaluator.format(value));
            }
        } catch (Exception e) {
            resultView.setText("");
        }
    }

    // --------------------------------------------------------------- mode page

    private View buildModePage() {
        LinearLayout body = vertical();
        pageHeader(body, "Mode", "Pick a page — everything works offline, no permissions.");

        String[][] modes = {
                {"calc", "123", "Calculate", "SHIFT · ALPHA · fractions"},
                {"graph", "↗", "Graph", "Plot f(x) and g(x)"},
                {"table", "≡", "Table", "f(x) value table"},
                {"equation", "x²", "Equation", "Quadratic · cubic · linear"},
                {"stats", "Σ", "Statistics", "Mean, SD, quartiles…"},
                {"matrix", "[ ]", "Matrix", "Det · inverse · A×B"},
                {"base", "01", "Base-N", "DEC BIN OCT HEX · logic"},
                {"units", "⇄", "Converter", "Length, mass, temp…"},
                {"complex", "i", "Complex", "a+bi · constants"},
                {"history", "↺", "History", "Past calculations"},
                {"vars", "A–M", "Variables", "A B C D X Y M · setup"},
        };
        for (int i = 0; i < modes.length; i += 2) {
            LinearLayout row = horizontal();
            row.setLayoutParams(matchWrap());
            row.addView(modeCard(modes[i]));
            if (i + 1 < modes.length) row.addView(modeCard(modes[i + 1]));
            else {
                View filler = new View(this);
                filler.setLayoutParams(lp(0, 1, 1));
                row.addView(filler);
            }
            body.addView(row);
        }

        LinearLayout setup = card();
        setup.addView(text("Setup", 17, GOLD_LIGHT, true));
        TextView info = text("Angle: " + angleName()
                + "   ·   Result: " + (fractionPref ? "Fraction first" : "Decimal first")
                + "   ·   Fractions: " + (mixedPref ? "Mixed" : "Improper"), 14, MUTED, false);
        info.setPadding(0, dp(6), 0, dp(10));
        setup.addView(info);
        LinearLayout row = horizontal();
        row.setLayoutParams(matchWrap());
        Button angleBtn = actionButton("Angle: " + angleName(), false, new SimpleAction() {
            @Override public void run() {
                angleMode = (angleMode + 1) % 3;
                saveState();
                showPage("mode");
            }
        });
        angleBtn.setLayoutParams(lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        setMargins(angleBtn, 2, 0, 2, 0);
        Button fracBtn = actionButton(fractionPref ? "FRAC first" : "DEC first", false,
                new SimpleAction() {
                    @Override public void run() {
                        fractionPref = !fractionPref;
                        saveState();
                        showPage("mode");
                    }
                });
        fracBtn.setLayoutParams(lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        setMargins(fracBtn, 2, 0, 2, 0);
        Button mixedBtn = actionButton(mixedPref ? "Mixed a b/c" : "Improper a/b", false,
                new SimpleAction() {
                    @Override public void run() {
                        mixedPref = !mixedPref;
                        saveState();
                        showPage("mode");
                    }
                });
        mixedBtn.setLayoutParams(lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        setMargins(mixedBtn, 2, 0, 2, 0);
        row.addView(angleBtn);
        row.addView(fracBtn);
        row.addView(mixedBtn);
        setup.addView(row);
        body.addView(setup);

        LinearLayout help = card();
        help.addView(text("Quick guide", 17, GOLD_LIGHT, true));
        TextView guide = text(
                "SHIFT (gold) gives the gold label above a key — sin⁻¹, 10ˣ, eˣ, ∛, x³…\n"
                + "ALPHA (red) gives variables A B C D X Y M on the red-labelled keys.\n"
                + "STO then a variable key stores the result. RCL shows stored values.\n"
                + "a/b makes fractions: 1 a/b 2 + 1 a/b 3 = 5/6 exactly. "
                + "SHIFT + a/b is mixed: 1 a b/c 2 a/b 3 = 1 2/3.\n"
                + "S⇔D switches the answer between fraction and decimal.\n"
                + "Graph: type f(x) with X (ALPHA + ln), drag to pan, pinch to zoom.",
                14, MUTED, false);
        guide.setPadding(0, dp(6), 0, 0);
        guide.setLineSpacing(dp(3), 1f);
        help.addView(guide);
        body.addView(help);

        return pageScroll(body);
    }

    private View modeCard(final String[] mode) {
        LinearLayout cardView = vertical();
        cardView.setBackground(pressable(CARD, CARD2, 18));
        cardView.setPadding(dp(14), dp(14), dp(14), dp(14));
        cardView.setLayoutParams(lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        setMargins(cardView, 4, 4, 4, 4);
        cardView.addView(text(mode[1], 24, GOLD, true));
        TextView title = text(mode[2], 16, TEXT, true);
        title.setPadding(0, dp(6), 0, dp(2));
        cardView.addView(title);
        cardView.addView(text(mode[3], 12, MUTED, false));
        cardView.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showPage(mode[0]); }
        });
        return cardView;
    }

    // -------------------------------------------------------------- graph page

    private View buildGraphPage() {
        LinearLayout body = vertical();
        pageHeader(body, "Graph", "Plot f(x) in gold and g(x) in blue. Drag to pan, "
                + "pinch or double-tap to zoom.");

        LinearLayout cardView = card();
        cardView.addView(text("f(x) =", 14, GOLD_LIGHT, true));
        final EditText fInput = input("e.g. sin(x), x²−2x+1, 1/x", graphF, false);
        cardView.addView(fInput);
        cardView.addView(text("g(x) =  (optional)", 14, BLUE, true));
        final EditText gInput = input("e.g. cos(x)", graphG, false);
        cardView.addView(gInput);

        final GraphView graph = new GraphView(this);
        graph.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(330)));
        graph.setBackground(roundedStroke(Color.rgb(18, 18, 24), 14,
                Color.argb(80, 212, 175, 55), 1));

        final TextView readout = outputView();
        readout.setText("Trace: move the slider to read f(x).");

        final GraphView.FunctionSource source = new GraphView.FunctionSource() {
            @Override public double eval(String expr, double x) {
                Map<String, Double> v = new HashMap<String, Double>(vars);
                v.put("x", x);
                try {
                    return Evaluator.evaluate(autoClosed(expr), angleMode, ans, hasAns, v);
                } catch (Exception e) {
                    return Double.NaN;
                }
            }
        };

        final Runnable plot = new Runnable() {
            @Override public void run() {
                graphF = fInput.getText().toString().trim();
                graphG = gInput.getText().toString().trim();
                graph.setFunctions(graphF, graphG, angleMode, source);
                saveState();
            }
        };

        LinearLayout presets = horizontal();
        presets.setLayoutParams(matchWrap());
        String[] presetExprs = {"sin(x)", "x²", "1/x", "tan(x)", "e^x"};
        // e^x is typed as e^(x) for the parser
        final String[] presetValues = {"sin(x)", "x²", "1/x", "tan(x)", "e^(x)"};
        for (int i = 0; i < presetExprs.length; i++) {
            final String value = presetValues[i];
            Button chip = actionButton(presetExprs[i], false, new SimpleAction() {
                @Override public void run() {
                    fInput.setText(value);
                    plot.run();
                }
            });
            chip.setTextSize(12);
            chip.setMinHeight(dp(38));
            chip.setLayoutParams(lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            setMargins(chip, 2, 0, 2, 8);
            presets.addView(chip);
        }
        cardView.addView(presets);

        Button plotBtn = actionButton("Plot graph", true, new SimpleAction() {
            @Override public void run() { plot.run(); }
        });
        plotBtn.setLayoutParams(matchWrap());
        cardView.addView(plotBtn);
        body.addView(cardView);

        LinearLayout graphCard = card();
        graphCard.addView(graph);
        LinearLayout zoomRow = horizontal();
        zoomRow.setLayoutParams(matchWrap());
        zoomRow.setPadding(0, dp(8), 0, 0);
        Button zoomOut = actionButton("− Zoom out", false, new SimpleAction() {
            @Override public void run() { graph.zoom(1.5); }
        });
        zoomOut.setLayoutParams(lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        setMargins(zoomOut, 2, 0, 2, 0);
        Button zoomIn = actionButton("+ Zoom in", false, new SimpleAction() {
            @Override public void run() { graph.zoom(0.66); }
        });
        zoomIn.setLayoutParams(lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        setMargins(zoomIn, 2, 0, 2, 0);
        Button reset = actionButton("Reset view", false, new SimpleAction() {
            @Override public void run() { graph.resetView(); }
        });
        reset.setLayoutParams(lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        setMargins(reset, 2, 0, 2, 0);
        zoomRow.addView(zoomOut);
        zoomRow.addView(zoomIn);
        zoomRow.addView(reset);
        graphCard.addView(zoomRow);

        TextView traceLabel = text("Trace f(x)", 13, MUTED, true);
        traceLabel.setPadding(0, dp(10), 0, 0);
        graphCard.addView(traceLabel);
        SeekBar trace = new SeekBar(this);
        trace.setMax(1000);
        trace.setProgress(500);
        trace.setLayoutParams(matchWrap());
        trace.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                double min = graph.visibleMinX();
                double max = graph.visibleMaxX();
                if (Double.isInfinite(min) || Double.isInfinite(max)) return;
                double x = min + (max - min) * progress / 1000.0;
                graph.setTraceX(x);
                double y = source.eval(graphF, x);
                String text = "x = " + Evaluator.format(x)
                        + "    f(x) = " + (Double.isNaN(y) ? "undefined"
                                : Evaluator.format(y));
                if (!graphG.trim().isEmpty()) {
                    double gy = source.eval(graphG, x);
                    text += "    g(x) = " + (Double.isNaN(gy) ? "undefined"
                            : Evaluator.format(gy));
                }
                readout.setText(text);
            }
            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) {}
        });
        graphCard.addView(trace);
        graphCard.addView(readout);
        body.addView(graphCard);

        graph.post(new Runnable() {
            @Override public void run() {
                graph.resetView();
                plot.run();
            }
        });
        return pageScroll(body);
    }

    // -------------------------------------------------------------- table page

    private View buildTablePage() {
        LinearLayout body = vertical();
        pageHeader(body, "Table", "Values of f(x) from start to end.");

        LinearLayout cardView = card();
        cardView.addView(text("f(x) =", 14, GOLD_LIGHT, true));
        final EditText fInput = input("e.g. x²+2x", "x²", false);
        cardView.addView(fInput);
        LinearLayout rangeRow = horizontal();
        rangeRow.setLayoutParams(matchWrap());
        final EditText startInput = input("Start", "-5", true);
        final EditText endInput = input("End", "5", true);
        final EditText stepInput = input("Step", "1", true);
        startInput.setLayoutParams(lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        endInput.setLayoutParams(lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        stepInput.setLayoutParams(lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        setMargins(startInput, 2, 4, 2, 8);
        setMargins(endInput, 2, 4, 2, 8);
        setMargins(stepInput, 2, 4, 2, 8);
        rangeRow.addView(startInput);
        rangeRow.addView(endInput);
        rangeRow.addView(stepInput);
        cardView.addView(rangeRow);
        final TextView output = outputView();
        output.setTypeface(Typeface.MONOSPACE);
        Button go = actionButton("Generate table", true, new SimpleAction() {
            @Override public void run() {
                try {
                    String expr = autoClosed(fInput.getText().toString().trim());
                    if (expr.isEmpty()) throw new IllegalArgumentException("Enter f(x)");
                    double start = parseInput(startInput, "start");
                    double end = parseInput(endInput, "end");
                    double step = parseInput(stepInput, "step");
                    if (step == 0) throw new IllegalArgumentException("Step must not be 0");
                    if ((end - start) / step < 0) {
                        throw new IllegalArgumentException("Step sign does not reach the end");
                    }
                    StringBuilder sb = new StringBuilder();
                    sb.append("x\t\tf(x)\n");
                    int count = 0;
                    for (double x = start;
                         step > 0 ? x <= end + 1e-9 : x >= end - 1e-9;
                         x += step) {
                        if (++count > 500) {
                            sb.append("… (stopped at 500 rows)");
                            break;
                        }
                        Map<String, Double> v = new HashMap<String, Double>(vars);
                        v.put("x", x);
                        String y;
                        try {
                            y = Evaluator.format(Evaluator.evaluate(
                                    expr, angleMode, ans, hasAns, v));
                        } catch (Exception e) {
                            y = "undefined";
                        }
                        sb.append(Evaluator.format(x)).append("\t\t").append(y).append('\n');
                    }
                    output.setText(sb.toString().trim());
                } catch (IllegalArgumentException e) {
                    output.setText("Error: " + e.getMessage());
                }
            }
        });
        go.setLayoutParams(matchWrap());
        cardView.addView(go);
        cardView.addView(output);
        body.addView(cardView);
        return pageScroll(body);
    }

    // ----------------------------------------------------------- equation page

    private View buildEquationPage() {
        LinearLayout body = vertical();
        pageHeader(body, "Equation", "Quadratic, cubic and simultaneous equations.");

        // Quadratic
        LinearLayout quad = card();
        quad.addView(text("Quadratic  a x² + b x + c = 0", 16, GOLD_LIGHT, true));
        final EditText qa = input("a", "1", true);
        final EditText qb = input("b", "-5", true);
        final EditText qc = input("c", "6", true);
        quad.addView(qa); quad.addView(qb); quad.addView(qc);
        final TextView quadOut = outputView();
        Button quadBtn = actionButton("Solve quadratic", true, new SimpleAction() {
            @Override public void run() {
                try {
                    double a = parseInput(qa, "a");
                    double b = parseInput(qb, "b");
                    double c = parseInput(qc, "c");
                    CalcMath.QuadraticResult r = CalcMath.solveQuadratic(a, b, c);
                    StringBuilder sb = new StringBuilder();
                    sb.append("Discriminant Δ = ").append(Evaluator.format(r.discriminant))
                      .append('\n');
                    if (r.complex) {
                        sb.append("x₁ = ").append(new CalcMath.Complex(r.x1Real, r.x1Imag).format())
                          .append("\nx₂ = ").append(new CalcMath.Complex(r.x2Real, r.x2Imag).format());
                    } else {
                        sb.append("x₁ = ").append(Evaluator.format(r.x1Real))
                          .append("\nx₂ = ").append(Evaluator.format(r.x2Real));
                        Fraction exact1 = Fraction.fromDoubleExact(r.x1Real);
                        Fraction exact2 = Fraction.fromDoubleExact(r.x2Real);
                        if (exact1 != null && exact2 != null
                                && (!exact1.isInteger() || !exact2.isInteger())) {
                            sb.append("\nAs fractions: x₁ = ").append(formatFraction(exact1))
                              .append(",  x₂ = ").append(formatFraction(exact2));
                        }
                    }
                    quadOut.setText(sb.toString());
                } catch (IllegalArgumentException e) {
                    quadOut.setText("Error: " + e.getMessage());
                }
            }
        });
        quadBtn.setLayoutParams(matchWrap());
        quad.addView(quadBtn);
        quad.addView(quadOut);
        body.addView(quad);

        // Cubic
        LinearLayout cubic = card();
        cubic.addView(text("Cubic  a x³ + b x² + c x + d = 0", 16, GOLD_LIGHT, true));
        final EditText ca = input("a", "1", true);
        final EditText cb = input("b", "-6", true);
        final EditText cc = input("c", "11", true);
        final EditText cd = input("d", "-6", true);
        cubic.addView(ca); cubic.addView(cb); cubic.addView(cc); cubic.addView(cd);
        final TextView cubicOut = outputView();
        Button cubicBtn = actionButton("Solve cubic", true, new SimpleAction() {
            @Override public void run() {
                try {
                    List<Double> roots = CalcMath.solveCubicReal(
                            parseInput(ca, "a"), parseInput(cb, "b"),
                            parseInput(cc, "c"), parseInput(cd, "d"));
                    StringBuilder sb = new StringBuilder("Real root(s):\n");
                    for (int i = 0; i < roots.size(); i++) {
                        sb.append("x").append(i + 1).append(" = ")
                          .append(Evaluator.format(roots.get(i)));
                        if (i < roots.size() - 1) sb.append('\n');
                    }
                    if (roots.size() == 1) {
                        sb.append("\n(The other two roots are complex.)");
                    }
                    cubicOut.setText(sb.toString());
                } catch (IllegalArgumentException e) {
                    cubicOut.setText("Error: " + e.getMessage());
                }
            }
        });
        cubicBtn.setLayoutParams(matchWrap());
        cubic.addView(cubicBtn);
        cubic.addView(cubicOut);
        body.addView(cubic);

        // Linear 2x2
        LinearLayout lin = card();
        lin.addView(text("Simultaneous  a₁x + b₁y = c₁ ,  a₂x + b₂y = c₂",
                16, GOLD_LIGHT, true));
        final EditText la1 = input("a₁", "2", true);
        final EditText lb1 = input("b₁", "3", true);
        final EditText lc1 = input("c₁", "8", true);
        final EditText la2 = input("a₂", "1", true);
        final EditText lb2 = input("b₂", "-1", true);
        final EditText lc2 = input("c₂", "1", true);
        lin.addView(la1); lin.addView(lb1); lin.addView(lc1);
        lin.addView(la2); lin.addView(lb2); lin.addView(lc2);
        final TextView linOut = outputView();
        Button linBtn = actionButton("Solve simultaneous", true, new SimpleAction() {
            @Override public void run() {
                try {
                    double[] sol = CalcMath.solveLinear2(
                            parseInput(la1, "a₁"), parseInput(lb1, "b₁"), parseInput(lc1, "c₁"),
                            parseInput(la2, "a₂"), parseInput(lb2, "b₂"), parseInput(lc2, "c₂"));
                    linOut.setText("x = " + Evaluator.format(sol[0])
                            + "\ny = " + Evaluator.format(sol[1]));
                } catch (IllegalArgumentException e) {
                    linOut.setText("Error: " + e.getMessage());
                }
            }
        });
        linBtn.setLayoutParams(matchWrap());
        lin.addView(linBtn);
        lin.addView(linOut);
        body.addView(lin);
        return pageScroll(body);
    }

    // ---------------------------------------------------------- statistics page

    private View buildStatsPage() {
        LinearLayout body = vertical();
        pageHeader(body, "Statistics", "Type numbers separated by commas or spaces.");

        LinearLayout cardView = card();
        final EditText dataInput = input("e.g. 4, 8, 15, 16, 23, 42", "4, 8, 15, 16, 23, 42", false);
        dataInput.setSingleLine(false);
        dataInput.setMinLines(2);
        cardView.addView(dataInput);
        final TextView output = outputView();
        Button go = actionButton("Calculate statistics", true, new SimpleAction() {
            @Override public void run() {
                try {
                    List<Double> data = CalcMath.parseNumberList(
                            dataInput.getText().toString());
                    CalcMath.Stats st = CalcMath.statistics(data);
                    StringBuilder sb = new StringBuilder();
                    sb.append("Count n = ").append(st.count).append('\n');
                    sb.append("Sum Σx = ").append(Evaluator.format(st.sum)).append('\n');
                    sb.append("Mean x̄ = ").append(Evaluator.format(st.mean)).append('\n');
                    sb.append("Median = ").append(Evaluator.format(st.median)).append('\n');
                    sb.append("Mode = ").append(st.modes.isEmpty() ? "none"
                            : CalcMath.joinDoubles(st.modes, ", ")).append('\n');
                    sb.append("Min = ").append(Evaluator.format(st.min))
                      .append("    Max = ").append(Evaluator.format(st.max)).append('\n');
                    sb.append("Range = ").append(Evaluator.format(st.range)).append('\n');
                    sb.append("Q1 = ").append(Evaluator.format(st.q1))
                      .append("    Q3 = ").append(Evaluator.format(st.q3)).append('\n');
                    sb.append("Population SD σ = ").append(Evaluator.format(st.popSd))
                      .append("    Variance σ² = ").append(Evaluator.format(st.popVariance))
                      .append('\n');
                    if (Double.isNaN(st.sampleSd)) {
                        sb.append("Sample SD s = — (need at least 2 values)");
                    } else {
                        sb.append("Sample SD s = ").append(Evaluator.format(st.sampleSd))
                          .append("    Variance s² = ")
                          .append(Evaluator.format(st.sampleVariance));
                    }
                    output.setText(sb.toString());
                } catch (IllegalArgumentException e) {
                    output.setText("Error: " + e.getMessage());
                }
            }
        });
        go.setLayoutParams(matchWrap());
        cardView.addView(go);
        cardView.addView(output);
        body.addView(cardView);
        return pageScroll(body);
    }

    // -------------------------------------------------------------- matrix page

    private EditText[][] matrixInputs;
    private EditText[][] matrixInputsB;
    private int matrixSize = 2;

    private LinearLayout matrixGrid(EditText[][] store, int size, String[][] defaults) {
        LinearLayout grid = vertical();
        grid.setLayoutParams(matchWrap());
        for (int i = 0; i < size; i++) {
            LinearLayout row = horizontal();
            row.setLayoutParams(matchWrap());
            for (int j = 0; j < size; j++) {
                EditText e = input("0", defaults[i][j], true);
                e.setGravity(Gravity.CENTER);
                e.setLayoutParams(lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                setMargins(e, 3, 3, 3, 3);
                store[i][j] = e;
                row.addView(e);
            }
            grid.addView(row);
        }
        return grid;
    }

    private double[][] readMatrix(EditText[][] store, int size) {
        double[][] m = new double[size][size];
        for (int i = 0; i < size; i++) {
            for (int j = 0; j < size; j++) {
                String s = store[i][j].getText().toString().trim();
                m[i][j] = s.isEmpty() ? 0 : parseInput(store[i][j], "matrix entry");
            }
        }
        return m;
    }

    private View buildMatrixPage() {
        LinearLayout body = vertical();
        pageHeader(body, "Matrix", "Determinant, inverse, transpose, A+B, A−B and A×B.");

        LinearLayout cardView = card();
        final LinearLayout grids = vertical();
        grids.setLayoutParams(matchWrap());
        final TextView output = outputView();
        output.setTypeface(Typeface.MONOSPACE);

        final Runnable rebuild = new Runnable() {
            @Override public void run() {
                grids.removeAllViews();
                matrixInputs = new EditText[matrixSize][matrixSize];
                matrixInputsB = new EditText[matrixSize][matrixSize];
                String[][] defA = matrixSize == 2
                        ? new String[][]{{"1", "2"}, {"3", "4"}}
                        : new String[][]{{"1", "2", "3"}, {"0", "1", "4"}, {"5", "6", "0"}};
                String[][] defB = matrixSize == 2
                        ? new String[][]{{"5", "6"}, {"7", "8"}}
                        : new String[][]{{"1", "0", "0"}, {"0", "1", "0"}, {"0", "0", "1"}};
                TextView labelA = text("Matrix A", 15, GOLD_LIGHT, true);
                labelA.setPadding(0, dp(4), 0, dp(2));
                grids.addView(labelA);
                grids.addView(matrixGrid(matrixInputs, matrixSize, defA));
                TextView labelB = text("Matrix B", 15, BLUE, true);
                labelB.setPadding(0, dp(8), 0, dp(2));
                grids.addView(labelB);
                grids.addView(matrixGrid(matrixInputsB, matrixSize, defB));
            }
        };

        chipSelector(cardView, new String[]{"2 × 2", "3 × 3"}, 0, new OnSelect() {
            @Override public void select(int index) {
                matrixSize = index == 0 ? 2 : 3;
                rebuild.run();
            }
        });
        cardView.addView(grids);
        rebuild.run();

        String[] ops = {"det A", "A⁻¹", "Aᵀ", "A+B", "A−B", "A×B"};
        LinearLayout opRow1 = horizontal();
        opRow1.setLayoutParams(matchWrap());
        LinearLayout opRow2 = horizontal();
        opRow2.setLayoutParams(matchWrap());
        for (int i = 0; i < ops.length; i++) {
            final int op = i;
            Button b = actionButton(ops[i], op == 0, new SimpleAction() {
                @Override public void run() {
                    try {
                        double[][] a = readMatrix(matrixInputs, matrixSize);
                        double[][] bMat = readMatrix(matrixInputsB, matrixSize);
                        switch (op) {
                            case 0:
                                output.setText("det(A) = "
                                        + Evaluator.format(CalcMath.determinant(a)));
                                break;
                            case 1:
                                output.setText("A⁻¹ =\n"
                                        + CalcMath.formatMatrix(CalcMath.inverse(a)));
                                break;
                            case 2:
                                output.setText("Aᵀ =\n"
                                        + CalcMath.formatMatrix(CalcMath.transpose(a)));
                                break;
                            case 3:
                                output.setText("A + B =\n"
                                        + CalcMath.formatMatrix(CalcMath.add(a, bMat)));
                                break;
                            case 4:
                                output.setText("A − B =\n"
                                        + CalcMath.formatMatrix(CalcMath.subtract(a, bMat)));
                                break;
                            default:
                                output.setText("A × B =\n"
                                        + CalcMath.formatMatrix(CalcMath.multiply(a, bMat)));
                                break;
                        }
                    } catch (IllegalArgumentException e) {
                        output.setText("Error: " + e.getMessage());
                    }
                }
            });
            b.setLayoutParams(lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            setMargins(b, 2, 6, 2, 0);
            if (i < 3) opRow1.addView(b); else opRow2.addView(b);
        }
        cardView.addView(opRow1);
        cardView.addView(opRow2);
        cardView.addView(output);
        body.addView(cardView);
        return pageScroll(body);
    }

    // --------------------------------------------------------------- base page

    private View buildBasePage() {
        LinearLayout body = vertical();
        pageHeader(body, "Base-N", "Convert between DEC, BIN, OCT and HEX, plus logic operations.");

        LinearLayout cardView = card();
        cardView.addView(text("Value", 14, GOLD_LIGHT, true));
        final EditText valueInput = input("e.g. 255, FF, 11111111", "255", false);
        cardView.addView(valueInput);
        cardView.addView(text("Input base", 14, MUTED, true));
        final int[] bases = {10, 2, 8, 16};
        final int[] selected = chipSelector(cardView,
                new String[]{"DEC", "BIN", "OCT", "HEX"}, 0, null);
        final TextView output = outputView();
        output.setTypeface(Typeface.MONOSPACE);
        Button convert = actionButton("Convert", true, new SimpleAction() {
            @Override public void run() {
                try {
                    long value = CalcMath.parseInBase(
                            valueInput.getText().toString(), bases[selected[0]]);
                    output.setText("DEC  " + CalcMath.toBase(value, 10)
                            + "\nBIN  " + CalcMath.toBase(value, 2)
                            + "\nOCT  " + CalcMath.toBase(value, 8)
                            + "\nHEX  " + CalcMath.toBase(value, 16));
                } catch (IllegalArgumentException e) {
                    output.setText("Error: " + e.getMessage());
                }
            }
        });
        convert.setLayoutParams(matchWrap());
        cardView.addView(convert);
        cardView.addView(output);
        body.addView(cardView);

        LinearLayout logic = card();
        logic.addView(text("Logic (decimal inputs)", 16, GOLD_LIGHT, true));
        final EditText aInput = input("A (decimal)", "12", true);
        final EditText bInput = input("B (decimal)", "10", true);
        logic.addView(aInput);
        logic.addView(bInput);
        final TextView logicOut = outputView();
        logicOut.setTypeface(Typeface.MONOSPACE);
        String[] ops = {"A AND B", "A OR B", "A XOR B", "NOT A", "A << 1", "A >> 1"};
        LinearLayout row1 = horizontal();
        row1.setLayoutParams(matchWrap());
        LinearLayout row2 = horizontal();
        row2.setLayoutParams(matchWrap());
        for (int i = 0; i < ops.length; i++) {
            final int op = i;
            Button b = actionButton(ops[i], false, new SimpleAction() {
                @Override public void run() {
                    try {
                        long a = (long) parseInput(aInput, "A");
                        long bVal = (long) parseInput(bInput, "B");
                        long result;
                        String name;
                        switch (op) {
                            case 0: result = a & bVal; name = "A AND B"; break;
                            case 1: result = a | bVal; name = "A OR B"; break;
                            case 2: result = a ^ bVal; name = "A XOR B"; break;
                            case 3: result = ~a; name = "NOT A"; break;
                            case 4: result = a << 1; name = "A << 1"; break;
                            default: result = a >> 1; name = "A >> 1"; break;
                        }
                        logicOut.setText(name + " = " + result
                                + "\nBIN  " + CalcMath.toBase(result, 2)
                                + "\nHEX  " + CalcMath.toBase(result, 16));
                    } catch (IllegalArgumentException e) {
                        logicOut.setText("Error: " + e.getMessage());
                    }
                }
            });
            b.setTextSize(12);
            b.setLayoutParams(lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            setMargins(b, 2, 6, 2, 0);
            if (i < 3) row1.addView(b); else row2.addView(b);
        }
        logic.addView(row1);
        logic.addView(row2);
        logic.addView(logicOut);
        body.addView(logic);
        return pageScroll(body);
    }

    // -------------------------------------------------------------- units page

    private View buildUnitsPage() {
        LinearLayout body = vertical();
        pageHeader(body, "Converter", "Length, mass, temperature, time, data, speed, area, volume.");

        LinearLayout cardView = card();
        final EditText valueInput = input("Value", "1", true);
        final Spinner fromSpinner = new Spinner(this);
        final Spinner toSpinner = new Spinner(this);
        final TextView output = outputView();
        final int[] category = {0};

        HorizontalScrollView catScroll = new HorizontalScrollView(this);
        catScroll.setHorizontalScrollBarEnabled(false);
        catScroll.setLayoutParams(matchWrap());
        LinearLayout catRow = horizontal();
        final List<Button> catChips = new ArrayList<Button>();
        for (int i = 0; i < CalcMath.UNIT_CATEGORIES.length; i++) {
            final int index = i;
            Button chip = new Button(this);
            chip.setText(CalcMath.UNIT_CATEGORIES[i]);
            chip.setAllCaps(false);
            chip.setTextSize(13);
            chip.setTypeface(Typeface.DEFAULT_BOLD);
            chip.setMinHeight(dp(40));
            chip.setPadding(dp(14), dp(4), dp(14), dp(4));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            p.setMargins(dp(2), dp(2), dp(2), dp(8));
            chip.setLayoutParams(p);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    category[0] = index;
                    styleChips(catChips, index);
                    fillUnitSpinners(fromSpinner, toSpinner, index);
                }
            });
            catChips.add(chip);
            catRow.addView(chip);
        }
        styleChips(catChips, 0);
        catScroll.addView(catRow);
        cardView.addView(catScroll);

        cardView.addView(text("Value", 14, GOLD_LIGHT, true));
        cardView.addView(valueInput);
        cardView.addView(text("From", 14, MUTED, true));
        fromSpinner.setLayoutParams(matchWrap());
        cardView.addView(fromSpinner);
        cardView.addView(text("To", 14, MUTED, true));
        toSpinner.setLayoutParams(matchWrap());
        cardView.addView(toSpinner);
        fillUnitSpinners(fromSpinner, toSpinner, 0);

        LinearLayout row = horizontal();
        row.setLayoutParams(matchWrap());
        Button convert = actionButton("Convert", true, new SimpleAction() {
            @Override public void run() {
                try {
                    double value = parseInput(valueInput, "value");
                    int from = fromSpinner.getSelectedItemPosition();
                    int to = toSpinner.getSelectedItemPosition();
                    double result = CalcMath.convertUnit(category[0], from, to, value);
                    String[] names = CalcMath.unitNames(category[0]);
                    output.setText(Evaluator.format(value) + " " + names[from]
                            + "  =  " + Evaluator.format(result) + " " + names[to]);
                } catch (IllegalArgumentException e) {
                    output.setText("Error: " + e.getMessage());
                }
            }
        });
        convert.setLayoutParams(lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 2));
        setMargins(convert, 2, 10, 2, 0);
        Button swap = actionButton("⇅ Swap", false, new SimpleAction() {
            @Override public void run() {
                int from = fromSpinner.getSelectedItemPosition();
                fromSpinner.setSelection(toSpinner.getSelectedItemPosition());
                toSpinner.setSelection(from);
            }
        });
        swap.setLayoutParams(lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        setMargins(swap, 2, 10, 2, 0);
        row.addView(convert);
        row.addView(swap);
        cardView.addView(row);
        cardView.addView(output);
        body.addView(cardView);
        return pageScroll(body);
    }

    private void fillUnitSpinners(Spinner from, Spinner to, int category) {
        String[] names = CalcMath.unitNames(category);
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(
                this, android.R.layout.simple_spinner_item, names) {
            @Override public View getView(int position, View convertView,
                                          ViewGroup parent) {
                View v = super.getView(position, convertView, parent);
                if (v instanceof TextView) ((TextView) v).setTextColor(TEXT);
                return v;
            }
        };
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        from.setAdapter(adapter);
        to.setAdapter(adapter);
        from.setSelection(0);
        to.setSelection(Math.min(2, names.length - 1));
        int bg = CARD2;
        from.setBackground(roundedStroke(bg, 10, Color.argb(90, 212, 175, 55), 1));
        to.setBackground(roundedStroke(bg, 10, Color.argb(90, 212, 175, 55), 1));
        from.setPadding(dp(10), dp(8), dp(10), dp(8));
        to.setPadding(dp(10), dp(8), dp(10), dp(8));
    }

    // ------------------------------------------------------------ complex page

    private View buildComplexPage() {
        LinearLayout body = vertical();
        pageHeader(body, "Complex & Constants",
                "Arithmetic with a + bi, polar form, and physical constants.");

        LinearLayout cardView = card();
        cardView.addView(text("First number  a + bi", 15, GOLD_LIGHT, true));
        final EditText re1 = input("a (real)", "3", true);
        final EditText im1 = input("b (imaginary)", "4", true);
        cardView.addView(re1);
        cardView.addView(im1);
        cardView.addView(text("Second number  c + di", 15, BLUE, true));
        final EditText re2 = input("c (real)", "1", true);
        final EditText im2 = input("d (imaginary)", "-2", true);
        cardView.addView(re2);
        cardView.addView(im2);
        final TextView output = outputView();

        String[] ops = {"z₁ + z₂", "z₁ − z₂", "z₁ × z₂", "z₁ ÷ z₂", "|z₁| & arg", "Polar z₁"};
        LinearLayout row1 = horizontal();
        row1.setLayoutParams(matchWrap());
        LinearLayout row2 = horizontal();
        row2.setLayoutParams(matchWrap());
        for (int i = 0; i < ops.length; i++) {
            final int op = i;
            Button b = actionButton(ops[i], op == 0, new SimpleAction() {
                @Override public void run() {
                    try {
                        CalcMath.Complex z1 = new CalcMath.Complex(
                                parseInput(re1, "a"), parseInput(im1, "b"));
                        CalcMath.Complex z2 = new CalcMath.Complex(
                                parseInput(re2, "c"), parseInput(im2, "d"));
                        switch (op) {
                            case 0: output.setText("z₁ + z₂ = " + z1.add(z2).format()); break;
                            case 1: output.setText("z₁ − z₂ = " + z1.subtract(z2).format()); break;
                            case 2: output.setText("z₁ × z₂ = " + z1.multiply(z2).format()); break;
                            case 3: output.setText("z₁ ÷ z₂ = " + z1.divide(z2).format()); break;
                            case 4:
                                output.setText("|z₁| = " + Evaluator.format(z1.modulus())
                                        + "\narg(z₁) = " + Evaluator.format(z1.argumentDeg())
                                        + "°");
                                break;
                            default:
                                output.setText("z₁ = " + Evaluator.format(z1.modulus())
                                        + " ∠ " + Evaluator.format(z1.argumentDeg()) + "°"
                                        + "\n= " + Evaluator.format(z1.modulus())
                                        + "(cos " + Evaluator.format(z1.argumentDeg())
                                        + "° + i sin " + Evaluator.format(z1.argumentDeg())
                                        + "°)");
                                break;
                        }
                    } catch (IllegalArgumentException e) {
                        output.setText("Error: " + e.getMessage());
                    }
                }
            });
            b.setTextSize(13);
            b.setLayoutParams(lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            setMargins(b, 2, 6, 2, 0);
            if (i < 3) row1.addView(b); else row2.addView(b);
        }
        cardView.addView(row1);
        cardView.addView(row2);
        cardView.addView(output);
        body.addView(cardView);

        LinearLayout constants = card();
        constants.addView(text("Constants — tap to insert into Calculate",
                16, GOLD_LIGHT, true));
        for (final String[] constant : CalcMath.CONSTANTS) {
            Button b = actionButton(constant[0] + "  =  " + constant[1], false,
                    new SimpleAction() {
                        @Override public void run() {
                            insertConstant(constant[1]);
                            showPage("calc");
                        }
                    });
            b.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            b.setTextSize(13);
            b.setLayoutParams(matchWrap());
            setMargins(b, 0, 4, 0, 0);
            constants.addView(b);
        }
        body.addView(constants);
        return pageScroll(body);
    }

    // ------------------------------------------------------------ history page

    private View buildHistoryPage() {
        LinearLayout body = vertical();
        pageHeader(body, "History", "Tap an entry to reuse its result in Calculate.");

        if (history.isEmpty()) {
            LinearLayout empty = card();
            empty.addView(text("No calculations yet.", 15, MUTED, false));
            body.addView(empty);
        } else {
            for (int i = history.size() - 1; i >= 0; i--) {
                final String[] entry = history.get(i);
                LinearLayout entryCard = vertical();
                entryCard.setBackground(pressable(CARD, CARD2, 16));
                entryCard.setPadding(dp(14), dp(10), dp(14), dp(10));
                entryCard.setLayoutParams(matchWrap());
                setMargins(entryCard, 0, 0, 0, 8);
                TextView expr = text(entry[0], 15, MUTED, false);
                expr.setGravity(Gravity.END);
                entryCard.addView(expr);
                TextView result = text("= " + entry[1], 19, GOLD_LIGHT, true);
                result.setGravity(Gravity.END);
                entryCard.addView(result);
                entryCard.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        expression = resultToExpression(entry[1]);
                        justEvaluated = false;
                        showPage("calc");
                    }
                });
                body.addView(entryCard);
            }
            Button clear = actionButton("Clear history", false, new SimpleAction() {
                @Override public void run() {
                    history.clear();
                    saveState();
                    showPage("history");
                }
            });
            clear.setLayoutParams(matchWrap());
            body.addView(clear);
        }
        return pageScroll(body);
    }

    /** "1 2/3" -> "1┘2┘3", "5/6" -> "5┘6", plain numbers stay as they are. */
    private String resultToExpression(String result) {
        String s = result.trim().replace('−', '-');
        try {
            if (s.contains(" ") && s.contains("/")) {
                String[] parts = s.split("\\s+");
                String[] frac = parts[1].split("/");
                return parts[0] + "┘" + frac[0] + "┘" + frac[1];
            }
            if (s.contains("/")) {
                String[] frac = s.split("/");
                return frac[0] + "┘" + frac[1];
            }
        } catch (RuntimeException ignored) {
            // fall through to the raw text
        }
        return s;
    }

    // ----------------------------------------------------------- variables page

    private View buildVarsPage() {
        LinearLayout body = vertical();
        pageHeader(body, "Variables & Setup",
                "ALPHA + a red-labelled key inserts a variable. STO stores into one.");

        LinearLayout cardView = card();
        for (final String name : VAR_NAMES) {
            final String key = name.toLowerCase(Locale.US);
            LinearLayout row = horizontal();
            row.setLayoutParams(matchWrap());
            row.setPadding(0, dp(4), 0, dp(4));
            TextView label = text(name, 18, RED, true);
            label.setLayoutParams(lp(dp(36), ViewGroup.LayoutParams.WRAP_CONTENT, 0));
            row.addView(label);
            double value = vars.containsKey(key) ? vars.get(key) : 0.0;
            Fraction exact = varFractions.get(key);
            String shown = exact != null
                    ? formatFraction(exact) + "  (" + Evaluator.format(value) + ")"
                    : Evaluator.format(value);
            TextView valueView = text("= " + shown, 16, TEXT, false);
            valueView.setLayoutParams(lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            row.addView(valueView);
            Button insertBtn = actionButton("Insert", false, new SimpleAction() {
                @Override public void run() {
                    insert(name);
                    showPage("calc");
                }
            });
            insertBtn.setMinHeight(dp(38));
            row.addView(insertBtn);
            cardView.addView(row);
        }
        LinearLayout ansRow = horizontal();
        ansRow.setLayoutParams(matchWrap());
        ansRow.setPadding(0, dp(4), 0, dp(4));
        TextView ansLabel = text("ANS", 16, GOLD, true);
        ansLabel.setLayoutParams(lp(dp(52), ViewGroup.LayoutParams.WRAP_CONTENT, 0));
        ansRow.addView(ansLabel);
        ansRow.addView(text(hasAns ? "= " + displayResult() : "= —", 16, TEXT, false));
        cardView.addView(ansRow);

        Button clearVars = actionButton("Clear all variables", false, new SimpleAction() {
            @Override public void run() {
                vars.clear();
                varFractions.clear();
                saveState();
                showPage("vars");
            }
        });
        clearVars.setLayoutParams(matchWrap());
        setMargins(clearVars, 0, 10, 0, 0);
        cardView.addView(clearVars);
        body.addView(cardView);

        LinearLayout setup = card();
        setup.addView(text("Setup", 17, GOLD_LIGHT, true));

        TextView angleLabel = text("Angle unit", 14, MUTED, true);
        angleLabel.setPadding(0, dp(10), 0, dp(2));
        setup.addView(angleLabel);
        chipSelector(setup, new String[]{"DEG", "RAD", "GRAD"}, angleMode, new OnSelect() {
            @Override public void select(int index) {
                angleMode = index;
                saveState();
            }
        });

        TextView resultLabel = text("Result preference", 14, MUTED, true);
        resultLabel.setPadding(0, dp(6), 0, dp(2));
        setup.addView(resultLabel);
        chipSelector(setup, new String[]{"Fraction first", "Decimal first"},
                fractionPref ? 0 : 1, new OnSelect() {
                    @Override public void select(int index) {
                        fractionPref = index == 0;
                        saveState();
                    }
                });

        TextView fracLabel = text("Fraction display", 14, MUTED, true);
        fracLabel.setPadding(0, dp(6), 0, dp(2));
        setup.addView(fracLabel);
        chipSelector(setup, new String[]{"Mixed  1 2/3", "Improper  5/3"},
                mixedPref ? 0 : 1, new OnSelect() {
                    @Override public void select(int index) {
                        mixedPref = index == 0;
                        saveState();
                    }
                });

        TextView note = text("S⇔D on the keypad switches one answer between "
                + "fraction and decimal. SHIFT + S⇔D switches mixed/improper.",
                13, MUTED, false);
        note.setPadding(0, dp(8), 0, 0);
        setup.addView(note);
        body.addView(setup);
        return pageScroll(body);
    }
}
