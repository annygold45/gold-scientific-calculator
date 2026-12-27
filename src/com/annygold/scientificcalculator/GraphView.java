package com.annygold.scientificcalculator;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Lightweight function plotter: grid, axes, labels, pan, pinch-zoom, trace. */
public class GraphView extends View {

    public interface FunctionSource {
        /** Returns NaN for undefined points. */
        double eval(String expr, double x);
    }

    private String exprF = "x²";
    private String exprG = "";
    private int angleMode = Evaluator.ANGLE_DEG;
    private FunctionSource source;

    private double centerX = 0, centerY = 0;
    private double unitsPerPixel = 20.0 / 400.0; // ~20 units across 400px initially
    private double traceX = Double.NaN;

    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint axisPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tracePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bgPaint = new Paint();

    private final GestureDetector gestureDetector;
    private final ScaleGestureDetector scaleDetector;
    private float lastTouchX, lastTouchY;
    private boolean dragging;

    public GraphView(Context context) {
        super(context);
        float density = getResources().getDisplayMetrics().density;
        bgPaint.setColor(Color.rgb(18, 18, 24));
        gridPaint.setColor(Color.argb(55, 212, 175, 55));
        gridPaint.setStrokeWidth(1f);
        axisPaint.setColor(Color.argb(200, 240, 220, 160));
        axisPaint.setStrokeWidth(1.6f * density);
        labelPaint.setColor(Color.rgb(200, 195, 180));
        labelPaint.setTextSize(11f * density);
        fPaint.setColor(Color.rgb(212, 175, 55));
        fPaint.setStyle(Paint.Style.STROKE);
        fPaint.setStrokeWidth(2.6f * density);
        fPaint.setStrokeCap(Paint.Cap.ROUND);
        gPaint.setColor(Color.rgb(80, 200, 250));
        gPaint.setStyle(Paint.Style.STROKE);
        gPaint.setStrokeWidth(2.6f * density);
        gPaint.setStrokeCap(Paint.Cap.ROUND);
        tracePaint.setColor(Color.rgb(255, 105, 150));
        tracePaint.setStyle(Paint.Style.FILL);

        gestureDetector = new GestureDetector(context,
                new GestureDetector.SimpleOnGestureListener() {
                    @Override public boolean onDoubleTap(MotionEvent e) {
                        zoom(0.6);
                        return true;
                    }
                });
        scaleDetector = new ScaleGestureDetector(context,
                new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    @Override public boolean onScale(ScaleGestureDetector d) {
                        float factor = d.getScaleFactor();
                        if (factor > 0) {
                            unitsPerPixel /= factor;
                            clampScale();
                            invalidate();
                        }
                        return true;
                    }
                });
    }

    public void setFunctions(String f, String g, int angleMode, FunctionSource source) {
        this.exprF = f == null ? "" : f;
        this.exprG = g == null ? "" : g;
        this.angleMode = angleMode;
        this.source = source;
        invalidate();
    }

    public void resetView() {
        centerX = 0; centerY = 0;
        unitsPerPixel = 20.0 / Math.max(200, getWidth());
        traceX = Double.NaN;
        invalidate();
    }

    public void zoom(double factor) {
        unitsPerPixel *= factor;
        clampScale();
        invalidate();
    }

    private void clampScale() {
        unitsPerPixel = Math.max(1e-9, Math.min(1e6, unitsPerPixel));
    }

    public void setTraceX(double x) { traceX = x; invalidate(); }
    public double getTraceX() { return traceX; }
    public double visibleMinX() { return centerX - getWidth() / 2.0 * unitsPerPixel; }
    public double visibleMaxX() { return centerX + getWidth() / 2.0 * unitsPerPixel; }

    private double toScreenX(double x) {
        return getWidth() / 2.0 + (x - centerX) / unitsPerPixel;
    }
    private double toScreenY(double y) {
        return getHeight() / 2.0 - (y - centerY) / unitsPerPixel;
    }
    private double toMathX(double px) {
        return centerX + (px - getWidth() / 2.0) * unitsPerPixel;
    }

    private double evalExpr(String expr, double x) {
        if (expr == null || expr.trim().isEmpty()) return Double.NaN;
        if (source != null) return source.eval(expr, x);
        Map<String, Double> vars = new HashMap<String, Double>();
        vars.put("x", x);
        try {
            return Evaluator.evaluate(expr, angleMode, 0, false, vars);
        } catch (Exception e) {
            return Double.NaN;
        }
    }

    /** Choose a "nice" grid step (1/2/5 × 10^n) near the target pixel spacing. */
    private double niceStep() {
        double target = 64 * unitsPerPixel; // aim ~64px between grid lines
        double pow = Math.pow(10, Math.floor(Math.log10(target)));
        double[] steps = {1, 2, 5, 10};
        for (double s : steps) {
            if (s * pow >= target) return s * pow;
        }
        return 10 * pow;
    }

    private String fmtLabel(double v) {
        if (v == 0) return "0";
        if (Math.abs(v) >= 10000 || Math.abs(v) < 0.001) {
            return String.format(Locale.US, "%.1e", v);
        }
        String s = String.format(Locale.US, "%.4f", v);
        while (s.contains(".") && (s.endsWith("0") || s.endsWith("."))) {
            s = s.substring(0, s.length() - 1);
        }
        return s;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0) return;
        canvas.drawRect(0, 0, w, h, bgPaint);

        double step = niceStep();
        double minX = visibleMinX(), maxX = visibleMaxX();
        double minY = centerY - h / 2.0 * unitsPerPixel;
        double maxY = centerY + h / 2.0 * unitsPerPixel;

        // Grid + labels
        double startX = Math.floor(minX / step) * step;
        for (double x = startX; x <= maxX; x += step) {
            float sx = (float) toScreenX(x);
            canvas.drawLine(sx, 0, sx, h, gridPaint);
            if (Math.abs(x) > step / 2) {
                float ly = (float) Math.max(14, Math.min(h - 4, toScreenY(0) + 14));
                canvas.drawText(fmtLabel(x), sx + 3, ly, labelPaint);
            }
        }
        double startY = Math.floor(minY / step) * step;
        for (double y = startY; y <= maxY; y += step) {
            float sy = (float) toScreenY(y);
            canvas.drawLine(0, sy, w, sy, gridPaint);
            if (Math.abs(y) > step / 2) {
                float lx = (float) Math.max(4, Math.min(w - 44, toScreenX(0) + 5));
                canvas.drawText(fmtLabel(y), lx, sy - 4, labelPaint);
            }
        }

        // Axes
        if (minX <= 0 && maxX >= 0) {
            float sx = (float) toScreenX(0);
            canvas.drawLine(sx, 0, sx, h, axisPaint);
        }
        if (minY <= 0 && maxY >= 0) {
            float sy = (float) toScreenY(0);
            canvas.drawLine(0, sy, w, sy, axisPaint);
        }
        canvas.drawText("0", (float) toScreenX(0) + 4, (float) toScreenY(0) + 14, labelPaint);

        plot(canvas, exprG, gPaint);
        plot(canvas, exprF, fPaint);

        // Trace point on f
        if (!Double.isNaN(traceX)) {
            double y = evalExpr(exprF, traceX);
            if (!Double.isNaN(y) && !Double.isInfinite(y)) {
                float sx = (float) toScreenX(traceX);
                float sy = (float) toScreenY(y);
                Paint line = new Paint();
                line.setColor(Color.argb(120, 255, 105, 150));
                line.setStrokeWidth(1.5f);
                canvas.drawLine(sx, 0, sx, h, line);
                canvas.drawCircle(sx, sy, 7f, tracePaint);
                Paint white = new Paint(Paint.ANTI_ALIAS_FLAG);
                white.setColor(Color.WHITE);
                canvas.drawCircle(sx, sy, 3f, white);
            }
        }
    }

    private void plot(Canvas canvas, String expr, Paint paint) {
        if (expr == null || expr.trim().isEmpty()) return;
        int w = getWidth(), h = getHeight();
        Path path = new Path();
        boolean penDown = false;
        double prevY = Double.NaN;
        double jumpLimit = h * 1.5; // break the line across asymptotes
        for (int px = 0; px <= w; px += 2) {
            double x = toMathX(px);
            double y = evalExpr(expr, x);
            if (Double.isNaN(y) || Double.isInfinite(y)) {
                penDown = false;
                prevY = Double.NaN;
                continue;
            }
            double sy = toScreenY(y);
            // Skip far off-screen points but keep continuity near the edges.
            if (sy < -h || sy > 2.0 * h) {
                if (penDown && !Double.isNaN(prevY)
                        && Math.abs(sy - prevY) <= jumpLimit) {
                    path.lineTo(px, (float) Math.max(-h, Math.min(2.0 * h, sy)));
                }
                penDown = false;
                prevY = sy;
                continue;
            }
            if (!penDown || (!Double.isNaN(prevY) && Math.abs(sy - prevY) > jumpLimit)) {
                path.moveTo(px, (float) sy);
            } else {
                path.lineTo(px, (float) sy);
            }
            penDown = true;
            prevY = sy;
        }
        canvas.drawPath(path, paint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        scaleDetector.onTouchEvent(event);
        gestureDetector.onTouchEvent(event);
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                lastTouchX = event.getX();
                lastTouchY = event.getY();
                dragging = true;
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (dragging && event.getPointerCount() == 1
                        && !scaleDetector.isInProgress()) {
                    float dx = event.getX() - lastTouchX;
                    float dy = event.getY() - lastTouchY;
                    centerX -= dx * unitsPerPixel;
                    centerY += dy * unitsPerPixel;
                    lastTouchX = event.getX();
                    lastTouchY = event.getY();
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
                performClick();
                return true;
            default:
                return true;
        }
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }
}
