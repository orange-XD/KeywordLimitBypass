package com.flyme.tweaks.patches.weather;

import android.app.Application;
import android.content.Context;

import com.flyme.tweaks.patches.Patch;
import com.flyme.tweaks.util.LogX;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XC_MethodReplacement;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * Weather ads — Plan A + B.
 * <p>
 * A: {@code AdHelper.m(Context, int, z1.b)} → {@code onNoAd} (business entry).
 * B: {@code advertise.d.b(Application)} → no-op (skip AdManager / mediation init).
 * <p>
 * Verified on 天气 54.3.60 ({@code com.meizu.flyme.weather}).
 * Obfuscated names may change with version.
 */
public class WeatherAdKillPatch implements Patch {

    public static final String PKG = "com.meizu.flyme.weather";
    private static final String AD_HELPER = "com.hy.weather.mz.advertise.AdHelper";
    private static final String AD_INIT = "com.hy.weather.mz.advertise.d";
    private static final String CB_CLASS = "z1.b";

    @Override
    public String id() {
        return "weather.ad_kill";
    }

    @Override
    public String packageName() {
        return PKG;
    }

    @Override
    public void apply(XC_LoadPackage.LoadPackageParam lpparam) {
        ClassLoader cl = lpparam.classLoader;
        hookBusinessEntry(cl);
        hookSdkInit(cl);
    }

    /** Plan A: all page ad loads go through AdHelper.m. */
    private void hookBusinessEntry(ClassLoader cl) {
        try {
            Class<?> helper = XposedHelpers.findClass(AD_HELPER, cl);
            Class<?> cbCls = XposedHelpers.findClass(CB_CLASS, cl);

            XposedHelpers.findAndHookMethod(helper, "m",
                    Context.class, int.class, cbCls,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            int pageType = (int) param.args[1];
                            Object cb = param.args[2];
                            if (cb != null) {
                                try {
                                    XposedHelpers.callMethod(cb, "onNoAd", 0L);
                                } catch (Throwable t) {
                                    LogX.e("weather.ad: onNoAd fail page=" + pageType, t);
                                }
                            }
                            param.setResult(null);
                            LogX.d("weather.ad: AdHelper.m pageType=" + pageType + " → onNoAd");
                        }
                    });
            LogX.d("weather.ad: hooked AdHelper.m (A)");
        } catch (Throwable t) {
            LogX.e("weather.ad: hook AdHelper.m failed", t);
        }
    }

    /**
     * Plan B: advertise.d.b normally calls AdManager.init + AdMediationManager.init
     * after privacy; replace with no-op so SDK never starts.
     */
    private void hookSdkInit(ClassLoader cl) {
        try {
            Class<?> initCls = XposedHelpers.findClass(AD_INIT, cl);
            XposedHelpers.findAndHookMethod(initCls, "b", Application.class,
                    XC_MethodReplacement.returnConstant(null));
            LogX.d("weather.ad: hooked advertise.d.b (B)");
        } catch (Throwable t) {
            LogX.e("weather.ad: hook advertise.d.b failed", t);
        }
    }
}
