package com.jiugeyo.hookhub.core

import de.robv.android.xposed.XSharedPreferences

/**
 * 配置存取约定：
 *  - 模块 UI 进程：直接写自有 SharedPreferences("hookhub")。LSPosed 会把模块 prefs 镜像到
 *    /data/misc/apexdata/<uuid>/prefs/<modulePkg>/ 下的 hookhub.xml（镜像文件），XSharedPreferences 实际读取该镜像文件；
 *    镜像默认 0660 属主为模块 uid，目标进程读不到会静默回退默认值。
 *    因此模块 UI 必须调用 [ensurePrefsReadable]（makeWorldReadable）把镜像文件设为 world-readable。
 *  - 目标进程（hook 端）：通过 LSPosed 的 XSharedPreferences(modulePkg, prefFile) 读取；
 *  - feature key：`<packageName>:<featureId>`，未写入时回退到 FeatureDef.defaultEnabled；
 *  - 应用级总开关 key：`enabled:<packageName>`，默认 true（关闭后 FeatureGuard 跳过该应用全部 hook）。
 */
object ConfigStore {

    const val MODULE_PKG = "com.jiugeyo.hookhub"
    const val PREFS_NAME = "hookhub"
    const val STATE_PREFS_NAME = "hookhub_state"
    const val APP_ENABLE_PREFIX = "enabled:"

    fun key(appPkg: String, featureId: String): String = "$appPkg:$featureId"
    fun appEnableKey(appPkg: String): String = APP_ENABLE_PREFIX + appPkg

    fun stateKey(appPkg: String, featureId: String): String = key(appPkg, featureId)
    fun detailKey(appPkg: String, featureId: String): String = key(appPkg, featureId) + "#detail"
    fun timeKey(appPkg: String, featureId: String): String = key(appPkg, featureId) + "#time"

    /**
     * 让模块 prefs 镜像文件对目标进程可读（模块 App 进程调用；在 UI 前台/写入开关后调用）。
     * 部分 ROM 对 /data/data 做了应用隔离，XSharedPreferences 读不到模块私有目录下的原文件，
     * 读取的是 LSPosed 的镜像文件；镜像默认 0660，需 chmod 为 world-readable 才能被目标进程读取。
     */
    fun ensurePrefsReadable() {
        try {
            XSharedPreferences(MODULE_PKG, PREFS_NAME).makeWorldReadable()
        } catch (_: Throwable) {
        }
    }

    /** 目标进程读取某个 feature 的开关 */
    fun isEnabled(appPkg: String, feature: FeatureDef): Boolean {
        return try {
            val xsp = XSharedPreferences(MODULE_PKG, PREFS_NAME)
            xsp.reload()
            xsp.getBoolean(key(appPkg, feature.id), feature.defaultEnabled)
        } catch (_: Throwable) {
            feature.defaultEnabled
        }
    }

    /** 目标进程读取应用级总开关（默认开启） */
    fun isAppEnabled(appPkg: String): Boolean {
        return try {
            val xsp = XSharedPreferences(MODULE_PKG, PREFS_NAME)
            xsp.reload()
            xsp.getBoolean(appEnableKey(appPkg), true)
        } catch (_: Throwable) {
            true
        }
    }
}
