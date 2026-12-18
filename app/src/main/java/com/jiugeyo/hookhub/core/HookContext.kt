package com.jiugeyo.hookhub.core

/** 目标进程 hook 上下文 */
data class HookContext(
    val packageName: String,
    val processName: String?,
    val classLoader: ClassLoader
)
