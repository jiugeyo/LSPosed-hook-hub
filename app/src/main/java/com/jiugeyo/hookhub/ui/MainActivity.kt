package com.jiugeyo.hookhub.ui

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import com.jiugeyo.hookhub.R
import com.jiugeyo.hookhub.core.AdaptedApps
import com.jiugeyo.hookhub.core.ConfigStore
import com.jiugeyo.hookhub.core.HookRegistry

/**
 * 简单 XML/View 风格 UI：按应用分组列出 Hook，开关 + 状态（OK / FAILED / DISABLED）。
 * 开关写入模块 SharedPreferences("hookhub")，目标进程通过 XSharedPreferences 读取，重启目标应用后生效。
 * 状态从 SharedPreferences("hookhub_state") 读取（由 HookStateReceiver 写入）；
 * 每秒检查状态签名，只有变化时才重建视图（避免动画导致界面不稳）。
 */
class MainActivity : Activity() {

    private lateinit var container: LinearLayout
    private val handler = Handler(Looper.getMainLooper())
    private var lastSignature: String? = null
    private val refresher = object : Runnable {
        override fun run() {
            val sig = computeSignature()
            if (sig != lastSignature) render()
            handler.postDelayed(this, 1000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = getString(R.string.app_name)

        val scroll = ScrollView(this)
        container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val p = dp(16)
            setPadding(p, p, p, p)
        }
        scroll.addView(container)
        setContentView(scroll)
        render()
    }

    override fun onResume() {
        super.onResume()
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

    private fun computeSignature(): String {
        val prefs = getSharedPreferences(ConfigStore.PREFS_NAME, MODE_PRIVATE)
        val statePrefs = getSharedPreferences(ConfigStore.STATE_PREFS_NAME, MODE_PRIVATE)
        val sb = StringBuilder()
        for (app in AdaptedApps.apps) {
            for (f in HookRegistry.byApp(app.packageName)) {
                val key = ConfigStore.key(app.packageName, f.id)
                sb.append(key).append('=')
                    .append(prefs.getBoolean(key, f.defaultEnabled)).append(',')
                    .append(statePrefs.getString(ConfigStore.stateKey(app.packageName, f.id), "")).append(';')
            }
        }
        return sb.toString()
    }

    private fun render() {
        container.removeAllViews()
        val prefs = getSharedPreferences(ConfigStore.PREFS_NAME, MODE_PRIVATE)
        val statePrefs = getSharedPreferences(ConfigStore.STATE_PREFS_NAME, MODE_PRIVATE)

        container.addView(TextView(this).apply {
            text = getString(R.string.ui_header)
            textSize = 15f
            setPadding(0, 0, 0, dp(12))
        })

        for (app in AdaptedApps.apps) {
            container.addView(TextView(this).apply {
                text = "${app.displayName}  (${app.packageName})"
                textSize = 18f
                setPadding(0, dp(10), 0, dp(4))
            })

            val features = HookRegistry.byApp(app.packageName)
            if (features.isEmpty()) {
                container.addView(TextView(this).apply {
                    text = getString(R.string.ui_no_hooks)
                    textSize = 13f
                    setPadding(dp(8), 0, 0, 0)
                })
                continue
            }

            for (f in features) {
                val key = ConfigStore.key(app.packageName, f.id)
                val enabled = prefs.getBoolean(key, f.defaultEnabled)
                val saved = statePrefs.getString(ConfigStore.stateKey(app.packageName, f.id), null)
                val status = when {
                    !enabled -> "DISABLED"
                    saved == "OK" -> "OK"
                    saved == "FAILED" -> "FAILED"
                    saved == "DISABLED" -> "DISABLED"
                    else -> getString(R.string.ui_state_pending)
                }

                val block = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(4), dp(8), dp(4), dp(8))
                }

                val titleRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                val sw = Switch(this).apply {
                    isChecked = enabled
                    setOnCheckedChangeListener { _, checked ->
                        prefs.edit().putBoolean(key, checked).apply()
                        render()
                    }
                }
                titleRow.addView(sw)
                titleRow.addView(TextView(this).apply {
                    text = if (f.verified) f.title else "${f.title} (未验证)"
                    textSize = 16f
                    setPadding(dp(8), 0, 0, 0)
                })
                block.addView(titleRow)

                block.addView(TextView(this).apply {
                    text = f.desc
                    textSize = 12f
                    setPadding(dp(48), 0, 0, 0)
                })

                block.addView(TextView(this).apply {
                    text = "状态: $status"
                    textSize = 12f
                    setPadding(dp(48), 0, 0, 0)
                })

                container.addView(block)
            }
        }

        container.addView(TextView(this).apply {
            text = getString(R.string.ui_footer)
            textSize = 12f
            setPadding(0, dp(16), 0, 0)
        })

        lastSignature = computeSignature()
    }
}
