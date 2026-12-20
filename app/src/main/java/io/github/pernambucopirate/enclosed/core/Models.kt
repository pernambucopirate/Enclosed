// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.pernambucopirate.enclosed.core

/** Bitmask de dias: bit 0 = segunda ... bit 6 = domingo. */
const val ALL_DAYS = 0b1111111
const val WEEKDAYS = 0b0011111
const val WEEKEND = 0b1100000

const val MINUTE_MS = 60_000L
const val HOUR_MS = 60 * MINUTE_MS
const val DAY_MS = 24 * HOUR_MS

/**
 * Período de bloqueio. start/end em minutos desde 00:00.
 * start > end = atravessa a meia-noite (ex.: 22:00–07:00).
 * start == end = dia inteiro.
 * O dia marcado é o dia em que o período COMEÇA.
 */
data class TimeWindow(
    val start: Int,
    val end: Int,
    val days: Int = ALL_DAYS,
)

data class Rule(
    val id: String,
    val name: String,
    val packages: Set<String>,
    val enabled: Boolean = true,
    /** 0 = sem limite diário. */
    val dailyLimitMin: Int = 0,
    /** true = cada app tem o limite inteiro; false = limite somado entre os apps da regra. */
    val limitPerApp: Boolean = false,
    val limitDays: Int = ALL_DAYS,
    val windows: List<TimeWindow> = emptyList(),
    /** Bloquear também os sites conhecidos dos apps da regra (ex.: Instagram → instagram.com). */
    val blockSites: Boolean = true,
    /** Sites extras digitados pelo usuário (domínios, ex.: "bet365.com"). */
    val extraSites: List<String> = emptyList(),
    /** Segundos da "pausa antes de abrir" (0 = desligada). */
    val pauseSeconds: Int = 0,
    /** Quantas vezes por dia cada app da regra pode ser aberto (0 = sem limite). */
    val maxOpens: Int = 0,
)

/** Chave usada no mapa de uso para o número de aberturas de hoje de um app. */
fun openKey(pkg: String) = "opens:$pkg"

/** Chave usada no mapa de uso para o tempo do app em janela flutuante (picture-in-picture). */
fun pipKey(pkg: String) = "pip:$pkg"

data class FocusSession(
    val packages: Set<String>,
    val until: Long,
)

/**
 * "Fique Fora do Celular": bloqueia tudo, menos os apps escolhidos (até 3) e o essencial
 * (telefone/chamadas, tela inicial, o próprio Muralha).
 */
data class Lockdown(
    val chosen: Set<String>,
    val essentials: Set<String>,
    val until: Long,
    /** true = não pode ser encerrado antes do fim. */
    val locked: Boolean,
    val startedAt: Long = 0L,
) {
    fun active(now: Long) = now < until
    fun blocks(pkg: String, now: Long) = active(now) && pkg !in chosen && pkg !in essentials
}

sealed class BlockReason {
    data class Focus(val until: Long) : BlockReason()
    data class Schedule(val ruleName: String, val until: Long) : BlockReason()
    data class Limit(val ruleName: String, val limitMin: Int, val perApp: Boolean) : BlockReason()
    data class Opens(val ruleName: String, val maxOpens: Int) : BlockReason()
    data class Lockdown(val until: Long) : BlockReason()
}

/** reason != null => bloquear. remainingMs = menor tempo restante entre os limites (quando liberado). */
data class Verdict(
    val reason: BlockReason?,
    val remainingMs: Long?,
)

data class RuleState(
    val blockedUntil: Long?,
    val usedMs: Long,
    val limitMs: Long,
    val limitReached: Boolean,
    /** Maior número de aberturas hoje entre os apps da regra. */
    val opensUsed: Int = 0,
    val maxOpens: Int = 0,
)

data class DayUsage(
    val time: Map<String, Long>,
    val opens: Map<String, Int>,
    val unlocks: Int,
) {
    companion object {
        val EMPTY = DayUsage(emptyMap(), emptyMap(), 0)
    }
}
