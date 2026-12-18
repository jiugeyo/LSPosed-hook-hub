package com.jiugeyo.hookhub.core

/**
 * 功能级失败隔离：
 *  - 先判断应用级总开关（`enabled:<pkg>`，默认开），关闭则跳过并上报 DISABLED；
 *  - 再判断每个 feature 自己的开关（XSharedPreferences）；
 *  - 关闭则跳过并上报 DISABLED；
 *  - 安装成功上报 OK；
 *  - 任意异常只影响该 feature，上报 FAILED，其它 feature 继续执行。
 */
object FeatureGuard {

    fun run(ctx: HookContext, featureId: String, block: () -> Unit): Boolean {
        val def = HookRegistry.feature(ctx.packageName, featureId)
        if (def == null) {
            HookLog.e(ctx.packageName, featureId, "FAIL 未在 HookRegistry 注册")
            StateReporter.report(ctx, featureId, "FAILED", "not registered in HookRegistry")
            return false
        }
        if (!ConfigStore.isAppEnabled(ctx.packageName)) {
            HookLog.i(ctx.packageName, featureId, "DISABLED app-switch")
            StateReporter.report(ctx, featureId, "DISABLED")
            return false
        }
        if (!ConfigStore.isEnabled(ctx.packageName, def)) {
            HookLog.i(ctx.packageName, featureId, "DISABLED")
            StateReporter.report(ctx, featureId, "DISABLED")
            return false
        }
        return try {
            block()
            HookLog.i(ctx.packageName, featureId, "OK")
            StateReporter.report(ctx, featureId, "OK")
            true
        } catch (t: Throwable) {
            HookLog.e(ctx.packageName, featureId, "FAIL", t)
            StateReporter.report(ctx, featureId, "FAILED", t.toString())
            false
        }
    }

    /** 聚合多个 hook 绑定结果，有任何失败则抛出交由 FeatureGuard 记为 FAILED。 */
    fun ensureNoFailures(failures: List<String>) {
        if (failures.isNotEmpty()) {
            throw IllegalStateException(failures.joinToString(separator = "; "))
        }
    }
}
