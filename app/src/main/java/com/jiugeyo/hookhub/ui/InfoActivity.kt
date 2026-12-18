package com.jiugeyo.hookhub.ui

import android.app.Activity
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView

import com.jiugeyo.hookhub.R

/**
 * 副页：关于应用 / 更新日志 / 设置（外观模式：跟随系统[默认]、浅色、深色）。
 * 更新日志来自 assets/CHANGELOG.md（构建时由根目录 CHANGELOG.md 自动同步）。
 */
class InfoActivity : Activity() {

    private lateinit var palette: ThemeManager.Palette
    private var appliedDark = false

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeManager.applyTheme(this)
        appliedDark = ThemeManager.isDark(this)
        super.onCreate(savedInstanceState)
        palette = ThemeManager.palette(this)
        buildUi()
    }

    override fun onResume() {
        super.onResume()
        if (appliedDark != ThemeManager.isDark(this)) recreate()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun card(): LinearLayout = LinearLayout(this).apply {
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

    private fun sectionTitle(text: String): TextView = TextView(this).apply {
        this.text = text
        textSize = 14f
        setTextColor(palette.sub)
        setPadding(dp(4), dp(12), 0, dp(6))
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(palette.bg)
        }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(56)
            )
            setPadding(dp(8), 0, 0, 0)
        }
        val back = ImageButton(this).apply {
            background = null
            setImageResource(R.drawable.ic_back)
            imageTintList = ColorStateList.valueOf(palette.text)
            val p = dp(12)
            setPadding(p, p, p, p)
            contentDescription = "返回"
            setOnClickListener { finish() }
        }
        topBar.addView(back, LinearLayout.LayoutParams(dp(48), dp(48)))
        topBar.addView(TextView(this).apply {
            text = "关于与设置"
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(palette.text)
            setPadding(dp(8), 0, 0, 0)
        })
        root.addView(topBar)

        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(4), dp(14), dp(24))
        }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT
        ))
        setContentView(root)

        // ---------- 关于应用 ----------
        content.addView(sectionTitle("关于应用"))
        val about = card()
        val nameRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        nameRow.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_launcher)
        }, LinearLayout.LayoutParams(dp(54), dp(54)))
        val version = try {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(packageName, 0).versionName
        } catch (_: Throwable) {
            "?"
        }
        val nameCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, 0, 0)
        }
        nameCol.addView(TextView(this).apply {
            text = "Hook Hub"
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(palette.text)
        })
        nameCol.addView(TextView(this).apply {
            text = "版本 $version · $packageName"
            textSize = 12f
            setTextColor(palette.sub)
            setPadding(0, dp(2), 0, 0)
        })
        nameRow.addView(nameCol)
        about.addView(nameRow)
        about.addView(TextView(this).apply {
            text = "LSPosed 多应用 Hook 合集：单 APK 多作用域，注册表驱动（AdaptedApps + HookRegistry），按应用分组管理各 Hook 开关与状态。"
            textSize = 13f
            setTextColor(palette.sub)
            setPadding(0, dp(10), 0, 0)
        })
        about.addView(TextView(this).apply {
            text = "GitHub: github.com/jiugeyo/LSPosed-hook-hub"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(palette.accent)
            setPadding(0, dp(8), 0, 0)
            setOnClickListener {
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/jiugeyo/LSPosed-hook-hub")))
                } catch (_: Throwable) {
                }
            }
        })
        content.addView(about)

        // ---------- 更新日志 ----------
        content.addView(sectionTitle("更新日志"))
        val logCard = card()
        logCard.addView(TextView(this).apply {
            text = readAsset("CHANGELOG.md")
            textSize = 13f
            setTextColor(palette.text)
            setLineSpacing(dp(2).toFloat(), 1f)
        })
        content.addView(logCard)

        // ---------- 设置 ----------
        content.addView(sectionTitle("设置"))
        val settings = card()
        settings.addView(TextView(this).apply {
            text = "外观模式"
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(palette.text)
        })
        settings.addView(TextView(this).apply {
            text = "默认跟随系统"
            textSize = 12f
            setTextColor(palette.sub)
            setPadding(0, dp(2), 0, dp(8))
        })

        val rg = RadioGroup(this)
        val modes = listOf(
            ThemeManager.MODE_SYSTEM to "跟随系统（默认）",
            ThemeManager.MODE_LIGHT to "浅色模式",
            ThemeManager.MODE_DARK to "深色模式"
        )
        val currentMode = ThemeManager.getMode(this)
        for ((mode, label) in modes) {
            val rb = RadioButton(this).apply {
                id = View.generateViewId()
                text = label
                textSize = 15f
                setTextColor(palette.text)
                buttonTintList = ColorStateList.valueOf(palette.accent)
            }
            rg.addView(rb)
            if (mode == currentMode) rg.check(rb.id)
            rb.setOnCheckedChangeListener { _, checked ->
                if (checked && ThemeManager.getMode(this@InfoActivity) != mode) {
                    ThemeManager.setMode(this@InfoActivity, mode)
                    recreate()
                }
            }
        }
        settings.addView(rg)
        content.addView(settings)
    }

    private fun readAsset(name: String): String {
        return try {
            assets.open(name).bufferedReader().use { it.readText() }
        } catch (_: Throwable) {
            "（未找到 $name）"
        }
    }
}
