package com.reed.fcmguard;

/**
 * Colour maths for the liquid-bead material (see {@link LiquidBead}). Pure ARGB ints, no
 * Android dependencies, so it is unit tested on the JVM.
 */
final class BeadColors {
    private BeadColors() {}

    /** {@code color} with its alpha replaced by {@code alpha} (0..1, clamped). */
    static int withAlpha(int color, float alpha) {
        float a = Math.max(0f, Math.min(1f, alpha));
        return (Math.round(a * 255f) << 24) | (color & 0x00FFFFFF);
    }

    static int white(float alpha) {
        return withAlpha(0xFFFFFFFF, alpha);
    }

    static int black(float alpha) {
        return withAlpha(0xFF000000, alpha);
    }

    /** Linear blend of every channel (alpha too): {@code t} 0 gives {@code a}, 1 gives {@code b}. */
    static int mix(int a, int b, float t) {
        return (lerp(a >>> 24, b >>> 24, t) << 24)
                | (lerp((a >> 16) & 0xFF, (b >> 16) & 0xFF, t) << 16)
                | (lerp((a >> 8) & 0xFF, (b >> 8) & 0xFF, t) << 8)
                | lerp(a & 0xFF, b & 0xFF, t);
    }

    private static int lerp(int from, int to, float t) {
        return clamp(Math.round(from + (to - from) * t));
    }

    /** WCAG 2.x contrast ratio of two opaque colours, from 1 (same) to 21 (black on white). */
    static double contrast(int a, int b) {
        double la = luminance(a);
        double lb = luminance(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    /**
     * {@code accent}, darkened in small steps only as far as needed for white text on it to
     * reach {@code minContrast}. Dark palettes use light accents, which would wash a white
     * label out; a dark enough accent comes back unchanged.
     */
    static int readableUnderWhite(int accent, double minContrast) {
        int opaque = accent | 0xFF000000;
        for (int step = 0; step <= 100; step++) {
            int candidate = shade(opaque, 1f - step / 100f);
            if (contrast(candidate, 0xFFFFFFFF) >= minContrast) return candidate;
        }
        return 0xFF000000;
    }

    /** Each RGB channel multiplied by {@code factor} (below 1 darkens); alpha is kept. */
    static int shade(int color, float factor) {
        int r = clamp(Math.round(((color >> 16) & 0xFF) * factor));
        int g = clamp(Math.round(((color >> 8) & 0xFF) * factor));
        int b = clamp(Math.round((color & 0xFF) * factor));
        return (color & 0xFF000000) | (r << 16) | (g << 8) | b;
    }

    private static int clamp(int channel) {
        return Math.max(0, Math.min(255, channel));
    }

    /** WCAG relative luminance of an opaque sRGB colour. */
    private static double luminance(int color) {
        return 0.2126 * linear((color >> 16) & 0xFF)
                + 0.7152 * linear((color >> 8) & 0xFF)
                + 0.0722 * linear(color & 0xFF);
    }

    private static double linear(int channel) {
        double c = channel / 255.0;
        return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }
}
