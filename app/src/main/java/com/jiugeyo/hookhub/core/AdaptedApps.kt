package com.jiugeyo.hookhub.core

import com.jiugeyo.hookhub.rules.goflyvpn.GoFlyVpnRule
import com.jiugeyo.hookhub.rules.wallet.WalletRule

/**
 * 已适配应用注册表（唯一真相来源）。
 * 规则：
 *  - 新增/删除应用必须同步更新 scope.list、res/values/arrays.xml(xposed_scope) 与 AndroidManifest.xml 的 <queries>；
 *  - 每个应用一个独立规则类，放在 rules/<app>/ 目录下；
 *  - scripts/check_scope.sh 会在 CI 校验四处一致。
 */
object AdaptedApps {

    val apps: List<AdaptedApp> = listOf(
        AdaptedApp("com.ambrose.overwall", "GoFlyVPN", GoFlyVpnRule::class.java, "6.1.0 (94)"),
        AdaptedApp("com.mipay.wallet", "小米钱包", WalletRule::class.java, "6.90.9.5361.2269 (30577609)", processes = listOf("com.mipay.wallet"))
    )

    fun find(packageName: String): AdaptedApp? = apps.firstOrNull { it.packageName == packageName }

    fun displayName(packageName: String): String =
        find(packageName)?.displayName ?: packageName
}
