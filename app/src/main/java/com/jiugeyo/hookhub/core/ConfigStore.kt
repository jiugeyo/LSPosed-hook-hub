package com.jiugeyo.hookhub.core

import de.robv.android.xposed.XSharedPreferences

/**
 * 配置存取约定：
 *  - 模块 UI 进程：直接读写自有的 SharedPreferences("hookhub")；
 *  - 目标进程（hook 端）：通过 LSPosed 的 XSharedPreferences(modulePkg, prefFile) 只读；
 *  - key 规则：`<packageName>:<featureId>`；未写入时回退到 FeatureDef.defaultEnabled。
 */
object ConfigStore {

    const val MODULE_PKG = "com.jiugeyo.hookhub"
    const val PREFS_NAME = "hookhub"
    const val STATE_PREFS_NAME = "hookhub_state"

    fun key(appPkg: String, featureId: String): String = "$appPkg:$featureId"

    fun stateKey(appPkg: String, featureId: String): String = key(appPkg, featureId)
    fun detailKey(appPkg: String, featureId: String): String = key(appPkg, featureId) + "#detail"
    fun timeKey(appPkg: String, featureId: String): String = key(appPkg, featureId) + "#time"

    /** 目标进程读取 hook 开关 */
    fun isEnabled(appPkg: String, feature: FeatureDef): Boolean {
        return try {
            val xsp = XSharedPreferences(MODULE_PKG, PREFS_NAME)
            xsp.reload()
            xsp.getBoolean(key(appPkg, feature.id), feature.defaultEnabled)
        } catch (_: Throwable) {
            feature.defaultEnabled
        }
    }
}
