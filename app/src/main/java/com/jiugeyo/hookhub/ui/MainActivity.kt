package com.jiugeyo.hookhub.ui

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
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
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import com.jiugeyo.hookhub.R
import com.jiugeyo.hookhub.core.AdaptedApp
import com.jiugeyo.hookhub.core.AdaptedApps
import com.jiugeyo.hookhub.core.ConfigStore
import com.jiugeyo.hookhub.core.HookRegistry

/**
 * 主界面（参考 HookVip 风格）：
 *  - 顶部：左上角四宫格（进入「关于与设置」副页）+ 居中渐变标题 Hook Hub；
 *  - 卡片列表：按 AdaptedApps 分组；卡片头部顺序：左侧折叠箭头 → 应用图标 → 应用名-已安装版本 + 包名 → 右侧 LSPosed 作用域开关；
 *  - 点击卡片头部可折叠/展开该应用的功能列表；折叠时显示摘要（Hook 数 / 已启用数 / 状态）；
 *  - 右侧开关为该应用 Hook 总开关（存 hookhub 的 enabled:<pkg>，默认开，目标进程 FeatureGuard 读取）；
 *    开启时若尚未收到该应用的作用域回传（推断 LSPosed 作用域未生效），提示并打开 LSPosed 管理器；
 *    LSPosed 不开放第三方修改作用域的 API，关闭开关可让模块直接跳过该应用全部 hook；
 *  - 展开后每个 feature 一行（自定义绿色勾选 CheckBox + 标题/说明/状态 OK|FAILED|DISABLED|未运行）；
 *  - 折叠状态存 SharedPreferences("hookhub_ui") 的 "expanded:<pkg>"（默认折叠）。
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
            ConfigStore.ensurePrefsReadable()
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
        ConfigStore.ensurePrefsReadable()
        buildUi()
        renderList()
    }

    override fun onResume() {
        super.onResume()
        if (appliedDark != ThemeManager.isDark(this)) {
            recreate()
            return
        }
        if (computeSignature() != lastSignature) renderList()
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

    private fun uiPrefs(): SharedPreferences = getSharedPreferences("hookhub_ui", MODE_PRIVATE)

    private fun isExpanded(pkg: String): Boolean =
        uiPrefs().getBoolean("expanded:$pkg", false)

    /** 作用域是否已生效：以是否收到过该应用的任一 hook 状态回传推断 */
    private fun isScopeSelected(pkg: String, statePrefs: SharedPreferences): Boolean {
        for (f in HookRegistry.byApp(pkg)) {
            val s = statePrefs.getString(ConfigStore.stateKey(pkg, f.id), null)
            if (s == "OK" || s == "FAILED" || s == "DISABLED") return true
        }
        return false
    }

    private fun openLsposedManager() {
        // LSPosed Manager 为寄生应用，入口 1：Intent(MAIN) + category org.lsposed.manager.LAUNCH_MANAGER
        //（LSPosed 系统侧 hook 会接管该 category 并启动管理器）
        try {
            val i = Intent(Intent.ACTION_MAIN)
                .addCategory("org.lsposed.manager.LAUNCH_MANAGER")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(i)
            return
        } catch (_: Throwable) {
        }
        // 入口 2：与 LSPosed action.sh 相同的秘钥码广播
        try {
            val secret = Intent(
                "android.telephony.action.SECRET_CODE",
                Uri.parse("android_secret_code://5776733")
            ).setPackage("android")
            sendBroadcast(secret)
            return
        } catch (_: Throwable) {
        }
        // 兜底：尝试显式组件（部分 LSPosed 版本）
        val candidates = listOf(
            ComponentName("com.android.shell", "org.lsposed.manager.ui.activity.MainActivity"),
            ComponentName("org.lsposed.manager", "org.lsposed.manager.ui.activity.MainActivity")
        )
        for (c in candidates) {
            try {
                startActivity(Intent().setComponent(c).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return
            } catch (_: Throwable) {
            }
        }
        Toast.makeText(this, "未找到 LSPosed 管理器", Toast.LENGTH_SHORT).show()
    }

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
            val appEnabled = prefs.getBoolean(ConfigStore.appEnableKey(app.packageName), true)
            sb.append(app.packageName).append(":expanded=")
                .append(isExpanded(app.packageName)).append(",appEnabled=")
                .append(appEnabled).append(",scope=")
                .append(isScopeSelected(app.packageName, statePrefs)).append(';')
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
        listContainer.addView(TextView(this).apply {
            text = "右侧开关 = 该应用 Hook 总开关（需同时在 LSPosed 作用域中勾选该应用）；功能开关在展开后修改。"
            textSize = 12f
            setTextColor(palette.sub)
            setPadding(dp(4), dp(8), dp(4), 0)
        })
        lastSignature = computeSignature()
        scrollView.post { scrollView.scrollTo(0, sy) }
    }

    private fun buildAppCard(
        app: AdaptedApp,
        prefs: SharedPreferences,
        statePrefs: SharedPreferences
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

        val expanded = isExpanded(app.packageName)
        val scopeActive = isScopeSelected(app.packageName, statePrefs)
        val appEnabled = prefs.getBoolean(ConfigStore.appEnableKey(app.packageName), true)

        // 头部（可点击折叠/展开）：左侧箭头 → 图标 → 名称/包名 → 右侧 LSPosed 作用域开关
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isClickable = true
            setOnClickListener {
                uiPrefs().edit().putBoolean("expanded:${app.packageName}", !expanded).apply()
                renderList()
            }
        }

        // 折叠/展开箭头（最左）
        header.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_chevron)
            imageTintList = ColorStateList.valueOf(palette.sub)
            rotation = if (expanded) 180f else 0f
            val p = dp(3)
            setPadding(p, p, p, p)
        }, LinearLayout.LayoutParams(dp(28), dp(28)))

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
            setPadding(dp(10), 0, dp(8), 0)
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

        // 右侧：该应用 Hook 总开关（需同时在 LSPosed 作用域中勾选该应用）
        val scopeSwitch = Switch(this).apply {
            isChecked = appEnabled
            contentDescription = "启用该应用 Hook"
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean(ConfigStore.appEnableKey(app.packageName), checked).apply()
                if (checked && !scopeActive) {
                    Toast.makeText(
                        this@MainActivity,
                        "已启用。请确认已在 LSPosed 作用域勾选「${app.displayName}」并重启目标应用（LSPosed 管理器可通过 LSPosed 通知或拨号 *#*#5776733#*#* 打开）",
                        Toast.LENGTH_LONG
                    ).show()
                    openLsposedManager()
                }
                renderList()
            }
        }
        header.addView(scopeSwitch)

        card.addView(header)

        val features = HookRegistry.byApp(app.packageName)

        card.addView(TextView(this).apply {
            text = "适配版本: ${app.adaptedVersion}"
            textSize = 12f
            setTextColor(palette.sub)
            setPadding(0, dp(6), 0, 0)
        })

        if (!expanded) {
            // 折叠态摘要：Hook 数 / 已启用数 / 汇总状态
            var enabledCount = 0
            var anyEnabled = false
            var anyFail = false
            var allOk = true
            for (f in features) {
                val enabled = appEnabled && prefs.getBoolean(ConfigStore.key(app.packageName, f.id), f.defaultEnabled)
                if (enabled) {
                    enabledCount++
                    anyEnabled = true
                    val saved = statePrefs.getString(ConfigStore.stateKey(app.packageName, f.id), null)
                    if (saved == "FAILED") anyFail = true
                    if (saved != "OK") allOk = false
                }
            }
            val status = when {
                !anyEnabled -> "DISABLED"
                anyFail -> "FAILED"
                allOk -> "OK"
                else -> "未运行"
            }
            val statusColor = when (status) {
                "OK" -> palette.ok
                "FAILED" -> palette.fail
                "DISABLED" -> palette.sub
                else -> palette.idle
            }
            card.addView(TextView(this).apply {
                text = "已启用 $enabledCount/${features.size} · 状态: $status · 点击卡片展开"
                textSize = 12f
                setTextColor(statusColor)
                setPadding(0, dp(4), 0, 0)
            })
            return card
        }

        // 展开态：每个 feature 一行
        for (f in features) {
            val key = ConfigStore.key(app.packageName, f.id)
            val enabled = appEnabled && prefs.getBoolean(key, f.defaultEnabled)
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
                isEnabled = appEnabled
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
