// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.pernambucopirate.enclosed.i18n

import android.content.Context
import android.text.format.DateFormat
import io.github.pernambucopirate.enclosed.R
import io.github.pernambucopirate.enclosed.core.ALL_DAYS
import io.github.pernambucopirate.enclosed.core.Fmt
import io.github.pernambucopirate.enclosed.core.MINUTE_MS
import io.github.pernambucopirate.enclosed.core.Purpose
import io.github.pernambucopirate.enclosed.core.PurposeKind
import io.github.pernambucopirate.enclosed.core.TimeWindow
import io.github.pernambucopirate.enclosed.core.WEEKDAYS
import io.github.pernambucopirate.enclosed.core.WEEKEND
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Formatação de horas, durações e dias no idioma escolhido. */
object Loc {

    private fun locale(ctx: Context): Locale {
        val c = L.ctx(ctx)
        @Suppress("DEPRECATION")
        return c.resources.configuration.locale ?: Locale.getDefault()
    }

    private fun pattern(ctx: Context, skeleton: String): String =
        DateFormat.getBestDateTimePattern(locale(ctx), skeleton)

    /** "14:30" ou "2:30 PM", conforme o idioma e o ajuste de 24 h do aparelho. */
    fun time(ctx: Context, t: Long): String {
        val sk = if (DateFormat.is24HourFormat(ctx)) "Hm" else "hm"
        return SimpleDateFormat(pattern(ctx, sk), locale(ctx)).format(Date(t))
    }

    /** Hora de hoje, "amanhã às X" ou "dia/mês às X". */
    fun clock(ctx: Context, t: Long, now: Long = System.currentTimeMillis()): String {
        val today = Fmt.startOfDay(now)
        val day = Fmt.startOfDay(t)
        val hm = time(ctx, t)
        return when (day) {
            today -> hm
            Fmt.startOfDay(Fmt.addDays(today, 1)) -> L.s(ctx, R.string.fmt_tomorrow_at, hm)
            else -> L.s(ctx, R.string.fmt_date_at, SimpleDateFormat(pattern(ctx, "dMMM"), locale(ctx)).format(Date(t)), hm)
        }
    }

    /** Minutos desde 00:00 → horário. */
    fun hm(ctx: Context, minutes: Int): String {
        val c = Calendar.getInstance()
        c.set(Calendar.HOUR_OF_DAY, minutes / 60)
        c.set(Calendar.MINUTE, minutes % 60)
        return time(ctx, c.timeInMillis)
    }

    fun duration(ctx: Context, ms: Long): String {
        if (ms <= 0L) return L.s(ctx, R.string.fmt_min, 0)
        if (ms < MINUTE_MS) return L.s(ctx, R.string.fmt_less_than_min)
        return minutesLabel(ctx, (ms / MINUTE_MS).toInt())
    }

    fun minutesLabel(ctx: Context, min: Int): String {
        val h = min / 60
        val m = min % 60
        return when {
            h == 0 -> L.s(ctx, R.string.fmt_min, m)
            m == 0 -> L.s(ctx, R.string.fmt_h, h)
            else -> L.s(ctx, R.string.fmt_h_min, h, m)
        }
    }

    /** Prazo longo: "3 dias" quando é múltiplo de dia, senão horas/minutos. */
    fun span(ctx: Context, ms: Long): String {
        val day = 24 * 60 * MINUTE_MS
        if (ms >= day && ms % day == 0L) {
            val n = (ms / day).toInt()
            return L.ctx(ctx).resources.getQuantityString(R.plurals.fmt_days, n, n)
        }
        return minutesLabel(ctx, (ms / MINUTE_MS).toInt())
    }

    /** Segunda = 0 … domingo = 6 */
    fun dayShort(ctx: Context, idx: Int): String = L.arr(ctx, R.array.days_short)[idx]

    fun days(ctx: Context, mask: Int): String = when (mask and ALL_DAYS) {
        ALL_DAYS -> L.s(ctx, R.string.fmt_every_day)
        WEEKDAYS -> L.s(ctx, R.string.fmt_weekdays)
        WEEKEND -> L.s(ctx, R.string.fmt_weekend)
        0 -> L.s(ctx, R.string.fmt_no_days)
        else -> (0..6).filter { Fmt.hasDay(mask, it) }.joinToString(", ") { dayShort(ctx, it) }
    }

    fun window(ctx: Context, w: TimeWindow): String =
        if (w.start == w.end) L.s(ctx, R.string.fmt_all_day) else "${hm(ctx, w.start)} – ${hm(ctx, w.end)}"

    fun todayLabel(ctx: Context): String =
        SimpleDateFormat(pattern(ctx, "EEEEdMMMM"), locale(ctx)).format(Date())
            .replaceFirstChar { it.uppercase() }

    fun purposeLabel(ctx: Context, p: Purpose?): String {
        if (p == null) return L.s(ctx, R.string.purpose_other)
        if (p.label.isNotBlank()) return p.label
        return when (p.id) {
            "estudar" -> L.s(ctx, R.string.purpose_study)
            "trabalhar" -> L.s(ctx, R.string.purpose_work)
            "pesquisar" -> L.s(ctx, R.string.purpose_research)
            "conversar" -> L.s(ctx, R.string.purpose_chat)
            "lazer" -> L.s(ctx, R.string.purpose_leisure)
            "tempo" -> L.s(ctx, R.string.purpose_kill_time)
            else -> L.s(ctx, R.string.purpose_other)
        }
    }

    fun kindLabel(ctx: Context, kind: Int): String = when (kind) {
        PurposeKind.PRODUTIVO -> L.s(ctx, R.string.kind_productive)
        PurposeKind.LAZER -> L.s(ctx, R.string.kind_leisure)
        else -> L.s(ctx, R.string.kind_neutral)
    }
}
