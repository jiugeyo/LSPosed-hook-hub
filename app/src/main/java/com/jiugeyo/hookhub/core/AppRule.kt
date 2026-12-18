package com.jiugeyo.hookhub.core

/**
 * 每个适配应用对应一个独立规则类，规则类只负责该应用的 hook 安装逻辑。
 * 入口 HookEntry 不感知具体应用，只按注册表路由。
 */
interface AppRule {
    fun install(ctx: HookContext)
}
