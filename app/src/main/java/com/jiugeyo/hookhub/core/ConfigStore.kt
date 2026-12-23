package com.jiugeyo.hookhub.core

import android.content.Context
import android.content.SharedPreferences
import de.robv.android.xposed.XSharedPreferences

/**
 * 配置存取约定：
 *  - 模块 UI 进程：必须用 [PREFS_MODE]（即 Context.MODE_WORLD_READABLE）打开 `SharedPreferences("hookhub")`。
 *    本项目 manifest 声明了 `xposedminversion=93`，LSPosed 会在模块 App 进程：
 *      1) hook `ContextImpl.checkMode`，放行 MODE_WORLD_READABLE（高版本 Android 默认会抛 SecurityException）；
 *      2) 把 `ContextImpl.getPreferencesDir` 重定向到 LSPosed 镜像目录
 *         `/data/misc/apexdata/<uuid>/prefs/<modulePkg>/`。
 *    因此 UI 写入的 `hookhub.xml` 落在镜像目录且权限为 world-readable（实测 0664），目标进程可直接读取。
 *    注意：不要在模块 UI 进程调用 XSharedPreferences —— 该进程不加载 xposed API 类（会 NoClassDefFoundError）。
 *  - 目标进程（hook 端）：通过 LSPosed 的 XSharedPreferences(modulePkg, prefFile) 读取上述镜像文件；
 *  - feature key：`<packageName>:<featureId>`，未写入时回退到 FeatureDef.defaultEnabled；
 *  - 应用级总开关 key：`enabled:<packageName>`，默认 true（关闭后 FeatureGuard 跳过该应用全部 hook）。
 */
object ConfigStore {

    const val MODULE_PKG = "com.jiugeyo.hookhub"
    const val PREFS_NAME = "hookhub"
    const val STATE_PREFS_NAME = "hookhub_state"
    const val APP_ENABLE_PREFIX = "enabled:"

    /** Context.MODE_WORLD_READABLE = 1；由 LSPosed 的 checkMode hook 放行。 */
    const val PREFS_MODE = 1

    fun key(appPkg: String, featureId: String): String = "$appPkg:$featureId"
    fun appEnableKey(appPkg: String): String = APP_ENABLE_PREFIX + appPkg

    fun stateKey(appPkg: String, featureId: String): String = key(appPkg, featureId)
    fun detailKey(appPkg: String, featureId: String): String = key(appPkg, featureId) + "#detail"
    fun timeKey(appPkg: String, featureId: String): String = key(appPkg, featureId) + "#time"

    /**
     * 模块 UI 进程读取/写入配置专用的 SharedPreferences。
     * LSPosed 未注入（如模块尚未启用）时退化为私有模式，保证 UI 仍可打开；此时开关无法传给目标进程。
     */
    fun uiPrefs(context: Context): SharedPreferences {
        return try {
            context.getSharedPreferences(PREFS_NAME, PREFS_MODE)
        } catch (_: SecurityException) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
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
