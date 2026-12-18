package com.jiugeyo.hookhub.core

import android.app.Application
import android.content.Intent
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedHelpers
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Hook 结果回传：
 * 目标进程在安装完成后通过广播把 OK/FAILED/DISABLED 发给模块 App（包名固定 com.jiugeyo.hookhub），
 * 模块 App 侧的 HookStateReceiver 收到后写入 SharedPreferences("hookhub_state") 供 UI 显示。
 * 若安装时 Application 尚不可用，则挂一次 Instrumentation.callApplicationOnCreate 后补发。
 */
object StateReporter {

    const val ACTION_HOOK_STATE = "com.jiugeyo.hookhub.ACTION_HOOK_STATE"
    private const val MODULE_PKG = "com.jiugeyo.hookhub"

    private data class Report(
        val app: String,
        val feature: String,
        val state: String,
        val detail: String
    )

    private val pending = ArrayList<Report>()
    private val hookInstalled = AtomicBoolean(false)

    fun report(ctx: HookContext, featureId: String, state: String, detail: String = "") {
        synchronized(pending) {
            pending.add(Report(ctx.packageName, featureId, state, detail))
        }
        flush(currentApplication())
        ensureFlushHook(ctx)
    }

    private fun currentApplication(): Application? {
        return try {
            val cls = Class.forName("android.app.AndroidAppHelper")
            cls.getMethod("currentApplication").invoke(null) as? Application
        } catch (_: Throwable) {
            null
        }
    }

    private fun flush(app: Application?) {
        val ctx: Application = app ?: return
        val items: ArrayList<Report>
        synchronized(pending) {
            if (pending.isEmpty()) return
            items = ArrayList(pending)
            pending.clear()
        }
        for (r in items) {
            try {
                val intent = Intent(ACTION_HOOK_STATE)
                    .setPackage(MODULE_PKG)
                    .addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES)
                    .putExtra("app", r.app)
                    .putExtra("feature", r.feature)
                    .putExtra("state", r.state)
                    .putExtra("detail", r.detail)
                ctx.sendBroadcast(intent)
            } catch (_: Throwable) {
            }
        }
    }

    private fun ensureFlushHook(ctx: HookContext) {
        if (!hookInstalled.compareAndSet(false, true)) return
        try {
            XposedHelpers.findAndHookMethod(
                "android.app.Instrumentation",
                ctx.classLoader,
                "callApplicationOnCreate",
                Application::class.java,
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: XC_MethodHook.MethodHookParam?) {
                        val args: Array<Any?>? = param?.args
                        val app = args?.getOrNull(0) as? Application
                        flush(app ?: currentApplication())
                    }
                }
            )
        } catch (_: Throwable) {
            hookInstalled.set(false)
        }
    }
}
