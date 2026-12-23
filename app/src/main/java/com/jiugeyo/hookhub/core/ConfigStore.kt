package com.jiugeyo.hookhub.core

import android.content.Context
import android.net.Uri
import de.robv.android.xposed.XSharedPreferences

/**
 * 配置存取约定：
 *  - 模块 UI 进程：直接写自有 SharedPreferences("hookhub")，经只读 ContentProvider
 *    （[ConfigProvider]，authority: `com.jiugeyo.hookhub.config`）暴露给目标进程；
 *  - 目标进程（hook 端）：优先用 ContentResolver 查询 [ConfigProvider]（应对部分 ROM 的
 *    /data/data 应用隔离导致 XSharedPreferences 读不到模块私有文件）；
 *    Provider 不可用时回退 XSharedPreferences(modulePkg, prefFile)；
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

    /** 目标进程读取某个 feature 的开关 */
    fun isEnabled(appPkg: String, feature: FeatureDef): Boolean {
        queryRemote(ConfigProvider.featureUri(appPkg, feature.id))?.let { return it }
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
        queryRemote(ConfigProvider.appUri(appPkg))?.let { return it }
        return try {
            val xsp = XSharedPreferences(MODULE_PKG, PREFS_NAME)
            xsp.reload()
            xsp.getBoolean(appEnableKey(appPkg), true)
        } catch (_: Throwable) {
            true
        }
    }

    /** 通过模块 App 的只读 ContentProvider 读取实时开关；不可用（无 Context / 未安装等）返回 null。 */
    private fun queryRemote(uri: Uri): Boolean? {
        val ctx = targetContext() ?: return null
        return try {
            ctx.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) == "1" else null
            }
        } catch (_: Throwable) {
            null
        }
    }

    /** 目标进程内获取当前 Application Context（AndroidAppHelper 由 LSPosed 提供）。 */
    private fun targetContext(): Context? {
        return try {
            val cls = Class.forName("android.app.AndroidAppHelper")
            cls.getMethod("currentApplication").invoke(null) as? Context
        } catch (_: Throwable) {
            null
        }
    }
}
