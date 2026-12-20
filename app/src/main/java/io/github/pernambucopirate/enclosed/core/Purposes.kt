// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.pernambucopirate.enclosed.core

/** Objetivo de uso escolhido ao abrir um app (ex.: 📚 Estudar). */
data class Purpose(
    val id: String,
    val emoji: String,
    val label: String,
    /** 0 = produtivo, 1 = neutro, 2 = lazer */
    val kind: Int,
)

object PurposeKind {
    const val PRODUTIVO = 0
    const val NEUTRO = 1
    const val LAZER = 2
    // Nomes traduzidos: Loc.kindLabel()
}

val DEFAULT_PURPOSES = listOf(
    Purpose("estudar", "📚", "", PurposeKind.PRODUTIVO),
    Purpose("trabalhar", "💼", "", PurposeKind.PRODUTIVO),
    Purpose("pesquisar", "🔎", "", PurposeKind.NEUTRO),
    Purpose("conversar", "💬", "", PurposeKind.NEUTRO),
    Purpose("lazer", "🎮", "", PurposeKind.LAZER),
    Purpose("tempo", "🌀", "", PurposeKind.LAZER),
)

object PurposeMath {
    /** Chave do mapa de uso por objetivo: "pacote|objetivo". */
    fun key(pkg: String, purposeId: String) = "$pkg|$purposeId"

    fun pkgOf(key: String) = key.substringBefore('|')
    fun purposeOf(key: String) = key.substringAfter('|')

    fun kindOf(purposeId: String, purposes: List<Purpose>): Int =
        purposes.firstOrNull { it.id == purposeId }?.kind ?: PurposeKind.NEUTRO

    /** Tempo por objetivo de um app: objetivo → ms (maior primeiro). */
    fun forApp(pkg: String, usage: Map<String, Long>): List<Pair<String, Long>> =
        usage.filterKeys { pkgOf(it) == pkg }
            .map { purposeOf(it.key) to it.value }
            .sortedByDescending { it.second }

    /** Tempo total por objetivo, somando todos os apps. */
    fun totals(usage: Map<String, Long>): List<Pair<String, Long>> {
        val out = HashMap<String, Long>()
        usage.forEach { (k, v) -> out[purposeOf(k)] = (out[purposeOf(k)] ?: 0L) + v }
        return out.entries.map { it.key to it.value }.sortedByDescending { it.second }
    }

    fun productive(usage: Map<String, Long>, purposes: List<Purpose>): Long =
        usage.entries.filter { kindOf(purposeOf(it.key), purposes) == PurposeKind.PRODUTIVO }.sumOf { it.value }
}
