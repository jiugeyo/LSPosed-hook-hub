package com.jiugeyo.hookhub.rules.goflyvpn

import android.app.Activity
import android.content.Context
import com.jiugeyo.hookhub.core.AdBlockCallback
import com.jiugeyo.hookhub.core.AppRule
import com.jiugeyo.hookhub.core.FeatureGuard
import com.jiugeyo.hookhub.core.HookContext
import com.jiugeyo.hookhub.core.HookRegistry
import com.jiugeyo.hookhub.core.HookUtil

/**
 * GoFlyVPN (com.ambrose.overwall) 6.1.0 / versionCode 94 去广告规则。
 * 由旧仓库 goflyvpn-adblock v1.2 已验证逻辑迁移而来（10 个 hook）。
 */
class GoFlyVpnRule : AppRule {

    private companion object {
        const val AD_VM = "com.ambrose.overwall.ad.AdmobViewModel"
        const val SDK = "com.google.android.libraries.ads.mobile.sdk."
    }

    override fun install(ctx: HookContext) {
        val cl = ctx.classLoader
        val f0 = HookUtil.classFor("kotlin.jvm.functions.Function0", cl)
        val f1 = HookUtil.classFor("kotlin.jvm.functions.Function1", cl)

        // 1) 插屏弹窗广告：直接执行原回调，保留切节点 / 连接成功后的流程
        FeatureGuard.run(ctx, HookRegistry.GOFLYVPN_POPUP_AD) {
            val failures = ArrayList<String>()
            HookUtil.tryBind(ctx, AD_VM, "showInterstitialAdIfAllowed",
                Context::class.java, String::class.java, f0, AdBlockCallback(0))
                ?.let { failures.add("showInterstitialAdIfAllowed=$it") }
            HookUtil.tryBind(ctx, AD_VM, "showInterstitialAd",
                Context::class.java, f0, AdBlockCallback(1))
                ?.let { failures.add("showInterstitialAd=$it") }
            FeatureGuard.ensureNoFailures(failures)
        }

        // 2) 插屏预加载拦截：App 侧预加载 + GMA Preloader
        FeatureGuard.run(ctx, HookRegistry.GOFLYVPN_PRELOAD_AD) {
            val failures = ArrayList<String>()
            val preloader = SDK + "interstitial.InterstitialAdPreloader\$Companion"
            val preloadConfig = HookUtil.classFor(SDK + "common.PreloadConfiguration", cl)
            val preloadCallback = HookUtil.classFor(SDK + "common.PreloadCallback", cl)
            HookUtil.tryBind(ctx, AD_VM, "loadInterstitialAd",
                String::class.java, AdBlockCallback(2))
                ?.let { failures.add("loadInterstitialAd=$it") }
            HookUtil.tryBind(ctx, preloader, "isAdAvailable",
                String::class.java, AdBlockCallback(3))
                ?.let { failures.add("isAdAvailable=$it") }
            HookUtil.tryBind(ctx, preloader, "start",
                String::class.java, preloadConfig, preloadCallback, AdBlockCallback(3))
                ?.let { failures.add("start=$it") }
            FeatureGuard.ensureNoFailures(failures)
        }

        // 3) 原生 / 横幅广告：App 侧加载 + SDK 层加载兜底
        FeatureGuard.run(ctx, HookRegistry.GOFLYVPN_NATIVE_BANNER_AD) {
            val failures = ArrayList<String>()
            val bannerAdView = SDK + "banner.AdView"
            val bannerReq = HookUtil.classFor(SDK + "banner.BannerAdRequest", cl)
            val adLoadCallback = HookUtil.classFor(SDK + "common.AdLoadCallback", cl)
            val nativeLoader = SDK + "nativead.NativeAdLoader\$Companion"
            val nativeReq = HookUtil.classFor(SDK + "nativead.NativeAdRequest", cl)
            val nativeCallback = HookUtil.classFor(SDK + "nativead.NativeAdLoaderCallback", cl)

            HookUtil.tryBind(ctx, AD_VM, "loadNativeAd",
                String::class.java, AdBlockCallback(2))
                ?.let { failures.add("loadNativeAd=$it") }
            HookUtil.tryBind(ctx, AD_VM, "createBannerAdView",
                Activity::class.java, Int::class.javaPrimitiveType, String::class.java,
                f1, f1, AdBlockCallback(2))
                ?.let { failures.add("createBannerAdView=$it") }
            HookUtil.tryBind(ctx, bannerAdView, "loadAd",
                bannerReq, adLoadCallback, AdBlockCallback(2))
                ?.let { failures.add("AdView.loadAd=$it") }
            HookUtil.tryBind(ctx, nativeLoader, "load",
                nativeReq, nativeCallback, AdBlockCallback(2))
                ?.let { failures.add("NativeAdLoader.load=$it") }
            FeatureGuard.ensureNoFailures(failures)
        }

        // 4) 广告 SDK 初始化拦截
        FeatureGuard.run(ctx, HookRegistry.GOFLYVPN_SDK_INIT) {
            val failures = ArrayList<String>()
            val mobileAds = SDK + "MobileAds\$Companion"
            val initConfig = HookUtil.classFor(SDK + "initialization.InitializationConfig", cl)
            val initListener = HookUtil.classFor(
                SDK + "initialization.OnAdapterInitializationCompleteListener", cl
            )
            HookUtil.tryBind(ctx, mobileAds, "initialize",
                Context::class.java, initConfig, initListener, AdBlockCallback(2))
                ?.let { failures.add("MobileAds.initialize=$it") }
            FeatureGuard.ensureNoFailures(failures)
        }
    }
}
