# FlymeTweaks

LSPosed 模块：一组 **Flyme 系统应用补丁**（可扩展，非单一功能）。

| Patch ID | 目标包 | 效果 | 验证版本 |
|----------|--------|------|----------|
| `safe.sms_keyword_limit` | `com.meizu.safe` | 短信关键字：数量 50 / 长度 10 限制解除 | 手机管家 12.1.48 |
| `weather.ad_kill` | `com.meizu.flyme.weather` | 天气广告：入口 no-ad + 禁 SDK init | 天气 54.3.60 |
| `weather.news_kill` | `com.meizu.flyme.weather` | 二级页「相关推荐」News 信息流 | 天气 54.3.60 |
| `installer.clean` | `com.android.packageinstaller` | 安装器：去病毒扫描 / 备案处置 / 商店联动 / 广告 | 软件包安装程序 16 |
| `appstore.splash_ad_kill` | `com.meizu.mstore` | 应用商店开屏广告（自有素材 + 平台广告） | 应用商店 12.13.3 |
| `appstore.ad_sdk_skip` | `com.meizu.mstore` | 应用商店：跳过广告 SDK 初始化 | 应用商店 12.13.3 |

## 需要

- Root + **LSPosed**
- 对应系统应用已安装

## 安装

1. 安装本模块 APK  
2. LSPosed → 启用 **FlymeTweaks**  
3. 作用域勾选：
   - 手机管家 `com.meizu.safe`
   - 天气 `com.meizu.flyme.weather`
   - 软件包安装程序 `com.android.packageinstaller`
   - 应用商店 `com.meizu.mstore`
4. 重启设备（或强停对应 App）

## 编译

```bat
cd FlymeTweaks
gradlew.bat assembleRelease
```

产物：`app\build\outputs\apk\release\app-release.apk`  
签名：根目录 `release.jks` + `keystore.properties`（gitignore，换机器需自行拷贝）。

## 日志

```bat
adb logcat | findstr FlymeTweaks
```

## 工程结构

```text
com.flyme.tweaks
├── MainHook            # 按包分发
├── patches.Patch       # 补丁接口
├── patches.safe.*      # 手机管家
├── patches.weather.*   # 天气
├── patches.installer.* # 软件包安装程序
└── util.LogX
```

新增补丁：实现 `Patch`，在 `MainHook.PATCHES` 注册，作用域 `arrays.xml` 加包名。  
后续可加 UI / prefs 控制 `Patch.isEnabled()`，当前默认全开。

## 开发文档

见 [AGENTS.md](./AGENTS.md)。
