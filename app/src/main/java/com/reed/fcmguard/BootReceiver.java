package com.reed.fcmguard;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        boolean enabled = SettingsGuard.isProtectionEnabled(context);
        String action = intent == null ? null : intent.getAction();
        if (action != null && action.startsWith("android.intent.action.")) {
            action = action.substring("android.intent.action.".length());
        }
        EventLogs.record(context, "boot_receiver", "action", action, "protection", enabled ? "on" : "off");
        if (!enabled) return;

        Intent service = new Intent(context, GuardService.class);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                    SettingsGuard.usePersistentNotification(context)) {
                context.startForegroundService(service);
            } else {
                context.startService(service);
            }
        } catch (Throwable t) {
            EventLogs.record(context, "service_start_failed", "from", "boot_receiver",
                    "error", t.getClass().getSimpleName());
        }
    }
}
