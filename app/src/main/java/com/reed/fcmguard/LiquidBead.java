package com.reed.fcmguard;

import static com.reed.fcmguard.BeadColors.black;
import static com.reed.fcmguard.BeadColors.shade;
import static com.reed.fcmguard.BeadColors.white;
import static com.reed.fcmguard.BeadColors.withAlpha;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;

/**
 * The app's "liquid bead" material: thick glass surfaces (see {@link BeadDrawable}) over
 * a soft, colourful page backdrop, built from the current palette's colours so every
 * palette and both light and dark get the same look.
 *
 * Layouts mark what a view is with an {@code android:tag} ({@code bead_card},
 * {@code bead_info}, {@code bead_hero}, {@code bead_pill}, {@code bead_primary},
 * {@code bead_tonal}, {@code bead_inset}, {@code bead_tile}); {@link #style(View)} paints
 * every tagged view in a tree. Code that swaps a background later uses the factories.
 *
 * The material itself never blurs: only the header band and the floating status card do,
 * through the existing {@link GlassBlur} (Android 12+, paused in Battery saver), and they
 * fall back to solid surfaces otherwise. The cards are translucent over the static
 * backdrop, which is already soft, so they look the same on every Android version.
 */
final class LiquidBead {
    /** Palette colours the looks are built from. */
    static final class Look {
        final float density;
        final boolean dark;
        final int accent;
        final int green;
        final int bg;
        final int surface;
        final int info;
        final int text;
        final int ripple;
        final int rippleOnPrimary;
        final int primaryDisabled;

        Look(Context context) {
            density = context.getResources().getDisplayMetrics().density;
            dark = ThemeHelper.isDark(context);
            accent = AppColors.get(context, R.attr.pal_blue);
            green = AppColors.get(context, R.attr.pal_green);
            bg = AppColors.get(context, R.attr.pal_bg);
            surface = AppColors.get(context, R.attr.pal_surface);
            info = AppColors.get(context, R.attr.pal_info_bg);
            text = AppColors.get(context, R.attr.pal_text_primary);
            ripple = AppColors.get(context, R.attr.pal_ripple_neutral);
            rippleOnPrimary = AppColors.get(context, R.attr.pal_ripple_on_primary);
            primaryDisabled = AppColors.get(context, R.attr.pal_primary_disabled);
        }

        BeadDrawable bead(float radiusDp) {
            return new BeadDrawable(density).radius(radiusDp);
        }
    }

    /** Deep navy used for light-mode shading and shadows (independent of the palette). */
    private static final int INK = 0xFF0A2540;
    /** Fixed violet and pink glows that give every palette's backdrop the same aurora. */
    private static final int GLOW_VIOLET = 0xFF8B5CF6;
    private static final int GLOW_PINK = 0xFFEC4899;

    /** White labels on the accent button reach WCAG AA for normal-size text. */
    static final double PRIMARY_TEXT_CONTRAST = 4.5;

    private LiquidBead() {}

    // ------------------------------------------------------------------ tagged views

    /** Paints every {@code bead_*}-tagged view under {@code root}. */
    static void style(View root) {
        style(root, new Look(root.getContext()));
    }

    private static void style(View view, Look look) {
        Object tag = view.getTag();
        if (tag instanceof String) apply(view, (String) tag, look);
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) style(group.getChildAt(i), look);
        }
    }

    private static void apply(View view, String tag, Look look) {
        switch (tag) {
            case "bead_card": setBackground(view, card(look, false)); break;
            case "bead_info": setBackground(view, card(look, true)); break;
            case "bead_hero": setBackground(view, hero(look)); break;
            case "bead_pill": setBackground(view, pill(look)); break;
            case "bead_primary": setBackground(view, primary(look)); break;
            case "bead_tonal": setBackground(view, tonal(look)); break;
            case "bead_inset": setBackground(view, inset(look)); break;
            case "bead_tile":
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) view.setForeground(tileOverlay(look));
                break;
            default: break;
        }
    }

    /**
     * Replaces the background but keeps the view's padding, and lets the parent draw the
     * bead's shadow outside the view.
     */
    static void setBackground(View view, Drawable background) {
        int l = view.getPaddingLeft();
        int t = view.getPaddingTop();
        int r = view.getPaddingRight();
        int b = view.getPaddingBottom();
        view.setBackground(background);
        view.setPadding(l, t, r, b);
        ViewParent parent = view.getParent();
        if (parent instanceof ViewGroup) {
            ((ViewGroup) parent).setClipChildren(false);
            ((ViewGroup) parent).setClipToPadding(false);
        }
    }

    // ------------------------------------------------------------------ looks

    /** The bead body shared by cards, the hero, pills and the value panel. */
    private static BeadDrawable body(Look look, float radiusDp, boolean shadow) {
        BeadDrawable d = look.bead(radiusDp);
        if (look.dark) {
            d.fillV(white(.10f), white(.03f)).specular(white(.22f))
                    .bottomShade(black(.30f), 26f).bottomCrescent(black(.45f), 1.5f)
                    .highlight(white(.42f), 1.2f).ring(black(.30f))
                    .edge(white(.55f), white(.06f), withAlpha(look.accent, .55f), white(.25f), 1.5f);
            if (shadow) d.shadow(black(.55f), 14f, 30f, -10f).shadow(withAlpha(look.accent, .20f), 18f, 36f, -14f);
        } else {
            d.fillV(white(.48f), white(.24f)).specular(white(.85f))
                    .bottomShade(withAlpha(INK, .07f), 26f).bottomCrescent(withAlpha(INK, .10f), 1.5f)
                    .highlight(white(1f), 1.5f).ring(withAlpha(look.text, .07f))
                    .edge(white(.98f), white(.30f), withAlpha(look.accent, .50f), white(.70f), 1.5f);
            if (shadow) d.shadow(withAlpha(look.accent, .26f), 14f, 30f, -10f).shadow(withAlpha(INK, .10f), 2f, 6f, 0f);
        }
        return d;
    }

    /** Content card; {@code info} tints it with the palette's info colour. */
    static Drawable card(Look look, boolean info) {
        int tint = info ? look.info : look.surface;
        return body(look, 26f, true).fill(withAlpha(tint, look.dark ? .25f : .30f));
    }

    /** The dashboard hero (radius concentric with the docked status card). */
    static Drawable hero(Look look) {
        return body(look, 28f, true);
    }

    /** Neutral capsule button (secondary actions, hero capsules). */
    static Drawable pill(Look look) {
        BeadDrawable d = body(look, 999f, false)
                .fillV(look.dark ? white(.14f) : white(.88f), look.dark ? white(.05f) : white(.58f));
        if (look.dark) {
            d.shadow(black(.45f), 6f, 14f, -4f);
        } else {
            d.shadow(withAlpha(INK, .14f), 6f, 14f, -4f).shadow(withAlpha(look.accent, .16f), 10f, 20f, -8f);
        }
        return ripple(look.ripple, d);
    }

    /**
     * Accent capsule with a white label. The accent is darkened only as far as needed to
     * keep that label readable (dark palettes use light accents).
     */
    static Drawable primary(Look look) {
        int base = BeadColors.readableUnderWhite(look.accent, PRIMARY_TEXT_CONTRAST);
        // The lightest stop is base itself, so the label keeps 4.5:1 everywhere on the capsule.
        BeadDrawable enabled = look.bead(999f)
                .fillV(base, shade(base, look.dark ? .72f : .84f)).specular(white(.30f))
                .bottomCrescent(black(.22f), 1.5f).highlight(white(.70f), 1.2f)
                .edge(white(.75f), white(.10f), white(0f), white(.35f), 1.2f)
                .shadow(withAlpha(look.accent, .50f), 8f, 18f, -6f);
        BeadDrawable disabled = look.bead(999f).fill(look.primaryDisabled)
                .highlight(white(.30f), 1.2f);
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[] {-android.R.attr.state_enabled}, disabled);
        states.addState(new int[0], enabled);
        return ripple(look.rippleOnPrimary, states);
    }

    /** Accent-tinted capsule for the main action next to a card title (Protect now). */
    static Drawable tonal(Look look) {
        BeadDrawable d = look.bead(999f)
                .fillV(withAlpha(look.accent, look.dark ? .22f : .12f), withAlpha(look.accent, look.dark ? .34f : .24f))
                .specular(white(look.dark ? .25f : .75f)).bottomCrescent(withAlpha(look.accent, .30f), 1.2f)
                .highlight(white(look.dark ? .40f : 1f), 1.2f)
                .edge(white(.9f), white(.2f), withAlpha(look.accent, .55f), white(.5f), 1.2f);
        return ripple(look.ripple, d);
    }

    /** Recessed panel inside a card: the whitelist value, inputs, the segmented control. */
    static Drawable inset(Look look) {
        return body(look, 18f, false)
                .fillV(look.dark ? white(.08f) : white(.62f), look.dark ? white(.03f) : white(.40f));
    }

    /** Glass details drawn over a status tile's tinted background (foreground, Android 6+). */
    static Drawable tileOverlay(Look look) {
        return look.bead(10f)
                .specular(look.dark ? white(.14f) : white(.60f))
                .bottomCrescent(look.dark ? black(.35f) : withAlpha(INK, .10f), 1.2f)
                .highlight(look.dark ? white(.30f) : white(1f), 1.2f)
                .edge(look.dark ? white(.40f) : white(.95f), look.dark ? white(.04f) : white(.25f),
                        look.dark ? white(.04f) : white(.20f), look.dark ? white(.18f) : white(.60f), 1f);
    }

    /** Fill of the floating status card: see-through over its blur, solid without it. */
    static int statusCardFill(Look look, boolean glass) {
        if (!glass) return look.surface;
        return look.dark ? withAlpha(look.surface, .45f) : white(.45f);
    }

    /** Bead details over the status card's own fill (it casts an elevation shadow). */
    static Drawable statusCardOverlay(Look look, float radiusDp) {
        return body(look, radiusDp, false).noFill();
    }

    /**
     * Opaque bead sheet for floating panels (theme panel, dialogs): the page colours never
     * show through, so text stays readable over anything.
     */
    static Drawable sheet(Look look, float radiusDp) {
        // No outer ring: the panel floats on its elevation shadow instead.
        return body(look, radiusDp, false).fill(look.surface)
                .fillV(look.dark ? white(.06f) : white(0f), look.dark ? white(0f) : withAlpha(look.accent, .04f))
                .ring(0);
    }

    /**
     * Gives an {@code FcmAlertDialog} the opaque bead sheet, inset like the platform's own
     * dialog background. Call before {@code show()}.
     */
    static void styleDialog(android.app.Dialog dialog) {
        android.view.Window window = dialog.getWindow();
        if (window == null) return;
        Look look = new Look(dialog.getContext());
        int inset = Math.round(16f * look.density);
        window.setBackgroundDrawable(new android.graphics.drawable.InsetDrawable(
                sheet(look, 24f), inset, inset, inset, inset));
    }

    private static Drawable ripple(int color, Drawable content) {
        return new RippleDrawable(ColorStateList.valueOf(color), content, null);
    }

    // ------------------------------------------------------------------ page backdrop

    /** The soft colourful page the glass sits on. */
    static Drawable backdrop(Look look) {
        float k = look.dark ? 1.25f : 1.6f;
        int[] colors = {
                withAlpha(look.accent, .34f * k), withAlpha(GLOW_VIOLET, .24f * k),
                withAlpha(look.green, .22f * k), withAlpha(GLOW_PINK, .16f * k),
                withAlpha(look.accent, .20f * k)};
        return new Backdrop(look.bg, colors);
    }

    /** Page colour with five large, soft radial glows. */
    private static final class Backdrop extends Drawable {
        /** Centre x, centre y (fractions of the bounds) and radius (fraction of the width). */
        private static final float[][] GLOWS = {
                {0.05f, 0.05f, 0.85f}, {0.98f, 0.32f, 0.75f}, {0.05f, 0.62f, 0.75f},
                {0.95f, 0.88f, 0.70f}, {0.45f, 1.05f, 0.70f}};
        private static final float[] STOPS = {0f, 0.5f, 1f};

        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int base;
        private final int[] colors;
        private final Shader[] shaders = new Shader[GLOWS.length];

        Backdrop(int base, int[] colors) {
            this.base = base;
            this.colors = colors;
        }

        @Override protected void onBoundsChange(Rect b) {
            float w = b.width();
            float h = b.height();
            for (int i = 0; i < GLOWS.length; i++) {
                int c = colors[i];
                float radius = Math.max(1f, GLOWS[i][2] * w);
                shaders[i] = new RadialGradient(b.left + GLOWS[i][0] * w, b.top + GLOWS[i][1] * h, radius,
                        new int[] {c, withAlpha(c, (c >>> 24) / 255f * 0.45f), 0}, STOPS,
                        Shader.TileMode.CLAMP);
            }
        }

        @Override public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (b.isEmpty() || shaders[0] == null) return;
            paint.setShader(null);
            paint.setColor(base);
            canvas.drawRect(b, paint);
            for (Shader shader : shaders) {
                paint.setShader(shader);
                canvas.drawRect(b, paint);
            }
        }

        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter colorFilter) {}
        @Override public int getOpacity() { return PixelFormat.OPAQUE; }
    }
}
