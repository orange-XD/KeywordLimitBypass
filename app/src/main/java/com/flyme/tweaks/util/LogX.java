package com.flyme.tweaks.util;

import de.robv.android.xposed.XposedBridge;

/** Single log tag for all patches. */
public final class LogX {
    public static final String TAG = "FlymeTweaks";

    private LogX() {}

    public static void d(String msg) {
        XposedBridge.log(TAG + ": " + msg);
    }

    public static void e(String msg, Throwable t) {
        XposedBridge.log(TAG + ": " + msg + " — " + t);
    }
}
