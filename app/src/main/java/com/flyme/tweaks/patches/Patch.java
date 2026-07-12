package com.flyme.tweaks.patches;

import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * One self-contained hook set for a target package.
 * Future UI can gate {@link #isEnabled()} without changing MainHook.
 */
public interface Patch {
    /** Unique id for prefs/UI later, e.g. "safe.sms_keyword_limit". */
    String id();

    /** Package this patch applies to. */
    String packageName();

    /** Default on; later read from SharedPreferences / module UI. */
    default boolean isEnabled() {
        return true;
    }

    void apply(XC_LoadPackage.LoadPackageParam lpparam) throws Throwable;
}
