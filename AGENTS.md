# AGENTS.md

FlymeTweaks 开发约定与逆向结论。

## 项目是什么

LSPosed 多补丁模块，包名 `com.flyme.tweaks`。  
入口：`MainHook` → 按目标包分发到 `patches.*`。

依赖：`compileOnly de.robv.android.xposed:api:82`（运行时由 LSPosed 提供）。

## 模块化约定

| 约定 | 说明 |
|------|------|
| 一个功能 = 一个 `Patch` 实现 | 放在 `patches/<app>/` |
| `id()` | 稳定字符串，将来 prefs/UI 用，如 `weather.ad_kill` |
| `packageName()` | 只处理该包 |
| `isEnabled()` | 默认 `true`；以后读 prefs，**暂不加 UI** |
| 新补丁 | 实现接口 + `MainHook.PATCHES` 注册 + `xposed_scope` 加包名 |
| 日志 | 统一 `LogX` / tag `FlymeTweaks` |

不要把 hook 逻辑塞回 `MainHook`。

## 已有补丁

### `safe.sms_keyword_limit` — 手机管家关键字限制

目标：`com.meizu.safe`，Activity `SmsKeyWordActivity`（12.1.48）。

| 限制 | 原值 | Hook |
|------|------|------|
| 条数 | 50 (`n0`) | before → `t0()` + `setResult(null)` |
| 长度 | 10 (`$n` + `t0`) | ctor 参数抬到 100；`t0` after 再设 `LengthFilter` |

字段 `p`/`q` 在 12.1.48 未实际读取，改字段无效。

### `weather.ad_kill` — 天气广告（方案 A + B）

目标：`com.meizu.flyme.weather`（业务代码包 `com.hy.weather.mz`），验证 **54.3.60**。

链路：

```text
advertise.d.b(Application)  → AdManager.init + AdMediationManager.init
AdHelper.m(ctx, pageType, z1.b cb)
  → 读 sp_all_ad_config_json → a2.a → SplashAd / AdView
```

| 方案 | Hook | 作用 |
|------|------|------|
| A | `AdHelper.m` → `onNoAd(0L)` | 业务入口直接 no-ad（开屏/首页/15日） |
| B | `advertise.d.b(Application)` no-op | 不初始化广告 SDK/中介 |

A 为底；B 减少启动时 SDK 加载。若 B 导致崩（少见）可只保 A。

**未做**：C — `WeatherFeatureManager.f` 对 `AD`/`SHOW_SPLASH` 返 false（广告侧；新闻侧见下）。

混淆名 `z1.b` / `advertise.d` 随版本会变；失效时搜 `AdHelper`、`AdManager;->init`、`onNoAd`。

### `weather.news_kill` — 二级页「相关推荐」信息流

**不是广告 SDK**，是 Flyme News Lite：

```text
WeatherFeatureManager.f(DETAIL_NEWS | NEWS_LITE | NEWS_SDK)
  → WeatherDetailFragment.p：插入 CategoryForNewsFlow("相关推荐") + NewsFlowBean
  → 指数页 m4/b：NEWS_LITE 时注册 n4.c binder
  → n4.c → com.meizu.flyme.media.news.lite.NewsFlowView
```

策略：hook `WeatherFeatureManager.f`，上述三个 enum 直接 `false`。

设置页也有 `preference_recommend_content` / `preferences_recommend`（`RecommendSettingActivity`），hook feature 更干净，不必改 MMKV。

字符串：`recommendation_title` = 「相关推荐」(`0x7f120463`)。

### `installer.clean` — 软件包安装程序去杂

目标：`com.android.packageinstaller`，验证 **16 / vc36**。
主路径：`InstallStart` → `FlymePackageInstallerActivity`。

| 功能 | Hook | 作用 |
|------|------|------|
| 病毒扫描 | `startSafeCheckService(File)` → 设 `mIsVirusCheckResultSafe=true` + `mHandler` msg5 | 不绑 `meizu.safe.DetectingService`，直接 `onScanFinish` |
| 处置本地库 | `fetchAppDisposal` → `-1`；`remoteUpdateAppDisposal` no-op | 不读 `com.meizu.safe.installer.appdisposal` |
| 处置 UI | `showDisposal` no-op | state 4 空操作 |
| 商店查询 | `getApkInfoFromMzAppCenter` → 清 `mzStoreAppInfo` 阻断标志 + `queryPackageInfoListener.onDone(null)` | 不走网络；补 `receivedMzStoreInfo` 门闩 |
| 后置消毒 | `onQueryPkgInfoFinish` after：`isBlackApp=false` / `isDisposaled=0` / `icpStatus=true` | 防残留阻断 |
| 广告 | `preloadAd` / `showAdView` / `refreshAd` no-op；`showAdDownload` → false | 安装页推荐广告 |

**双门闩**：`mIsVirusCheckFinish` + `receivedMzStoreInfo` 都 true 后才跑 `afterScanAction` → `updateViewForNewState(3)`。
两边都要完成本地完成，否则会卡扫描页。

保留：APK 解析、未知来源确认、安装确认、真正 `PackageInstaller` 安装。

## 工程约定

- `minSdk 28` / `compileSdk 36` / Java 17 / `versionCode` 递增
- release 签名：`keystore.properties` + `release.jks`（gitignore）
- 勿提交：`local.properties`、密钥、APK、`.idea/`、`build/`
- Xposed API 必须 `compileOnly`，不要打进 APK
- 不要重打包系统 APK；只做运行时 hook

## 构建

```bat
gradlew.bat assembleDebug
gradlew.bat assembleRelease
```

## 适配新版本

1. 打开新 APK，按 AGENTS 里各补丁的字符串/类名重定位  
2. 更新对应 `patches/*` 混淆名  
3. 装模块 → 勾作用域 → 强停 App → `adb logcat | findstr FlymeTweaks`

## 不要做的事

- 不要为「以后可能」加设置页（用户明确要求时再加）
- 不要在一个 Patch 里堆多个无关 App 的 hook
- 不要 hook 天气 SDK 全套 API（优先业务入口）
- 不要重打包系统 PackageInstaller；只 hook 业务入口
