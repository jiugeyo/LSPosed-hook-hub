# Hook Hub（LSPosed 多应用 Hook 合集）

一个 LSPosed 模块 APK 集成多个应用的功能 Hook：**单 APK + 多作用域**，按 `packageName` 路由到独立的应用规则类，模块内提供简单 UI 管理各 Hook 的开关与运行状态。

- 模块包名：`com.jiugeyo.hookhub`
- 应用显示名：**Hook Hub**
- 入口类：`com.jiugeyo.hookhub.HookEntry`（`assets/xposed_init`）
- LSPosed API：传统 `de.robv.android.xposed`（已适配 LSPosed 2.2.2）
- 版本：1.0.0（versionCode 1），minSdk 24，targetSdk / compileSdk 34
- 许可证：MIT

> 面向后续 AI 开发者：动手改代码前**先读 [`AGENTS.md`](AGENTS.md)**；Hook 清单与版本兼容矩阵见 [`HOOKS.md`](HOOKS.md)。

## 当前支持的 Hook

| 应用 | 包名 | Hook 功能 | 默认 | 状态 |
|---|---|---|---|---|
| GoFlyVPN | `com.ambrose.overwall` | 插屏弹窗广告拦截 / 插屏预加载拦截 / 原生与横幅广告 / 广告 SDK 初始化 | 开 | 已验证（6.1.0 / versionCode 94） |

详细明细见 [`HOOKS.md`](HOOKS.md)。

## 架构一览

```
app/src/main/java/com/jiugeyo/hookhub/
├── HookEntry.kt                # 唯一入口：按注册表路由，不写死任何 App
├── core/
│   ├── AdaptedApps.kt          # 已适配应用注册表（唯一真相来源）
│   ├── HookRegistry.kt         # Hook 功能注册表（唯一真相来源，含默认值与 verified）
│   ├── AppRule.kt              # 应用规则接口
│   ├── FeatureGuard.kt         # 功能级失败隔离（OK / FAIL / DISABLED 上报）
│   ├── ConfigStore.kt          # 开关读取（XSharedPreferences）与 key 约定
│   ├── StateReporter.kt        # 目标进程 -> 模块 App 的状态回传（广播）
│   ├── HookUtil.kt / Callbacks.kt / HookLog.kt / HookContext.kt
├── rules/goflyvpn/GoFlyVpnRule.kt   # 每个应用一个独立规则类
└── ui/                         # 传统 XML/View 风格 UI（无 Compose）
    ├── MainActivity.kt
    └── HookStateReceiver.kt
xposed-stub/                    # 编译期 stub（compileOnly，禁止打包进 APK）
scope.list / scripts/check_scope.sh  # 作用域清单与三处一致性校验
```

- **配置**：模块 UI 写 SharedPreferences(`hookhub`)；目标进程用 LSPosed 的 `XSharedPreferences("com.jiugeyo.hookhub", "hookhub")` 读取。key 为 `<packageName>:<featureId>`，未设置时使用 `FeatureDef.defaultEnabled`。
- **状态**：目标进程安装完 hook 后向模块广播 `OK / FAILED / DISABLED`，`HookStateReceiver` 写入 `hookhub_state` 供 UI 显示（未运行前显示“未运行”）。
- **默认值**：已验证 hook 默认开；新增未验证 hook 必须默认关并在 `HookRegistry` 中标记 `verified=false`。

## 安装与使用

1. 从 GitHub Release / Actions artifact 下载 APK 并安装（需 LSPosed 已激活）。
2. 打开 **Hook Hub**，在列表中确认各 Hook 开关；首次使用默认值即可。
3. LSPosed 管理器 → 模块 → 启用 **Hook Hub** → 作用域勾选已适配应用（`xposedscope` 已预填，可参考 `scope.list`）。
4. 强制停止目标应用后重新打开；在 Hook Hub 中查看状态应为 `OK`（`FAILED` 会在 `logcat` 有 `[HookHub][包名][feature] FAIL` 日志）。

## 构建

### GitHub Actions（推荐）

push 到 `main` 自动构建并上传 artifact；推送 `v*` tag 自动创建 Release。

签名策略：优先使用仓库 Secrets 中的固定 release keystore（支持覆盖升级）；未配置时自动回退 debug 签名。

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
2. 新增应用时同步 `scope.list` 与 `res/values/arrays.xml`（CI `scripts/check_scope.sh` 强校验）；
3. 规则类放在 `rules/<app>/`，只在独立规则类中写具体类名/方法名；
4. 用 `FeatureGuard.run(ctx, featureId) { ... }` 安装，保证单项失败不影响其它功能；
5. 更新 `HOOKS.md`、`CHANGELOG.md`（必要时 `SECURITY.md`）。

## 迁移说明

本仓库的 GoFlyVPN 去广告逻辑迁移自已归档的 `jiugeyo/goflyvpn-adblock` v1.2（10 个已验证 hook），旧仓库仅保留归档，不再维护。

## License

[MIT](LICENSE)
