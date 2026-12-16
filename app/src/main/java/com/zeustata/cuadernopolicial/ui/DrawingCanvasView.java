package com.zeustata.cuadernopolicial.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;

import androidx.annotation.Nullable;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Lienzo táctil optimizado para lápiz (Honor Magic-Pencil / stylus) y dedo.
 * Permite dibujar sobre papel cuadriculado/rayado/liso o directamente sobre una foto.
 * Los trazos se guardan en coordenadas normalizadas (0..1) independientes de la foto.
 */
public class DrawingCanvasView extends View {
    public static class Stroke {
        public int color;
        public float widthDp;
        public boolean highlighter;
        public String shapeType = "free"; // "free", "oval", "rect", "triangle"
        public final List<float[]> points = new ArrayList<>(); // normalized [x, y] in 0..1
    }

    public static class PinMarker {
        public int number;
        public float nx;
        public float ny;
        public String text;
        public int targetSlide = -1; // -1 = solo texto explicativo; >=0 = índice de diapositiva destino

        public PinMarker(int number, float nx, float ny, String text) {
            this(number, nx, ny, text, -1);
        }

        public PinMarker(int number, float nx, float ny, String text, int targetSlide) {
            this.number = number;
            this.nx = nx;
            this.ny = ny;
            this.text = text != null ? text : "";
            this.targetSlide = targetSlide;
        }
    }

    public interface PinListener {
        void onPinTapped(PinMarker pin);
        void onAddPinRequested(float nx, float ny);
    }

    private final List<Stroke> strokes = new ArrayList<>();
    private final List<PinMarker> pins = new ArrayList<>();
    private PinListener pinListener = null;
    private boolean pinMode = false;
    private float downX = 0f;
    private float downY = 0f;
    private PinMarker pendingTapPin = null;

    private Stroke activeStroke = null;
    private Bitmap backgroundPhoto = null;
    private final RectF photoDestRect = new RectF();

    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint photoPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint pinFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pinBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pinGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pinRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pinTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path tempPath = new Path();
    private ValueAnimator pinPulseAnimator;
    private float pinPulseProgress = 0f;

    private int currentColor = Color.parseColor("#38BDF8");
    private float currentWidthDp = 3.2f;
    private boolean highlighterMode = false;
    private String currentShapeType = "oval"; // "free", "oval", "rect", "triangle"
    private boolean eraserMode = false;
    private boolean laserMode = false;
    private final List<float[]> laserPoints = new ArrayList<>(); // [nx, ny, timestampMs]
    private final Paint laserGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint laserCorePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean stylusOnlyMode = false;
    private String paperStyle = "grid"; // "grid", "lined", "plain"

    // Zoom & Pan directo con 2 dedos (sin lag ni bloqueos de ScaleGestureDetector)
    private float zoomScale = 1.0f;
    private float panX = 0f;
    private float panY = 0f;
    private boolean isMultiTouchGesture = false;
    private float lastPanFocusX = 0f;
    private float lastPanFocusY = 0f;
    private float lastPinchSpan = 0f;

    public DrawingCanvasView(Context context) {
        super(context);
        init();
    }

    public DrawingCanvasView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public DrawingCanvasView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        strokePaint.setStrokeJoin(Paint.Join.ROUND);

        gridPaint.setColor(Color.parseColor("#1D2C49"));
        gridPaint.setStrokeWidth(1.2f);

        pinFillPaint.setStyle(Paint.Style.FILL);
        pinFillPaint.setColor(Color.parseColor("#0EA5E9"));
        pinBorderPaint.setStyle(Paint.Style.STROKE);
        pinBorderPaint.setColor(Color.parseColor("#FACC15"));
        pinBorderPaint.setStrokeWidth(2.4f * getResources().getDisplayMetrics().density);
        pinGlowPaint.setStyle(Paint.Style.FILL);
        pinGlowPaint.setColor(Color.parseColor("#38BDF8"));
        pinRingPaint.setStyle(Paint.Style.STROKE);
        pinRingPaint.setColor(Color.parseColor("#FACC15"));
        pinRingPaint.setStrokeWidth(2.0f * getResources().getDisplayMetrics().density);
        pinTextPaint.setColor(Color.WHITE);
        pinTextPaint.setTextAlign(Paint.Align.CENTER);
        pinTextPaint.setFakeBoldText(true);
        pinTextPaint.setTextSize(14f * getResources().getDisplayMetrics().density);
    }

    private void updatePinPulseAnimator() {
        if (pins.isEmpty()) {
            if (pinPulseAnimator != null && pinPulseAnimator.isRunning()) {
                pinPulseAnimator.pause();
            }
            return;
        }
        if (pinPulseAnimator == null) {
            pinPulseAnimator = ValueAnimator.ofFloat(0f, 1f);
            pinPulseAnimator.setDuration(1900L);
            pinPulseAnimator.setRepeatCount(ValueAnimator.INFINITE);
            pinPulseAnimator.setRepeatMode(ValueAnimator.REVERSE);
            pinPulseAnimator.setInterpolator(new AccelerateDecelerateInterpolator());
            pinPulseAnimator.addUpdateListener(a -> {
                pinPulseProgress = (float) a.getAnimatedValue();
                invalidate();
            });
        }
        if (!pinPulseAnimator.isStarted()) {
            pinPulseAnimator.start();
        } else if (pinPulseAnimator.isPaused()) {
            pinPulseAnimator.resume();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (pinPulseAnimator != null) {
            pinPulseAnimator.cancel();
        }
    }

    public void resetZoom() {
        zoomScale = 1.0f;
        panX = 0f;
        panY = 0f;
        invalidate();
    }

    public float getZoomScale() {
        return zoomScale;
    }

    private void clampPan() {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;
        float minX = w - w * zoomScale;
        float minY = h - h * zoomScale;
        panX = Math.max(minX, Math.min(0f, panX));
        panY = Math.max(minY, Math.min(0f, panY));
    }

    private float screenToCanvasX(float sx) {
        return (sx - panX) / zoomScale;
    }

    private float screenToCanvasY(float sy) {
        return (sy - panY) / zoomScale;
    }

    public Bitmap renderToBitmap(int targetWidth, int targetHeight) {
        Bitmap bmp = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        c.drawColor(Color.parseColor("#0B1220"));
        if (backgroundPhoto != null && !backgroundPhoto.isRecycled()) {
            float scale = Math.min((float) targetWidth / backgroundPhoto.getWidth(),
                    (float) targetHeight / backgroundPhoto.getHeight());
            float dw = backgroundPhoto.getWidth() * scale;
            float dh = backgroundPhoto.getHeight() * scale;
            RectF dst = new RectF((targetWidth - dw) * 0.5f, (targetHeight - dh) * 0.5f,
                    (targetWidth + dw) * 0.5f, (targetHeight + dh) * 0.5f);
            c.drawBitmap(backgroundPhoto, null, dst, photoPaint);
        }
        float density = getResources().getDisplayMetrics().density;
        for (Stroke s : strokes) {
            drawStroke(c, s, targetWidth, targetHeight, density);
        }
        drawPins(c, targetWidth, targetHeight, density);
        return bmp;
    }

    public void setPinListener(PinListener listener) {
        this.pinListener = listener;
    }

    public void setPinMode(boolean enabled) {
        this.pinMode = enabled;
        if (enabled) {
            this.eraserMode = false;
        }
    }

    public boolean isPinMode() {
        return pinMode;
    }

    public int getNextPinNumber() {
        int max = 0;
        for (PinMarker p : pins) {
            if (p.number > max) max = p.number;
        }
        return max + 1;
    }

    public void addPin(PinMarker pin) {
        pins.add(pin);
        updatePinPulseAnimator();
        invalidate();
    }

    public void removePin(PinMarker pin) {
        pins.remove(pin);
        updatePinPulseAnimator();
        invalidate();
    }

    public List<PinMarker> getPins() {
        return new ArrayList<>(pins);
    }

    public void setPenColor(int color, float widthDp, boolean isHighlighter) {
        setPenTool(color, widthDp, isHighlighter, "free");
    }

    public void setPenTool(int color, float widthDp, boolean isHighlighter, String shapeType) {
        this.currentColor = color;
        this.currentWidthDp = widthDp;
        this.highlighterMode = isHighlighter;
        this.currentShapeType = shapeType != null ? shapeType : "free";
        this.eraserMode = false;
        this.pinMode = false;
        this.laserMode = false;
    }

    public void setEraserMode(boolean enabled) {
        this.eraserMode = enabled;
        if (enabled) {
            this.pinMode = false;
            this.laserMode = false;
        }
    }

    public void setLaserMode(boolean enabled) {
        this.laserMode = enabled;
        if (enabled) {
            this.eraserMode = false;
            this.pinMode = false;
        } else {
            this.laserPoints.clear();
            invalidate();
        }
    }

    public boolean isLaserMode() {
        return laserMode;
    }

    public void setStylusOnlyMode(boolean enabled) {
        this.stylusOnlyMode = enabled;
    }

    public boolean isStylusOnlyMode() {
        return stylusOnlyMode;
    }

    public void setPaperStyle(String style) {
        this.paperStyle = style != null ? style : "grid";
        invalidate();
    }

    public String getPaperStyle() {
        return paperStyle;
    }

    public void setBackgroundPhoto(@Nullable Bitmap bitmap) {
        this.backgroundPhoto = bitmap;
        computePhotoRect();
        invalidate();
    }

    public void undo() {
        if (!strokes.isEmpty()) {
            strokes.remove(strokes.size() - 1);
            invalidate();
        }
    }

    public void clearInk() {
        strokes.clear();
        activeStroke = null;
        invalidate();
    }

    public boolean hasInk() {
        return !strokes.isEmpty() || !pins.isEmpty();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        computePhotoRect();
    }

    private void computePhotoRect() {
        if (backgroundPhoto == null || getWidth() <= 0 || getHeight() <= 0) return;
        float vw = getWidth();
        float vh = getHeight();
        float bw = backgroundPhoto.getWidth();
        float bh = backgroundPhoto.getHeight();
        float scale = Math.min(vw / bw, vh / bh);
        float dw = bw * scale;
        float dh = bh * scale;
        float left = (vw - dw) * 0.5f;
        float top = (vh - dh) * 0.5f;
        photoDestRect.set(left, top, left + dw, top + dh);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawColor(Color.parseColor("#0B1220"));

        canvas.save();
        canvas.translate(panX, panY);
        canvas.scale(zoomScale, zoomScale);

        if (backgroundPhoto != null && !backgroundPhoto.isRecycled()) {
            if (photoDestRect.isEmpty()) computePhotoRect();
            canvas.drawBitmap(backgroundPhoto, null, photoDestRect, photoPaint);
        } else {
            drawPaperBackground(canvas);
        }

        int w = getWidth();
        int h = getHeight();
        if (w > 0 && h > 0) {
            float density = getResources().getDisplayMetrics().density;
            for (Stroke s : strokes) {
                drawStroke(canvas, s, w, h, density);
            }
            if (activeStroke != null) {
                drawStroke(canvas, activeStroke, w, h, density);
            }
            drawPins(canvas, w, h, density);
        }
        canvas.restore();
    }

    private void drawPins(Canvas canvas, int w, int h, float density) {
        float radius = 15f * density;
        float glowRadius = radius * (1.28f + 0.52f * pinPulseProgress);
        int glowAlpha = (int) (95 - 55 * pinPulseProgress);
        int ringAlpha = (int) (185 - 125 * pinPulseProgress);
        Paint.FontMetrics fm = pinTextPaint.getFontMetrics();
        float textOffsetY = -(fm.ascent + fm.descent) * 0.5f;
        for (PinMarker p : pins) {
            float cx = p.nx * w;
            float cy = p.ny * h;
            // Halo luminoso exterior con respiración suave
            pinGlowPaint.setAlpha(Math.max(20, glowAlpha));
            canvas.drawCircle(cx, cy, glowRadius, pinGlowPaint);
            pinRingPaint.setAlpha(Math.max(30, ringAlpha));
            canvas.drawCircle(cx, cy, glowRadius, pinRingPaint);

            canvas.drawCircle(cx, cy, radius, pinFillPaint);
            canvas.drawCircle(cx, cy, radius, pinBorderPaint);
            canvas.drawText(String.valueOf(p.number), cx, cy + textOffsetY, pinTextPaint);
        }
        drawLaserTrail(canvas, w, h, density);
    }

    private void drawLaserTrail(Canvas canvas, int w, int h, float density) {
        if (laserPoints.isEmpty()) return;
        long now = android.os.SystemClock.uptimeMillis();
        long ttl = 1800L;
        laserPoints.removeIf(pt -> (now - (long) pt[2]) > ttl);
        if (laserPoints.isEmpty()) return;

        laserGlowPaint.setStyle(Paint.Style.STROKE);
        laserGlowPaint.setStrokeCap(Paint.Cap.ROUND);
        laserGlowPaint.setStrokeWidth(14f * density);
        laserGlowPaint.setColor(Color.parseColor("#EF4444"));

        laserCorePaint.setStyle(Paint.Style.STROKE);
        laserCorePaint.setStrokeCap(Paint.Cap.ROUND);
        laserCorePaint.setStrokeWidth(4.5f * density);
        laserCorePaint.setColor(Color.parseColor("#FEF2F2"));

        for (int i = 1; i < laserPoints.size(); i++) {
            float[] a = laserPoints.get(i - 1);
            float[] b = laserPoints.get(i);
            float age = (now - (long) b[2]) / (float) ttl;
            float alpha = Math.max(0f, 1f - age);
            float dist = (float) Math.hypot((b[0] - a[0]) * w, (b[1] - a[1]) * h);
            if (dist > 140f * density) continue; // salto entre trazos distintos
            laserGlowPaint.setAlpha((int) (alpha * 165));
            laserCorePaint.setAlpha((int) (alpha * 255));
            canvas.drawLine(a[0] * w, a[1] * h, b[0] * w, b[1] * h, laserGlowPaint);
            canvas.drawLine(a[0] * w, a[1] * h, b[0] * w, b[1] * h, laserCorePaint);
        }
        postInvalidateOnAnimation();
    }

    private PinMarker findPinAt(float px, float py) {
        int w = getWidth();
        int h = getHeight();
        float hitRadius = 24f * getResources().getDisplayMetrics().density;
        float hitSq = hitRadius * hitRadius;
        for (int i = pins.size() - 1; i >= 0; i--) {
            PinMarker p = pins.get(i);
            float dx = p.nx * w - px;
            float dy = p.ny * h - py;
            if (dx * dx + dy * dy <= hitSq) {
                return p;
            }
        }
        return null;
    }

    private void drawPaperBackground(Canvas canvas) {
        if ("plain".equals(paperStyle)) return;
        float step = 28f * getResources().getDisplayMetrics().density;
        int w = getWidth();
        int h = getHeight();
        for (float y = step; y < h; y += step) {
            canvas.drawLine(0, y, w, y, gridPaint);
        }
        if ("grid".equals(paperStyle)) {
            for (float x = step; x < w; x += step) {
                canvas.drawLine(x, 0, x, h, gridPaint);
            }
        }
    }

    private void drawStroke(Canvas canvas, Stroke s, int w, int h, float density) {
        if (s.points.isEmpty()) return;
        strokePaint.setColor(s.color);
        strokePaint.setAlpha(s.highlighter ? 95 : 255);
        strokePaint.setStrokeWidth(s.widthDp * density);

        if ("oval".equals(s.shapeType) && s.points.size() >= 2) {
            float[] p0 = s.points.get(0);
            float[] p1 = s.points.get(s.points.size() - 1);
            float left = Math.min(p0[0], p1[0]) * w;
            float top = Math.min(p0[1], p1[1]) * h;
            float right = Math.max(p0[0], p1[0]) * w;
            float bottom = Math.max(p0[1], p1[1]) * h;
            canvas.drawOval(left, top, right, bottom, strokePaint);
            return;
        }
        if ("rect".equals(s.shapeType) && s.points.size() >= 2) {
            float[] p0 = s.points.get(0);
            float[] p1 = s.points.get(s.points.size() - 1);
            float left = Math.min(p0[0], p1[0]) * w;
            float top = Math.min(p0[1], p1[1]) * h;
            float right = Math.max(p0[0], p1[0]) * w;
            float bottom = Math.max(p0[1], p1[1]) * h;
            float r = 6f * density;
            canvas.drawRoundRect(left, top, right, bottom, r, r, strokePaint);
            return;
        }
        if ("triangle".equals(s.shapeType) && s.points.size() >= 2) {
            float[] p0 = s.points.get(0);
            float[] p1 = s.points.get(s.points.size() - 1);
            float left = Math.min(p0[0], p1[0]) * w;
            float top = Math.min(p0[1], p1[1]) * h;
            float right = Math.max(p0[0], p1[0]) * w;
            float bottom = Math.max(p0[1], p1[1]) * h;
            tempPath.reset();
            tempPath.moveTo((left + right) * 0.5f, top);
            tempPath.lineTo(left, bottom);
            tempPath.lineTo(right, bottom);
            tempPath.close();
            canvas.drawPath(tempPath, strokePaint);
            return;
        }
        if ("arrow".equals(s.shapeType) && s.points.size() >= 2) {
            float[] p0 = s.points.get(0);
            float[] p1 = s.points.get(s.points.size() - 1);
            float x0 = p0[0] * w, y0 = p0[1] * h;
            float x1 = p1[0] * w, y1 = p1[1] * h;
            canvas.drawLine(x0, y0, x1, y1, strokePaint);
            double angle = Math.atan2(y1 - y0, x1 - x0);
            float headLen = Math.max(14f * density, s.widthDp * density * 4.2f);
            float spread = (float) Math.toRadians(28);
            float ax = x1 - (float) (headLen * Math.cos(angle - spread));
            float ay = y1 - (float) (headLen * Math.sin(angle - spread));
            float bx = x1 - (float) (headLen * Math.cos(angle + spread));
            float by = y1 - (float) (headLen * Math.sin(angle + spread));
            tempPath.reset();
            tempPath.moveTo(x1, y1);
            tempPath.lineTo(ax, ay);
            tempPath.lineTo(bx, by);
            tempPath.close();
            strokePaint.setStyle(Paint.Style.FILL);
            canvas.drawPath(tempPath, strokePaint);
            strokePaint.setStyle(Paint.Style.STROKE);
            return;
        }
        if ("censor".equals(s.shapeType) && s.points.size() >= 2) {
            float[] p0 = s.points.get(0);
            float[] p1 = s.points.get(s.points.size() - 1);
            float left = Math.min(p0[0], p1[0]) * w;
            float top = Math.min(p0[1], p1[1]) * h;
            float right = Math.max(p0[0], p1[0]) * w;
            float bottom = Math.max(p0[1], p1[1]) * h;
            float r = 4f * density;
            strokePaint.setStyle(Paint.Style.FILL);
            strokePaint.setColor(Color.parseColor("#090D16"));
            strokePaint.setAlpha(255);
            canvas.drawRoundRect(left, top, right, bottom, r, r, strokePaint);
            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setColor(Color.parseColor("#334155"));
            strokePaint.setStrokeWidth(1.5f * density);
            canvas.drawRoundRect(left, top, right, bottom, r, r, strokePaint);
            return;
        }

        tempPath.reset();
        float[] first = s.points.get(0);
        float prevX = first[0] * w;
        float prevY = first[1] * h;
        tempPath.moveTo(prevX, prevY);

        if (s.points.size() == 1) {
            tempPath.lineTo(prevX + 0.5f, prevY + 0.5f);
        } else {
            for (int i = 1; i < s.points.size(); i++) {
                float[] pt = s.points.get(i);
                float curX = pt[0] * w;
                float curY = pt[1] * h;
                float midX = (prevX + curX) * 0.5f;
                float midY = (prevY + curY) * 0.5f;
                tempPath.quadTo(prevX, prevY, midX, midY);
                prevX = curX;
                prevY = curY;
            }
            tempPath.lineTo(prevX, prevY);
        }
        canvas.drawPath(tempPath, strokePaint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        // Gestos de 2 dedos: Zoom directo y desplazamiento (Pan)
        if (event.getPointerCount() >= 2) {
            getParent().requestDisallowInterceptTouchEvent(true);
            activeStroke = null;
            pendingTapPin = null;
            float x0 = event.getX(0);
            float y0 = event.getY(0);
            float x1 = event.getX(1);
            float y1 = event.getY(1);
            float focusX = (x0 + x1) * 0.5f;
            float focusY = (y0 + y1) * 0.5f;
            float span = (float) Math.hypot(x1 - x0, y1 - y0);

            if (!isMultiTouchGesture) {
                isMultiTouchGesture = true;
                lastPanFocusX = focusX;
                lastPanFocusY = focusY;
                lastPinchSpan = span;
            } else if (event.getActionMasked() == MotionEvent.ACTION_MOVE) {
                if (lastPinchSpan > 10f && span > 10f) {
                    float factor = span / lastPinchSpan;
                    float prevScale = zoomScale;
                    zoomScale = Math.max(1.0f, Math.min(5.0f, zoomScale * factor));
                    float scaleChange = zoomScale / prevScale;
                    panX = focusX - (focusX - panX) * scaleChange;
                    panY = focusY - (focusY - panY) * scaleChange;
                }
                panX += (focusX - lastPanFocusX);
                panY += (focusY - lastPanFocusY);
                lastPanFocusX = focusX;
                lastPanFocusY = focusY;
                lastPinchSpan = span;
                clampPan();
                invalidate();
            }
            return true;
        }

        if (isMultiTouchGesture) {
            if (event.getActionMasked() == MotionEvent.ACTION_UP || event.getActionMasked() == MotionEvent.ACTION_CANCEL) {
                isMultiTouchGesture = false;
                lastPinchSpan = 0f;
            }
            return true;
        }

        int toolType = event.getToolType(0);
        boolean isStylus = (toolType == MotionEvent.TOOL_TYPE_STYLUS
                || toolType == MotionEvent.TOOL_TYPE_ERASER);

        // Rechazo de palma: si "Solo lápiz" está activo, ignora toques con el dedo/palma
        if (stylusOnlyMode && !isStylus) {
            return false;
        }

        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return false;

        float cx = screenToCanvasX(event.getX());
        float cy = screenToCanvasY(event.getY());
        float nx = clamp(cx / w);
        float ny = clamp(cy / h);

        boolean useEraser = eraserMode || toolType == MotionEvent.TOOL_TYPE_ERASER;

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                getParent().requestDisallowInterceptTouchEvent(true);
                downX = cx;
                downY = cy;
                pendingTapPin = findPinAt(downX, downY);
                if (pendingTapPin != null) {
                    return true;
                }
                if (pinMode) {
                    return true;
                }
                if (laserMode) {
                    laserPoints.add(new float[]{nx, ny, (float) android.os.SystemClock.uptimeMillis()});
                    invalidate();
                    return true;
                }
                if (useEraser) {
                    eraseNear(nx, ny);
                } else {
                    activeStroke = new Stroke();
                    activeStroke.color = currentColor;
                    activeStroke.widthDp = currentWidthDp;
                    activeStroke.highlighter = highlighterMode;
                    activeStroke.shapeType = currentShapeType;
                    activeStroke.points.add(new float[]{nx, ny});
                }
                invalidate();
                return true;

            case MotionEvent.ACTION_MOVE:
                if (pendingTapPin != null || pinMode) {
                    return true;
                }
                if (laserMode) {
                    laserPoints.add(new float[]{nx, ny, (float) android.os.SystemClock.uptimeMillis()});
                    invalidate();
                    return true;
                }
                if (useEraser) {
                    eraseNear(nx, ny);
                } else if (activeStroke != null) {
                    if (activeStroke.highlighter) {
                        // Subrayador siempre en línea recta (horizontal si el trazo es casi horizontal)
                        float[] start = activeStroke.points.get(0);
                        float targetY = Math.abs(ny - start[1]) < Math.abs(nx - start[0]) * 0.35f ? start[1] : ny;
                        if (activeStroke.points.size() == 1) {
                            activeStroke.points.add(new float[]{nx, targetY});
                        } else {
                            activeStroke.points.set(1, new float[]{nx, targetY});
                        }
                    } else if (!"free".equals(activeStroke.shapeType)) {
                        // Formas geométricas (óvalo, rectángulo, triángulo): solo inicio y fin
                        if (activeStroke.points.size() == 1) {
                            activeStroke.points.add(new float[]{nx, ny});
                        } else {
                            activeStroke.points.set(1, new float[]{nx, ny});
                        }
                    } else {
                        int historySize = event.getHistorySize();
                        for (int i = 0; i < historySize; i++) {
                            float hx = clamp(screenToCanvasX(event.getHistoricalX(i)) / w);
                            float hy = clamp(screenToCanvasY(event.getHistoricalY(i)) / h);
                            activeStroke.points.add(new float[]{hx, hy});
                        }
                        activeStroke.points.add(new float[]{nx, ny});
                    }
                }
                invalidate();
                return true;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (pendingTapPin != null) {
                    PinMarker tapped = pendingTapPin;
                    pendingTapPin = null;
                    if (event.getActionMasked() == MotionEvent.ACTION_UP && pinListener != null) {
                        pinListener.onPinTapped(tapped);
                    }
                    return true;
                }
                if (pinMode) {
                    if (event.getActionMasked() == MotionEvent.ACTION_UP && pinListener != null) {
                        pinListener.onAddPinRequested(nx, ny);
                    }
                    return true;
                }
                if (!useEraser && activeStroke != null) {
                    strokes.add(activeStroke);
                    activeStroke = null;
                }
                invalidate();
                return true;
        }
        return super.onTouchEvent(event);
    }

    private void eraseNear(float nx, float ny) {
        float thresholdSq = 0.032f * 0.032f;
        for (int i = strokes.size() - 1; i >= 0; i--) {
            Stroke s = strokes.get(i);
            if (!"free".equals(s.shapeType) && s.points.size() >= 2) {
                float[] p0 = s.points.get(0);
                float[] p1 = s.points.get(s.points.size() - 1);
                float left = Math.min(p0[0], p1[0]) - 0.02f;
                float right = Math.max(p0[0], p1[0]) + 0.02f;
                float top = Math.min(p0[1], p1[1]) - 0.02f;
                float bottom = Math.max(p0[1], p1[1]) + 0.02f;
                if (nx >= left && nx <= right && ny >= top && ny <= bottom) {
                    strokes.remove(i);
                    continue;
                }
            }
            for (float[] pt : s.points) {
                float dx = pt[0] - nx;
                float dy = pt[1] - ny;
                if (dx * dx + dy * dy <= thresholdSq) {
                    strokes.remove(i);
                    break;
                }
            }
        }
    }

    private float clamp(float v) {
        return Math.max(0f, Math.min(1f, v));
    }

    public String exportStrokesJson() {
        try {
            JSONArray arr = new JSONArray();
            for (Stroke s : strokes) {
                JSONObject o = new JSONObject();
                o.put("c", s.color);
                o.put("w", s.widthDp);
                o.put("h", s.highlighter);
                o.put("s", s.shapeType != null ? s.shapeType : "free");
                JSONArray pts = new JSONArray();
                for (float[] pt : s.points) {
                    pts.put(Math.round(pt[0] * 10000f) / 10000.0);
                    pts.put(Math.round(pt[1] * 10000f) / 10000.0);
                }
                o.put("p", pts);
                arr.put(o);
            }
            return arr.toString();
        } catch (Exception e) {
            return "[]";
        }
    }

    public void importStrokesJson(@Nullable String json) {
        strokes.clear();
        activeStroke = null;
        if (json == null || json.trim().length() < 3) {
            invalidate();
            return;
        }
        try {
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Stroke s = new Stroke();
                s.color = o.optInt("c", Color.parseColor("#38BDF8"));
                s.widthDp = (float) o.optDouble("w", 3.2);
                s.highlighter = o.optBoolean("h", false);
                s.shapeType = o.optString("s", "free");
                JSONArray pts = o.optJSONArray("p");
                if (pts != null) {
                    for (int j = 0; j + 1 < pts.length(); j += 2) {
                        s.points.add(new float[]{
                                (float) pts.optDouble(j, 0),
                                (float) pts.optDouble(j + 1, 0)
                        });
                    }
                }
                if (!s.points.isEmpty()) {
                    strokes.add(s);
                }
            }
        } catch (Exception ignored) {
        }
        invalidate();
    }

    public String exportPinsJson() {
        try {
            JSONArray arr = new JSONArray();
            for (PinMarker p : pins) {
                JSONObject o = new JSONObject();
                o.put("n", p.number);
                o.put("x", Math.round(p.nx * 10000f) / 10000.0);
                o.put("y", Math.round(p.ny * 10000f) / 10000.0);
                o.put("t", p.text != null ? p.text : "");
                if (p.targetSlide >= 0) o.put("ts", p.targetSlide);
                arr.put(o);
            }
            return arr.toString();
        } catch (Exception e) {
            return "[]";
        }
    }

    public void importPinsJson(@Nullable String json) {
        pins.clear();
        if (json == null || json.trim().length() < 3) {
            invalidate();
            return;
        }
        try {
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                int n = o.optInt("n", i + 1);
                float x = (float) o.optDouble("x", 0.5);
                float y = (float) o.optDouble("y", 0.5);
                String t = o.optString("t", "");
                int ts = o.optInt("ts", -1);
                pins.add(new PinMarker(n, x, y, t, ts));
            }
        } catch (Exception ignored) {
        }
        updatePinPulseAnimator();
        invalidate();
    }
}
