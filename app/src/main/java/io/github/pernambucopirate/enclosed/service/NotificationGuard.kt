// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.pernambucopirate.enclosed.service

import android.os.Build
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import io.github.pernambucopirate.enclosed.core.DAY_MS
import io.github.pernambucopirate.enclosed.core.Engine
import io.github.pernambucopirate.enclosed.core.MINUTE_MS
import io.github.pernambucopirate.enclosed.data.AccessibilityKeeper
import io.github.pernambucopirate.enclosed.data.Store
import io.github.pernambucopirate.enclosed.data.UsageCache

/**
 * Esconde as notificações de apps bloqueados. Em vez de apagar, "adia" (snooze) até o
 * bloqueio acabar — assim elas voltam sozinhas quando o app é liberado.
 */
class NotificationGuard : NotificationListenerService() {

    companion object {
        @Volatile
        private var instance: NotificationGuard? = null

        /** Reavalia as notificações já exibidas (chamado quando um bloqueio começa). */
        fun sweepNow() {
            try {
                instance?.sweep()
            } catch (_: Exception) {
            }
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private val watchdog = object : Runnable {
        override fun run() {
            try {
                AccessibilityKeeper.ensure(this@NotificationGuard)
            } catch (_: Exception) {
            }
            handler.postDelayed(this, 60_000L)
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
        try {
            sweep()
        } catch (_: Exception) {
        }
        handler.removeCallbacks(watchdog)
        handler.postDelayed(watchdog, 30_000L)
    }

    override fun onListenerDisconnected() {
        handler.removeCallbacks(watchdog)
        if (instance === this) instance = null
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        handler.removeCallbacks(watchdog)
        if (instance === this) instance = null
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val s = sbn ?: return
        try {
            handle(s)
        } catch (_: Exception) {
        }
    }

    private fun handle(s: StatusBarNotification) {
        if (!Store.hideNotifications) return
        if (!s.isClearable) return
        val pkg = s.packageName ?: return
        if (pkg == packageName) return
        val now = System.currentTimeMillis()
        val ld = Store.lockdownActive(now)
        if (ld != null && ld.blocks(pkg, now)) {
            snooze(s, (ld.until - now).coerceIn(MINUTE_MS, DAY_MS))
            return
        }
        if (!Engine.isRuled(pkg, Store.rules, Store.focus, now)) return
        val reason = Engine.evaluate(pkg, now, Store.rules, Store.focus) { UsageCache.get(this, now) }.reason ?: return
        snooze(s, (Engine.reasonEnd(reason, now) - now).coerceIn(MINUTE_MS, DAY_MS))
    }

    private fun snooze(s: StatusBarNotification, dur: Long) {
        try {
            // Android 7 não tem "adiar": a notificação é dispensada.
            if (Build.VERSION.SDK_INT >= 26) snoozeNotification(s.key, dur) else cancelNotification(s.key)
        } catch (_: Exception) {
            try {
                cancelNotification(s.key)
            } catch (_: Exception) {
            }
        }
    }

    fun sweep() {
        if (!Store.hideNotifications) return
        val list: Array<StatusBarNotification>? = try {
            activeNotifications
        } catch (_: Exception) {
            null
        }
        list?.forEach {
            try {
                handle(it)
            } catch (_: Exception) {
            }
        }
    }
}
