package com.jiugeyo.hookhub.core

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
