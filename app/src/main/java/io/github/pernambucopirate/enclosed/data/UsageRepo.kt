// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.pernambucopirate.enclosed.data

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import io.github.pernambucopirate.enclosed.core.DayUsage
import io.github.pernambucopirate.enclosed.core.Fmt
import io.github.pernambucopirate.enclosed.core.UsageAccumulator
import kotlin.math.min

object UsageRepo {

    private class Ev(val type: Int, val pkg: String, val cls: String, val t: Long)

    fun query(ctx: Context, start: Long, end: Long): DayUsage {
        val usm = ctx.getSystemService(UsageStatsManager::class.java) ?: return DayUsage.EMPTY
        val events: UsageEvents? = try {
            usm.queryEvents(start, end)
        } catch (e: Exception) {
            null
        }
        if (events == null) return DayUsage.EMPTY

        // 1ª passada: guarda os eventos (precisa olhar adiante para saber se a tela
        // estava ligada/desbloqueada no início da janela)
        val list = ArrayList<Ev>()
        val ev = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(ev)
            val pkg = ev.packageName ?: continue
            list.add(Ev(ev.eventType, pkg, ev.className ?: "", ev.timeStamp))
        }
        val (screenOn, unlocked) = UsageAccumulator.initialState(list.map { it.type })

        val acc = UsageAccumulator(start, screenOn, unlocked)
        for (e in list) acc.add(e.type, e.pkg, e.cls, e.t)
        return acc.finish(min(end, System.currentTimeMillis()))
    }

    fun today(ctx: Context, now: Long = System.currentTimeMillis()): DayUsage =
        query(ctx, Fmt.startOfDay(now), now)
}
