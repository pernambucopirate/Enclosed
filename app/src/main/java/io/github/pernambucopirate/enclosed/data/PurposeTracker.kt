// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.pernambucopirate.enclosed.data

/**
 * Sessão atual com objetivo (ex.: ChatGPT → Estudar). Soma o tempo enquanto o app está na tela.
 * Voltar ao app em menos de 1 minuto continua a mesma sessão, sem perguntar de novo.
 */
object PurposeTracker {
    private const val GRACE_MS = 60_000L

    private var pkg: String? = null
    private var purpose: String? = null
    private var active = false
    private var since = 0L
    private var endedAt = 0L

    @Synchronized
    fun begin(p: String, purposeId: String, now: Long = System.currentTimeMillis()) {
        flush(now)
        pkg = p
        purpose = purposeId
        active = true
        since = now
    }

    @Synchronized
    fun needsAsk(p: String, now: Long): Boolean =
        !(pkg == p && purpose != null && (active || now - endedAt < GRACE_MS))

    /** Chamado a cada troca de app em primeiro plano. */
    @Synchronized
    fun onForeground(fg: String, now: Long) {
        val cur = pkg ?: return
        if (active && fg != cur) {
            flush(now)
            active = false
            endedAt = now
        } else if (!active && fg == cur && purpose != null && now - endedAt < GRACE_MS) {
            active = true
            since = now
        }
    }

    @Synchronized
    fun tick(fg: String?, interactive: Boolean, now: Long) {
        if (!active) return
        if (fg == pkg && interactive) flush(now) else since = now
    }

    @Synchronized
    fun flush(now: Long) {
        val p = pkg
        val pu = purpose
        if (active && p != null && pu != null) {
            val dt = now - since
            if (dt in 1L..120_000L) Store.addPurposeUsage(p, pu, dt)
        }
        since = now
    }

    /** Encerra a sessão de vez (ex.: celular ficou bloqueado muito tempo): a próxima entrada pergunta de novo. */
    @Synchronized
    fun expire() {
        active = false
        endedAt = 0L
    }

    @Synchronized
    fun resetClock(now: Long) {
        since = now
    }

    @Synchronized
    fun currentPurpose(p: String): String? = if (active && pkg == p) purpose else null

    /** Objetivo da última sessão deste app (ativa ou recém-encerrada). */
    @Synchronized
    fun purposeFor(p: String): String? = if (pkg == p) purpose else null

    /** O app continua sendo usado fora da tela cheia (ex.: janela flutuante): mantém a sessão "fresca". */
    @Synchronized
    fun touch(p: String, now: Long) {
        if (pkg == p && !active) endedAt = now
    }
}
