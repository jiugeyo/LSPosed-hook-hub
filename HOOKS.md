# HOOKS.md — Hook 清单与版本兼容矩阵

> 本文件由人工与 AI 同步维护；新增/修改 Hook、目标应用升级后必须更新。
> 代码侧唯一真相来源：`core/AdaptedApps.kt` 与 `core/HookRegistry.kt`。

## 作用域（与 `scope.list` / `AdaptedApps.kt` / `arrays.xml` / `AndroidManifest.xml` `<queries>` 四处一致）

- `com.ambrose.overwall` — GoFlyVPN
- `com.mipay.wallet` — 小米钱包

## 功能清单

| 应用 | featureId | 名称 | 说明 | 默认 | 已验证 |
|---|---|---|---|---|---|
| GoFlyVPN | `goflyvpn_popup_ad` | 插屏弹窗广告 | 拦截切节点 / 连接成功后的全屏插屏广告，直接执行原回调 | 开 | 是 |
| GoFlyVPN | `goflyvpn_preload_ad` | 插屏预加载拦截 | App 侧 `loadInterstitialAd` + GMA `InterstitialAdPreloader` 预加载器关闭 | 开 | 是 |
| GoFlyVPN | `goflyvpn_native_banner_ad` | 原生/横幅广告 | 节点列表原生广告、底部横幅及 SDK 层加载兜底 | 开 | 是 |
| GoFlyVPN | `goflyvpn_sdk_init` | 广告 SDK 初始化 | 跳过 `MobileAds.initialize` | 开 | 是 |
| 小米钱包 | `wallet_task_free` | 会员任务免跳转 | 玩家视界：看10秒广告与做任务试用（1天/2天/游戏）点击即完成，免跳转/等待/下载 | 开 | 是 |

## 版本兼容矩阵

| 应用 | packageName | versionName | versionCode | 适配日期 | 状态 | 备注 |
|---|---|---|---|---|---|---|
| GoFlyVPN | `com.ambrose.overwall` | 6.1.0 | 94 | 2026-12-18 | 已验证 | 10 个 hook 在真机日志全部 `OK`；旧仓库 goflyvpn-adblock v1.2 迁移 |
| 小米钱包 | `com.mipay.wallet` | 6.90.9.5361.2269 | 30577609 | 2026-12-23 | 已验证 | HookHub 集成构建真机验证：`[HookHub][com.mipay.wallet][wallet_task_free] OK`，看10秒/做任务点击即完成且未跳转；仅主进程生效 |

> 新版本适配时请**追加**新行并保留旧行（旧行备注“旧版”），不要覆盖历史。

## 底层 Hook 明细（GoFlyVPN 6.1.0 / 94）

应用侧类：`com.ambrose.overwall.ad.AdmobViewModel`

| # | 目标方法（参数…） | 所属 feature | 处理 |
|---|---|---|---|
| 1 | `showInterstitialAdIfAllowed(Context, String, Function0)` | `goflyvpn_popup_ad` | 直接执行 `onDone`（第 3 个参数）回调，跳过弹窗 |
| 2 | `showInterstitialAd(Context, Function0)` | `goflyvpn_popup_ad` | 直接执行回调 |
| 3 | `loadInterstitialAd(String)` | `goflyvpn_preload_ad` | 空操作 |
| 4 | `loadNativeAd(String)` | `goflyvpn_native_banner_ad` | 空操作 |
| 5 | `createBannerAdView(Activity, int, String, Function1, Function1)` | `goflyvpn_native_banner_ad` | 返回 `null`（调用方已有 admob 未初始化的 null 分支） |
| 6 | `InterstitialAdPreloader$Companion.isAdAvailable(String)` | `goflyvpn_preload_ad` | 返回 `false` |
| 7 | `InterstitialAdPreloader$Companion.start(String, PreloadConfiguration, PreloadCallback)` | `goflyvpn_preload_ad` | 返回 `false` |
| 8 | `banner.AdView.loadAd(BannerAdRequest, AdLoadCallback)` | `goflyvpn_native_banner_ad` | 空操作 |
| 9 | `nativead.NativeAdLoader$Companion.load(NativeAdRequest, NativeAdLoaderCallback)` | `goflyvpn_native_banner_ad` | 空操作 |
| 10 | `MobileAds$Companion.initialize(Context, InitializationConfig, OnAdapterInitializationCompleteListener)` | `goflyvpn_sdk_init` | 空操作 |

SDK 包前缀：`com.google.android.libraries.ads.mobile.sdk`。

保留未处理：`showRewardedAd` / `loadRewardedAd`（激励视频由用户手动触发，奖励类型字符串会写入 `ServiceStore.rewardedAdType` 并以 `G-App-Reward` 上报服务端换权益，本地伪造可能影响“解锁更多节点/兑换码”）。

## 底层 Hook 明细（小米钱包 6.90.9.5361.2269 / 30577609）

应用侧类：`com.xiaomi.jr.web.WebFragment`、`com.xiaomi.jr.web.WebFragment$c`

| # | 目标方法（参数…） | 所属 feature | 处理 |
|---|---|---|---|
| 1 | `WebFragment.l1(String, View, boolean)` | `wallet_task_free` | after hook：读取 `mWebView`，延迟 250ms~16s 多次 `evaluateJavascript` 注入 Base64 内嵌 JS（脚本幂等） |
| 2 | `WebFragment$c.shouldOverrideUrlLoading(WebView, String)` | `wallet_task_free` | after hook：重定向加载时补注入同一段 JS |

注入 JS（原 `payload.js`，Base64 内嵌于 `WalletRule.kt`）做的事：
- 覆写 `Storage.prototype.getItem/setItem`：对带 `timestamp/browseTime/activityCode` 的任务缓存伪造已满足 10 秒的 `timestamp`，写入后重置 Vue 组件 `visibilitychangeTime` 并调用 `VisibilityManager` 回调触发完成校验；
- 捕获 `.ad-btn-wrap/.shadow-btn` 点击与 `EventBus` 的 `adTaskHandleClick`，对「看10秒」任务直接 `fetchClickTask` + `storeBrowseTaskData`，跳过跳转与提示框；
- 包装 `WebFragment.handleDownloadClick`：点击「去下载/去试用」直接写入任务/业务缓存并触发 `completeTaskV2`（1天/2天/游戏任务，必要时先取 `browsClickUrlId` 并拦截其自动下载跳转）；
- 8 秒窗口内拦截 `MiFiHybrid.invoke(Navigator.startActivity / System.launchApp…)`、`$Mifi.startActivity`、`window.open`，隐藏“即将跳转”遮罩；
- 该进程 `handleLoadPackage` 触发时 `lpparam.classLoader` 可能为 WebView 提供者类加载器，规则内延迟等待 `ActivityThread.mInitialApplication.classLoader` 就绪后再安装 hook。
