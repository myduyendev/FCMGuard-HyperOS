package com.reed.fcmguard;

import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.Build;

import java.util.ArrayList;
import java.util.List;

/**
 * One liquid-bead surface (see {@link LiquidBead} for the looks built from it): a thick
 * glass shape with a fill, a top-left specular glint, a soft inner shade and dark
 * crescent along the bottom, a bright crescent along the top, an outer ring, a
 * refraction-like gradient edge and soft drop shadows.
 *
 * Shadows are drawn outside the shape (clipped out, so a translucent fill is never
 * darkened) and therefore outside the bounds: the parent must not clip its children.
 * They need Android 9 (hardware-accelerated blur mask); earlier versions draw none.
 * Everything else is plain canvas drawing and works down to minSdk 21.
 */
final class BeadDrawable extends android.graphics.drawable.Drawable {
    private final float density;
    private float radius;
    private int fill;
    private int[] fillV;
    private int specular;
    private int bottomShade;
    private float bottomShadePx;
    private int bottomCrescent;
    private float bottomCrescentPx;
    private int highlight;
    private float highlightPx;
    private int ring;
    private int[] edge;
    private float edgePx;
    private final List<Shadow> shadows = new ArrayList<>();

    /** A CSS-like box shadow, in px. */
    private static final class Shadow {
        final int color;
        final float dy;
        final float blur;
        final float spread;
        BlurMaskFilter mask;

        Shadow(int color, float dy, float blur, float spread) {
            this.color = color;
            this.dy = dy;
            this.blur = blur;
            this.spread = spread;
        }

        void buildMask() {
            if (mask == null && blur > 0f) mask = new BlurMaskFilter(blur * 0.6f, BlurMaskFilter.Blur.NORMAL);
        }
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final RectF tmp = new RectF();
    private final Path shape = new Path();
    private final Path crescentTop = new Path();
    private final Path crescentBottom = new Path();
    private final Matrix matrix = new Matrix();
    private float drawnRadius;
    private int alpha = 255;
    /** Built for the current bounds in {@link #onBoundsChange}, so drawing allocates nothing. */
    private Shader fillShader;
    private Shader glintShader;
    private Shader shadeShader;
    private Shader edgeShader;

    private static final float[] EDGE_STOPS = {0f, 0.45f, 0.82f, 1f};

    BeadDrawable(float density) {
        this.density = density;
        stroke.setStyle(Paint.Style.STROKE);
    }

    private float dp(float v) {
        return v * density;
    }

    BeadDrawable radius(float dpv) { radius = dp(dpv); return this; }
    /** Flat colour drawn first, under the vertical fill. */
    BeadDrawable fill(int color) { fill = color; return this; }
    /** Vertical gradient fill, top to bottom. */
    BeadDrawable fillV(int top, int bottom) { fillV = new int[] {top, bottom}; return this; }
    /** Drops both fills: details only, over a surface painted elsewhere. */
    BeadDrawable noFill() { fill = 0; fillV = null; return this; }
    BeadDrawable specular(int color) { specular = color; return this; }
    BeadDrawable bottomShade(int color, float dpv) { bottomShade = color; bottomShadePx = dp(dpv); return this; }
    BeadDrawable bottomCrescent(int color, float dpv) { bottomCrescent = color; bottomCrescentPx = dp(dpv); return this; }
    BeadDrawable highlight(int color, float dpv) { highlight = color; highlightPx = dp(dpv); return this; }
    BeadDrawable ring(int color) { ring = color; return this; }
    /** 135-degree gradient edge: top-left, middle, lower-right (refraction), bottom-right. */
    BeadDrawable edge(int topLeft, int middle, int refraction, int bottomRight, float dpv) {
        edge = new int[] {topLeft, middle, refraction, bottomRight};
        edgePx = dp(dpv);
        return this;
    }
    BeadDrawable shadow(int color, float dyDp, float blurDp, float spreadDp) {
        shadows.add(new Shadow(color, dp(dyDp), dp(blurDp), dp(spreadDp)));
        return this;
    }

    @Override protected void onBoundsChange(Rect bounds) {
        super.onBoundsChange(bounds);
        rect.set(bounds);
        drawnRadius = Math.min(radius, Math.min(rect.width(), rect.height()) / 2f);
        float r = drawnRadius;
        shape.reset();
        shape.addRoundRect(rect, r, r, Path.Direction.CW);
        crescent(crescentTop, highlightPx, r);
        crescent(crescentBottom, -bottomCrescentPx, r);
        buildShaders();
        for (Shadow s : shadows) s.buildMask();
    }

    private void buildShaders() {
        fillShader = fillV == null ? null : new LinearGradient(0, rect.top, 0, rect.bottom,
                fillV[0], fillV[1], Shader.TileMode.CLAMP);
        glintShader = null;
        if (specular != 0 && rect.width() > 0f && rect.height() > 0f) {
            // A glint, not a wash: wide pills keep it near their top-left end.
            float rad = Math.min(Math.max(rect.width(), rect.height()) * 0.5f, rect.height() * 2.2f);
            RadialGradient glint = new RadialGradient(0, 0, rad,
                    new int[] {specular, BeadColors.withAlpha(specular, (specular >>> 24) / 255f * 0.35f), 0},
                    new float[] {0f, 0.45f, 1f}, Shader.TileMode.CLAMP);
            float sy = Math.min(1f, Math.max(0.35f, rect.height() / rect.width() * 1.4f));
            matrix.setScale(1f, sy);
            matrix.postTranslate(rect.left + rect.width() * 0.18f, rect.top + rect.height() * 0.02f);
            glint.setLocalMatrix(matrix);
            glintShader = glint;
        }
        shadeShader = bottomShade == 0 ? null : new LinearGradient(
                0, rect.bottom - bottomShadePx, 0, rect.bottom, 0, bottomShade, Shader.TileMode.CLAMP);
        edgeShader = edge == null || edgePx <= 0f ? null : diagonal(rect, edge);
    }

    /** The shape minus itself shifted by {@code dy}: a thin crescent along one edge. */
    private void crescent(Path out, float dy, float r) {
        out.reset();
        if (dy == 0f) return;
        Path shifted = new Path();
        tmp.set(rect);
        tmp.offset(0f, dy);
        shifted.addRoundRect(tmp, r, r, Path.Direction.CW);
        out.op(shape, shifted, Path.Op.DIFFERENCE);
    }

    @Override public void draw(Canvas canvas) {
        if (rect.isEmpty()) return;
        float r = drawnRadius;
        drawShadows(canvas, r);

        paint.setShader(null);
        if (fill != 0) {
            paint.setColor(fill);
            fade(paint);
            canvas.drawRoundRect(rect, r, r, paint);
        }
        paint.setColor(0xFFFFFFFF); // The paint alpha would otherwise scale the shaders.
        fade(paint);
        drawShaded(canvas, fillShader, r);
        drawShaded(canvas, glintShader, r);
        drawShaded(canvas, shadeShader, r);
        paint.setShader(null);
        if (highlight != 0 && !crescentTop.isEmpty()) {
            paint.setColor(highlight);
            fade(paint);
            canvas.drawPath(crescentTop, paint);
        }
        if (bottomCrescent != 0 && !crescentBottom.isEmpty()) {
            paint.setColor(bottomCrescent);
            fade(paint);
            canvas.drawPath(crescentBottom, paint);
        }
        if (ring != 0) {
            float w = dp(1f);
            stroke.setShader(null);
            stroke.setStrokeWidth(w);
            stroke.setColor(ring);
            fade(stroke);
            tmp.set(rect);
            tmp.inset(-w / 2f, -w / 2f);
            canvas.drawRoundRect(tmp, r + w / 2f, r + w / 2f, stroke);
        }
        if (edgeShader != null) {
            stroke.setStrokeWidth(edgePx);
            stroke.setColor(0xFFFFFFFF);
            fade(stroke);
            stroke.setShader(edgeShader);
            tmp.set(rect);
            tmp.inset(edgePx / 2f, edgePx / 2f);
            float er = Math.max(0f, r - edgePx / 2f);
            canvas.drawRoundRect(tmp, er, er, stroke);
        }
    }

    private void drawShaded(Canvas canvas, Shader shader, float r) {
        if (shader == null) return;
        paint.setShader(shader);
        canvas.drawRoundRect(rect, r, r, paint);
    }

    /** Applies {@link #setAlpha} on top of the paint's own colour alpha. */
    private void fade(Paint p) {
        if (alpha < 255) p.setAlpha(p.getAlpha() * alpha / 255);
    }

    /** CSS-style 135deg gradient (top-left to bottom-right) spanning {@code r}. */
    private static LinearGradient diagonal(RectF r, int[] colors) {
        float dx = (float) Math.sin(Math.toRadians(135));
        float dy = (float) -Math.cos(Math.toRadians(135));
        float len = Math.abs(r.width() * dx) + Math.abs(r.height() * dy);
        float cx = r.centerX();
        float cy = r.centerY();
        return new LinearGradient(cx - dx * len / 2f, cy - dy * len / 2f,
                cx + dx * len / 2f, cy + dy * len / 2f, colors, EDGE_STOPS, Shader.TileMode.CLAMP);
    }

    private void drawShadows(Canvas canvas, float r) {
        if (shadows.isEmpty() || Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return;
        int save = canvas.save();
        canvas.clipOutPath(shape);
        for (Shadow s : shadows) {
            shadowPaint.setColor(s.color);
            fade(shadowPaint);
            shadowPaint.setMaskFilter(s.mask);
            tmp.set(rect);
            tmp.inset(-s.spread, -s.spread);
            tmp.offset(0f, s.dy);
            float rr = Math.max(0f, r + s.spread);
            canvas.drawRoundRect(tmp, rr, rr, shadowPaint);
        }
        canvas.restoreToCount(save);
    }

    @Override public void setAlpha(int alpha) {
        if (this.alpha == alpha) return;
        this.alpha = alpha;
        invalidateSelf();
    }

    @Override public int getAlpha() {
        return alpha;
    }

    @Override public void setColorFilter(ColorFilter colorFilter) {}

    @Override public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
