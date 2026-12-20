// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.pernambucopirate.enclosed.data

import android.content.Context
import io.github.pernambucopirate.enclosed.core.Sites
import io.github.pernambucopirate.enclosed.core.openKey
import io.github.pernambucopirate.enclosed.core.pipKey

/**
 * Uso de hoje (apps + sites no navegador) com cache curto, compartilhado pelos serviços.
 * Sites entram com a chave "web:dominio".
 */
object UsageCache {
    private var apps: Map<String, Long> = emptyMap()
    private var at = 0L

    @Synchronized
    fun get(ctx: Context, now: Long = System.currentTimeMillis()): Map<String, Long> {
        if (now - at > 4_000L || now < at) {
            apps = UsageRepo.today(ctx, now).time
            at = now
        }
        val web = Store.siteUsageToday()
        val opens = Store.opensToday()
        val pip = Store.pipUsageToday()
        if (web.isEmpty() && opens.isEmpty() && pip.isEmpty()) return apps
        val out = HashMap(apps)
        web.forEach { (d, ms) -> out[Sites.key(d)] = ms }
        opens.forEach { (p, n) -> out[openKey(p)] = n.toLong() }
        pip.forEach { (p, ms) -> out[pipKey(p)] = ms }
        return out
    }

    @Synchronized
    fun invalidate() {
        at = 0L
    }
}
