package com.jiugeyo.hookhub.core

import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XC_MethodReplacement
import de.robv.android.xposed.XposedHelpers

/**
 * 通用 Hook 回调：
 *  mode 0: 直接调用 param.args[2].invoke()（保留原流程回调）
 *  mode 1: 直接调用 param.args[1].invoke()
 *  mode 2: 直接返回 null（空操作）
 *  mode 3: 直接返回 false
 */
class AdBlockCallback(private val mode: Int) : XC_MethodReplacement() {

    override fun replaceHookedMethod(param: XC_MethodHook.MethodHookParam?): Any? {
        if (mode == 2) return null
        if (mode == 3) return java.lang.Boolean.FALSE
        val args: Array<Any?>? = param?.args ?: return null
        val idx = if (mode == 0) 2 else 1
        if (idx >= args.size) return null
        val cb = args[idx] ?: return null
        try {
            XposedHelpers.callMethod(cb, "invoke")
        } catch (_: Throwable) {
        }
        return null
    }
}
