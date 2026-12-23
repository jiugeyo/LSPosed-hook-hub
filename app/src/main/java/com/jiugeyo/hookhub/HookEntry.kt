package com.jiugeyo.hookhub

import android.app.Application
import com.jiugeyo.hookhub.core.AdaptedApps
import com.jiugeyo.hookhub.core.HookContext
import com.jiugeyo.hookhub.core.HookLog
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 唯一入口：不写死任何具体 App，只按 AdaptedApps 注册表路由到独立规则类。
 *
 * 规则安装时机：延迟到 `Instrumentation.callApplicationOnCreate` 之前（此时 Application 已创建），
 * 保证 `FeatureGuard` 读取开关时能拿到 Context（ConfigStore 优先通过只读 ContentProvider
 * 读取模块开关；部分 ROM 对 /data/data 做了应用隔离，早期没有 Context 时 XSharedPreferences 会失效）。
 * 若挂载 callApplicationOnCreate 失败则退回立即安装。
 */
class HookEntry : IXposedHookLoadPackage {

    private companion object {
        val installed = AtomicBoolean(false)
    }

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam?) {
        if (lpparam == null) return
        val pkg = lpparam.packageName ?: return
        val app = AdaptedApps.find(pkg) ?: return
        if (!app.matchesProcess(lpparam.processName)) return
        val classLoader = lpparam.classLoader ?: return
        val ctx = HookContext(pkg, lpparam.processName, classLoader)

        val installRule = {
            if (installed.compareAndSet(false, true)) {
                try {
                    val rule = app.ruleClass.getDeclaredConstructor().newInstance()
                    rule.install(ctx)
                } catch (t: Throwable) {
                    HookLog.e(pkg, "rule", "FAIL", t)
                }
            }
        }

        val deferred = try {
            XposedHelpers.findAndHookMethod(
                "android.app.Instrumentation",
                classLoader,
                "callApplicationOnCreate",
                Application::class.java,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: XC_MethodHook.MethodHookParam?) {
                        installRule()
                    }
                }
            )
            true
        } catch (_: Throwable) {
            false
        }
        if (!deferred) installRule()
    }
}
