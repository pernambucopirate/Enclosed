// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.pernambucopirate.enclosed.i18n

import android.content.Context
import io.github.pernambucopirate.enclosed.R
import io.github.pernambucopirate.enclosed.core.BlockReason

/** Textos das telas de bloqueio, no idioma escolhido. */
object Texts {

    fun quote(ctx: Context, seed: Long): String {
        val q = L.arr(ctx, R.array.quotes)
        return q[(((seed % q.size) + q.size) % q.size).toInt()]
    }

    /** Título e mensagem para a tela de bloqueio. */
    fun describe(ctx: Context, reason: BlockReason, now: Long = System.currentTimeMillis()): Pair<String, String> = when (reason) {
        is BlockReason.Lockdown ->
            L.s(ctx, R.string.lockdown_name) to L.s(ctx, R.string.block_lockdown_msg, Loc.clock(ctx, reason.until, now))

        is BlockReason.Focus ->
            L.s(ctx, R.string.block_focus_title) to L.s(ctx, R.string.block_focus_msg, Loc.clock(ctx, reason.until, now))

        is BlockReason.Schedule ->
            L.s(ctx, R.string.block_schedule_title) to
                L.s(ctx, R.string.block_schedule_msg, reason.ruleName, Loc.clock(ctx, reason.until, now))

        is BlockReason.Limit ->
            L.s(ctx, R.string.block_limit_title) to
                if (reason.perApp) L.s(ctx, R.string.block_limit_msg_app, Loc.minutesLabel(ctx, reason.limitMin))
                else L.s(ctx, R.string.block_limit_msg_rule, Loc.minutesLabel(ctx, reason.limitMin), reason.ruleName)

        is BlockReason.Opens ->
            L.s(ctx, R.string.block_opens_title) to L.s(ctx, R.string.block_opens_msg, reason.maxOpens, reason.ruleName)
    }

    /** Título e mensagem quando um site é bloqueado no navegador. */
    fun describeSite(ctx: Context, host: String, reason: BlockReason, now: Long = System.currentTimeMillis()): Pair<String, String> {
        val msg = when (reason) {
            is BlockReason.Focus -> L.s(ctx, R.string.site_focus_msg, host, Loc.clock(ctx, reason.until, now))
            is BlockReason.Lockdown -> L.s(ctx, R.string.site_lockdown_msg, Loc.clock(ctx, reason.until, now))
            is BlockReason.Schedule -> L.s(ctx, R.string.site_schedule_msg, host, reason.ruleName, Loc.clock(ctx, reason.until, now))
            is BlockReason.Limit -> L.s(ctx, R.string.site_limit_msg, Loc.minutesLabel(ctx, reason.limitMin), reason.ruleName, host)
            is BlockReason.Opens -> L.s(ctx, R.string.site_opens_msg, host, reason.ruleName)
        }
        return L.s(ctx, R.string.site_blocked_title) to msg
    }

    fun protectedScreen(ctx: Context, strictUntil: Long, now: Long = System.currentTimeMillis()): Pair<String, String> =
        L.s(ctx, R.string.protected_title) to L.s(ctx, R.string.protected_msg, Loc.clock(ctx, strictUntil, now))

    fun strictDenied(ctx: Context, strictUntil: Long): String =
        L.s(ctx, R.string.strict_denied, Loc.clock(ctx, strictUntil))
}
