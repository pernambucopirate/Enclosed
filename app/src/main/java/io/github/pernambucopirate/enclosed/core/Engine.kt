// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.pernambucopirate.enclosed.core

import kotlin.math.min

/** Regras de decisão puras (sem Android), para poderem ser testadas. */
object Engine {

    /** Se o período está ativo em [now], devolve o instante em que termina; senão null. */
    fun activeWindowEnd(w: TimeWindow, now: Long): Long? {
        val today = Fmt.dayIndex(now)
        val yesterday = (today + 6) % 7
        val m = Fmt.minuteOfDay(now)
        val dayStart = Fmt.startOfDay(now)
        val nextDayStart = Fmt.startOfDay(Fmt.addDays(dayStart, 1))
        return when {
            w.start == w.end ->
                if (Fmt.hasDay(w.days, today)) nextDayStart else null

            w.start < w.end ->
                if (Fmt.hasDay(w.days, today) && m >= w.start && m < w.end) dayStart + w.end * MINUTE_MS else null

            else -> when {
                m >= w.start && Fmt.hasDay(w.days, today) -> nextDayStart + w.end * MINUTE_MS
                m < w.end && Fmt.hasDay(w.days, yesterday) -> dayStart + w.end * MINUTE_MS
                else -> null
            }
        }
    }

    fun focusActive(focus: FocusSession?, now: Long): Boolean = focus != null && now < focus.until

    /** O app está coberto por alguma regra ativa ou sessão de foco? */
    fun isRuled(pkg: String, rules: List<Rule>, focus: FocusSession?, now: Long): Boolean {
        if (focusActive(focus, now) && focus != null && pkg in focus.packages) return true
        return rules.any { it.enabled && pkg in it.packages }
    }

    /**
     * Tempo já usado hoje que conta para o limite da regra.
     * Inclui o tempo gasto nos sites da regra pelo navegador (chaves "web:dominio").
     * [pkg] = app avaliado (modo "cada app"); [domain] = site avaliado quando não há app.
     */
    fun usedFor(r: Rule, m: Map<String, Long>, pkg: String?, domain: String?): Long {
        if (!r.limitPerApp) {
            return r.packages.sumOf { (m[it] ?: 0L) + (m[pipKey(it)] ?: 0L) } +
                Sites.ruleDomains(r).sumOf { m[Sites.key(it)] ?: 0L }
        }
        if (pkg != null) {
            val web = if (r.blockSites) Sites.domainsFor(pkg).sumOf { m[Sites.key(it)] ?: 0L } else 0L
            return (m[pkg] ?: 0L) + (m[pipKey(pkg)] ?: 0L) + web
        }
        if (domain != null) {
            val owner = Sites.ownerPackage(domain, r.packages)
            if (owner != null && r.blockSites) return usedFor(r, m, owner, null)
            return m[Sites.key(domain)] ?: 0L
        }
        return 0L
    }

    private fun evalRules(
        now: Long,
        rules: List<Rule>,
        usage: () -> Map<String, Long>,
        applies: (Rule) -> Boolean,
        usedOf: (Rule, Map<String, Long>) -> Long,
        opensPkg: String? = null,
    ): Verdict {
        var cached: Map<String, Long>? = null
        fun u(): Map<String, Long> {
            val c = cached
            if (c != null) return c
            val fresh = usage()
            cached = fresh
            return fresh
        }

        val today = Fmt.dayIndex(now)
        var schedule: BlockReason.Schedule? = null
        var limit: BlockReason.Limit? = null
        var opens: BlockReason.Opens? = null
        var remaining: Long? = null

        for (r in rules) {
            if (!r.enabled || !applies(r)) continue
            for (w in r.windows) {
                val end = activeWindowEnd(w, now) ?: continue
                val s = schedule
                if (s == null || end > s.until) schedule = BlockReason.Schedule(r.name, end)
            }
            if (r.dailyLimitMin > 0 && Fmt.hasDay(r.limitDays, today)) {
                val used = usedOf(r, u())
                val left = r.dailyLimitMin * MINUTE_MS - used
                if (left <= 0L) {
                    if (limit == null) limit = BlockReason.Limit(r.name, r.dailyLimitMin, r.limitPerApp)
                } else {
                    val cur = remaining
                    remaining = if (cur == null) left else min(cur, left)
                }
            }
            // aberturas: a contagem inclui a tentativa atual, então só passa do limite na (máx+1)ª
            if (opensPkg != null && r.maxOpens > 0 && opens == null) {
                val count = u()[openKey(opensPkg)] ?: 0L
                if (count > r.maxOpens) opens = BlockReason.Opens(r.name, r.maxOpens)
            }
        }
        val reason: BlockReason? = schedule ?: limit ?: opens
        return Verdict(reason, if (reason == null) remaining else null)
    }

    fun evaluate(
        pkg: String,
        now: Long,
        rules: List<Rule>,
        focus: FocusSession?,
        usage: () -> Map<String, Long>,
    ): Verdict {
        if (focus != null && now < focus.until && pkg in focus.packages) {
            return Verdict(BlockReason.Focus(focus.until), null)
        }
        return evalRules(
            now, rules, usage,
            applies = { pkg in it.packages },
            usedOf = { r, m -> usedFor(r, m, pkg, null) },
            opensPkg = pkg
        )
    }

    /** Mesmo cálculo de [evaluate], para um site aberto no navegador. */
    fun evaluateSite(
        host: String,
        now: Long,
        rules: List<Rule>,
        focus: FocusSession?,
        usage: () -> Map<String, Long>,
    ): Verdict {
        if (focus != null && now < focus.until &&
            focus.packages.any { p -> Sites.domainsFor(p).any { Sites.matches(host, it) } }
        ) {
            return Verdict(BlockReason.Focus(focus.until), null)
        }
        return evalRules(
            now, rules, usage,
            applies = { r -> Sites.ruleDomains(r).any { Sites.matches(host, it) } },
            usedOf = { r, m ->
                val d = Sites.ruleDomains(r).firstOrNull { Sites.matches(host, it) }
                usedFor(r, m, null, d)
            }
        )
    }

    /** Quando o bloqueio termina (para adiar notificações até lá). */
    fun reasonEnd(reason: BlockReason, now: Long): Long = when (reason) {
        is BlockReason.Focus -> reason.until
        is BlockReason.Lockdown -> reason.until
        is BlockReason.Schedule -> reason.until
        is BlockReason.Limit, is BlockReason.Opens -> Fmt.startOfDay(Fmt.addDays(Fmt.startOfDay(now), 1))
    }

    /** Já usou todas as aberturas de hoje (a próxima será bloqueada)? */
    fun opensExhausted(pkg: String, rules: List<Rule>, m: Map<String, Long>): Boolean =
        rules.any { it.enabled && it.maxOpens > 0 && pkg in it.packages && (m[openKey(pkg)] ?: 0L) >= it.maxOpens }

    fun pauseSecondsFor(pkg: String, rules: List<Rule>): Int =
        rules.filter { it.enabled && pkg in it.packages }.maxOfOrNull { it.pauseSeconds } ?: 0

    /** Todos os pacotes que devem estar bloqueados agora (usado pelo modo Device Owner). */
    fun blockedNow(
        rules: List<Rule>,
        focus: FocusSession?,
        now: Long,
        usage: () -> Map<String, Long>,
    ): Set<String> {
        val all = HashSet<String>()
        rules.filter { it.enabled }.forEach { all.addAll(it.packages) }
        if (focus != null && now < focus.until) all.addAll(focus.packages)
        var cached: Map<String, Long>? = null
        val lazyUsage: () -> Map<String, Long> = {
            val c = cached
            if (c != null) c else usage().also { cached = it }
        }
        return all.filter { evaluate(it, now, rules, focus, lazyUsage).reason != null }.toSet()
    }

    fun ruleState(r: Rule, now: Long, usage: Map<String, Long>): RuleState {
        val until = if (r.enabled) r.windows.mapNotNull { activeWindowEnd(it, now) }.maxOrNull() else null
        val limitActive = r.enabled && r.dailyLimitMin > 0 && Fmt.hasDay(r.limitDays, Fmt.dayIndex(now))
        val used: Long = if (r.limitPerApp) {
            val perApp = r.packages.map { usedFor(r, usage, it, null) }
            val loose = r.extraSites
                .filter { Sites.ownerPackage(it, r.packages) == null }
                .map { usage[Sites.key(it)] ?: 0L }
            (perApp + loose).maxOrNull() ?: 0L
        } else {
            usedFor(r, usage, null, null)
        }
        val limitMs = if (limitActive) r.dailyLimitMin * MINUTE_MS else 0L
        val opensUsed = r.packages.maxOfOrNull { (usage[openKey(it)] ?: 0L).toInt() } ?: 0
        return RuleState(until, used, limitMs, limitActive && used >= limitMs, opensUsed, if (r.enabled) r.maxOpens else 0)
    }

    /**
     * Durante o Modo Rígido só é permitido deixar a regra igual ou MAIS restrita.
     */
    fun isTightening(old: Rule, new: Rule): Boolean {
        if (!new.packages.containsAll(old.packages)) return false
        if (old.enabled && !new.enabled) return false
        if (old.dailyLimitMin > 0) {
            if (new.dailyLimitMin <= 0 || new.dailyLimitMin > old.dailyLimitMin) return false
            if (!old.limitPerApp && new.limitPerApp) return false
            if ((new.limitDays and old.limitDays) != old.limitDays) return false
        }
        if (!new.windows.containsAll(old.windows)) return false
        if (old.blockSites && !new.blockSites) return false
        if (!new.extraSites.containsAll(old.extraSites)) return false
        if (new.pauseSeconds < old.pauseSeconds) return false
        if (old.maxOpens > 0 && (new.maxOpens <= 0 || new.maxOpens > old.maxOpens)) return false
        return true
    }
}
