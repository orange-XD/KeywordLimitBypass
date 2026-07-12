package com.flyme.tweaks.patches.safe;

import android.text.InputFilter;
import android.widget.TextView;

import com.flyme.tweaks.patches.Patch;
import com.flyme.tweaks.util.LogX;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * Meizu Safe SMS keyword UI limits (verified on 12.1.48):
 * - count 50 → skip check, open dialog
 * - length 10 → raise InputFilter max
 */
public class SmsKeywordLimitPatch implements Patch {

    public static final String PKG = "com.meizu.safe";
    private static final String CLS =
            "com.meizu.safe.blockService.blockui.SmsKeyWordActivity";
    private static final int MAX_LEN = 100;

    @Override
    public String id() {
        return "safe.sms_keyword_limit";
    }

    @Override
    public String packageName() {
        return PKG;
    }

    @Override
    public void apply(XC_LoadPackage.LoadPackageParam lpparam) {
        ClassLoader cl = lpparam.classLoader;
        hookCountLimit(cl);
        hookLengthFilter(cl);
        hookLengthOnDialog(cl);
    }

    /** n0(View): size>=50 shows limit; else t0(). Always call t0(). */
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
                                LogX.d("sms_kw: n0 bypassed → t0()");
                            } catch (Throwable t) {
                                LogX.e("sms_kw: n0 bypass fail", t);
                            }
                        }
                    });
            LogX.d("sms_kw: hooked n0");
        } catch (Throwable t) {
            LogX.e("sms_kw: hook n0 failed", t);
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
                        LogX.d("sms_kw: InputFilter max " + orig + " → " + MAX_LEN);
                    }
                }
            });
            LogX.d("sms_kw: hooked $n ctor");
        } catch (Throwable t) {
            LogX.e("sms_kw: hook $n failed", t);
        }
    }

    /** After t0() builds dialog EditText, force LengthFilter. */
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
                            LogX.d("sms_kw: EditText → LengthFilter(" + MAX_LEN + ")");
                        }
                    } catch (Throwable t) {
                        LogX.e("sms_kw: t0 after fail", t);
                    }
                }
            });
            LogX.d("sms_kw: hooked t0");
        } catch (Throwable t) {
            LogX.e("sms_kw: hook t0 failed", t);
        }
    }
}
