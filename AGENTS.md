# AGENTS.md — AI/自动化开发规范（Hook Hub）

本文件面向后续接手本仓库的 AI 与开发者，**任何代码修改前必须先阅读并遵守本文件**。
目标：多人/AI 持续往同一个 LSPosed 模块里追加不同应用的 Hook 时，保持结构一致、可回滚、可验证、不互相破坏。

---

## 0. 硬性约束（不可违反）

1. **单 APK 多目标**：所有 Hook 打进同一个模块 APK（`com.jiugeyo.hookhub`），作用域为多个目标包；不得拆成多个 APK。
2. **入口不含具体 App**：`HookEntry.kt` 只按注册表路由，**禁止**在入口里出现具体应用包名、类名、方法名。
3. **注册表唯一真相来源**：`core/AdaptedApps.kt`（应用）与 `core/HookRegistry.kt`（功能）是唯一真相来源；**禁止**用 JSON/配置文件替代或另建第二份注册表。
4. **应用隔离**：每个目标应用一个规则类，位于 `rules/<app_slug>/<App>Rule.kt`；规则类之间不得互相引用。
5. **失败隔离**：所有 Hook 安装必须包在 `FeatureGuard.run(ctx, featureId) { ... }` 中；单个 hook 失败只影响该 feature，不得让进程崩溃或影响其它 feature。
6. **默认值规则**：`FeatureDef.defaultEnabled` 由每个 hook 自己声明；**已验证**的 hook 默认 `true`，**新增未验证**的 hook 必须 `defaultEnabled=false` + `verified=false`，验证通过后再改。
7. **API 基线**：传统 `de.robv.android.xposed` API，目标环境 **LSPosed 2.2.2**；只通过 `xposed-stub`（`compileOnly`）编译。
8. **禁止打包 stub**：`xposed-stub` 仅 `compileOnly`，任何情况下不得让它进入 APK（CI 有 dexdump 校验步骤）。
9. **禁止入库密钥**：keystore、私钥、密码、GitHub token、签名配置等一律不入库（`.gitignore` 已覆盖常见格式）；唯一例外是仓库专用、公开、非机密的 CI 统一签名 `signing/hookhub-ci.p12`（见 §8 与 SECURITY.md）。
10. **UI 技术栈**：Kotlin + 传统 XML/View（`android.widget.*`）；**不使用 Compose、不使用 AndroidX**（`android.useAndroidX=false`）。
11. **提交规范**：Conventional Commits（`feat:` / `fix:` / `docs:` / `chore:` / `ci:` / `refactor:`），中文描述为主。
12. **单次修改边界**：一次提交/PR 只做一件事（新增/修改一个应用的规则，或一个 Hook 功能，或一个框架修复）；禁止顺手重构无关代码。

---

## 1. API 基线与已知兼容点（LSPosed 2.2.2）

- 入口：`assets/xposed_init` = `com.jiugeyo.hookhub.HookEntry`；实现 `de.robv.android.xposed.IXposedHookLoadPackage`。
- **`XposedHelpers.findAndHookMethod(...)` 在 LSPosed 2.2.2 的返回类型是 `XC_MethodHook$Unhook`，不是旧版 `Set<Unhook>`**。
  方法描述符包含返回类型，若按旧版写 `Ljava/util/Set;` 会在运行时抛
  `NoSuchMethodError: No static method findAndHookMethod(...)Ljava/util/Set;`，导致全部 hook 静默失效。
  因此 `xposed-stub` 中 `findAndHookMethod` 返回 `XC_MethodHook.Unhook`，Kotlin 端直接调用、忽略返回值即可。
- **XSharedPreferences**：LSPosed 支持 `XSharedPreferences(String modulePackageName, String prefFileName)` 构造；目标进程用 `XSharedPreferences("com.jiugeyo.hookhub", "hookhub")` 读取模块 UI 写入的开关。
- **配置读取（重要）**：
  - manifest 必须保留 `xposedminversion=93`（>92）。LSPosed 据此在模块 App 进程 hook `ContextImpl.checkMode` 放行 `MODE_WORLD_READABLE`，并把 `ContextImpl.getPreferencesDir` 重定向到镜像目录 `/data/misc/apexdata/<uuid>/prefs/com.jiugeyo.hookhub/`。
  - 模块 UI 对 `hookhub` 的所有读写必须走 `ConfigStore.uiPrefs(context)`（内部使用 `PREFS_MODE = 1`，即 `MODE_WORLD_READABLE`）。这样 `hookhub.xml` 写入镜像目录且权限为 0664，目标进程的 `XSharedPreferences` 才能按 DAC 读到；若用 `MODE_PRIVATE`，文件为 0660，目标进程读不到会静默回退默认值。
  - 禁止在模块 App 进程直接构造 `XSharedPreferences`：该进程不加载 xposed API 类，会抛 `NoClassDefFoundError`（旧方案 `ensurePrefsReadable()` / `makeWorldReadable()` 已废弃）。
- **AndroidAppHelper**：LSPosed 2.2.2 中位于 `android.app.AndroidAppHelper`（不是 `de.robv.android.xposed.AndroidAppHelper`）；本仓库通过反射 `Class.forName("android.app.AndroidAppHelper").getMethod("currentApplication")` 使用（`core/StateReporter.kt`）。
- **状态回传**：目标进程通过显式包名广播（`Intent.setPackage("com.jiugeyo.hookhub")` + `FLAG_INCLUDE_STOPPED_PACKAGES`）发给模块的 `HookStateReceiver`（manifest 中 `exported=true`，只接受 `HookRegistry` 中已登记的 `(app, feature)` 与 `OK/FAILED/DISABLED`）。
- **不要双 API 抽象层**：不引入 `libxposed` 新 API，也不包装两套接口。

---

## 2. 目录与职责

```
app/src/main/java/com/jiugeyo/hookhub/
├── HookEntry.kt                 # 唯一入口，按 AdaptedApps 路由
├── core/
│   ├── AdaptedApps.kt           # 应用注册表（SSOT，条目写成 AdaptedApp("包名", ...) 单行格式）
│   ├── HookRegistry.kt          # 功能注册表（SSOT）
│   ├── AdaptedApp.kt / AppRule.kt / HookContext.kt
│   ├── FeatureGuard.kt          # 开关判定 + 失败隔离 + 状态上报
│   ├── ConfigStore.kt           # main/功能 key 约定、uiPrefs(MODE_WORLD_READABLE)、XSharedPreferences 读取
│   ├── StateReporter.kt         # 状态广播（含 Instrumentation 延迟补发）
│   ├── HookUtil.kt              # classFor / tryBind（单项失败不抛）
│   ├── Callbacks.kt             # 通用回调（AdBlockCallback：mode 0/1/2/3）
│   └── HookLog.kt               # 统一日志
├── rules/<app>/<App>Rule.kt     # 每个目标应用一个规则类
└── ui/
    ├── MainActivity.kt          # 主界面（HookVip 风格卡片列表）
    ├── InfoActivity.kt          # 副页：关于应用 / 更新日志 / 设置
    ├── ThemeManager.kt          # 外观模式（跟随系统/浅色/深色）与深/浅配色
    └── HookStateReceiver.kt     # 接收目标进程状态广播

app/src/main/res/
├── drawable/ic_grid.xml / ic_back.xml / ic_chevron.xml / ic_check_on.xml / ic_check_off.xml
├── drawable/checkbox_selector.xml / ic_app_default.xml / ic_launcher.xml
└── values/{strings,arrays,styles}.xml

xposed-stub/                     # 编译期 stub（compileOnly）
scope.list                       # 作用域清单
scripts/check_scope.sh           # 作用域四处一致性校验（CI 必跑）
```

---

## 3. 单一真相来源与同步规则

- **应用**：`AdaptedApps.apps`，条目必须保持单行 `AdaptedApp("包名", "显示名", <App>Rule::class.java, "适配版本")`（`scripts/check_scope.sh` 依赖该格式）；`processes` 可选，null/空匹配该应用所有进程，否则仅匹配列出的进程名。
- **功能**：`HookRegistry.features`（`FeatureDef(appPkg, id, title, desc, defaultEnabled, verified)`）；`id` 命名 `<app_slug>_<feature>`，全仓库唯一。
- **scope 同步规则（强制）**：新增/删除目标应用必须同时改四处且完全一致：
  1. `scope.list`
  2. `core/AdaptedApps.kt` 中 `AdaptedApp("包名", ...)` 列表
  3. `app/src/main/res/values/arrays.xml` 的 `xposed_scope`
  4. `app/src/main/AndroidManifest.xml` 的 `<queries><package android:name="包名"/>`（用于读取目标应用图标/版本；缺了 UI 只显示默认图标与不带版本的名字）
  CI 的 `scripts/check_scope.sh` 会对比四处并失败；本地请先跑 `bash scripts/check_scope.sh`。
- 文档同步：`HOOKS.md`（清单+兼容矩阵）、`CHANGELOG.md`（每次发版）、`SECURITY.md`（安全模型变更时）。

---

## 4. 新增 App 的标准步骤

1. 用 `search_apps` / `aapt2 dump badging` / `dex_editor` 确认目标包名、版本、入口进程；
2. 打开目标 dex，**核对类名、方法名、参数类型、返回类型**（记录到 `HOOKS.md` 的兼容矩阵）；
3. 新建 `rules/<slug>/<App>Rule.kt`，实现 `AppRule.install(ctx)`；**只在该文件写具体类名/方法名**；
4. 在 `AdaptedApps.kt` 追加单行 `AdaptedApp("包名", "显示名", <App>Rule::class.java, "适配版本")`（必要时指定 `processes`）；
5. 在 `HookRegistry.kt` 追加该应用的 `FeatureDef`，**新功能的 `defaultEnabled=false`、`verified=false`**；
6. 同步 `scope.list`、`res/values/arrays.xml` 与 `AndroidManifest.xml` 的 `<queries><package .../>`；
7. 更新 `HOOKS.md`（应用、功能表、兼容矩阵）与 `CHANGELOG.md`；
8. 本地 `bash scripts/check_scope.sh` → 推 CI 构建 → 真机验证后把 `verified=true` 并（如已稳定）改 `defaultEnabled=true`，再次更新文档。

## 5. 新增 Hook 的标准步骤

1. 在 `HookRegistry.kt` 添加 `FeatureDef`（`defaultEnabled=false`，`verified=false`），`id` 按 `<app_slug>_<feature>` 命名；
2. 在对应 `<App>Rule.kt` 的 `install(ctx)` 中新增一段：
   ```kotlin
   FeatureGuard.run(ctx, HookRegistry.<YOUR_ID>) {
       val failures = ArrayList<String>()
       HookUtil.tryBind(ctx, "目标类全名", "方法名", 参数类型1, 参数类型2, ..., AdBlockCallback(2))
           ?.let { failures.add("方法名=$it") }
       FeatureGuard.ensureNoFailures(failures)
   }
   ```
3. 回调语义优先复用 `AdBlockCallback(mode)`：`0`=调用 args[2] 回调、`1`=调用 args[1] 回调、`2`=返回 null、`3`=返回 false；特殊语义在 `rules/<app>` 下新建独立回调类（放规则包内，勿污染 core）。
4. 目标参数类型可从 `ctx.classLoader` 用 `HookUtil.classFor("全名", cl)` 获取（Kotlin 类、SDK 类）；框架类可直接用 `Context::class.java` 等。
5. 更新 `HOOKS.md`（功能表 + 底层 hook 明细）与 `CHANGELOG.md`；构建后在真机用 `logcat -d | grep '\[HookHub\]'` 验证该 feature 输出 `OK`，再改 `verified=true`。

---

## 6. FeatureGuard、状态与日志规范

- **FeatureGuard**：先读应用级总开关（`ConfigStore.isAppEnabled`，key `enabled:<pkg>`，默认 true）→ 关闭则全部 feature 记 `DISABLED`；再读 feature 开关（`ConfigStore.isEnabled`）→ 关闭则记 `DISABLED`；执行 block；成功记 `OK`；异常记 `FAIL` 并 `StateReporter` 上报 `FAILED`。
- **日志格式（统一）**：`[HookHub][<packageName>][<featureId>] <OK|FAIL|DISABLED> ...`
  - 例：`[HookHub][com.ambrose.overwall][goflyvpn_popup_ad] OK`
  - 禁止在规则代码里直接 `Log.x` 或自定义其它前缀。
- **状态**：`OK / FAILED / DISABLED`；模块 UI 在从未收到上报时显示“未运行”。
- **开关 key**：feature 级 `<packageName>:<featureId>`、应用级 `enabled:<packageName>`（UI 右侧总开关，默认 true），均存于模块 `SharedPreferences("hookhub")`；状态存于 `SharedPreferences("hookhub_state")`（key 同 feature 级，另有 `#detail` / `#time`）。
- **改开关后必须重启目标应用**（XSharedPreferences 在目标进程启动时读取；切勿试图在目标进程写模块 prefs）。

---

## 7. 版本兼容矩阵规则

- 每个适配应用必须在 `HOOKS.md` 的兼容矩阵中记录：`packageName / versionName / versionCode / 适配日期 / 状态`；`AdaptedApp.adaptedVersion` 与矩阵保持一致。
- 目标应用升级后：先对比新旧 dex 的类名/方法签名，再决定是否需要适配；在矩阵新增一行，旧版本行保留（标注“旧版”）。
- 签名不匹配（方法不存在）时，`FeatureGuard` 应上报 `FAILED`，不得静默吞掉也不得让目标进程崩溃。

---

## 8. 构建、CI 与发布

- 本地：`gradle :app:assembleRelease`（无 release 环境变量时优先使用公开 CI 签名 `signing/hookhub-ci.p12`；该文件缺失时才回退 debug 签名）。
- CI：`.github/workflows/build.yml`
  1. `scripts/check_scope.sh`
  2. Gradle 构建（Gradle 8.7 / AGP 8.5.2 / Kotlin 2.0.21 / JDK 17 / compileSdk 34）
  3. dexdump 校验 `xposed-stub` 未被打包
  4. 上传 artifact；推送 `v*` tag 自动发 Release
- **签名策略（优先级）**：1) CI Secrets / 本地环境变量提供的私密 keystore（`RELEASE_KEYSTORE_BASE64` + `RELEASE_KEYSTORE_PASSWORD` + `RELEASE_KEY_ALIAS` + `RELEASE_KEY_PASSWORD`，本地为 `RELEASE_KEYSTORE_PATH` 等）；2) 仓库内公开、非机密的统一 CI 签名 `signing/hookhub-ci.p12`（alias `hookhub`，密码 `hookhub-ci-key-2026`，SHA-256 `69FAD118A7647D52E3B26EA113B44E8E0DF0555BB9B04A88A2DE26C6C8C47995`，保证所有默认 CI 构建同一签名、更新可直接覆盖安装）；3) debug 签名兜底。**任何真实/私人密钥、密码、token 禁止入库、禁止写进日志或文档（唯一例外为上述公开 CI keystore）**。
- 版本号：发版同时改 `app/build.gradle.kts` 的 `versionName`/`versionCode`、`CHANGELOG.md`、并打 `vX.Y.Z` tag。

---

## 9. AI 单次修改边界与回滚方案

- **单次边界**：一次只允许修改“一个应用规则 / 一个 feature / 一个框架问题 + 对应文档”。不要在一次改动里混合多应用。
- **改动前**：确认当前 `main` 可构建（必要时本地/CI 先跑一次）；重要改动前打 `backup/<desc>-<date>` tag 或记录 commit SHA。
- **改动后**：必须更新 `HOOKS.md` / `CHANGELOG.md`；CI 必须绿；真机日志输出 `OK` 才可把 `verified` 置 true。
- **回滚**：
  - 代码回滚：`git revert <commit>` 或回退到上一个 tag；不要 rebase 已发布历史。
  - 功能回滚（不发版）：在 `HookRegistry` 中把 `defaultEnabled` 改回 `false`（已验证问题则同时 `verified=false`）。
  - 发布回滚：删除/标记 Release 为 pre-release，并在 `CHANGELOG.md` 记录回滚原因。

---

## 10. 禁止事项（Security / 合规）

- 禁止把 `xposed-stub` 打包进 APK；禁止修改 `xposed-stub` 使其与 LSPosed 2.2.2 真实签名不一致（改 stub 前必须重新核对 `framework.dex`）。
- 禁止 hook 系统进程（`android`、`com.android.systemui` 等）或未登记在 `AdaptedApps` 的包；模块仅作用于 `scope.list` 中的应用。
- 禁止修改目标应用 APK/资源（本模块是运行时 Hook，不重打包目标）。
- 禁止在模块中引入网络请求、上传用户数据、收集隐私；模块本身不申请任何危险权限。
- `HookStateReceiver` 为 `exported=true`：只能接受 `HookRegistry` 已登记的 `(app, feature)` 和 `OK/FAILED/DISABLED`，不得扩展为接收任意指令；新增字段需在 `SECURITY.md` 说明。
- 禁止在代码/日志/提交/文档中出现 token、keystore 密码、真实用户数据。
- 禁止用未经真机验证的 hook 默认开启。

---

## 11. UI / 主题规范（v1.1.0 起）

- **主界面**（`ui/MainActivity.kt`）：参考 HookVip 风格。顶部栏：左侧四宫格 `ImageButton`（`res/drawable/ic_grid.xml`，点击进入 `InfoActivity`）+ 居中标题 `Hook Hub`（`LinearGradient` 渐变：绿→紫→蓝）；下方 `ScrollView` 按 `AdaptedApps.apps` 顺序渲染应用卡片。
- **应用卡片**：`GradientDrawable` 圆角背景（`palette.card`）。头部（可点击折叠/展开，点击写 `hookhub_ui` 的 `expanded:<pkg>` 后 `renderList()`）从左到右：**折叠箭头**（`ic_chevron`，展开时 `rotation = 180f`）→ 应用图标（`getApplicationIcon`，失败回退 `ic_app_default`）→ `显示名 - 已安装版本` + 包名（weight=1）→ **右侧该应用 Hook 总开关 `Switch`**（`isChecked` 读 `hookhub` 的 `enabled:<pkg>`，默认 true；切换时写入该 key 并 `renderList()`；开启且尚未收到该应用任何 hook 回传时提示并调用 `openLsposedManager()`；关闭后目标进程 `FeatureGuard` 直接跳过该应用全部 feature 并上报 DISABLED）。`openLsposedManager()` 首选 `Intent(ACTION_MAIN) + category org.lsposed.manager.LAUNCH_MANAGER`，兜底秘钥码广播 `android_secret_code://5776733` 与显式组件；LSPosed 未向第三方开放修改作用域的 API，作用域仍需用户在 LSPosed 管理器中勾选（实测秘钥码广播仅 shell/root 生效，普通 App 只能以 Toast 提示用户手动打开 LSPosed 管理器）。卡片固定显示 `适配版本: <adaptedVersion>`；**折叠态（默认）**显示摘要行「已启用 n/total · 状态: OK/FAILED/DISABLED/未运行 · 点击卡片展开」；**展开态**显示每个 feature 一行（`CheckBox` + `checkbox_selector` 绿色勾 + 标题 + 说明 + 状态；应用总开关关闭时 CheckBox `isEnabled=false`）。列表底部固定提示“右侧开关 = 该应用 Hook 总开关（需同时在 LSPosed 作用域中勾选该应用）；功能开关在展开后修改。”。
- **副页**（`ui/InfoActivity.kt`）固定三块：`关于应用`（图标/版本/包名/GitHub 链接）、`更新日志`（读 `assets/CHANGELOG.md`）、`设置`（外观模式 `RadioGroup`：跟随系统[默认]/浅色/深色）。
- **主题**：统一走 `ui/ThemeManager.kt`：
  - 偏好存在 `SharedPreferences("hookhub_ui")` 的 `theme_mode`（0=跟随系统，1=浅色，2=深色，默认 0）；
  - 颜色不写死：所有新 View 使用 `ThemeManager.palette(ctx)` 的字段（bg/card/text/sub/accent/divider/ok/fail/idle）；
  - Activity 在 `onCreate` 调 `ThemeManager.applyTheme(this)` 且在 `onResume` 检查 `ThemeManager.isDark` 变化后 `recreate()`；
  - 新的 Activity/弹窗也必须遵循以上三点，禁止直接用 `Color.parseColor` 写死深色/浅色。
- **更新日志资产**：根目录 `CHANGELOG.md` 是唯一来源；`app/build.gradle.kts` 的 `syncChangelogAssets`（`preBuild` 依赖）会把根目录 `CHANGELOG.md` 复制到 `build/generated/assets/CHANGELOG.md`。**禁止**在 `app/src/main/assets/` 下提交 `CHANGELOG.md`。
- **新增资源**：图标用 vector XML 放 `res/drawable/`；文案尽量放 `res/values/strings.xml`（现有 UI 中以中文硬编码的短文案可接受，但状态/通用字符串优先复用 `strings.xml`）。
- **不要引入 AndroidX / Compose / 第三方 UI 库**；保持纯 `android.widget.*` + 平台 API。

---

## 12. 验收清单（每次提交前）

- [ ] `bash scripts/check_scope.sh` 通过
- [ ] `gradle :app:assembleRelease` / CI 构建成功
- [ ] CI 的 `xposed-stub not packaged` 检查通过
- [ ] 新 hook 已登记 `HookRegistry`，未验证则 `defaultEnabled=false` + `verified=false`
- [ ] 日志前缀符合 `[HookHub][pkg][feature] OK/FAIL/...`
- [ ] 新 UI 使用 `ThemeManager.palette`，深浅色/跟随系统都正常（副页三块齐全）
- [ ] `HOOKS.md`（功能表 + 兼容矩阵）、`CHANGELOG.md` 已更新（根目录，不要手改 assets）
- [ ] 真机验证：`logcat -d | grep '\[HookHub\]'` 显示 `OK`，目标应用功能正常
- [ ] 无密钥/隐私数据入库

---

## 13. 常见坑（务必看）

1. **LSPosed 2.2.2 `findAndHookMethod` 返回 `Unhook`**（见 §1）；不要改回 `Set`。
2. **XSharedPreferences 读取延迟**：目标进程启动时读取；UI 改开关后必须**强制停止目标应用再重开**。
3. **Android 14+ 广播**：`Intent.setPackage(...)` 显式广播 + `FLAG_INCLUDE_STOPPED_PACKAGES`，否则模块 App 未启动时收不到状态。
4. **Android 15+/17 前台服务 app-op**：部分应用（如 GoFlyVPN）在 Android 15+ 上需要
   `cmd appops set <pkg> FOREGROUND_SERVICE_SPECIAL_USE allow` 才能正常启动，本模块不处理此项。
5. **Kotlin 引用 stub 不等于打包 stub**：类型引用会出现在 dex 字符串里，CI 用 dexdump 检查的是“是否有 stub 类定义”。
6. **目标应用的方法被混淆/改名**：`FeatureGuard` 会报 `FAILED` 并在日志写清哪个方法失败；按 `HOOKS.md` 兼容矩阵流程重新核对即可。
7. **`AdaptedApps.kt` 条目格式**：必须保持单行 `AdaptedApp("包名", ...)`，否则 `scripts/check_scope.sh` 无法匹配（会把 scope 判为不同步）。
8. **千万不要在 `app/src/main/assets/` 放 `CHANGELOG.md`**：会与构建生成的版本冲突；只改根目录 `CHANGELOG.md`。
9. **主题切换**：所有新 Activity 都要 `ThemeManager.applyTheme(this)` + `onResume` 重建检查，否则深浅色切换后旧页面不刷新。
10. **模块 UI 的配置 prefs 必须用 `ConfigStore.uiPrefs(context)`**：不要改成 `MODE_PRIVATE`（目标进程读不到），也不要在模块 App 进程调用 `XSharedPreferences`（类不存在）。
