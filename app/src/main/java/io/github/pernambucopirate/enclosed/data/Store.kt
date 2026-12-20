// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.pernambucopirate.enclosed.data

import io.github.pernambucopirate.enclosed.R
import io.github.pernambucopirate.enclosed.i18n.Loc
import io.github.pernambucopirate.enclosed.i18n.L
import io.github.pernambucopirate.enclosed.i18n.Texts
import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import android.service.quicksettings.TileService
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.pernambucopirate.enclosed.core.Engine
import io.github.pernambucopirate.enclosed.core.FocusSession
import io.github.pernambucopirate.enclosed.core.Lockdown
import io.github.pernambucopirate.enclosed.core.Fmt
import io.github.pernambucopirate.enclosed.core.DEFAULT_PURPOSES
import io.github.pernambucopirate.enclosed.core.MINUTE_MS
import io.github.pernambucopirate.enclosed.core.Purpose
import io.github.pernambucopirate.enclosed.core.PurposeMath
import io.github.pernambucopirate.enclosed.core.Rule
import io.github.pernambucopirate.enclosed.service.FocusTileService
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.abs
import kotlin.math.max

/**
 * Estado do app (regras, foco, Modo Rígido, ajustes e contadores do dia).
 * Fica em memória e é salvo em SharedPreferences. Os serviços rodam no mesmo processo e leem daqui.
 */
object Store {
    private const val PREFS = "enclosed"
    private lateinit var prefs: SharedPreferences
    private lateinit var appCtx: Context

    var rules by mutableStateOf<List<Rule>>(emptyList())
        private set
    var focus by mutableStateOf<FocusSession?>(null)
        private set
    var strictUntil by mutableLongStateOf(0L)
        private set
    var lockdown by mutableStateOf<Lockdown?>(null)
        private set

    // ---- ajustes ----
    var hideNotifications by mutableStateOf(true)
        private set
    var dailyGoalMin by mutableIntStateOf(0)
        private set
    var focusMinutes by mutableIntStateOf(25)
        private set
    var lastFocusPackages by mutableStateOf<Set<String>>(emptySet())
        private set

    // ---- contadores do dia ----
    private var counterDay by mutableStateOf("")
    private var blockCounts by mutableStateOf<Map<String, Int>>(emptyMap())
    private var pauseQuits by mutableIntStateOf(0)
    private var siteUsage: Map<String, Long> = emptyMap()
    private var opens: Map<String, Int> = emptyMap()
    private var pipUsage: Map<String, Long> = emptyMap()

    // ---- objetivos de uso ----
    var purposes by mutableStateOf(DEFAULT_PURPOSES)
        private set
    /** Apps que perguntam o objetivo ao abrir. */
    var purposeApps by mutableStateOf<Set<String>>(emptySet())
        private set
    /** Apps com objetivo fixo (sem perguntar): pacote → objetivo. */
    var fixedPurposes by mutableStateOf<Map<String, String>>(emptyMap())
        private set
    /** Descontar o tempo produtivo da meta diária de tela. */
    var discountProductive by mutableStateOf(true)
        private set
    private var purposeDay = ""
    /** Hoje: "pacote|objetivo" → ms */
    private var purposeToday by mutableStateOf<Map<String, Long>>(emptyMap())
    /** Dias anteriores: "yyyyMMdd|pacote|objetivo" → ms (até 90 dias) */
    private var purposeHistory by mutableStateOf<Map<String, Long>>(emptyMap())

    // ---- histórico de tempo de tela por dia (para meta e sequência) ----
    var history by mutableStateOf<Map<String, Long>>(emptyMap())
        private set

    private val listeners = CopyOnWriteArrayList<() -> Unit>()

    fun init(ctx: Context) {
        appCtx = ctx.applicationContext
        prefs = appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        rules = Codec.rulesFrom(prefs.getString("rules", null))
        focus = Codec.focusFrom(prefs.getString("focus", null))
        strictUntil = prefs.getLong("strictUntil", 0L)
        lockdown = Codec.lockdownFrom(prefs.getString("lockdown", null))
        hideNotifications = prefs.getBoolean("hideNotifications", true)
        dailyGoalMin = prefs.getInt("dailyGoalMin", 0)
        focusMinutes = prefs.getInt("focusMinutes", 25)
        lastFocusPackages = Codec.setFrom(prefs.getString("lastFocusPackages", null))
        counterDay = prefs.getString("blockDay", "") ?: ""
        blockCounts = Codec.countsFrom(prefs.getString("blockCounts", null))
        pauseQuits = prefs.getInt("pauseQuits", 0)
        siteUsage = Codec.longsFrom(prefs.getString("siteUsage", null))
        opens = Codec.countsFrom(prefs.getString("opens", null))
        history = Codec.longsFrom(prefs.getString("history", null))
        // v2: o cálculo de tempo de tela passou a ignorar tela apagada/bloqueada — refaz o histórico
        if (prefs.getInt("historyVer", 1) < 2) {
            history = emptyMap()
            prefs.edit().remove("history").putInt("historyVer", 2).apply()
        }
        purposes = Codec.purposesFrom(prefs.getString("purposes", null)) ?: DEFAULT_PURPOSES
        purposeApps = Codec.setFrom(prefs.getString("purposeApps", null))
        fixedPurposes = Codec.stringsFrom(prefs.getString("fixedPurposes", null))
        pipUsage = Codec.longsFrom(prefs.getString("pipUsage", null))
        discountProductive = prefs.getBoolean("discountProductive", true)
        purposeDay = prefs.getString("purposeDay", "") ?: ""
        purposeToday = Codec.longsFrom(prefs.getString("purposeToday", null))
        purposeHistory = Codec.longsFrom(prefs.getString("purposeHistory", null))
    }

    fun addListener(l: () -> Unit) {
        listeners.add(l)
    }

    fun removeListener(l: () -> Unit) {
        listeners.remove(l)
    }

    private fun changed() {
        listeners.forEach { it() }
    }

    fun isStrict(now: Long = System.currentTimeMillis()): Boolean = now < strictUntil

    // ---------- Regras ----------

    /** Salva/atualiza a regra. Devolve mensagem de erro ou null se deu certo. */
    fun upsertRule(r: Rule): String? {
        val old = rules.firstOrNull { it.id == r.id }
        if (old != null && isStrict() && !Engine.isTightening(old, r)) return Texts.strictDenied(appCtx, strictUntil)
        rules = if (old == null) rules + r else rules.map { if (it.id == r.id) r else it }
        prefs.edit().putString("rules", Codec.rulesTo(rules)).apply()
        changed()
        return null
    }

    fun deleteRule(id: String): String? {
        if (isStrict()) return L.s(appCtx, R.string.strict_no_delete, Loc.clock(appCtx, strictUntil))
        rules = rules.filterNot { it.id == id }
        prefs.edit().putString("rules", Codec.rulesTo(rules)).apply()
        changed()
        return null
    }

    fun setRuleEnabled(id: String, enabled: Boolean): String? {
        val r = rules.firstOrNull { it.id == id } ?: return null
        return upsertRule(r.copy(enabled = enabled))
    }

    // ---------- Foco ----------

    fun startFocus(pkgs: Set<String>, minutes: Int) {
        val now = System.currentTimeMillis()
        val cur = focus?.takeIf { it.until > now }
        val newUntil = now + minutes * MINUTE_MS
        focus = if (cur != null && isStrict(now)) {
            // no Modo Rígido um novo foco só pode somar, nunca encurtar
            FocusSession(cur.packages + pkgs, max(cur.until, newUntil))
        } else {
            FocusSession(pkgs, newUntil)
        }
        focusMinutes = minutes
        lastFocusPackages = pkgs
        prefs.edit()
            .putString("focus", Codec.focusTo(focus))
            .putInt("focusMinutes", minutes)
            .putString("lastFocusPackages", Codec.setTo(pkgs))
            .apply()
        changed()
        refreshTile()
    }

    fun cancelFocus(): String? {
        if (isStrict()) return L.s(appCtx, R.string.strict_no_cancel_focus)
        focus = null
        prefs.edit().remove("focus").apply()
        changed()
        refreshTile()
        return null
    }

    // ---------- Fique Fora do Celular ----------

    fun lockdownActive(now: Long = System.currentTimeMillis()): Lockdown? = lockdown?.takeIf { it.active(now) }

    fun lockdownBlocks(pkg: String, now: Long = System.currentTimeMillis()): Boolean =
        lockdown?.blocks(pkg, now) ?: false

    fun startLockdown(chosen: Set<String>, essentials: Set<String>, minutes: Int, locked: Boolean, saver: Boolean = false) {
        val now = System.currentTimeMillis()
        val cur = lockdownActive(now)
        // economia de bateria: liga junto e lembra que fomos nós (para desligar só nesse caso)
        if (saver && !BatterySaver.isOn(appCtx) && BatterySaver.set(appCtx, true)) {
            prefs.edit().putBoolean("lockdownSaver", true).apply()
        }
        val until = now + minutes * MINUTE_MS
        // com um modo já travado (ou no Modo Rígido), só dá para estender e nunca liberar mais apps
        val l = if (cur != null && (cur.locked || isStrict(now))) {
            Lockdown(cur.chosen.intersect(chosen).ifEmpty { cur.chosen }, cur.essentials, max(cur.until, until), true, cur.startedAt)
        } else if (cur != null) {
            Lockdown(chosen, essentials, until, locked, cur.startedAt)
        } else {
            Lockdown(chosen, essentials, until, locked, now)
        }
        lockdown = l
        prefs.edit().putString("lockdown", Codec.lockdownTo(l)).apply()
        changed()
    }

    /** Desliga a Economia de bateria se foi o "Fique Fora do Celular" que ligou e o modo já acabou. */
    fun restoreSaverIfEnded() {
        if (!prefs.getBoolean("lockdownSaver", false)) return
        if (lockdownActive() != null) return
        BatterySaver.set(appCtx, false)
        prefs.edit().remove("lockdownSaver").apply()
    }

    /** Limpa um modo que já terminou (depois do "Pronto!"). */
    fun clearEndedLockdown() {
        val cur = lockdown ?: return
        if (cur.active(System.currentTimeMillis())) return
        restoreSaverIfEnded()
        lockdown = null
        prefs.edit().remove("lockdown").apply()
        changed()
    }

    fun cancelLockdown(): String? {
        val cur = lockdownActive() ?: return null
        if (cur.locked) return L.s(appCtx, R.string.lockdown_locked_until, Loc.clock(appCtx, cur.until))
        if (isStrict()) return L.s(appCtx, R.string.strict_no_end_lockdown)
        lockdown = null
        prefs.edit().remove("lockdown").apply()
        restoreSaverIfEnded()
        changed()
        return null
    }

    /** Apps usados pelo atalho de foco das Configurações rápidas. */
    fun quickFocusPackages(): Set<String> =
        lastFocusPackages.ifEmpty { rules.filter { it.enabled }.flatMap { it.packages }.toSet() }

    private fun refreshTile() {
        try {
            TileService.requestListeningState(appCtx, ComponentName(appCtx, FocusTileService::class.java))
        } catch (_: Exception) {
        }
    }

    // ---------- Ajustes ----------

    fun setHideNotifications(v: Boolean): String? {
        if (!v && isStrict()) return L.s(appCtx, R.string.strict_no_show_notifs)
        hideNotifications = v
        prefs.edit().putBoolean("hideNotifications", v).apply()
        changed()
        return null
    }

    fun setDailyGoal(min: Int) {
        dailyGoalMin = min
        prefs.edit().putInt("dailyGoalMin", min).apply()
    }

    // ---------- Modo Rígido ----------

    /** Só estende, nunca encurta. */
    fun activateStrict(durationMs: Long) {
        val now = System.currentTimeMillis()
        strictUntil = max(strictUntil, now + durationMs)
        prefs.edit().putLong("strictUntil", strictUntil).apply()
        changed()
    }

    // ---------- Anti-truque do relógio ----------

    fun recordClockOffset() {
        prefs.edit().putLong("clockOffset", System.currentTimeMillis() - SystemClock.elapsedRealtime()).apply()
    }

    /**
     * Chamado quando a data/hora do sistema muda. Se o relógio pulou (ex.: alguém adiantou
     * a hora para fugir do Modo Rígido), empurra os prazos na mesma quantidade.
     */
    fun onClockChanged() {
        val newOffset = System.currentTimeMillis() - SystemClock.elapsedRealtime()
        val oldOffset = prefs.getLong("clockOffset", newOffset)
        val delta = newOffset - oldOffset
        val e = prefs.edit().putLong("clockOffset", newOffset)
        if (abs(delta) > 5_000L) {
            val oldNow = System.currentTimeMillis() - delta
            if (strictUntil > oldNow) {
                strictUntil += delta
                e.putLong("strictUntil", strictUntil)
            }
            val ld = lockdown
            if (ld != null && ld.until > oldNow) {
                val moved = ld.copy(until = ld.until + delta)
                lockdown = moved
                e.putString("lockdown", Codec.lockdownTo(moved))
            }
            val f = focus
            if (f != null && f.until > oldNow) {
                val moved = f.copy(until = f.until + delta)
                focus = moved
                e.putString("focus", Codec.focusTo(moved))
            }
        }
        e.apply()
        changed()
    }

    // ---------- Contadores do dia ----------

    private fun rollDay() {
        val day = Fmt.dayKey(System.currentTimeMillis())
        if (day == counterDay) return
        counterDay = day
        blockCounts = emptyMap()
        pauseQuits = 0
        siteUsage = emptyMap()
        opens = emptyMap()
        pipUsage = emptyMap()
        prefs.edit()
            .remove("opens")
            .remove("pipUsage")
            .putString("blockDay", day)
            .remove("blockCounts")
            .putInt("pauseQuits", 0)
            .remove("siteUsage")
            .apply()
    }

    fun countBlock(key: String) {
        rollDay()
        blockCounts = blockCounts + (key to ((blockCounts[key] ?: 0) + 1))
        prefs.edit().putString("blockCounts", Codec.countsTo(blockCounts)).apply()
    }

    fun blocksToday(): Map<String, Int> =
        if (counterDay == Fmt.dayKey(System.currentTimeMillis())) blockCounts else emptyMap()

    fun countPauseQuit() {
        rollDay()
        pauseQuits += 1
        prefs.edit().putInt("pauseQuits", pauseQuits).apply()
    }

    fun pauseQuitsToday(): Int =
        if (counterDay == Fmt.dayKey(System.currentTimeMillis())) pauseQuits else 0

    /** Tempo de um app em janela flutuante (picture-in-picture). */
    @Synchronized
    fun addPipUsage(pkg: String, ms: Long) {
        if (ms <= 0L) return
        rollDay()
        pipUsage = pipUsage + (pkg to ((pipUsage[pkg] ?: 0L) + ms))
        prefs.edit().putString("pipUsage", Codec.longsTo(pipUsage)).apply()
    }

    @Synchronized
    fun pipUsageToday(): Map<String, Long> =
        if (counterDay == Fmt.dayKey(System.currentTimeMillis())) pipUsage else emptyMap()

    /** Conta uma abertura (ou tentativa) de um app com limite de aberturas. */
    @Synchronized
    fun countOpen(pkg: String) {
        rollDay()
        opens = opens + (pkg to ((opens[pkg] ?: 0) + 1))
        prefs.edit().putString("opens", Codec.countsTo(opens)).apply()
    }

    @Synchronized
    fun opensToday(): Map<String, Int> =
        if (counterDay == Fmt.dayKey(System.currentTimeMillis())) opens else emptyMap()

    @Synchronized
    fun addSiteUsage(domain: String, ms: Long) {
        if (ms <= 0L) return
        rollDay()
        siteUsage = siteUsage + (domain to ((siteUsage[domain] ?: 0L) + ms))
        prefs.edit().putString("siteUsage", Codec.longsTo(siteUsage)).apply()
    }

    @Synchronized
    fun siteUsageToday(): Map<String, Long> =
        if (counterDay == Fmt.dayKey(System.currentTimeMillis())) siteUsage else emptyMap()

    // ---------- Objetivos de uso ----------

    fun updatePurposes(list: List<Purpose>) {
        purposes = list
        prefs.edit().putString("purposes", Codec.purposesTo(list)).apply()
    }

    fun updateFixedPurposes(map: Map<String, String>) {
        fixedPurposes = map
        prefs.edit().putString("fixedPurposes", Codec.stringsTo(map)).apply()
    }

    fun updatePurposeApps(apps: Set<String>) {
        purposeApps = apps
        prefs.edit().putString("purposeApps", Codec.setTo(apps)).apply()
    }

    fun updateDiscountProductive(v: Boolean) {
        discountProductive = v
        prefs.edit().putBoolean("discountProductive", v).apply()
    }

    private fun rollPurposeDay() {
        val today = Fmt.dayKey(System.currentTimeMillis())
        if (purposeDay == today) return
        if (purposeDay.isNotEmpty() && purposeToday.isNotEmpty()) {
            val merged = HashMap(purposeHistory)
            purposeToday.forEach { (k, v) -> merged[purposeDay + "|" + k] = v }
            val cutoff = Fmt.dayKey(Fmt.addDays(System.currentTimeMillis(), -90))
            purposeHistory = merged.filterKeys { it.substringBefore('|') >= cutoff }
            prefs.edit().putString("purposeHistory", Codec.longsTo(purposeHistory)).apply()
        }
        purposeDay = today
        purposeToday = emptyMap()
        prefs.edit().putString("purposeDay", today).remove("purposeToday").apply()
    }

    fun addPurposeUsage(pkg: String, purposeId: String, ms: Long) {
        if (ms <= 0L) return
        rollPurposeDay()
        val k = PurposeMath.key(pkg, purposeId)
        purposeToday = purposeToday + (k to ((purposeToday[k] ?: 0L) + ms))
        prefs.edit().putString("purposeToday", Codec.longsTo(purposeToday)).apply()
    }

    /** Uso por objetivo num dia ("pacote|objetivo" → ms). */
    fun purposeUsageOn(day: String): Map<String, Long> {
        if (day == purposeDay) return purposeToday
        val prefix = "$day|"
        return purposeHistory.filterKeys { it.startsWith(prefix) }.mapKeys { it.key.removePrefix(prefix) }
    }

    fun purposeUsageToday(): Map<String, Long> = purposeUsageOn(Fmt.dayKey(System.currentTimeMillis()))

    fun productiveOn(day: String): Long = PurposeMath.productive(purposeUsageOn(day), purposes)

    /** Histórico de tempo de tela já descontando o tempo produtivo (se o ajuste estiver ligado). */
    fun effectiveHistory(): Map<String, Long> =
        if (!discountProductive) history
        else history.mapValues { (day, total) -> (total - productiveOn(day)).coerceAtLeast(0L) }

    // ---------- Histórico ----------

    private val main = android.os.Handler(android.os.Looper.getMainLooper())

    fun recordHistory(entries: Map<String, Long>) {
        if (entries.isEmpty()) return
        if (android.os.Looper.myLooper() != android.os.Looper.getMainLooper()) {
            main.post { recordHistory(entries) }
            return
        }
        val merged = HashMap(history)
        merged.putAll(entries)
        val trimmed = merged.entries.sortedByDescending { it.key }.take(90).associate { it.key to it.value }
        history = trimmed
        prefs.edit().putString("history", Codec.longsTo(trimmed)).apply()
    }

    // ---------- Device Owner ----------

    var ownerSuspended: Set<String>
        get() = HashSet(prefs.getStringSet("ownerSuspended", emptySet()) ?: emptySet())
        set(value) {
            prefs.edit().putStringSet("ownerSuspended", HashSet(value)).apply()
        }
}
