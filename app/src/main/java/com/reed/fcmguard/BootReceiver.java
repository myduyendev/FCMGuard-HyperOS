package com.reed.fcmguard;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        boolean enabled = SettingsGuard.isProtectionEnabled(context);
        String action = intent == null ? null : intent.getAction();
        if (action != null && action.startsWith("android.intent.action.")) {
            action = action.substring("android.intent.action.".length());
        }
        EventLogs.record(context, "boot_receiver", "action", action, "protection", enabled ? "on" : "off");
        ServiceStart.start(context, "boot_receiver");
    }
}
