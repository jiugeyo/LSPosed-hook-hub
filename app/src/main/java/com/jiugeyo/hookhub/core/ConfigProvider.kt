package com.jiugeyo.hookhub.core

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri

/**
 * 模块配置只读提供者（authority: com.jiugeyo.hookhub.config）。
 *
 * 背景：部分 ROM / 隔离方案会让目标进程的 /data/data 命名空间看不到模块的私有目录，
 * XSharedPreferences 直接读文件失败后会静默回退到默认值，导致 Hook Hub 的开关不生效。
 * 本 Provider 在模块 App 进程内读自己的 SharedPreferences，向目标进程提供只读开关值；
 * 仅响应 AdaptedApps / HookRegistry 已登记的 (pkg, featureId)，不暴露任意键、不接收写入。
 *
 * URI：
 *  - content://com.jiugeyo.hookhub.config/feature?pkg=<pkg>&id=<featureId>  -> "1" / "0"
 *  - content://com.jiugeyo.hookhub.config/app?pkg=<pkg>                     -> "1" / "0"
 */
class ConfigProvider : ContentProvider() {

    companion object {
        const val AUTHORITY = "com.jiugeyo.hookhub.config"
        const val COLUMN_VALUE = "value"
        private val BASE_URI: Uri = Uri.parse("content://$AUTHORITY")

        fun featureUri(pkg: String, featureId: String): Uri =
            BASE_URI.buildUpon().appendPath("feature")
                .appendQueryParameter("pkg", pkg)
                .appendQueryParameter("id", featureId)
                .build()

        fun appUri(pkg: String): Uri =
            BASE_URI.buildUpon().appendPath("app")
                .appendQueryParameter("pkg", pkg)
                .build()
    }

    override fun onCreate(): Boolean = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? {
        val ctx: Context = context ?: return null
        val pkg = uri.getQueryParameter("pkg") ?: return null
        val prefs = ctx.getSharedPreferences(ConfigStore.PREFS_NAME, Context.MODE_PRIVATE)
        val value: Boolean = when (uri.pathSegments.firstOrNull()) {
            "feature" -> {
                val id = uri.getQueryParameter("id") ?: return null
                val def = HookRegistry.feature(pkg, id) ?: return null
                prefs.getBoolean(ConfigStore.key(pkg, id), def.defaultEnabled)
            }
            "app" -> {
                if (AdaptedApps.find(pkg) == null) return null
                prefs.getBoolean(ConfigStore.appEnableKey(pkg), true)
            }
            else -> return null
        }
        val cursor = MatrixCursor(arrayOf(COLUMN_VALUE))
        cursor.addRow(arrayOf(if (value) "1" else "0"))
        return cursor
    }

    override fun getType(uri: Uri): String = "text/plain"

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?
    ): Int = 0
}
