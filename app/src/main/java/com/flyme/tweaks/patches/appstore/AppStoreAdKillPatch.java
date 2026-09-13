package com.flyme.tweaks.patches.appstore;

import com.flyme.tweaks.patches.Patch;
import com.flyme.tweaks.util.LogX;

import de.robv.android.xposed.XC_MethodReplacement;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * 应用商店开屏广告 — 单个业务入口拦截。
 *
 * <p>冷启动分流闸门 {@code rd.j}（JumpFirstAdInterface）：
 * <pre>
 * BaseActivity.onCreate → rd.j.e(activity) → f() → b()
 * </pre>
 * {@code b()} 为 true 表示「本轮展示开屏广告」，f() 立刻 return true，
 * BaseActivity 跳过 {@code setupOnCreate()}，改由广告页接管。
 *
 * <p>b() 内部两条素材通路（互斥，商店自有优先）：
 * <ul>
 *   <li>{@code key_show_store_splash} → 商店自有素材 MStoreSplashAdHelper → FirstAdActivity</li>
 *   <li>{@code key_show_platform_splash} → 平台广告（MzAd 广告位 {@code 886551970951}）→ SplashAdActivity</li>
 * </ul>
 * 压成 false 一次掐断两条通路，不动广告 SDK、不动 sp_config 配置项。
 * b() 是纯判定（boolean 返回值，无副作用），不影响后续 a(true) 冷启排行。
 *
 * <p>验证：应用商店 12.13.3。
 * 混淆名随版本会变；失效时在 smali 搜 {@code 判断 checkFirstAd 之后，isRedirected = {}}
 * 重新定位持有 b()Z 的类（调用方 {@code BaseActivity.onCreate} 亦步亦趋）。
 */
public class AppStoreAdKillPatch implements Patch {

    public static final String PKG = "com.meizu.mstore";

    /** 冷启动重定向代理；版本升级后按 {@code checkFirstAd 之后} 日志定位。 */
    private static final String REDIRECT_DELEGATE = "rd.j";

    @Override
    public String id() {
        return "appstore.splash_ad_kill";
    }

    @Override
    public String packageName() {
        return PKG;
    }

    @Override
    public void apply(XC_LoadPackage.LoadPackageParam lpparam) {
        ClassLoader cl = lpparam.classLoader;
        try {
            Class<?> delegate = XposedHelpers.findClass(REDIRECT_DELEGATE, cl);
            XposedHelpers.findAndHookMethod(delegate, "b",
                    XC_MethodReplacement.returnConstant(false));
            LogX.d("appstore.ad: hooked " + REDIRECT_DELEGATE + ".b() → false");
        } catch (Throwable t) {
            LogX.e("appstore.ad: hook " + REDIRECT_DELEGATE + ".b() failed", t);
        }
    }
}
