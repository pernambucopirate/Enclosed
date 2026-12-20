// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.pernambucopirate.enclosed.core

import kotlin.math.roundToInt

/** Cálculos do resumo semanal e da meta diária de tempo de tela. */
object Weekly {

    /** totals[0] = ontem, totals[1] = anteontem... null = dia sem dados. */
    fun streak(totals: List<Long?>, goalMs: Long): Int {
        if (goalMs <= 0L) return 0
        var n = 0
        for (t in totals) {
            if (t == null || t > goalMs) break
            n++
        }
        return n
    }

    fun daysWithin(totals: List<Long?>, goalMs: Long): Int =
        if (goalMs <= 0L) 0 else totals.count { it != null && it <= goalMs }

    /** Variação percentual (arredondada) de [cur] em relação a [prev]; null se não dá para comparar. */
    fun changePct(cur: Long, prev: Long): Int? =
        if (prev <= 0L) null else (((cur - prev).toDouble() * 100.0) / prev.toDouble()).roundToInt()

    /** Lista do histórico a partir de ontem, voltando [days] dias. */
    fun backFromYesterday(history: Map<String, Long>, now: Long, days: Int): List<Long?> {
        val out = ArrayList<Long?>()
        val today = Fmt.startOfDay(now)
        for (i in 1..days) {
            val key = Fmt.dayKey(Fmt.startOfDay(Fmt.addDays(today, -i)) + HOUR_MS)
            out.add(history[key])
        }
        return out
    }
}
