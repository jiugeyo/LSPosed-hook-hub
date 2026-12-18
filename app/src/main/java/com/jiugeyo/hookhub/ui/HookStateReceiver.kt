package com.jiugeyo.hookhub.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.jiugeyo.hookhub.core.ConfigStore
import com.jiugeyo.hookhub.core.HookRegistry
import com.jiugeyo.hookhub.core.StateReporter

/**
 * 接收目标进程回传的 hook 状态，持久化到 SharedPreferences("hookhub_state")。
 * 只接受 HookRegistry 中已登记 (app, feature) 的状态值 OK / FAILED / DISABLED。
 */
class HookStateReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null || intent == null) return
        if (intent.action != StateReporter.ACTION_HOOK_STATE) return

        val app = intent.getStringExtra("app") ?: return
        val feature = intent.getStringExtra("feature") ?: return
        val state = intent.getStringExtra("state") ?: return
        if (state != "OK" && state != "FAILED" && state != "DISABLED") return
        if (HookRegistry.feature(app, feature) == null) return

        val detail = intent.getStringExtra("detail") ?: ""
        val prefs = context.getSharedPreferences(ConfigStore.STATE_PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(ConfigStore.stateKey(app, feature), state)
            .putString(ConfigStore.detailKey(app, feature), detail)
            .putLong(ConfigStore.timeKey(app, feature), System.currentTimeMillis())
            .apply()
    }
}
