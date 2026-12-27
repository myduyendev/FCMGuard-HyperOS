package com.reed.fcmguard;

import android.content.Context;

/** Converts layout sizes written in dp to pixels for the current screen. */
final class Dimens {
    private Dimens() {}

    /** Pixels per dp on this screen; multiply float sizes by it. */
    static float density(Context context) {
        return context.getResources().getDisplayMetrics().density;
    }

    static int dp(Context context, int value) {
        return Math.round(value * density(context));
    }
}
