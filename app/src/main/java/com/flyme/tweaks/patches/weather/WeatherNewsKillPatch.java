package com.flyme.tweaks.patches.weather;

import com.flyme.tweaks.patches.Patch;
import com.flyme.tweaks.util.LogX;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * Kill Flyme News Lite / related-recommend feed on weather detail pages.
 * <p>
 * 穿衣指数 / 钓鱼指数 等二级页底部「相关推荐」不是广告 SDK，而是：
 * <pre>
 *   WeatherFeatureManager.f(DETAIL_NEWS | NEWS_LITE | NEWS_SDK)
 *     → WeatherDetailFragment.p 插入 CategoryForNewsFlow + NewsFlowBean
 *     → n4.c binder → NewsFlowView (com.meizu.flyme.media.news.lite)
 * </pre>
 * Turning those features off skips feed registration entirely.
 * <p>
 * Verified on 天气 54.3.60.
 */
public class WeatherNewsKillPatch implements Patch {

    public static final String PKG = "com.meizu.flyme.weather";

    private static final Set<String> BLOCK = new HashSet<>(Arrays.asList(
            "DETAIL_NEWS", // 详情页相关推荐
            "NEWS_LITE",   // 指数页 NewsFlowView
            "NEWS_SDK"     // 全量 News SDK 入口
    ));

    @Override
    public String id() {
        return "weather.news_kill";
    }

    @Override
    public String packageName() {
        return PKG;
    }

    @Override
    public void apply(XC_LoadPackage.LoadPackageParam lpparam) {
        try {
            XposedHelpers.findAndHookMethod(
                    "com.hy.weather.mz.feature.WeatherFeatureManager",
                    lpparam.classLoader,
                    "f",
                    "com.hy.weather.mz.feature.WeatherFeature",
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            Object feature = param.args[0];
                            if (!(feature instanceof Enum)) {
                                return;
                            }
                            String name = ((Enum<?>) feature).name();
                            if (BLOCK.contains(name)) {
                                param.setResult(false);
                                LogX.d("weather.news: feature " + name + " → false");
                            }
                        }
                    });
            LogX.d("weather.news: hooked WeatherFeatureManager.f");
        } catch (Throwable t) {
            LogX.e("weather.news: hook failed", t);
        }
    }
}
