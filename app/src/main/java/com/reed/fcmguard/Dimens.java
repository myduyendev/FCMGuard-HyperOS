package com.reed.fcmguard;

import android.content.Context;

/** Converts layout sizes written in dp to whole pixels for the current screen. */
final class Dimens {
    private Dimens() {}

    static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
