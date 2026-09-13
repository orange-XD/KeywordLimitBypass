package com.flyme.tweaks.patches.appstore;

import com.flyme.tweaks.patches.Patch;
import com.flyme.tweaks.util.LogX;

import de.robv.android.xposed.XC_MethodReplacement;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * 应用商店广告 SDK 初始化跳过。
 *
 * <p>{@code com.meizu.advertise.api.AdManager} 有 6 个 {@code init} 重载，
 * 只有两个真正干活，其余全是转发：
 * <pre>
 *   init(Context, String, boolean)                          ← 落点
 *   init(Context, String, boolean, PluginInstallListener)   ← 落点
 * </pre>
 * 两者主体相同：幂等守卫（{@code sContext != null} 就返回）→ 写 {@code sContext}/{@code sAppId}
 * → {@code installPlugin(isDebug)}。重活只有 {@code installPlugin} 这一句：
 * 起线程加载广告插件 dex + 中介层组件派发。
 *
 * <p>所以把 {@code installPlugin} 的两个重载压成 no-op，等于掐掉整条初始化，
 * 同时保留 {@code sContext}/{@code sAppId} —— 其它广告位调用点不会拿到 null context。
 * {@code sAdDataLoaderProxy} 在 {@code <clinit>} 就建好了，不依赖 init，故不会 NPE。
 *
 * <p>每次冷启必做、且每次都白做的元凶就在这里：
 * <pre>
 * AdLog-Plugin / AdLog-Mediation / AdLog-Host
 * component load failed!: Didn't find class
 *   "com.meizu.advertise.admediation.ttad.component.TtAdComponent"
 * [init][dispatch] init sdk error: ad component not found: sdkName = Bytedance
 * </pre>
 * 穿山甲中介组件根本不在包里。
 *
 * <p>副作用：商店其余广告位（首页 banner/信息流、详情页、搜索）一并失效。
 * 与 {@code appstore.splash_ad_kill} 叠加。
 *
 * <p>验证：应用商店 12.13.3。混淆名随版本会变；
 * 失效时搜 smali {@code AdManager;->init(} 与字符串 {@code AdSdk-plugin-load} 重定位。
 */
public class AppStoreAdSdkSkipPatch implements Patch {

    public static final String PKG = "com.meizu.mstore";

    private static final String AD_MANAGER = "com.meizu.advertise.api.AdManager";
    private static final String PLUGIN_INSTALL_LISTENER = AD_MANAGER + "$PluginInstallListener";

    @Override
    public String id() {
        return "appstore.ad_sdk_skip";
    }

    @Override
    public String packageName() {
        return PKG;
    }

    @Override
    public void apply(XC_LoadPackage.LoadPackageParam lpparam) {
        ClassLoader cl = lpparam.classLoader;

        Class<?> adManager;
        try {
            adManager = XposedHelpers.findClass(AD_MANAGER, cl);
        } catch (Throwable t) {
            LogX.e("appstore.ad: " + AD_MANAGER + " not found", t);
            return;
        }

        // 两个重载各自 try/catch：任一在新版本改名，另一个仍生效。
        try {
            XposedHelpers.findAndHookMethod(adManager, "installPlugin",
                    boolean.class, XC_MethodReplacement.DO_NOTHING);
            LogX.d("appstore.ad: AdManager.installPlugin(Z) → no-op");
        } catch (Throwable t) {
            LogX.e("appstore.ad: hook installPlugin(Z) failed", t);
        }

        try {
            Class<?> listener = XposedHelpers.findClass(PLUGIN_INSTALL_LISTENER, cl);
            XposedHelpers.findAndHookMethod(adManager, "installPlugin",
                    boolean.class, listener, XC_MethodReplacement.DO_NOTHING);
            LogX.d("appstore.ad: AdManager.installPlugin(Z,listener) → no-op");
        } catch (Throwable t) {
            LogX.e("appstore.ad: hook installPlugin(Z,listener) failed", t);
        }
    }
}
