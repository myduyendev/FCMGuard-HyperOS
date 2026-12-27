package com.reed.fcmguard;

import android.content.Context;
import android.content.res.Resources;
import android.util.TypedValue;

/**
 * Resolves the UI colours from the current theme. Colours are theme attributes
 * ({@code R.attr.pal_*}) so the selected palette (see {@link Palettes}) applies everywhere.
 */
final class AppColors {
    private AppColors() {}

    /**
     * {@code top} (with alpha) laid over the opaque {@code base}; the result is opaque.
     * The status tiles, the theme previews and the glass backdrop all tint this way.
     */
    static int over(int top, int base) {
        float a = (top >>> 24) / 255f;
        int r = Math.round(((top >> 16) & 0xFF) * a + ((base >> 16) & 0xFF) * (1f - a));
        int g = Math.round(((top >> 8) & 0xFF) * a + ((base >> 8) & 0xFF) * (1f - a));
        int b = Math.round((top & 0xFF) * a + (base & 0xFF) * (1f - a));
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    static int get(Context context, int attr) {
        return get(context.getTheme(), attr);
    }

    @SuppressWarnings("deprecation") // getColor(int, Theme) needs API 23; minSdk is 21.
    static int get(Resources.Theme theme, int attr) {
        TypedValue value = new TypedValue();
        if (!theme.resolveAttribute(attr, value, true)) return 0xFFFF00FF; // Loud on purpose.
        if (value.type >= TypedValue.TYPE_FIRST_COLOR_INT && value.type <= TypedValue.TYPE_LAST_COLOR_INT) {
            return value.data;
        }
        return theme.getResources().getColor(value.resourceId); // A colour state list.
    }
}
