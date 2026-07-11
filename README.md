# KeywordLimitBypass

LSPosed 模块：解除魅族 **手机管家** 短信关键字拦截的添加限制。

| 限制 | 管家默认 | 模块效果 |
|------|----------|----------|
| 关键字数量 | 最多 50 条 | 不再拦截，可继续添加 |
| 关键字长度 | 最多 10 字 | 默认最多 **100** 字 |

已在 **手机管家 12.1.48**（`com.meizu.safe`）上验证可用。其他版本若管家更新导致混淆名变化，可能失效。

## 需要

- 已 Root，并安装 **LSPosed**（推荐 Magisk + Zygisk 版）
- 系统已安装魅族手机管家

## 安装

1. 从 Releases 下载 APK，或自行编译（见下方）
2. 安装 APK
3. 打开 **LSPosed 管理器** → 模块 → 启用 **KeywordLimitBypass**
4. 作用域勾选 **手机管家**（`com.meizu.safe`）
5. 重启设备

## 使用说明

- 数量：点「添加关键字」时不再出现「已达到添加上限」
- 长度：输入框可输入更长关键字（默认上限 100）
- 仅影响**添加关键字的界面限制**，不改变管家其它拦截逻辑

## 自行编译

环境：JDK 17+、Android SDK、命令行或 Android Studio。

```bat
git clone <本仓库 URL>
cd KeywordLimitBypass
```

配置 SDK 路径（任选其一）：

- 用 Android Studio 打开工程，自动生成 `local.properties`，或
- 自建 `local.properties`：`sdk.dir=你的SDK路径`

构建：

```bat
gradlew.bat assembleRelease
```

产物：

```text
app\build\outputs\apk\release\app-release.apk
```

> 本地 release 使用工程根目录的 **专用 keystore**（`release.jks` + `keystore.properties`，已 gitignore，不会进仓库）。换机器编译需自行拷贝这两份文件，或重新生成密钥（重新生成后无法覆盖安装旧签名包）。

调试包：

```bat
gradlew.bat assembleDebug
```

## 日志

模块启用后若无效，可看 LSPosed / logcat：

```bat
adb logcat | findstr KeywordLimitBypass
```

正常时大致会有：`loaded com.meizu.safe`、`hooked n0`、`hooked $n`、`hooked t0` 等日志。

## 改长度上限

编辑 `MainHook.java` 中的 `MAX_LEN`，重新编译安装即可。数量限制为直接绕过，无数字上限。

## 兼容性与风险

- 仅作用于 `com.meizu.safe`；请在 LSPosed 中只勾选该应用
- 手机管家大版本更新后可能需同步更新本模块
- 修改系统安全类应用行为有风险，请自行评估；本项目按「自用工具」提供

## 许可证

按仓库内 LICENSE 文件为准（若尚未添加，使用前请自行补充）。

## 开发文档

贡献或适配新版本管家时，见 [AGENTS.md](./AGENTS.md)（逆向结论、hook 点、工程约定）。
