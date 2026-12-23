package com.jiugeyo.hookhub.rules.wallet

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.view.View
import android.webkit.WebView
import com.jiugeyo.hookhub.core.AppRule
import com.jiugeyo.hookhub.core.FeatureGuard
import com.jiugeyo.hookhub.core.HookContext
import com.jiugeyo.hookhub.core.HookRegistry
import com.jiugeyo.hookhub.core.HookUtil
import de.robv.android.xposed.XC_MethodHook

/**
 * 小米钱包 (com.mipay.wallet) 6.90.9.5361.2269 / 30577609 玩家视界会员任务规则。
 *
 * 玩家视界 H5 (m.jr.mi.com/mp/activity/videoActivity) 的"看10秒 领会员"与"做任务 领会员"
 * 采用本地 localStorage 时间戳判定浏览时长（videoActivityAdTask / store_new_ad*）。本规则在
 * WebFragment 加载页面时向 WebView 注入一段 JS（Base64 内嵌），实现：
 *  - 点击"看10秒"按钮直接完成（跳过跳转外部 App 与 10 秒等待）；
 *  - 点击任务列表的"去下载/去试用"直接完成（1天/2天/游戏，含连续2天试用）；
 *  - 拦截外部跳转、隐藏"即将跳转"黑色提示框。
 *
 * 注意：com.mipay.wallet 的 handleLoadPackage 会在 WebView 提供者类加载期间触发，
 * 此时 lpparam.classLoader 可能是 WebView 提供者类加载器而非 App 的 PathClassLoader，
 * 因此这里启动后台线程等待 ActivityThread.mInitialApplication 就绪后再安装 hook。
 */
class WalletRule : AppRule {

    private companion object {
        const val WEB_FRAGMENT = "com.xiaomi.jr.web.WebFragment"
        const val WEB_FRAGMENT_CLIENT = "com.xiaomi.jr.web.WebFragment\$c"
        private val INJECT_DELAYS = longArrayOf(250L, 800L, 2000L, 4500L, 7000L, 11000L, 16000L)

        // 注入 JS（Base64，UTF-8）。源码见独立模块 wallet_hook/payload.js。
        const val JS_B64 = "KGZ1bmN0aW9uICgpIHsKICBpZiAod2luZG93Ll9fd2FsbGV0VGFza0hvb2tJbnN0YWxsZWQpIHJldHVybjsKICB3aW5kb3cuX193YWxsZXRUYXNrSG9va0luc3RhbGxlZCA9IHRydWU7CgogIHZhciBMT0dfVEFHID0gJ1tXYWxsZXRUYXNrSG9va10gJzsKICBmdW5jdGlvbiBsb2coKSB7CiAgICB0cnkgeyBjb25zb2xlLmxvZy5hcHBseShjb25zb2xlLCBbTE9HX1RBR10uY29uY2F0KEFycmF5LnByb3RvdHlwZS5zbGljZS5jYWxsKGFyZ3VtZW50cykpKTsgfSBjYXRjaCAoZSkge30KICB9CgogIHZhciBibG9ja1VudGlsID0gMDsKICB2YXIgcGVuZGluZ0p1bXBCbG9jayA9IDA7CiAgdmFyIGxhc3RGb3JjZSA9IDA7CiAgdmFyIGFkVGFza1ZtID0gbnVsbDsKCiAgdHJ5IHsKICAgIHZhciBfX3BrID0gWydfX3d0X3Byb2JlX2luc3RhbGwnLCdfX3d0X3Byb2JlX2FkdGFzaycsJ19fd3RfcHJvYmVfY2xpY2snLCdfX3d0X3Byb2JlX2RpcmVjdCddOwogICAgZm9yICh2YXIgX19waSA9IDA7IF9fcGkgPCBfX3BrLmxlbmd0aDsgX19waSsrKSB3aW5kb3cubG9jYWxTdG9yYWdlLnJlbW92ZUl0ZW0oX19wa1tfX3BpXSk7CiAgfSBjYXRjaCAoZSkge30KCiAgZnVuY3Rpb24gaXNUYXNrUGF5bG9hZCh2KSB7CiAgICBpZiAodHlwZW9mIHYgIT09ICdzdHJpbmcnIHx8IHYubGVuZ3RoIDwgMTIgfHwgdi5pbmRleE9mKCd0aW1lc3RhbXAnKSA8IDApIHJldHVybiBmYWxzZTsKICAgIHRyeSB7CiAgICAgIHZhciBvID0gSlNPTi5wYXJzZSh2KTsKICAgICAgcmV0dXJuICEhbyAmJiB0eXBlb2YgbyA9PT0gJ29iamVjdCcgJiYgdHlwZW9mIG8udGltZXN0YW1wID09PSAnbnVtYmVyJyAmJgogICAgICAgICh0eXBlb2Ygby5icm93c2VUaW1lID09PSAnbnVtYmVyJyB8fCB0eXBlb2Ygby52aWV3VGltZSA9PT0gJ251bWJlcicgfHwgdHlwZW9mIG8uYWN0aXZpdHlDb2RlID09PSAnc3RyaW5nJyk7CiAgICB9IGNhdGNoIChlKSB7IHJldHVybiBmYWxzZTsgfQogIH0KCiAgdHJ5IHsKICAgIHZhciBwcm90byA9IHdpbmRvdy5TdG9yYWdlICYmIHdpbmRvdy5TdG9yYWdlLnByb3RvdHlwZTsKICAgIGlmIChwcm90byAmJiBwcm90by5nZXRJdGVtICYmIHByb3RvLnNldEl0ZW0gJiYgIXByb3RvLl9fd3RQYXRjaGVkKSB7CiAgICAgIHByb3RvLl9fd3RQYXRjaGVkID0gdHJ1ZTsKICAgICAgdmFyIG9yaWdHZXQgPSBwcm90by5nZXRJdGVtOwogICAgICB2YXIgb3JpZ1NldCA9IHByb3RvLnNldEl0ZW07CiAgICAgIHByb3RvLmdldEl0ZW0gPSBmdW5jdGlvbiAoa2V5KSB7CiAgICAgICAgdmFyIHYgPSBvcmlnR2V0LmNhbGwodGhpcywga2V5KTsKICAgICAgICBpZiAoaXNUYXNrUGF5bG9hZCh2KSkgewogICAgICAgICAgdHJ5IHsKICAgICAgICAgICAgdmFyIG8gPSBKU09OLnBhcnNlKHYpOwogICAgICAgICAgICB2YXIgYnQgPSAodHlwZW9mIG8uYnJvd3NlVGltZSA9PT0gJ251bWJlcicpID8gby5icm93c2VUaW1lIDogKCh0eXBlb2Ygby52aWV3VGltZSA9PT0gJ251bWJlcicpID8gby52aWV3VGltZSA6IDUwMDApOwogICAgICAgICAgICBpZiAoIShidCA+PSAwKSB8fCBidCA+IDMwMDAwMCkgYnQgPSA1MDAwOwogICAgICAgICAgICBvLnRpbWVzdGFtcCA9IERhdGUubm93KCkgLSBidCAtIDYwMDAwOwogICAgICAgICAgICByZXR1cm4gSlNPTi5zdHJpbmdpZnkobyk7CiAgICAgICAgICB9IGNhdGNoIChlKSB7fQogICAgICAgIH0KICAgICAgICByZXR1cm4gdjsKICAgICAgfTsKICAgICAgcHJvdG8uc2V0SXRlbSA9IGZ1bmN0aW9uIChrZXksIHZhbHVlKSB7CiAgICAgICAgb3JpZ1NldC5jYWxsKHRoaXMsIGtleSwgdmFsdWUpOwogICAgICAgIGlmIChpc1Rhc2tQYXlsb2FkKHZhbHVlKSkgewogICAgICAgICAgcGVuZGluZ0p1bXBCbG9jayA9IE1hdGgubWF4KHBlbmRpbmdKdW1wQmxvY2ssIDMpOwogICAgICAgICAgYmxvY2tVbnRpbCA9IERhdGUubm93KCkgKyA4MDAwOwogICAgICAgICAgbG9nKCd0YXNrIHN0b3JlIHdyaXR0ZW46ICcgKyBrZXkpOwogICAgICAgICAgc2V0VGltZW91dChmb3JjZUNvbXBsZXRlLCA1MCk7CiAgICAgICAgICBzZXRUaW1lb3V0KGhpZGVBZFRvYXN0LCAxODApOwogICAgICAgICAgc2V0VGltZW91dChoaWRlQWRUb2FzdCwgOTAwKTsKICAgICAgICB9CiAgICAgIH07CiAgICB9CiAgfSBjYXRjaCAoZSkgeyBsb2coJ3N0b3JhZ2UgcGF0Y2ggZmFpbGVkJywgZSk7IH0KCiAgZnVuY3Rpb24gd2Fsa1ZtcyhjYikgewogICAgdHJ5IHsKICAgICAgdmFyIGVsID0gZG9jdW1lbnQucXVlcnlTZWxlY3RvcignI2FwcCcpOwogICAgICB2YXIgcm9vdCA9IGVsICYmIGVsLl9fdnVlX187CiAgICAgIGlmICghcm9vdCkgcmV0dXJuOwogICAgICB2YXIgc3RhY2sgPSBbcm9vdF0sIG4gPSAwOwogICAgICB3aGlsZSAoc3RhY2subGVuZ3RoICYmIG4gPCA1MDAwKSB7CiAgICAgICAgdmFyIHZtID0gc3RhY2sucG9wKCk7IG4rKzsKICAgICAgICB0cnkgeyBjYih2bSk7IH0gY2F0Y2ggKGUpIHt9CiAgICAgICAgdmFyIGNoID0gdm0uJGNoaWxkcmVuOwogICAgICAgIGlmIChjaCAmJiBjaC5sZW5ndGgpIGZvciAodmFyIGkgPSAwOyBpIDwgY2gubGVuZ3RoOyBpKyspIHN0YWNrLnB1c2goY2hbaV0pOwogICAgICB9CiAgICB9IGNhdGNoIChlKSB7fQogIH0KCiAgZnVuY3Rpb24gcmVzZXRWdWVUaW1lcygpIHsKICAgIHdhbGtWbXMoZnVuY3Rpb24gKHZtKSB7CiAgICAgIHRyeSB7CiAgICAgICAgaWYgKHR5cGVvZiB2bS5fdmlzaWJpbGl0eWNoYW5nZVRpbWUgPT09ICdudW1iZXInKSB2bS5fdmlzaWJpbGl0eWNoYW5nZVRpbWUgPSAwOwogICAgICAgIGlmICh0eXBlb2Ygdm0udmlzaWJpbGl0eWNoYW5nZVRpbWUgPT09ICdudW1iZXInKSB2bS52aXNpYmlsaXR5Y2hhbmdlVGltZSA9IDA7CiAgICAgIH0gY2F0Y2ggKGUpIHt9CiAgICB9KTsKICB9CgogIGZ1bmN0aW9uIGNsZWFyU2hhZG93RmxhZ3MoKSB7CiAgICB3YWxrVm1zKGZ1bmN0aW9uICh2bSkgewogICAgICB0cnkgewogICAgICAgIGlmICh2bS5zaG93U2hhZG93VG9hc3RCb3gpIHZtLnNob3dTaGFkb3dUb2FzdEJveCA9IGZhbHNlOwogICAgICAgIGlmICh2bS5zaG93U2hhZG93UmV0dXJuUGFnZVRvU2hvd1ByaXplUG9wdXBHYXApIHZtLnNob3dTaGFkb3dSZXR1cm5QYWdlVG9TaG93UHJpemVQb3B1cEdhcCA9IGZhbHNlOwogICAgICB9IGNhdGNoIChlKSB7fQogICAgfSk7CiAgfQoKICBmdW5jdGlvbiBmb3JjZUNvbXBsZXRlKCkgewogICAgdmFyIG5vdyA9IERhdGUubm93KCk7CiAgICBpZiAobm93IC0gbGFzdEZvcmNlIDwgMjAwKSByZXR1cm47CiAgICBsYXN0Rm9yY2UgPSBub3c7CiAgICByZXNldFZ1ZVRpbWVzKCk7CiAgICB0cnkgewogICAgICB2YXIgbWdyID0gd2luZG93LlZpc2liaWxpdHlNYW5hZ2VyOwogICAgICBpZiAobWdyICYmIG1nci5saXN0ZW5lcnMgJiYgbWdyLmxpc3RlbmVycy5sZW5ndGgpIHsKICAgICAgICB2YXIgbHMgPSBtZ3IubGlzdGVuZXJzLnNsaWNlKCk7CiAgICAgICAgZm9yICh2YXIgaSA9IDA7IGkgPCBscy5sZW5ndGg7IGkrKykgewogICAgICAgICAgdHJ5IHsgaWYgKGxzW2ldICYmIHR5cGVvZiBsc1tpXS5jYWxsYmFjayA9PT0gJ2Z1bmN0aW9uJykgbHNbaV0uY2FsbGJhY2sodHJ1ZSk7IH0gY2F0Y2ggKGUpIHt9CiAgICAgICAgfQogICAgICB9CiAgICB9IGNhdGNoIChlKSB7IGxvZygndmlzaWJpbGl0eSBjYWxsYmFja3MgZXJyJywgZSk7IH0KICAgIHRyeSB7CiAgICAgIHZhciBldnQgPSBkb2N1bWVudC5jcmVhdGVFdmVudCgnRXZlbnQnKTsKICAgICAgZXZ0LmluaXRFdmVudCgndmlzaWJpbGl0eWNoYW5nZScsIHRydWUsIGZhbHNlKTsKICAgICAgZG9jdW1lbnQuZGlzcGF0Y2hFdmVudChldnQpOwogICAgICB2YXIgZXZ0MiA9IGRvY3VtZW50LmNyZWF0ZUV2ZW50KCdFdmVudCcpOwogICAgICBldnQyLmluaXRFdmVudCgncmVzdW1lJywgdHJ1ZSwgZmFsc2UpOwogICAgICBkb2N1bWVudC5kaXNwYXRjaEV2ZW50KGV2dDIpOwogICAgfSBjYXRjaCAoZSkge30KICB9CgogIGZ1bmN0aW9uIGhpZGVBZFRvYXN0KCkgewogICAgdHJ5IHsKICAgICAgdmFyIGJveGVzID0gZG9jdW1lbnQucXVlcnlTZWxlY3RvckFsbCgnLnRvYXN0LWJveCcpOwogICAgICBmb3IgKHZhciBpID0gMDsgaSA8IGJveGVzLmxlbmd0aDsgaSsrKSB7CiAgICAgICAgdmFyIGIgPSBib3hlc1tpXTsKICAgICAgICB2YXIgdHh0ID0gYi50ZXh0Q29udGVudCB8fCAnJzsKICAgICAgICBpZiAodHh0LmluZGV4T2YoJ+a1j+iniCcpID49IDAgfHwgdHh0LmluZGV4T2YoJ+eri+WNs+i3s+i9rCcpID49IDAgfHwgdHh0LmluZGV4T2YoJ+WNs+Wwhui3s+i9rCcpID49IDApIHsKICAgICAgICAgIHZhciB3cmFwID0gYi5wYXJlbnROb2RlOwogICAgICAgICAgaWYgKHdyYXAgJiYgd3JhcC5zdHlsZSkgd3JhcC5zdHlsZS5kaXNwbGF5ID0gJ25vbmUnOwogICAgICAgICAgdHJ5IHsgaWYgKGIuX192dWVfXyAmJiB0eXBlb2YgYi5fX3Z1ZV9fLmNsb3NlID09PSAnZnVuY3Rpb24nKSBiLl9fdnVlX18uY2xvc2UoKTsgfSBjYXRjaCAoZSkge30KICAgICAgICB9CiAgICAgIH0KICAgIH0gY2F0Y2ggKGUpIHt9CiAgICBjbGVhclNoYWRvd0ZsYWdzKCk7CiAgfQoKICBmdW5jdGlvbiBhZEV4dHJhKHZtKSB7CiAgICB2YXIgZXh0cmEgPSB7IHRhc2tTb3VyY2U6ICdhZFRhc2tCdG4nIH07CiAgICB0cnkgewogICAgICB2YXIgZiA9IHZtLmZvcm1hdEVtaUFkVGFza0luZm87CiAgICAgIGlmIChmICYmIGYuZW1pSWQpIGV4dHJhLnlpbWlBZEluZm9zSWQgPSBmLmVtaUlkOwogICAgICBpZiAoZiAmJiBmLnRyaWdnZXJJZCkgZXh0cmEudHJpZ2dlcklkID0gZi50cmlnZ2VySWQ7CiAgICB9IGNhdGNoIChlKSB7fQogICAgcmV0dXJuIGV4dHJhOwogIH0KCiAgZnVuY3Rpb24gZGlyZWN0Q29tcGxldGVBZFRhc2sodm0pIHsKICAgIGlmICghdm0pIHJldHVybiBmYWxzZTsKICAgIHZhciBzdDsKICAgIHRyeSB7IHN0ID0gdm0uYnRuU3RhdHVzOyB9IGNhdGNoIChlKSB7IHJldHVybiBmYWxzZTsgfQogICAgaWYgKHN0ICE9PSAnZmlyc3RDb21wbGV0ZScgJiYgc3QgIT09ICdnb09uQ29tcGxldGUnKSByZXR1cm4gZmFsc2U7CiAgICB0cnkgewogICAgICBpZiAod2luZG93LiRNaWZpICYmIHR5cGVvZiAkTWlmaS5pc0xvZ2luID09PSAnZnVuY3Rpb24nICYmICEkTWlmaS5pc0xvZ2luKCkpIHJldHVybiBmYWxzZTsKICAgIH0gY2F0Y2ggKGUpIHt9CiAgICB2YXIgdGFzazsKICAgIHRyeSB7IHRhc2sgPSB2bS5hZEJyb3dzZVRhc2s7IH0gY2F0Y2ggKGUpIHsgcmV0dXJuIGZhbHNlOyB9CiAgICBpZiAoIXRhc2sgfHwgISh0YXNrLnRhc2tJZCB8fCB0YXNrLnRhc2tDb2RlKSkgcmV0dXJuIGZhbHNlOwogICAgdmFyIHJ1biA9IGZ1bmN0aW9uICgpIHsKICAgICAgdHJ5IHsKICAgICAgICB2bS5zdG9yZUJyb3dzZVRhc2tEYXRhKHRhc2ssIGFkRXh0cmEodm0pLCB2bS5hY3Rpdml0eUNvZGUsICd2aWRlb0FjdGl2aXR5QWRUYXNrJyk7CiAgICAgICAgbG9nKCdBZFRhc2tCdG4gZGlyZWN0IGNvbXBsZXRlJyk7CiAgICAgIH0gY2F0Y2ggKGUpIHsgbG9nKCdkaXJlY3QgY29tcGxldGUgZXJyJywgZSk7IH0KICAgIH07CiAgICB0cnkgewogICAgICB2YXIgcCA9ICh0eXBlb2Ygdm0uZmV0Y2hDbGlja1Rhc2sgPT09ICdmdW5jdGlvbicpID8gdm0uZmV0Y2hDbGlja1Rhc2sodGFzaykgOiBudWxsOwogICAgICBpZiAocCAmJiB0eXBlb2YgcC50aGVuID09PSAnZnVuY3Rpb24nKSBwLnRoZW4ocnVuLCBydW4pOwogICAgICBlbHNlIHJ1bigpOwogICAgfSBjYXRjaCAoZSkgeyBydW4oKTsgfQogICAgcmV0dXJuIHRydWU7CiAgfQoKICBmdW5jdGlvbiBwYXRjaEFkVGFza1ZtKHZtKSB7CiAgICBpZiAodHlwZW9mIHZtLmNsaWNrQWRUYXNrICE9PSAnZnVuY3Rpb24nIHx8IHR5cGVvZiB2bS5zdG9yZUJyb3dzZVRhc2tEYXRhICE9PSAnZnVuY3Rpb24nKSByZXR1cm47CiAgICBpZiAodHlwZW9mIHZtLmZldGNoR2V0QWRUYXNrICE9PSAnZnVuY3Rpb24nKSByZXR1cm47CiAgICBhZFRhc2tWbSA9IHZtOwogICAgdHJ5IHsKICAgICAgaWYgKCF2bS5fX3d0Q2xpY2tQYXRjaGVkKSB7CiAgICAgICAgdm0uX193dENsaWNrUGF0Y2hlZCA9IHRydWU7CiAgICAgICAgdmFyIG9yaWcgPSB2bS5jbGlja0FkVGFzazsKICAgICAgICB2bS5jbGlja0FkVGFzayA9IGZ1bmN0aW9uICh0KSB7CiAgICAgICAgICB0cnkgeyBpZiAoZGlyZWN0Q29tcGxldGVBZFRhc2sodm0pKSByZXR1cm47IH0gY2F0Y2ggKGUpIHt9CiAgICAgICAgICByZXR1cm4gb3JpZy5hcHBseSh0aGlzLCBhcmd1bWVudHMpOwogICAgICAgIH07CiAgICAgIH0KICAgIH0gY2F0Y2ggKGUpIHt9CiAgICB0cnkgewogICAgICB2YXIgYnVzID0gd2luZG93LiRFdmVudEJ1czsKICAgICAgdmFyIGFyciA9IGJ1cyAmJiBidXMuX2V2ZW50cyAmJiBidXMuX2V2ZW50c1snYWRUYXNrSGFuZGxlQ2xpY2snXTsKICAgICAgaWYgKGFyciAmJiBhcnIubGVuZ3RoKSB7CiAgICAgICAgZm9yICh2YXIgaSA9IDA7IGkgPCBhcnIubGVuZ3RoOyBpKyspIHsKICAgICAgICAgIHZhciBmbiA9IGFycltpXTsKICAgICAgICAgIGlmICh0eXBlb2YgZm4gPT09ICdmdW5jdGlvbicgJiYgIWZuLl9fd3RXcmFwcGVkKSB7CiAgICAgICAgICAgIGFycltpXSA9IChmdW5jdGlvbiAob3JpZ0ZuKSB7CiAgICAgICAgICAgICAgdmFyIHcgPSBmdW5jdGlvbiAoKSB7CiAgICAgICAgICAgICAgICB0cnkgeyBpZiAoZGlyZWN0Q29tcGxldGVBZFRhc2soYWRUYXNrVm0pKSByZXR1cm47IH0gY2F0Y2ggKGUpIHt9CiAgICAgICAgICAgICAgICByZXR1cm4gb3JpZ0ZuLmFwcGx5KHRoaXMsIGFyZ3VtZW50cyk7CiAgICAgICAgICAgICAgfTsKICAgICAgICAgICAgICB3Ll9fd3RXcmFwcGVkID0gdHJ1ZTsKICAgICAgICAgICAgICByZXR1cm4gdzsKICAgICAgICAgICAgfSkoZm4pOwogICAgICAgICAgfQogICAgICAgIH0KICAgICAgfQogICAgfSBjYXRjaCAoZSkge30KICB9CgogIGZ1bmN0aW9uIHBhdGNoTmV3VGFza1ZtKHZtKSB7CiAgICBpZiAodHlwZW9mIHZtLmhhbmRsZURvd25sb2FkQ2xpY2sgIT09ICdmdW5jdGlvbicpIHJldHVybjsKICAgIGlmICh0eXBlb2Ygdm0uX3N0b3JlQnJvd3NlVGFza0RhdGEgIT09ICdmdW5jdGlvbicgfHwgdHlwZW9mIHZtLnNldFN0b3JlQnVzaW5lc3NEYXRhICE9PSAnZnVuY3Rpb24nKSByZXR1cm47CiAgICBpZiAodHlwZW9mIHZtLmZldGNoQ29tcGxldGVUYXNrICE9PSAnZnVuY3Rpb24nKSByZXR1cm47CiAgICBpZiAodm0uX193dERsUGF0Y2hlZCkgcmV0dXJuOwogICAgdm0uX193dERsUGF0Y2hlZCA9IHRydWU7CiAgICB2YXIgb3JpZyA9IHZtLmhhbmRsZURvd25sb2FkQ2xpY2s7CiAgICB2bS5oYW5kbGVEb3dubG9hZENsaWNrID0gZnVuY3Rpb24gKHQsIGUpIHsKICAgICAgdHJ5IHsKICAgICAgICB2YXIgc2VsZiA9IHRoaXM7CiAgICAgICAgdmFyIGluZm8gPSBzZWxmLm5ld1Rhc2tJbmZvOwogICAgICAgIGlmIChpbmZvICYmIChpbmZvLnRhc2tJZCB8fCBpbmZvLnRhc2tDb2RlKSkgewogICAgICAgICAgdmFyIGRvSXQgPSBmdW5jdGlvbiAoKSB7CiAgICAgICAgICAgIHRyeSB7CiAgICAgICAgICAgICAgdmFyIGN1ciA9IHNlbGYubmV3VGFza0luZm8gfHwgaW5mbzsKICAgICAgICAgICAgICBzZWxmLl9zdG9yZUJyb3dzZVRhc2tEYXRhKHNlbGYuYWN0aXZpdHlDb2RlLCBzZWxmLnN0b3JlTmFtZSwgY3VyLCB7fSk7CiAgICAgICAgICAgICAgc2VsZi5zZXRTdG9yZUJ1c2luZXNzRGF0YShjdXIsIHNlbGYuc3RvcmVOYW1lQnVzaW5lc3MsIHsKICAgICAgICAgICAgICAgIHRhc2tTb3VyY2U6ICdhZE5ld1Rhc2tMaXN0JywKICAgICAgICAgICAgICAgIHRhc2tJZDogY3VyLnRhc2tJZCwKICAgICAgICAgICAgICAgIGFkSW5mb0lkOiAnJywKICAgICAgICAgICAgICAgIHRyaWdnZXJJZDogJycKICAgICAgICAgICAgICB9KTsKICAgICAgICAgICAgICBsb2coJ05ld1Rhc2sgZGlyZWN0IGNvbXBsZXRlICcgKyBzZWxmLnRhc2tQZXJpb2QgKyAnICcgKyBjdXIudGFza0lkKTsKICAgICAgICAgICAgfSBjYXRjaCAoZXJyKSB7IGxvZygnTmV3VGFzayBzdG9yZSBlcnInLCBlcnIpOyB9CiAgICAgICAgICB9OwogICAgICAgICAgdHJ5IHsKICAgICAgICAgICAgdmFyIG5lZWRDbGljayA9ICFpbmZvLmJyb3dzQ2xpY2tVcmxJZCAmJiBpbmZvLmhhc0RyYXcgPT09IGZhbHNlICYmIHR5cGVvZiBzZWxmLmZldGNoQ2xpY2tFbWlOZXdUYXNrVjIgPT09ICdmdW5jdGlvbic7CiAgICAgICAgICAgIGlmIChuZWVkQ2xpY2spIHsKICAgICAgICAgICAgICBibG9ja1VudGlsID0gRGF0ZS5ub3coKSArIDgwMDA7CiAgICAgICAgICAgICAgcGVuZGluZ0p1bXBCbG9jayA9IE1hdGgubWF4KHBlbmRpbmdKdW1wQmxvY2ssIDIpOwogICAgICAgICAgICAgIHZhciBwID0gc2VsZi5mZXRjaENsaWNrRW1pTmV3VGFza1YyKCk7CiAgICAgICAgICAgICAgaWYgKHAgJiYgdHlwZW9mIHAudGhlbiA9PT0gJ2Z1bmN0aW9uJykgcC50aGVuKGRvSXQsIGRvSXQpOwogICAgICAgICAgICAgIGVsc2UgZG9JdCgpOwogICAgICAgICAgICB9IGVsc2UgewogICAgICAgICAgICAgIGRvSXQoKTsKICAgICAgICAgICAgfQogICAgICAgICAgfSBjYXRjaCAoZXJyMikgeyBkb0l0KCk7IH0KICAgICAgICAgIHJldHVybjsKICAgICAgICB9CiAgICAgIH0gY2F0Y2ggKGVycikgeyBsb2coJ2hhbmRsZURvd25sb2FkQ2xpY2sgcGF0Y2ggZXJyJywgZXJyKTsgfQogICAgICByZXR1cm4gb3JpZy5hcHBseSh0aGlzLCBhcmd1bWVudHMpOwogICAgfTsKICB9CgogIGZ1bmN0aW9uIGluc3RhbGxKdW1wUGF0Y2goKSB7CiAgICB0cnkgewogICAgICB2YXIgbWggPSB3aW5kb3cuTWlGaUh5YnJpZDsKICAgICAgaWYgKG1oICYmIHR5cGVvZiBtaC5pbnZva2UgPT09ICdmdW5jdGlvbicgJiYgIW1oLl9fd3RCbG9ja2VkKSB7CiAgICAgICAgdmFyIG9pID0gbWguaW52b2tlOwogICAgICAgIG1oLmludm9rZSA9IGZ1bmN0aW9uIChzdmMsIG1ldGhvZCwgYXJncywgY2IpIHsKICAgICAgICAgIHRyeSB7CiAgICAgICAgICAgIGlmIChEYXRlLm5vdygpIDwgYmxvY2tVbnRpbCAmJiBwZW5kaW5nSnVtcEJsb2NrID4gMCkgewogICAgICAgICAgICAgIHZhciBoaXQgPSBmYWxzZTsKICAgICAgICAgICAgICBpZiAoc3ZjID09PSAnTmF2aWdhdG9yJyAmJiBtZXRob2QgPT09ICdzdGFydEFjdGl2aXR5JykgaGl0ID0gdHJ1ZTsKICAgICAgICAgICAgICBpZiAoc3ZjID09PSAnU3lzdGVtJyAmJiAobWV0aG9kID09PSAnc3RhcnRBY3Rpdml0eScgfHwgbWV0aG9kID09PSAnbGF1bmNoQXBwJyB8fCBtZXRob2QgPT09ICdsYXVuY2hBcHBPbk1pdWknIHx8IG1ldGhvZCA9PT0gJ29wZW5BcHAnIHx8IG1ldGhvZCA9PT0gJ29wZW5VcmwnKSkgaGl0ID0gdHJ1ZTsKICAgICAgICAgICAgICBpZiAoaGl0KSB7CiAgICAgICAgICAgICAgICBwZW5kaW5nSnVtcEJsb2NrLS07CiAgICAgICAgICAgICAgICBsb2coJ2Jsb2NrZWQgTWlGaUh5YnJpZCAnICsgc3ZjICsgJy4nICsgbWV0aG9kKTsKICAgICAgICAgICAgICAgIGlmICh0eXBlb2YgY2IgPT09ICdmdW5jdGlvbicpIHsgdHJ5IHsgY2IoeyBjb2RlOiAwLCBjb250ZW50OiB0cnVlIH0pOyB9IGNhdGNoIChlKSB7fSB9CiAgICAgICAgICAgICAgICByZXR1cm4geyBjb2RlOiAwLCBjb250ZW50OiB0cnVlIH07CiAgICAgICAgICAgICAgfQogICAgICAgICAgICB9CiAgICAgICAgICB9IGNhdGNoIChlKSB7fQogICAgICAgICAgcmV0dXJuIG9pLmFwcGx5KHRoaXMsIGFyZ3VtZW50cyk7CiAgICAgICAgfTsKICAgICAgICBtaC5fX3d0QmxvY2tlZCA9IHRydWU7CiAgICAgIH0KICAgIH0gY2F0Y2ggKGUpIHt9CiAgICB0cnkgewogICAgICB2YXIgbWYgPSB3aW5kb3cuJE1pZmk7CiAgICAgIGlmIChtZiAmJiB0eXBlb2YgbWYuc3RhcnRBY3Rpdml0eSA9PT0gJ2Z1bmN0aW9uJyAmJiAhbWYuX193dEJsb2NrZWQpIHsKICAgICAgICB2YXIgb3MgPSBtZi5zdGFydEFjdGl2aXR5OwogICAgICAgIG1mLnN0YXJ0QWN0aXZpdHkgPSBmdW5jdGlvbiAodSkgewogICAgICAgICAgaWYgKERhdGUubm93KCkgPCBibG9ja1VudGlsICYmIHBlbmRpbmdKdW1wQmxvY2sgPiAwKSB7CiAgICAgICAgICAgIHBlbmRpbmdKdW1wQmxvY2stLTsKICAgICAgICAgICAgbG9nKCdibG9ja2VkICRNaWZpLnN0YXJ0QWN0aXZpdHkgJyArIHUpOwogICAgICAgICAgICByZXR1cm47CiAgICAgICAgICB9CiAgICAgICAgICByZXR1cm4gb3MuYXBwbHkodGhpcywgYXJndW1lbnRzKTsKICAgICAgICB9OwogICAgICAgIG1mLl9fd3RCbG9ja2VkID0gdHJ1ZTsKICAgICAgfQogICAgfSBjYXRjaCAoZSkge30KICAgIHRyeSB7CiAgICAgIGlmICghd2luZG93Ll9fd3RPcGVuQmxvY2tlZCkgewogICAgICAgIHdpbmRvdy5fX3d0T3BlbkJsb2NrZWQgPSB0cnVlOwogICAgICAgIHZhciBvdyA9IHdpbmRvdy5vcGVuOwogICAgICAgIHdpbmRvdy5vcGVuID0gZnVuY3Rpb24gKHUpIHsKICAgICAgICAgIGlmIChEYXRlLm5vdygpIDwgYmxvY2tVbnRpbCAmJiBwZW5kaW5nSnVtcEJsb2NrID4gMCkgewogICAgICAgICAgICBwZW5kaW5nSnVtcEJsb2NrLS07CiAgICAgICAgICAgIGxvZygnYmxvY2tlZCB3aW5kb3cub3BlbiAnICsgdSk7CiAgICAgICAgICAgIHJldHVybiBudWxsOwogICAgICAgICAgfQogICAgICAgICAgcmV0dXJuIG93LmFwcGx5KHdpbmRvdywgYXJndW1lbnRzKTsKICAgICAgICB9OwogICAgICB9CiAgICB9IGNhdGNoIChlKSB7fQogIH0KCiAgZnVuY3Rpb24gc2NhbigpIHsKICAgIHdhbGtWbXMoZnVuY3Rpb24gKHZtKSB7CiAgICAgIHBhdGNoQWRUYXNrVm0odm0pOwogICAgICBwYXRjaE5ld1Rhc2tWbSh2bSk7CiAgICB9KTsKICAgIGluc3RhbGxKdW1wUGF0Y2goKTsKICB9CgogIHNldEludGVydmFsKGZ1bmN0aW9uICgpIHsgdHJ5IHsgc2NhbigpOyB9IGNhdGNoIChlKSB7fSB9LCA0MDApOwogIHNldFRpbWVvdXQoZnVuY3Rpb24gKCkgeyB0cnkgeyBzY2FuKCk7IH0gY2F0Y2ggKGUpIHt9IH0sIDApOwoKICBkb2N1bWVudC5hZGRFdmVudExpc3RlbmVyKCdjbGljaycsIGZ1bmN0aW9uIChldikgewogICAgdHJ5IHsKICAgICAgdmFyIHQgPSBldi50YXJnZXQ7CiAgICAgIGlmICghdCB8fCAhdC5jbG9zZXN0KSByZXR1cm47CiAgICAgIGlmICh0LmNsb3Nlc3QoJy5hZC1idG4td3JhcCcpIHx8IHQuY2xvc2VzdCgnLnNoYWRvdy1idG4nKSkgewogICAgICAgIGlmIChkaXJlY3RDb21wbGV0ZUFkVGFzayhhZFRhc2tWbSkpIHsKICAgICAgICAgIGV2LnByZXZlbnREZWZhdWx0KCk7CiAgICAgICAgICBldi5zdG9wUHJvcGFnYXRpb24oKTsKICAgICAgICAgIGV2LnN0b3BJbW1lZGlhdGVQcm9wYWdhdGlvbigpOwogICAgICAgICAgbG9nKCdhZCBidXR0b24gY2xpY2sgaW50ZXJjZXB0ZWQnKTsKICAgICAgICB9CiAgICAgIH0KICAgIH0gY2F0Y2ggKGUpIHt9CiAgfSwgdHJ1ZSk7Cn0pKCk7Cg=="

        @Volatile
        private var jsPayload: String? = null

        fun js(): String {
            jsPayload?.let { return it }
            val decoded = String(Base64.decode(JS_B64, Base64.NO_WRAP), Charsets.UTF_8)
            jsPayload = decoded
            return decoded
        }

        fun scheduleInject(webView: WebView) {
            val handler = Handler(Looper.getMainLooper())
            val runnable = Runnable {
                try {
                    webView.evaluateJavascript(js(), null)
                } catch (_: Throwable) {
                }
            }
            for (delay in INJECT_DELAYS) handler.postDelayed(runnable, delay)
        }

        fun findWebView(obj: Any?): WebView? {
            var c: Class<*>? = obj?.javaClass
            while (c != null && c != Any::class.java) {
                try {
                    val f = c.getDeclaredField("mWebView")
                    f.isAccessible = true
                    return f.get(obj) as? WebView
                } catch (_: Throwable) {
                }
                c = c.superclass
            }
            return null
        }
    }

    override fun install(ctx: HookContext) {
        val t = Thread(Runnable {
            val appCl = waitForAppClassLoader()
            if (appCl == null) {
                FeatureGuard.run(ctx, HookRegistry.WALLET_TASK_FREE) {
                    throw IllegalStateException("wait app classloader timeout")
                }
            } else {
                val appCtx = HookContext(ctx.packageName, ctx.processName, appCl)
                FeatureGuard.run(appCtx, HookRegistry.WALLET_TASK_FREE) {
                    val failures = ArrayList<String>()
                    val l1Hook = object : XC_MethodHook() {
                        override fun afterHookedMethod(param: XC_MethodHook.MethodHookParam?) {
                            try {
                                val wv = findWebView(param?.thisObject) ?: return
                                scheduleInject(wv)
                            } catch (_: Throwable) {
                            }
                        }
                    }
                    HookUtil.tryBind(appCtx, WEB_FRAGMENT, "l1",
                        String::class.java, View::class.java, Boolean::class.javaPrimitiveType, l1Hook)
                        ?.let { failures.add("WebFragment.l1=$it") }

                    val clientHook = object : XC_MethodHook() {
                        override fun afterHookedMethod(param: XC_MethodHook.MethodHookParam?) {
                            try {
                                val args = param?.args ?: return
                                val wv = args.getOrNull(0) as? WebView ?: return
                                scheduleInject(wv)
                            } catch (_: Throwable) {
                            }
                        }
                    }
                    HookUtil.tryBind(appCtx, WEB_FRAGMENT_CLIENT, "shouldOverrideUrlLoading",
                        WebView::class.java, String::class.java, clientHook)
                        ?.let { failures.add("WebFragment\$c.shouldOverrideUrlLoading=$it") }
                    FeatureGuard.ensureNoFailures(failures)
                }
            }
        }, "HookHub-Wallet")
        t.isDaemon = true
        t.start()
    }

    private fun waitForAppClassLoader(): ClassLoader? {
        for (i in 0 until 120) {
            try {
                val at = Class.forName("android.app.ActivityThread")
                val f = at.getDeclaredField("sCurrentActivityThread")
                f.isAccessible = true
                val thread = f.get(null)
                if (thread != null) {
                    val af = at.getDeclaredField("mInitialApplication")
                    af.isAccessible = true
                    val app = af.get(thread) as? Context
                    val cl = app?.classLoader
                    if (cl != null) {
                        try {
                            Class.forName(WEB_FRAGMENT, false, cl)
                            return cl
                        } catch (_: Throwable) {
                        }
                    }
                }
            } catch (_: Throwable) {
            }
            try {
                Thread.sleep(500L)
            } catch (_: InterruptedException) {
                return null
            }
        }
        return null
    }
}
