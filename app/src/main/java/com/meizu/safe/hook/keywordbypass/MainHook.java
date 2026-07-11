package com.meizu.safe.hook.keywordbypass;

import android.text.InputFilter;
import android.widget.TextView;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * Bypass Meizu Safe SMS keyword limits (v12.1.48):
 * - count: 50  (SmsKeyWordActivity.n0) — skip check, open dialog
 * - length: 10 (SmsKeyWordActivity.t0 + $n InputFilter)
 *
 * Method names are obfuscated; may change with app version.
 */
public class MainHook implements IXposedHookLoadPackage {

    private static final String TAG = "KeywordLimitBypass";
    private static final String PKG = "com.meizu.safe";
    private static final String CLS =
            "com.meizu.safe.blockService.blockui.SmsKeyWordActivity";

    private static final int MAX_LEN = 100;

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) {
        if (!PKG.equals(lpparam.packageName)) {
            return;
        }
        log("loaded " + PKG + " process=" + lpparam.processName);

        ClassLoader cl = lpparam.classLoader;
        hookCountLimit(cl);
        hookLengthFilter(cl);
        hookLengthOnDialog(cl);
    }

    /** n0(View): size>=50 shows limit dialog; else t0(). Always call t0(). */
    private void hookCountLimit(ClassLoader cl) {
        try {
            Class<?> act = XposedHelpers.findClass(CLS, cl);
            XposedHelpers.findAndHookMethod(act, "n0", android.view.View.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            try {
                                XposedHelpers.callMethod(param.thisObject, "t0");
                                param.setResult(null);
                                log("n0 bypassed → t0()");
                            } catch (Throwable t) {
                                log("n0 bypass fail: " + t);
                            }
                        }
                    });
            log("hooked n0 (count limit)");
        } catch (Throwable t) {
            log("hook n0 failed: " + t);
        }
    }

    /** $n implements InputFilter with max length 10. */
    private void hookLengthFilter(ClassLoader cl) {
        try {
            Class<?> filterCls = XposedHelpers.findClass(CLS + "$n", cl);
            XposedHelpers.findAndHookConstructor(filterCls, int.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    int orig = (int) param.args[0];
                    if (orig > 0 && orig < MAX_LEN) {
                        param.args[0] = MAX_LEN;
                        log("InputFilter max " + orig + " → " + MAX_LEN);
                    }
                }
            });
            log("hooked $n ctor (length limit)");
        } catch (Throwable t) {
            log("hook $n failed: " + t);
        }
    }

    /** After t0() builds the dialog EditText, force LengthFilter. */
    private void hookLengthOnDialog(ClassLoader cl) {
        try {
            Class<?> act = XposedHelpers.findClass(CLS, cl);
            XposedHelpers.findAndHookMethod(act, "t0", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    try {
                        Object edit = XposedHelpers.getObjectField(param.thisObject, "n");
                        if (edit instanceof TextView) {
                            ((TextView) edit).setFilters(new InputFilter[]{
                                    new InputFilter.LengthFilter(MAX_LEN)
                            });
                            log("EditText filters → LengthFilter(" + MAX_LEN + ")");
                        }
                    } catch (Throwable t) {
                        log("t0 after fail: " + t);
                    }
                }
            });
            log("hooked t0 (dialog length)");
        } catch (Throwable t) {
            log("hook t0 failed: " + t);
        }
    }

    private static void log(String msg) {
        XposedBridge.log(TAG + ": " + msg);
    }
}
