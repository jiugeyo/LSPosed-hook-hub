package com.jiugeyo.hookhub.ui

import android.app.Activity
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.CheckBox
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.jiugeyo.hookhub.R
import com.jiugeyo.hookhub.core.AdaptedApp
import com.jiugeyo.hookhub.core.AdaptedApps
import com.jiugeyo.hookhub.core.ConfigStore
import com.jiugeyo.hookhub.core.HookRegistry

/**
 * 主界面（参考 HookVip 风格）：
 *  - 顶部：左上角四宫格（进入「关于与设置」副页）+ 居中渐变标题 Hook Hub；
 *  - 卡片列表：按 AdaptedApps 分组；卡片含应用图标、应用名-已安装版本、包名、适配版本、
 *    每个 feature 一行（自定义绿色勾选 CheckBox + 标题/说明/状态 OK|FAILED|DISABLED|未运行）。
 * 开关写入 SharedPreferences("hookhub")，目标进程用 XSharedPreferences 读取，重启目标应用生效。
 */
class MainActivity : Activity() {

    private lateinit var palette: ThemeManager.Palette
    private lateinit var listContainer: LinearLayout
    private lateinit var scrollView: ScrollView
    private val handler = Handler(Looper.getMainLooper())
    private var lastSignature: String? = null
    private var appliedDark = false

    private val refresher = object : Runnable {
        override fun run() {
            if (appliedDark != ThemeManager.isDark(this@MainActivity)) {
                recreate()
                return
            }
            if (computeSignature() != lastSignature) renderList()
            handler.postDelayed(this, 1000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeManager.applyTheme(this)
        appliedDark = ThemeManager.isDark(this)
        super.onCreate(savedInstanceState)
        palette = ThemeManager.palette(this)
        buildUi()
        renderList()
    }

    override fun onResume() {
        super.onResume()
        if (appliedDark != ThemeManager.isDark(this)) {
            recreate()
            return
        }
        handler.post(refresher)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(refresher)
    }

    override fun onDestroy() {
        handler.removeCallbacks(refresher)
        super.onDestroy()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(palette.bg)
        }

        // 顶部栏
        val topBar = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(56)
            )
        }
        val grid = ImageButton(this).apply {
            background = null
            setImageResource(R.drawable.ic_grid)
            imageTintList = ColorStateList.valueOf(palette.text)
            val p = dp(12)
            setPadding(p, p, p, p)
            contentDescription = "关于与设置"
            setOnClickListener {
                startActivity(Intent(this@MainActivity, InfoActivity::class.java))
            }
        }
        topBar.addView(grid, FrameLayout.LayoutParams(
            dp(48), dp(48), Gravity.START or Gravity.CENTER_VERTICAL
        ).apply { leftMargin = dp(8) })

        val title = TextView(this).apply {
            text = "Hook Hub"
            textSize = 26f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
        }
        topBar.addView(title, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.CENTER
        ))
        root.addView(topBar)

        scrollView = ScrollView(this)
        listContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(4), dp(14), dp(20))
        }
        scrollView.addView(listContainer)
        root.addView(scrollView, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT
        ))
        setContentView(root)

        // 标题渐变（绿 -> 紫 -> 蓝）
        title.post {
            val w = title.paint.measureText(title.text.toString())
            title.paint.shader = LinearGradient(
                0f, 0f, w, 0f,
                intArrayOf(0xFF4CD964.toInt(), 0xFF6C63FF.toInt(), 0xFF00C6FF.toInt()),
                null, Shader.TileMode.CLAMP
            )
            title.invalidate()
        }
    }

    private fun computeSignature(): String {
        val prefs = getSharedPreferences(ConfigStore.PREFS_NAME, MODE_PRIVATE)
        val statePrefs = getSharedPreferences(ConfigStore.STATE_PREFS_NAME, MODE_PRIVATE)
        val sb = StringBuilder()
        for (app in AdaptedApps.apps) {
            for (f in HookRegistry.byApp(app.packageName)) {
                val key = ConfigStore.key(app.packageName, f.id)
                sb.append(key).append('=')
                    .append(prefs.getBoolean(key, f.defaultEnabled)).append(',')
                    .append(statePrefs.getString(ConfigStore.stateKey(app.packageName, f.id), ""))
                    .append(';')
            }
        }
        return sb.toString()
    }

    private fun renderList() {
        val prefs = getSharedPreferences(ConfigStore.PREFS_NAME, MODE_PRIVATE)
        val statePrefs = getSharedPreferences(ConfigStore.STATE_PREFS_NAME, MODE_PRIVATE)
        val sy = scrollView.scrollY
        listContainer.removeAllViews()
        for (app in AdaptedApps.apps) {
            listContainer.addView(buildAppCard(app, prefs, statePrefs))
        }
        lastSignature = computeSignature()
        scrollView.post { scrollView.scrollTo(0, sy) }
    }

    private fun buildAppCard(
        app: AdaptedApp,
        prefs: android.content.SharedPreferences,
        statePrefs: android.content.SharedPreferences
    ): LinearLayout {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(palette.card)
            }
            val p = dp(14)
            setPadding(p, p, p, p)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }

        // 头部：图标 + 应用名(已安装版本) + 包名
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val iconView = ImageView(this).apply {
            val d = appIcon(app.packageName)
            if (d != null) {
                setImageDrawable(d)
            } else {
                setImageResource(R.drawable.ic_app_default)
                imageTintList = ColorStateList.valueOf(palette.sub)
            }
        }
        header.addView(iconView, LinearLayout.LayoutParams(dp(48), dp(48)))

        val installedVersion = appVersion(app.packageName)
        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, 0, 0)
        }
        titleCol.addView(TextView(this).apply {
            text = app.displayName + if (installedVersion != null) " - $installedVersion" else ""
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(palette.text)
        })
        titleCol.addView(TextView(this).apply {
            text = app.packageName
            textSize = 12f
            setTextColor(palette.sub)
            setPadding(0, dp(2), 0, 0)
        })
        header.addView(titleCol, LinearLayout.LayoutParams(
            0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
        ))
        card.addView(header)

        card.addView(TextView(this).apply {
            text = "适配版本: ${app.adaptedVersion}"
            textSize = 12f
            setTextColor(palette.sub)
            setPadding(0, dp(6), 0, 0)
        })

        // 每个 feature 一行：绿色勾 CheckBox + 标题 / 说明 / 状态
        for (f in HookRegistry.byApp(app.packageName)) {
            val key = ConfigStore.key(app.packageName, f.id)
            val enabled = prefs.getBoolean(key, f.defaultEnabled)
            val saved = statePrefs.getString(ConfigStore.stateKey(app.packageName, f.id), null)
            val statusText: String
            val statusColor: Int
            when {
                !enabled -> {
                    statusText = "DISABLED"
                    statusColor = palette.sub
                }
                saved == "OK" -> {
                    statusText = "OK"
                    statusColor = palette.ok
                }
                saved == "FAILED" -> {
                    statusText = "FAILED"
                    statusColor = palette.fail
                }
                saved == "DISABLED" -> {
                    statusText = "DISABLED"
                    statusColor = palette.sub
                }
                else -> {
                    statusText = "未运行"
                    statusColor = palette.idle
                }
            }

            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.TOP
                setPadding(0, dp(12), 0, 0)
            }
            val check = CheckBox(this).apply {
                buttonDrawable = getDrawable(R.drawable.checkbox_selector)
                text = ""
                isChecked = enabled
                setPadding(0, 0, 0, 0)
                setOnCheckedChangeListener { _, checked ->
                    prefs.edit().putBoolean(key, checked).apply()
                    renderList()
                }
            }
            row.addView(check, LinearLayout.LayoutParams(dp(40), dp(40)))

            val fcol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(8), 0, 0, 0)
            }
            fcol.addView(TextView(this).apply {
                text = if (f.verified) f.title else "${f.title} (未验证)"
                textSize = 16f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(palette.text)
            })
            fcol.addView(TextView(this).apply {
                text = f.desc
                textSize = 13f
                setTextColor(palette.sub)
                setPadding(0, dp(2), 0, 0)
            })
            fcol.addView(TextView(this).apply {
                text = "状态: $statusText"
                textSize = 12f
                setTextColor(statusColor)
                setPadding(0, dp(2), 0, 0)
            })
            row.addView(fcol, LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
            ))
            card.addView(row)
        }

        return card
    }

    private fun appIcon(pkg: String): Drawable? {
        return try {
            packageManager.getApplicationIcon(pkg)
        } catch (_: Throwable) {
            null
        }
    }

    private fun appVersion(pkg: String): String? {
        return try {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(pkg, 0).versionName
        } catch (_: Throwable) {
            null
        }
    }
}
