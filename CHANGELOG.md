# Changelog

格式遵循 [Keep a Changelog](https://keepachangelog.com/zh-CN/1.1.0/)，版本号遵循 SemVer。

## [Unreleased]

## [1.2.0] - 2026-12-24

### Fixed
- 修复部分 ROM（`/data/data` 应用隔离）下目标进程读不到模块开关、Hook Hub 开关不生效的问题：根因是模块 UI 用 `MODE_PRIVATE` 写入 LSPosed 镜像目录 `/data/misc/apexdata/<uuid>/prefs/com.jiugeyo.hookhub/hookhub.xml`，文件权限 0660 导致目标进程按 DAC 读不到而静默回退默认值；现改用 `ConfigStore.uiPrefs()`（`MODE_WORLD_READABLE`）写入，LSPosed 的 `checkMode` hook 会放行权限，镜像文件变为 0664，并移除在模块 App 进程调用 `XSharedPreferences` 的无效 `ensurePrefsReadable()`。
- `HookUtil.currentApplication()` 增加 ActivityThread 反射回退（`sCurrentActivityThread` / `mInitialApplication`），`StateReporter` 改用之，修复延迟安装的规则（如小米钱包）状态一直显示“未运行”的问题。

### Added
- 新增小米钱包（`com.mipay.wallet` 6.90.9.5361.2269 / 30577609）适配：`wallet_task_free`「会员任务免跳转」——玩家视界看10秒广告任务与做任务试用（1天/2天/游戏，含下载应用连续2天试用）点击直接判定完成，免跳转、免等待、免下载；作用域同步 `scope.list` / `AdaptedApps` / `arrays.xml` / `AndroidManifest` `<queries>`，更新 `HOOKS.md` 兼容矩阵与底层 hook 明细。已真机验证并默认开启，规则仅对 `com.mipay.wallet` 主进程生效（`AdaptedApp.processes`）。

## [1.1.0] - 2026-12-19

### Changed
- 重做模块 UI（参考 HookVip 风格）：顶部左侧四宫格入口 + 居中渐变标题 Hook Hub；卡片列表展示应用图标、应用名-已安装版本、包名、适配版本、各 Hook 独立绿色勾选开关与状态（OK / FAILED / DISABLED / 未运行）。
- 主界面应用卡片支持折叠/展开：默认折叠，点击卡片头部切换，折叠态显示摘要（已启用 n/total · 汇总状态），展开后才显示各 Hook 独立开关与状态；折叠状态存 SharedPreferences("hookhub_ui") 的 expanded:<pkg>。应用总开关关闭时 feature 勾选框禁用并显示 DISABLED。
- 新增 `<queries>` 包可见性声明（`com.ambrose.overwall`），主界面卡片可显示目标应用图标与已安装版本；`scripts/check_scope.sh` 校验范围扩展为四处一致（scope.list / AdaptedApps / arrays.xml / manifest queries）。
- 新增依赖库版本显示与「适配版本」字段（`AdaptedApp.adaptedVersion`）。

### Added
- 「关于与设置」副页（`InfoActivity`）：关于应用（版本、包名、GitHub 链接）、更新日志（`assets/CHANGELOG.md`，构建时由根目录 `CHANGELOG.md` 同步）、设置。
- 外观模式设置：跟随系统（默认）/ 浅色模式 / 深色模式；`ThemeManager` 管理主题与配色，Activity 在模式变化时自动重建。
- 启动图标 `res/drawable/ic_launcher.xml` 与默认应用图标 `ic_app_default.xml`。

- 统一构建签名：新增仓库专用公开 CI keystore `signing/hookhub-ci.p12`（非机密），CI 默认使用它签名（Secrets 中的私密 keystore 优先级最高），所有构建同一签名、更新可直接覆盖安装。
- 主界面卡片头部顺序调整：左侧折叠箭头 → 应用图标 → 名称/包名 → 右侧「应用 Hook 总开关」（写入 `hookhub` 的 `enabled:<pkg>`，默认开；开启时若尚未检测到作用域回传会提示并通过 LSPosed 入口 category org.lsposed.manager.LAUNCH_MANAGER 打开管理器）；`FeatureGuard` 会遵守该总开关。

## [1.0.0] - 2026-12-19

### Added
- 多应用 Hook 框架：`HookEntry` 按 `AdaptedApps` + `HookRegistry` 注册表路由，入口不含具体 App。
- 功能级失败隔离 `FeatureGuard`：开关判定、异常隔离、状态上报（`OK / FAILED / DISABLED`）。
- 模块 UI（XML/View，无 Compose）：按应用分组列出 Hook、独立开关与运行状态。
- 配置存取：模块 `SharedPreferences("hookhub")` + 目标进程 `XSharedPreferences("com.jiugeyo.hookhub", "hookhub")`；状态存于 `hookhub_state`，由 `HookStateReceiver` 接收目标进程广播。
- `xposed-stub` 编译期 stub，对齐 LSPosed 2.2.2（`findAndHookMethod` 返回 `XC_MethodHook$Unhook`）。
- `scope.list` + `scripts/check_scope.sh`：作用域三处一致性校验（CI 强制）。
- CI：GitHub Actions 构建、artifact 上传、tag 自动 Release；固定 release keystore（Secrets）+ debug 签名回退；dexdump 校验 stub 不打包。
- 文档：`README.md`、`AGENTS.md`、`HOOKS.md`、`SECURITY.md`、`CHANGELOG.md`。

### Migrated
- 从旧仓库 `jiugeyo/goflyvpn-adblock` v1.2 迁入已验证的 GoFlyVPN（`com.ambrose.overwall` 6.1.0 / 94）去广告逻辑，拆分为 4 个 feature、10 个底层 hook（插屏弹窗、插屏预加载、原生/横幅、SDK 初始化）。
