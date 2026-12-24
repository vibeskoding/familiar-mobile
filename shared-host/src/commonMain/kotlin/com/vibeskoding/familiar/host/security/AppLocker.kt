package com.vibeskoding.familiar.host.security

/** Locks the app at once. It needs no screen and may be called from a service or a notification, on any thread. */
public fun interface AppLocker {
    /**
     * From now on the app shows nothing of its content until the person is confirmed, also when the app lock is turned
     * off in the settings and when the system ends the process meanwhile: it returns once the lock is stored.
     * Connections and cards go on. Safe to call twice.
     */
    public suspend fun lockNow()
}
