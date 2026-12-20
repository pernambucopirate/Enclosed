// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.pernambucopirate.enclosed.data

/**
 * Controla quando mostrar a "pausa antes de abrir": só na entrada do app,
 * e não de novo se a pessoa saiu e voltou em menos de 90 segundos.
 */
object PauseGate {
    private const val GRACE_MS = 90_000L
    private val lastSeen = HashMap<String, Long>()

    @Synchronized
    fun touch(pkg: String, now: Long = System.currentTimeMillis()) {
        lastSeen[pkg] = now
    }

    /** Usuário esperou a pausa e escolheu abrir. */
    @Synchronized
    fun allow(pkg: String) {
        lastSeen[pkg] = System.currentTimeMillis()
    }

    /** Usuário desistiu: a próxima abertura pede pausa de novo. */
    @Synchronized
    fun forget(pkg: String) {
        lastSeen.remove(pkg)
    }

    @Synchronized
    fun needsPause(pkg: String, now: Long): Boolean {
        val t = lastSeen[pkg] ?: return true
        return now - t > GRACE_MS
    }
}
