# Changelog

格式遵循 [Keep a Changelog](https://keepachangelog.com/zh-CN/1.1.0/)，版本号遵循 SemVer。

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
