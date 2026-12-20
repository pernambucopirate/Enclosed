// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.pernambucopirate.enclosed.data

import android.content.Context
import io.github.pernambucopirate.enclosed.core.Fmt
import io.github.pernambucopirate.enclosed.core.HOUR_MS

/**
 * Guarda o tempo de tela total de cada dia encerrado. O Android só mantém os eventos de uso por
 * poucos dias; com isso a meta e a sequência de dias continuam funcionando depois.
 */
object HistoryRepo {

    fun totalOf(ctx: Context, time: Map<String, Long>, home: Set<String>): Long =
        time.filterKeys { it !in home && it != ctx.packageName }.values.sum()

    /** Registra os últimos [days] dias encerrados que ainda não estão no histórico. Rodar fora da thread principal. */
    fun refresh(ctx: Context, days: Int = 6) {
        val now = System.currentTimeMillis()
        val home = Apps.homePackages(ctx)
        val today = Fmt.startOfDay(now)
        val have = Store.history
        val found = HashMap<String, Long>()
        for (i in 1..days) {
            val start = Fmt.startOfDay(Fmt.addDays(today, -i))
            val key = Fmt.dayKey(start + HOUR_MS)
            if (have.containsKey(key)) continue
            val end = Fmt.startOfDay(Fmt.addDays(start, 1))
            val u = UsageRepo.query(ctx, start, end)
            if (u.time.isEmpty()) continue // sem dados (fora da retenção do Android)
            found[key] = totalOf(ctx, u.time, home)
        }
        Store.recordHistory(found)
    }
}
