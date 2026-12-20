// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.pernambucopirate.enclosed.core

/**
 * Calcula o tempo em primeiro plano por app a partir da sequência de eventos do UsageStatsManager.
 *
 * Só conta tempo de TELA DE VERDADE: tela ligada e celular desbloqueado. Apps que ficam "abertos"
 * por cima da tela de bloqueio ou com a tela apagada (ex.: Moto Unplugged durante a noite, despertador,
 * tela de chamada) não somam tempo.
 */
class UsageAccumulator(
    private val start: Long,
    initialScreenOn: Boolean = true,
    initialUnlocked: Boolean = true,
) {

    companion object {
        const val RESUMED = 1          // UsageEvents.Event.ACTIVITY_RESUMED
        const val PAUSED = 2           // UsageEvents.Event.ACTIVITY_PAUSED
        const val SCREEN_ON = 15       // UsageEvents.Event.SCREEN_INTERACTIVE
        const val SCREEN_OFF = 16      // UsageEvents.Event.SCREEN_NON_INTERACTIVE
        const val KEYGUARD_SHOWN = 17  // UsageEvents.Event.KEYGUARD_SHOWN (bloqueou)
        const val KEYGUARD_HIDDEN = 18 // UsageEvents.Event.KEYGUARD_HIDDEN (desbloqueou)
        const val SHUTDOWN = 26        // UsageEvents.Event.DEVICE_SHUTDOWN

        /**
         * Estado no início da janela, deduzido do primeiro evento de cada tipo:
         * se o primeiro evento de tela é "ligou", ela estava desligada no início; etc.
         * Recebe os tipos de evento em ordem.
         */
        fun initialState(types: List<Int>): Pair<Boolean, Boolean> {
            val firstScreen = types.firstOrNull { it == SCREEN_ON || it == SCREEN_OFF }
            val firstLock = types.firstOrNull { it == KEYGUARD_SHOWN || it == KEYGUARD_HIDDEN }
            val screenOn = firstScreen != SCREEN_ON          // primeiro foi "ligou" => estava desligada
            val unlocked = firstLock != KEYGUARD_HIDDEN      // primeiro foi "desbloqueou" => estava bloqueado
            return screenOn to unlocked
        }
    }

    private val time = HashMap<String, Long>()
    private val opens = HashMap<String, Int>()
    private val seen = HashSet<String>()
    private var unlocks = 0

    private var screenOn = initialScreenOn
    private var unlocked = initialUnlocked
    private var active = initialScreenOn && initialUnlocked
    /** Desde quando está ativo sem interrupção (só vale enquanto active). */
    private var activeFrom = start
    private var anyResume = false

    private var cur: String? = null
    private val curClasses = HashSet<String>()
    private var countingSince: Long? = null
    private var lastOpened: String? = null
    /** Quando cada app saiu da tela (para ignorar "voltei rapidinho" na contagem de aberturas). */
    private val lastLeft = HashMap<String, Long>()

    fun add(type: Int, pkg: String, cls: String, t: Long) {
        when (type) {
            RESUMED -> {
                anyResume = true
                if (pkg != cur) {
                    stopCount(t)
                    cur?.let { lastLeft[it] = t }
                    cur = pkg
                    curClasses.clear()
                    if (active) {
                        val left = lastLeft[pkg]
                        val quickReturn = left != null && t - left < 60_000L
                        if (pkg != lastOpened && !quickReturn) opens[pkg] = (opens[pkg] ?: 0) + 1
                        lastOpened = pkg
                    }
                    if (active) countingSince = t
                }
                curClasses.add(cls)
                seen.add(pkg)
            }

            PAUSED -> {
                if (pkg == cur) {
                    curClasses.remove(cls)
                    if (curClasses.isEmpty()) {
                        stopCount(t)
                        lastLeft[pkg] = t
                        cur = null
                    }
                } else if (cur == null && !anyResume && pkg !in seen && active) {
                    // estava aberto (e com tela ativa) desde antes do início da janela consultada
                    addTime(pkg, t - activeFrom)
                }
                seen.add(pkg)
            }

            SCREEN_ON -> {
                screenOn = true
                updateActive(t)
            }

            SCREEN_OFF -> {
                screenOn = false
                updateActive(t)
                lastOpened = null
            }

            KEYGUARD_SHOWN -> {
                unlocked = false
                updateActive(t)
            }

            KEYGUARD_HIDDEN -> {
                unlocks++
                unlocked = true
                updateActive(t)
            }

            SHUTDOWN -> {
                stopCount(t)
                cur = null
                curClasses.clear()
            }
        }
    }

    private fun updateActive(t: Long) {
        val now = screenOn && unlocked
        if (now == active) return
        active = now
        if (now) {
            activeFrom = t
            if (cur != null) countingSince = t
        } else {
            stopCount(t)
        }
    }

    private fun stopCount(t: Long) {
        val c = cur
        val s = countingSince
        if (c != null && s != null) addTime(c, t - s)
        countingSince = null
    }

    private fun addTime(p: String, d: Long) {
        if (d > 0L) time[p] = (time[p] ?: 0L) + d
    }

    fun finish(end: Long): DayUsage {
        stopCount(end)
        return DayUsage(HashMap(time), HashMap(opens), unlocks)
    }
}
