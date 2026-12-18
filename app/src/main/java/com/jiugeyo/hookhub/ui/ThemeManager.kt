package com.jiugeyo.hookhub.ui

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import android.view.View
import com.jiugeyo.hookhub.R

/**
 * 主题管理：
 *  - 偏好模式：跟随系统（默认）/ 浅色 / 深色，存 SharedPreferences("hookhub_ui")；
 *  - 主题实际颜色也用代码里的 Palette（不依赖 AndroidX/AppCompat）；
 *  - Activity 在 onCreate 调 applyTheme，并在 onResume 检查模式变化后 recreate()。
 */
object ThemeManager {

    const val MODE_SYSTEM = 0
    const val MODE_LIGHT = 1
    const val MODE_DARK = 2

    private const val PREFS = "hookhub_ui"
    private const val KEY_MODE = "theme_mode"

    fun getMode(ctx: Context): Int =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_MODE, MODE_SYSTEM)

    fun setMode(ctx: Context, mode: Int) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(KEY_MODE, mode).apply()
    }

    fun isDark(ctx: Context): Boolean = when (getMode(ctx)) {
        MODE_DARK -> true
        MODE_LIGHT -> false
        else -> (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
    }

    fun applyTheme(activity: Activity) {
        val dark = isDark(activity)
        activity.setTheme(if (dark) R.style.AppThemeDark else R.style.AppThemeLight)
        val window = activity.window
        val bg = if (dark) 0xFF0F0F12.toInt() else 0xFFF2F3F5.toInt()
        window.statusBarColor = bg
        window.navigationBarColor = bg
        var flags = window.decorView.systemUiVisibility
        flags = if (dark) {
            flags and View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR.inv()
        } else {
            flags or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        }
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = flags
    }

    data class Palette(
        val bg: Int,
        val card: Int,
        val text: Int,
        val sub: Int,
        val accent: Int,
        val divider: Int,
        val ok: Int,
        val fail: Int,
        val idle: Int
    )

    fun palette(ctx: Context): Palette {
        return if (isDark(ctx)) {
            Palette(
                bg = 0xFF0F0F12.toInt(),
                card = 0xFF1C1C22.toInt(),
                text = 0xFFFFFFFF.toInt(),
                sub = 0xFF9A9AA0.toInt(),
                accent = 0xFF4CD964.toInt(),
                divider = 0xFF2A2A32.toInt(),
                ok = 0xFF4CD964.toInt(),
                fail = 0xFFFF5A5F.toInt(),
                idle = 0xFFFFB020.toInt()
            )
        } else {
            Palette(
                bg = 0xFFF2F3F5.toInt(),
                card = 0xFFFFFFFF.toInt(),
                text = 0xFF141418.toInt(),
                sub = 0xFF6B6B75.toInt(),
                accent = 0xFF2FB344.toInt(),
                divider = 0xFFE3E4E8.toInt(),
                ok = 0xFF2FB344.toInt(),
                fail = 0xFFE5484D.toInt(),
                idle = 0xFFE08A00.toInt()
            )
        }
    }
}
