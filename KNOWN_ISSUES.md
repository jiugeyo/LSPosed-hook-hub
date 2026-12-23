# Known Issues / 已知问题

> 记录时间：2026-12-24（v1.2.0 发布时复查）。以下问题不阻塞当前已验证的 Hook 功能，后续有空再修；修复后请更新本文件状态并同步 `CHANGELOG.md`。

## 1. 主题导航栏图标亮暗未同步
- 位置：`app/src/main/java/com/jiugeyo/hookhub/ui/ThemeManager.kt`
- 现象：`applyTheme()` 只切换 `SYSTEM_UI_FLAG_LIGHT_STATUS_BAR`，未处理 `SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR`，浅色/深色模式下导航栏图标可能对比度不足。
- 建议：API 26+ 同步切换导航栏亮色图标标志，或使用 `WindowInsetsController`。

## 2. HookStateReceiver 状态广播可被伪造
- 位置：`app/src/main/java/com/jiugeyo/hookhub/ui/HookStateReceiver.kt`
- 现象：接收器 `exported=true`，任意应用可发送同名 action 伪造 `OK / FAILED / DISABLED` 状态或写入超长 `detail`。
- 建议：API 34+ 使用 `getSentFromUid()` 校验发送方 UID 对应 `app` 包名，并限制 `detail` 长度。

## 3. 规则安装异常未回传状态
- 位置：`app/src/main/java/com/jiugeyo/hookhub/HookEntry.kt`
- 现象：`rule.install()` 抛异常时只记录 `[...][rule] FAIL`，未调用 `StateReporter`，UI 保持“未运行”而非 `FAILED`。
- 建议：捕获后按规则对应的 feature 上报 `FAILED`（需确认注册表关联方式），或统一补一条规则级失败记录。

## 4. CI 在缺少 dexdump 时静默跳过校验
- 位置：`.github/workflows/build.yml` 的 `Verify xposed-stub not packaged`
- 现象：`DEXDUMP` 为空时循环不执行，仍输出 `OK: xposed-stub classes not packaged`。
- 建议：找不到 `dexdump` 时直接失败退出。

## 5. 仓库内遗留旧构建 APK
- 位置：`HookHub-v1.0.0-ci.apk`
- 现象：该文件被 Git 跟踪，但 `.gitignore` 已忽略 `*.apk`，且版本已过期。
- 建议：从仓库移除（Release 继续通过 Actions artifact/Release 发布）。

## 6. 小米钱包注入脚本源码未纳入仓库
- 位置：`app/src/main/java/com/jiugeyo/hookhub/rules/wallet/WalletRule.kt`
- 现象：`JS_B64` 内嵌脚本注释引用仓库外的 `wallet_hook/payload.js`，后续审阅/修改需先解码 Base64。
- 建议：将 `payload.js` 源码（及构建时生成 Base64 的说明或脚本）纳入仓库并更新注释。

## 7. LSPosed 管理器唤起在寄生管理器上不可用
- 位置：`MainActivity.openLsposedManager()`
- 现象：本机寄生式 LSPosed 管理器无法被普通 App 通过 category/secret code 唤起；当前已用 Toast 提示用户通过通知或拨号 `*#*#5776733#*#*` 手动打开，属已知体验限制。
- 建议：后续可在 UI 中展示更明确的图文指引，或探测 LSPosed 管理器可用入口。
