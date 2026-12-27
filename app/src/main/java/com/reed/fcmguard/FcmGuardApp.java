package com.reed.fcmguard;

import android.app.Application;

/** Installs the event log's crash handler as soon as the process starts. */
public final class FcmGuardApp extends Application {
    @Override public void onCreate() {
        super.onCreate();
        EventLogs.installCrashHandler(this);
    }
}
