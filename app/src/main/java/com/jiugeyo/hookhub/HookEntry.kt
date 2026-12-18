package com.jiugeyo.hookhub

import com.jiugeyo.hookhub.core.AdaptedApps
import com.jiugeyo.hookhub.core.HookContext
import com.jiugeyo.hookhub.core.HookLog
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.callbacks.XC_LoadPackage

/**
 * 唯一入口：不写死任何具体 App，只按 AdaptedApps 注册表路由到独立规则类。
 */
class HookEntry : IXposedHookLoadPackage {

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam?) {
        if (lpparam == null) return
        val pkg = lpparam.packageName ?: return
        val app = AdaptedApps.find(pkg) ?: return
        if (!app.matchesProcess(lpparam.processName)) return

        val ctx = HookContext(pkg, lpparam.processName, lpparam.classLoader ?: return)
        try {
            val rule = app.ruleClass.getDeclaredConstructor().newInstance()
            rule.install(ctx)
        } catch (t: Throwable) {
            HookLog.e(pkg, "rule", "FAIL", t)
        }
    }
}
