// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.pernambucopirate.enclosed.data

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import io.github.pernambucopirate.enclosed.service.GuardService

/**
 * Religa a Acessibilidade do Muralha sozinho quando o Android a desliga.
 * Precisa da permissão WRITE_SECURE_SETTINGS, concedida uma única vez pelo PC:
 *   adb shell pm grant io.github.pernambucopirate.enclosed android.permission.WRITE_SECURE_SETTINGS
 */
object AccessibilityKeeper {
    const val GRANT_CMD = "adb shell pm grant io.github.pernambucopirate.enclosed android.permission.WRITE_SECURE_SETTINGS"

    private var processStart = 0L
    private var lastToggle = 0L

    fun markStart() {
        processStart = SystemClock.elapsedRealtime()
    }

    fun canWrite(ctx: Context): Boolean =
        ctx.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    private fun write(ctx: Context, list: List<String>) {
        val cr = ctx.contentResolver
        Settings.Secure.putString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, list.joinToString(":"))
        if (list.isNotEmpty()) Settings.Secure.putInt(cr, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
    }

    fun ensure(ctx: Context) {
        if (!canWrite(ctx)) return
        try {
            val me = ComponentName(ctx, GuardService::class.java)
            val meStr = me.flattenToString()
            val cur = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: ""
            val list = cur.split(':').filter { it.isNotBlank() }
            val others = list.filter { ComponentName.unflattenFromString(it) != me }
            val listed = others.size != list.size
            val now = SystemClock.elapsedRealtime()
            if (!listed) {
                write(ctx, others + meStr)
                return
            }
            // está na lista mas não conectou (ex.: travou): desliga e liga de novo, no máximo a cada 5 min
            if (!GuardService.connected && now - processStart > 20_000L && now - lastToggle > 5 * 60_000L) {
                lastToggle = now
                write(ctx, others)
                Handler(Looper.getMainLooper()).postDelayed({
                    try {
                        write(ctx, others + meStr)
                    } catch (_: Exception) {
                    }
                }, 800L)
            }
        } catch (_: Exception) {
        }
    }
}
