package com.jiugeyo.hookhub.core

import android.app.Application
import de.robv.android.xposed.XposedHelpers

/** 绑定辅助：单项失败不抛出，由调用方聚合后抛给 FeatureGuard 记为 FAILED。 */
object HookUtil {

    fun classFor(name: String, cl: ClassLoader): Class<*>? {
        return try {
            Class.forName(name, false, cl)
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * 目标进程内获取当前 Application（Context）：
     *  1) 优先 LSPosed 的 AndroidAppHelper.currentApplication()；
     *  2) 回退 ActivityThread 反射（部分环境模块类加载器看不到 AndroidAppHelper，或需在早期获取）。
     */
    fun currentApplication(): Application? {
        try {
            val cls = Class.forName("android.app.AndroidAppHelper")
            (cls.getMethod("currentApplication").invoke(null) as? Application)?.let { return it }
        } catch (_: Throwable) {
        }
        return try {
            val at = Class.forName("android.app.ActivityThread")
            val f = at.getDeclaredField("sCurrentActivityThread")
            f.isAccessible = true
            val thread = f.get(null) ?: return null
            val af = at.getDeclaredField("mInitialApplication")
            af.isAccessible = true
            af.get(thread) as? Application
        } catch (_: Throwable) {
            null
        }
    }

    fun tryBind(ctx: HookContext, className: String, methodName: String, vararg params: Any?): Throwable? {
        return try {
            // 注意：LSPosed 2.2.2 中返回类型为 XC_MethodHook$Unhook（stub 已对齐）
            XposedHelpers.findAndHookMethod(className, ctx.classLoader, methodName, *params)
            null
        } catch (t: Throwable) {
            t
        }
    }
}
