# Hook Hub（LSPosed 多应用 Hook 合集）

一个 LSPosed 模块 APK 集成多个应用的功能 Hook：**单 APK + 多作用域**，按 `packageName` 路由到独立的应用规则类，模块内提供 UI 管理各 Hook 的开关与运行状态。

- 模块包名：`com.jiugeyo.hookhub`
- 应用显示名：**Hook Hub**
- 入口类：`com.jiugeyo.hookhub.HookEntry`（`assets/xposed_init`）
- LSPosed API：传统 `de.robv.android.xposed`（已适配 LSPosed 2.2.2）
- 版本：1.2.0（versionCode 3），minSdk 24，targetSdk / compileSdk 34
- 许可证：MIT

> 面向后续 AI 开发者：动手改代码前**先读 [`AGENTS.md`](AGENTS.md)**；Hook 清单与版本兼容矩阵见 [`HOOKS.md`](HOOKS.md)；已知问题与后续改进计划见 [`KNOWN_ISSUES.md`](KNOWN_ISSUES.md)。

## 当前支持的 Hook

| 应用 | 包名 | Hook 功能 | 默认 | 状态 |
|---|---|---|---|---|
| GoFlyVPN | `com.ambrose.overwall` | 插屏弹窗广告拦截 / 插屏预加载拦截 / 原生与横幅广告 / 广告 SDK 初始化 | 开 | 已验证（6.1.0 / versionCode 94） |
| 小米钱包 | `com.mipay.wallet` | 玩家视界会员任务（看10秒广告 / 做任务试用）免跳转、免等待、点击即完成 | 开 | 已验证（6.90.9.5361.2269 / versionCode 30577609） |

详细明细见 [`HOOKS.md`](HOOKS.md)。

## UI

- **主界面**：顶部左侧四宫格图标（进入副页）+ 居中渐变标题 `Hook Hub`；下方按应用分组展示卡片：应用图标、应用名 - 已安装版本、包名、适配版本；卡片**默认折叠**，折叠态显示摘要（已启用 n/total · 状态），卡片头部从左到右为「折叠箭头 → 图标 → 名称/包名 → 右侧应用 Hook 总开关」。点击头部展开后显示每个 Hook 一行（绿色勾选开关 + 标题/说明/运行状态 `OK / FAILED / DISABLED / 未运行`）。右侧总开关写入 `hookhub` 的 `enabled:<pkg>`（默认开，关闭后模块跳过该应用全部 hook）；开启时若尚未检测到该应用的作用域回传，会提示并通过 LSPosed 入口打开管理器设置作用域（LSPosed 未开放第三方修改作用域的 API）。
- **副页「关于与设置」**（`InfoActivity`）：
  - 关于应用：图标、版本、包名、GitHub 仓库链接；
  - 更新日志：读取 `assets/CHANGELOG.md`（构建时由根目录 `CHANGELOG.md` 通过 Gradle `syncChangelogAssets` 自动同步）；
  - 设置 → 外观模式：**跟随系统（默认）/ 浅色模式 / 深色模式**，写入 `SharedPreferences("hookhub_ui")`，立即生效并随系统深浅色联动。
- 技术栈：Kotlin + 传统 XML/View（`android.widget.*`），无 Compose、无 AndroidX；主题配色由 `ui/ThemeManager.kt` 的 `Palette` 提供（深/浅两套），Activity 在 `onCreate` 调 `ThemeManager.applyTheme()`。

## 架构一览

```
app/src/main/java/com/jiugeyo/hookhub/
├── HookEntry.kt                # 唯一入口：按注册表路由，不写死任何 App
├── core/
│   ├── AdaptedApps.kt          # 已适配应用注册表（唯一真相来源）
│   ├── HookRegistry.kt         # Hook 功能注册表（唯一真相来源，含默认值与 verified）
│   ├── AppRule.kt              # 应用规则接口
│   ├── FeatureGuard.kt         # 功能级失败隔离（OK / FAIL / DISABLED 上报）
│   ├── ConfigStore.kt          # 配置存取（uiPrefs + XSharedPreferences）与 key 约定
│   ├── StateReporter.kt        # 目标进程 -> 模块 App 的状态回传（广播）
│   ├── HookUtil.kt / Callbacks.kt / HookLog.kt / HookContext.kt
├── rules/goflyvpn/GoFlyVpnRule.kt   # 每个应用一个独立规则类
├── rules/wallet/WalletRule.kt       # 小米钱包玩家视界会员任务规则
└── ui/
    ├── MainActivity.kt         # 主界面（HookVip 风格卡片列表）
    ├── InfoActivity.kt         # 副页：关于应用 / 更新日志 / 设置
    ├── ThemeManager.kt         # 外观模式（跟随系统/浅色/深色）与配色
    └── HookStateReceiver.kt    # 接收目标进程状态广播
xposed-stub/                    # 编译期 stub（compileOnly，禁止打包进 APK）
scope.list / scripts/check_scope.sh  # 作用域清单与四处一致性校验（含 AndroidManifest <queries>）
```

- **配置**：模块 UI 通过 `ConfigStore.uiPrefs`（`MODE_WORLD_READABLE`）读写 SharedPreferences(`hookhub`)，LSPosed（`xposedminversion=93`）会将其重定向到镜像目录并放行权限；目标进程用 `XSharedPreferences("com.jiugeyo.hookhub", "hookhub")` 读取。feature 开关 key 为 `<packageName>:<featureId>`（未设置时使用 `FeatureDef.defaultEnabled`）；应用级总开关 key 为 `enabled:<packageName>`（默认 true）。
- **状态**：目标进程安装完 hook 后向模块广播 `OK / FAILED / DISABLED`，`HookStateReceiver` 写入 `hookhub_state` 供 UI 显示。
- **默认值**：已验证 hook 默认开；新增未验证 hook 必须默认关并在 `HookRegistry` 中标记 `verified=false`。

## 安装与使用

1. 从 GitHub Release / Actions artifact 下载 APK 并安装（需 LSPosed 已激活）。
2. 打开 **Hook Hub**，在卡片中确认各 Hook 开关；首次使用默认值即可。
3. LSPosed 管理器 → 模块 → 启用 **Hook Hub** → 作用域勾选已适配应用（`xposedscope` 已预填，可参考 `scope.list`）。
4. 强制停止目标应用后重新打开；在 Hook Hub 中查看状态应为 `OK`（`FAILED` 会在 `logcat` 有 `[HookHub][包名][feature] FAIL` 日志）。

## 构建

### GitHub Actions（推荐）

push 到 `main` 自动构建并上传 artifact；推送 `v*` tag 自动创建 Release。

签名策略：1) 优先使用 GitHub Secrets 中的私密 release keystore；2) 未配置时使用仓库内公开、非机密的统一 CI 签名 `signing/hookhub-ci.p12`（alias `hookhub` / 密码 `hookhub-ci-key-2026`，保证所有默认构建同一签名，更新可直接覆盖安装）；3) debug 签名兜底。

| Secret | 说明 |
|---|---|
| `RELEASE_KEYSTORE_BASE64` | release keystore 文件的 base64（PKCS12/JKS，建议 `.p12`） |
| `RELEASE_KEYSTORE_PASSWORD` | keystore 密码 |
| `RELEASE_KEY_ALIAS` | key alias |
| `RELEASE_KEY_PASSWORD` | key 密码 |

### 本地

```bash
gradle :app:assembleRelease
# 需要 release 签名时设置环境变量：
# RELEASE_KEYSTORE_PATH / RELEASE_KEYSTORE_PASSWORD / RELEASE_KEY_ALIAS / RELEASE_KEY_PASSWORD
```

## 新增 Hook / 新增应用

规范步骤见 [`AGENTS.md`](AGENTS.md) 的“新增 App 的标准步骤”和“新增 Hook 的标准步骤”。核心要求：

1. 在 `AdaptedApps.kt`（新增应用）和 `HookRegistry.kt`（新增功能）登记；
2. 新增应用时同步 `scope.list`、`res/values/arrays.xml` 与 `AndroidManifest.xml` 的 `<queries>`（CI `scripts/check_scope.sh` 强校验四处一致）；
3. 规则类放在 `rules/<app>/`，只在独立规则类中写具体类名/方法名；
4. 用 `FeatureGuard.run(ctx, featureId) { ... }` 安装，保证单项失败不影响其它功能；
5. 更新 `HOOKS.md`、`CHANGELOG.md`（必要时 `SECURITY.md`）。

## 迁移说明

本仓库的 GoFlyVPN 去广告逻辑迁移自已归档的 `jiugeyo/goflyvpn-adblock` v1.2（10 个已验证 hook），旧仓库仅保留归档，不再维护。

## License

[MIT](LICENSE)
