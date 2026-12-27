package com.reed.fcmguard;

/**
 * How the guard service is started when the page opens. HyperOS can kill the service at
 * any time, so with protection on the page always restarts it: the start is idempotent
 * (GuardService only re-applies what changed). Whether the notification can be shown does
 * not decide whether the guard runs; it only decides how visible it is.
 */
final class ServiceStart {
    enum Mode { NONE, BACKGROUND, FOREGROUND }

    private ServiceStart() {}

    static Mode onPageResume(boolean protectionEnabled, boolean persistentNotification) {
        if (!protectionEnabled) return Mode.NONE;
        return persistentNotification ? Mode.FOREGROUND : Mode.BACKGROUND;
    }
}
