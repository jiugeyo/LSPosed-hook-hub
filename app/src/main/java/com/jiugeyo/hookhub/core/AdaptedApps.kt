package com.jiugeyo.hookhub.core

import com.jiugeyo.hookhub.rules.goflyvpn.GoFlyVpnRule

/**
 * 已适配应用注册表（唯一真相来源）。
 * 规则：
 *  - 新增/删除应用必须同步更新 scope.list 与 res/values/arrays.xml(xposed_scope)；
 *  - 每个应用一个独立规则类，放在 rules/<app>/ 目录下；
 *  - scripts/check_scope.sh 会在 CI 校验三处一致。
 */
object AdaptedApps {

    val apps: List<AdaptedApp> = listOf(
        AdaptedApp("com.ambrose.overwall", "GoFlyVPN", GoFlyVpnRule::class.java, "6.1.0 (94)")
    )

    fun find(packageName: String): AdaptedApp? = apps.firstOrNull { it.packageName == packageName }

    fun displayName(packageName: String): String =
        find(packageName)?.displayName ?: packageName
}
