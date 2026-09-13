package com.flyme.tweaks;

import com.flyme.tweaks.patches.Patch;
import com.flyme.tweaks.patches.appstore.AppStoreAdKillPatch;
import com.flyme.tweaks.patches.appstore.AppStoreAdSdkSkipPatch;
import com.flyme.tweaks.patches.installer.InstallerCleanPatch;
import com.flyme.tweaks.patches.safe.SmsKeywordLimitPatch;
import com.flyme.tweaks.patches.weather.WeatherAdKillPatch;
import com.flyme.tweaks.patches.weather.WeatherNewsKillPatch;
import com.flyme.tweaks.util.LogX;

import java.util.Arrays;
import java.util.List;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * Dispatches package load to registered patches.
 * Add new patches to {@link #PATCHES} only.
 */
public class MainHook implements IXposedHookLoadPackage {

    // ponytail: static list until prefs/UI exist
    private static final List<Patch> PATCHES = Arrays.asList(
            new SmsKeywordLimitPatch(),
            new WeatherAdKillPatch(),
            new WeatherNewsKillPatch(),
            new InstallerCleanPatch(),
            new AppStoreAdKillPatch(),
            new AppStoreAdSdkSkipPatch()
    );

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) {
        String pkg = lpparam.packageName;
        for (Patch p : PATCHES) {
            if (!p.packageName().equals(pkg) || !p.isEnabled()) {
                continue;
            }
            try {
                LogX.d("apply " + p.id() + " → " + pkg);
                p.apply(lpparam);
            } catch (Throwable t) {
                LogX.e("apply " + p.id() + " failed", t);
            }
        }
    }
}
