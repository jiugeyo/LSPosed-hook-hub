package com.jiugeyo.hookhub.core

/**
 * 已适配应用定义（注册表条目）。
 *  - processes 为 null/空表示匹配该应用所有进程；否则仅匹配列出的进程名（如 "包名:background"）；
 *  - adaptedVersion 为已验证适配的版本（显示在 UI“适配版本”与 HOOKS.md 兼容矩阵）。
 */
data class AdaptedApp(
    val packageName: String,
    val displayName: String,
    val ruleClass: Class<out AppRule>,
    val adaptedVersion: String,
    val processes: List<String>? = null
) {
    fun matchesProcess(processName: String?): Boolean {
        if (processes.isNullOrEmpty()) return true
        return processName != null && processes.contains(processName)
    }
}
