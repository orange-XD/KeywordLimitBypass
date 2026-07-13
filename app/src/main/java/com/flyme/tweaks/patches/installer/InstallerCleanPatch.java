package com.flyme.tweaks.patches.installer;

import android.os.Handler;

import com.flyme.tweaks.patches.Patch;
import com.flyme.tweaks.util.LogX;

import java.io.File;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XC_MethodReplacement;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * Flyme PackageInstaller clean-up — verified on 软件包安装程序 16 (vc36).
 * <p>
 * Keeps parse / confirm / install. Removes:
 * virus scan (meizu.safe DetectingService),
 * ICP/disposal gate + blacklist,
 * MzStore network query side-effects,
 * install-page ads.
 * <p>
 * Flow barrier: scan + store query both must finish before afterScanAction.
 * We complete both locally with safe flags so UI reaches state 3 confirm.
 */
public class InstallerCleanPatch implements Patch {

    public static final String PKG = "com.android.packageinstaller";
    private static final String ACT =
            "com.android.packageinstaller.FlymePackageInstallerActivity";

    @Override
    public String id() {
        return "installer.clean";
    }

    @Override
    public String packageName() {
        return PKG;
    }

    @Override
    public void apply(XC_LoadPackage.LoadPackageParam lpparam) {
        ClassLoader cl = lpparam.classLoader;
        hookVirusScan(cl);
        hookDisposal(cl);
        hookStoreQuery(cl);
        hookAds(cl);
    }

    /** Skip DetectingService; mark safe and finish scan barrier (msg 5). */
    private void hookVirusScan(ClassLoader cl) {
        try {
            XposedHelpers.findAndHookMethod(ACT, cl, "startSafeCheckService",
                    File.class, new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            Object act = param.thisObject;
                            XposedHelpers.setBooleanField(act,
                                    "mIsVirusCheckResultSafe", true);
                            Object handler = XposedHelpers.getObjectField(act, "mHandler");
                            if (handler instanceof Handler) {
                                // MainHandler what=5 → onScanFinish if not finished
                                ((Handler) handler).sendEmptyMessage(5);
                            }
                            param.setResult(null);
                            LogX.d("installer: skip virus scan → safe + msg5");
                        }
                    });
            LogX.d("installer: hooked startSafeCheckService");
        } catch (Throwable t) {
            LogX.e("installer: hook startSafeCheckService failed", t);
        }
    }

    /** Local disposal provider + UI disposal page. */
    private void hookDisposal(ClassLoader cl) {
        try {
            XposedHelpers.findAndHookMethod(ACT, cl, "fetchAppDisposal",
                    XC_MethodReplacement.returnConstant(-1));
            LogX.d("installer: hooked fetchAppDisposal → -1");
        } catch (Throwable t) {
            LogX.e("installer: hook fetchAppDisposal failed", t);
        }
        try {
            XposedHelpers.findAndHookMethod(ACT, cl, "remoteUpdateAppDisposal",
                    XC_MethodReplacement.DO_NOTHING);
            LogX.d("installer: hooked remoteUpdateAppDisposal no-op");
        } catch (Throwable t) {
            LogX.e("installer: hook remoteUpdateAppDisposal failed", t);
        }
        try {
            XposedHelpers.findAndHookMethod(ACT, cl, "showDisposal",
                    XC_MethodReplacement.DO_NOTHING);
            LogX.d("installer: hooked showDisposal no-op");
        } catch (Throwable t) {
            LogX.e("installer: hook showDisposal failed", t);
        }
    }

    /**
     * Skip MzAppCenter HTTP; inject clean MzStoreAppInfo and complete
     * query barrier via listener.onDone(null) → msg 2 → onQueryPkgInfoFinish.
     */
    private void hookStoreQuery(ClassLoader cl) {
        try {
            XposedHelpers.findAndHookMethod(ACT, cl, "getApkInfoFromMzAppCenter",
                    File.class, new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            Object act = param.thisObject;
                            sanitizeStoreInfo(act);
                            try {
                                Object listener = XposedHelpers.getObjectField(
                                        act, "queryPackageInfoListener");
                                if (listener != null) {
                                    XposedHelpers.callMethod(listener, "onDone",
                                            new Object[]{null});
                                }
                            } catch (Throwable t) {
                                LogX.e("installer: onDone fail", t);
                            }
                            param.setResult(null);
                            LogX.d("installer: skip mzstore query → clean flags");
                        }
                    });
            LogX.d("installer: hooked getApkInfoFromMzAppCenter");
        } catch (Throwable t) {
            LogX.e("installer: hook getApkInfoFromMzAppCenter failed", t);
        }

        // Belt: after server path (if any) still force non-blocking flags.
        try {
            XposedHelpers.findAndHookMethod(ACT, cl, "onQueryPkgInfoFinish",
                    new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            sanitizeStoreInfo(param.thisObject);
                        }
                    });
            LogX.d("installer: hooked onQueryPkgInfoFinish after-sanitize");
        } catch (Throwable t) {
            LogX.e("installer: hook onQueryPkgInfoFinish failed", t);
        }
    }

    private static void sanitizeStoreInfo(Object act) {
        XposedHelpers.setBooleanField(act, "isBlackApp", false);
        XposedHelpers.setIntField(act, "isDisposaled", 0);
        XposedHelpers.setIntField(act, "fetchAppDisposal", -1);

        Object info = XposedHelpers.getObjectField(act, "mzStoreAppInfo");
        if (info == null) {
            return;
        }
        XposedHelpers.setBooleanField(info, "icpStatus", true);
        XposedHelpers.setBooleanField(info, "isDisposalApp", false);
        XposedHelpers.setBooleanField(info, "isBlackApp", false);
        XposedHelpers.setBooleanField(info, "isRival", false);
        // keep showConfirm default true → normal install confirm, not auto-install
        try {
            Object risks = XposedHelpers.getObjectField(info, "installer_risk_app");
            if (risks instanceof java.util.List) {
                ((java.util.List<?>) risks).clear();
            }
        } catch (Throwable ignored) {
            // ponytail: optional field
        }
    }

    private void hookAds(ClassLoader cl) {
        for (String m : new String[]{"preloadAd", "showAdView", "refreshAd"}) {
            try {
                if ("refreshAd".equals(m)) {
                    XposedHelpers.findAndHookMethod(ACT, cl, m,
                            String.class, boolean.class,
                            XC_MethodReplacement.DO_NOTHING);
                } else {
                    XposedHelpers.findAndHookMethod(ACT, cl, m,
                            XC_MethodReplacement.DO_NOTHING);
                }
                LogX.d("installer: hooked " + m + " no-op");
            } catch (Throwable t) {
                LogX.e("installer: hook " + m + " failed", t);
            }
        }
        try {
            XposedHelpers.findAndHookMethod(ACT, cl, "showAdDownload",
                    XC_MethodReplacement.returnConstant(false));
            LogX.d("installer: hooked showAdDownload → false");
        } catch (Throwable t) {
            LogX.e("installer: hook showAdDownload failed", t);
        }
    }
}
