package com.jiugeyo.hookhub.core

import de.robv.android.xposed.XposedBridge

/** 统一日志格式：[HookHub][App][Feature] OK/FAIL ... */
object HookLog {

    private fun format(appPkg: String, feature: String, msg: String): String =
        "[HookHub][$appPkg][$feature] $msg"

    fun i(appPkg: String, feature: String, msg: String) {
        try {
            XposedBridge.log(format(appPkg, feature, msg))
        } catch (_: Throwable) {
        }
    }

    fun e(appPkg: String, feature: String, msg: String, t: Throwable? = null) {
        try {
            XposedBridge.log(format(appPkg, feature, "$msg : $t"))
        } catch (_: Throwable) {
        }
    }
}
