package com.jiugeyo.hookhub.core

/**
 * 每个 hook 功能的定义。
 *  - defaultEnabled：该 hook 自己声明的默认开关值；
 *  - verified：是否已在真机验证通过（未验证 hook 的 defaultEnabled 必须为 false）。
 */
data class FeatureDef(
    val appPkg: String,
    val id: String,
    val title: String,
    val desc: String,
    val defaultEnabled: Boolean,
    val verified: Boolean
)

/**
 * Hook 注册表（唯一真相来源）。
 * 新增 hook 必须在此登记，并在 HOOKS.md 与 CHANGELOG.md 中同步。
 */
object HookRegistry {

    const val GOFLYVPN_POPUP_AD = "goflyvpn_popup_ad"
    const val GOFLYVPN_PRELOAD_AD = "goflyvpn_preload_ad"
    const val GOFLYVPN_NATIVE_BANNER_AD = "goflyvpn_native_banner_ad"
    const val GOFLYVPN_SDK_INIT = "goflyvpn_sdk_init"
    const val WALLET_TASK_FREE = "wallet_task_free"

    val features: List<FeatureDef> = listOf(
        FeatureDef(
            appPkg = "com.ambrose.overwall",
            id = GOFLYVPN_POPUP_AD,
            title = "插屏弹窗广告",
            desc = "拦截切换节点 / 连接成功后的全屏插屏广告，保留原回调流程",
            defaultEnabled = true,
            verified = true
        ),
        FeatureDef(
            appPkg = "com.ambrose.overwall",
            id = GOFLYVPN_PRELOAD_AD,
            title = "插屏预加载拦截",
            desc = "阻止插屏广告预加载与预加载器取广告",
            defaultEnabled = true,
            verified = true
        ),
        FeatureDef(
            appPkg = "com.ambrose.overwall",
            id = GOFLYVPN_NATIVE_BANNER_AD,
            title = "原生/横幅广告",
            desc = "禁用节点列表原生广告与底部横幅",
            defaultEnabled = true,
            verified = true
        ),
        FeatureDef(
            appPkg = "com.ambrose.overwall",
            id = GOFLYVPN_SDK_INIT,
            title = "广告 SDK 初始化",
            desc = "跳过 Google Mobile Ads SDK 初始化",
            defaultEnabled = true,
            verified = true
        ),
        FeatureDef(
            appPkg = "com.mipay.wallet",
            id = WALLET_TASK_FREE,
            title = "会员任务免跳转",
            desc = "玩家视界：看10秒广告与做任务试用（1天/2天/游戏）点击即完成，免跳转/等待/下载",
            defaultEnabled = false,
            verified = false
        )
    )

    fun feature(appPkg: String, id: String): FeatureDef? =
        features.firstOrNull { it.appPkg == appPkg && it.id == id }

    fun byApp(appPkg: String): List<FeatureDef> =
        features.filter { it.appPkg == appPkg }
}
