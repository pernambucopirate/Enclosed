// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.pernambucopirate.enclosed.data

import android.content.Context
import java.io.PrintWriter
import java.io.StringWriter

/** Guarda o último erro do app (para você me mandar e eu corrigir a causa). */
object CrashLog {
    private const val PREFS = "enclosed_crash"

    fun install(ctx: Context) {
        val app = ctx.applicationContext
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            save(app, e, fatal = true)
            prev?.uncaughtException(t, e)
        }
    }

    /** Erro capturado sem derrubar o app. */
    fun record(ctx: Context, e: Throwable) = save(ctx.applicationContext, e, fatal = false)

    private fun save(ctx: Context, e: Throwable, fatal: Boolean) {
        try {
            val sw = StringWriter()
            e.printStackTrace(PrintWriter(sw))
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putLong("at", System.currentTimeMillis())
                .putBoolean("fatal", fatal)
                .putString("trace", sw.toString().take(8000))
                .commit()
        } catch (_: Throwable) {
        }
    }

    class Entry(val at: Long, val fatal: Boolean, val trace: String)

    fun last(ctx: Context): Entry? {
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val trace = p.getString("trace", null) ?: return null
        return Entry(p.getLong("at", 0L), p.getBoolean("fatal", false), trace)
    }

    fun clear(ctx: Context) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    }
}
