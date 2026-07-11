# AGENTS.md

开发/维护本模块时的结论与约定。

## 项目是什么

LSPosed 模块，绕过魅族手机管家（`com.meizu.safe`）短信「关键字拦截」UI 上的两条硬编码限制：

| 限制 | 原值 | 绕过策略 |
|------|------|----------|
| 关键字条数 | 50 | hook 添加按钮回调，跳过 `size >= 50` 分支 |
| 单条关键字长度 | 10 | hook `InputFilter` 构造参数 + 对话框 `EditText` 过滤器 |

入口：`app/src/main/java/com/meizu/safe/hook/keywordbypass/MainHook.java`  
模块声明：`AndroidManifest` meta-data + `assets/xposed_init`  
依赖：`compileOnly de.robv.android.xposed:api:82`（运行时由 LSPosed 提供）

## 已验证版本

- 目标 APK：手机管家 **12.1.48**，包名 `com.meizu.safe`
- 用户已实测：本模块对上述版本可用
- 混淆名随版本会变；升级管家后优先重对 smali，再改 hook 方法名

## 反向工程结论（关键字限制）

### UI 入口

- Activity：`com.meizu.safe.blockService.blockui.SmsKeyWordActivity`
- 父类：`BaseSimStateActivity`
- Manifest：`exported=false`，设置页 Preference key：`pref_key_sms_key_word`
- 文案：`R.string.sms_key_word_adding_limit_reached` → 中文 **「已达到添加上限」**

### 数量上限 = 50（`0x32`）

实现：`SmsKeyWordActivity.n0(Landroid/view/View;)V`（添加按钮点击）

逻辑摘要：

1. 同步读列表字段 `j`（`List`）的 `size()`
2. `if (size >= 0x32)` → 弹 `sms_key_word_adding_limit_reached`
3. 否则调用 `t0()` 打开添加对话框，并打点 `"click_add_key_word_block"`

构造函数里有 `q = 0x32`，**12.1.48 的 `n0` 判断用的是字面量 `0x32`，不读 `q`**。  
因此改字段 `q` 无效；有效做法是 hook `n0` 直接走 `t0()`。

模块策略：`beforeHookedMethod` 里 `callMethod(this, "t0")` + `setResult(null)`，不再做数量数字替换（无 `MAX_COUNT`）。

### 长度上限 = 10（`0xa`）

实现：`SmsKeyWordActivity.t0()V` 构建添加对话框时：

```text
new SmsKeyWordActivity$n(0xa)  // 实现 android.text.InputFilter
editText.setFilters([filter])
```

- `$n.filter(...)`：按构造传入的 max 截断输入（含 surrogate 处理）
- 构造函数里有 `p = 0xa`，同样**实际生效的是 `t0` 里的字面量 `0xa`**

模块策略（双保险）：

1. hook `$n.<init>(int)`：参数 `< MAX_LEN` 时改成 `MAX_LEN`
2. hook `t0` after：对字段 `n`（`EditText`）再设 `InputFilter.LengthFilter(MAX_LEN)`

可调常量：`MainHook.MAX_LEN`（默认 100）。

### 相关但未 hook 的点

- 关键字匹配/拦截链路在 `blockService` / AIDL `IMzBlockService`（如 `isSmsContainUserKeyWord*`），与「添加上限」UI 无关
- 列表去重：`l0(String)` 会查是否已存在关键字（日志 `"SmsKeyWordActivity-> keyword exists!"`）
- 字段 `p`/`q` 在 12.1.48 仅写入未读；不要假设 patch 字段就能改上限

## 工程约定

- `minSdk 28` / `compileSdk 36` / Java 17
- `release` 签名：读取根目录 `keystore.properties` + `release.jks`（均已 gitignore）；无配置时 release 可能无签名
- 不要提交：`local.properties`、`keystore.properties`、`*.jks`、`*.apk`、`.idea/`、`build/`
- 日志 tag：`KeywordLimitBypass`（`XposedBridge.log`）

## 改版本 / 失效时怎么查

1. 打开新版 `com.meizu.safe` APK，定位 `SmsKeyWordActivity`（或搜字符串 `sms_key_word_adding_limit_reached` / `已达到添加上限`）
2. 找：列表 `size` 与 `0x32` 比较 → 新的「添加点击」方法名
3. 找：`InputFilter` 内部类 + `const/16 ..., 0xa` → 新的对话框/filter 方法名
4. 更新 `MainHook` 中方法名 / 内部类名 / 字段名（`j` 列表、`n` EditText）
5. 装模块 → 作用域 `com.meizu.safe` → 强停管家 → `adb logcat | findstr KeywordLimitBypass`

## 构建

```bat
gradlew.bat assembleDebug
gradlew.bat assembleRelease
```

产物：`app/build/outputs/apk/{debug,release}/app-*.apk`

## 不要做的事

- 不要为了「可配置上限」加设置页/Prefs，除非明确需求（当前数量是无限绕过，长度一个常量够用）
- 不要把 Xposed API 打进 APK（必须 `compileOnly`）
- 不要重打包手机管家 APK；本项目只做运行时 hook
