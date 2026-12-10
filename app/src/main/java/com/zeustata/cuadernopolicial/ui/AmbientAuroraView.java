package com.zeustata.cuadernopolicial.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.LinearInterpolator;

import androidx.annotation.Nullable;

/**
 * Fondo Aurora Líquida táctica (3 halos difusos animados con mínimo consumo).
 */
public class AmbientAuroraView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float phase = 0f;
    private ValueAnimator animator;

    public AmbientAuroraView(Context context) {
        super(context);
    }

    public AmbientAuroraView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    public AmbientAuroraView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    public void startAurora() {
        if (animator == null) {
            animator = ValueAnimator.ofFloat(0f, (float) (Math.PI * 2.0));
            animator.setDuration(14000L);
            animator.setRepeatCount(ValueAnimator.INFINITE);
            animator.setInterpolator(new LinearInterpolator());
            animator.addUpdateListener(a -> {
                phase = (float) a.getAnimatedValue();
                invalidate();
            });
        }
        if (!animator.isStarted()) {
            animator.start();
        } else if (animator.isPaused()) {
            animator.resume();
        }
    }

    public void pauseAurora() {
        if (animator != null && animator.isRunning()) {
            animator.pause();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (animator != null) {
            animator.cancel();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float minDim = Math.min(w, h);
        // Halo 1: Azul cielo Policía Local (arriba-izquierda, vivo y luminoso)
        drawHalo(canvas,
                w * (0.16f + 0.08f * (float) Math.sin(phase)),
                h * (0.14f + 0.06f * (float) Math.cos(phase)),
                minDim * 0.72f,
                Color.parseColor("#4A00B4F0"));

        // Halo 2: Azul real brillante (derecha-centro)
        drawHalo(canvas,
                w * (0.84f + 0.07f * (float) Math.cos(phase * 0.9)),
                h * (0.44f + 0.08f * (float) Math.sin(phase * 0.9)),
                minDim * 0.68f,
                Color.parseColor("#3D2563EB"));

        // Halo 3: Destello cálido carmesí Gijón + dorado suave (abajo-izquierda)
        drawHalo(canvas,
                w * (0.28f + 0.09f * (float) Math.sin(phase + 2.1)),
                h * (0.88f + 0.05f * (float) Math.cos(phase + 1.4)),
                minDim * 0.58f,
                Color.parseColor("#2EE11D48"));

        // Halo 4: Toque dorado insignia (abajo-derecha)
        drawHalo(canvas,
                w * (0.76f + 0.06f * (float) Math.cos(phase + 1.1)),
                h * (0.82f + 0.06f * (float) Math.sin(phase + 0.7)),
                minDim * 0.45f,
                Color.parseColor("#24FACC15"));
    }

    private void drawHalo(Canvas canvas, float cx, float cy, float radius, int centerColor) {
        RadialGradient grad = new RadialGradient(
                cx, cy, radius,
                new int[]{centerColor, Color.TRANSPARENT},
                new float[]{0f, 1f},
                Shader.TileMode.CLAMP);
        paint.setShader(grad);
        canvas.drawCircle(cx, cy, radius, paint);
    }
}
