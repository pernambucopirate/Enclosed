// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.pernambucopirate.enclosed.core

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object Fmt {
    fun startOfDay(t: Long): Long {
        val c = Calendar.getInstance()
        c.timeInMillis = t
        c.set(Calendar.HOUR_OF_DAY, 0)
        c.set(Calendar.MINUTE, 0)
        c.set(Calendar.SECOND, 0)
        c.set(Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }

    fun addDays(t: Long, n: Int): Long {
        val c = Calendar.getInstance()
        c.timeInMillis = t
        c.add(Calendar.DAY_OF_YEAR, n)
        return c.timeInMillis
    }

    /** Segunda = 0 ... domingo = 6 */
    fun dayIndex(t: Long): Int {
        val c = Calendar.getInstance()
        c.timeInMillis = t
        return (c.get(Calendar.DAY_OF_WEEK) + 5) % 7
    }

    fun minuteOfDay(t: Long): Int {
        val c = Calendar.getInstance()
        c.timeInMillis = t
        return c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE)
    }

    fun hasDay(mask: Int, idx: Int): Boolean = ((mask shr idx) and 1) == 1

    fun dayKey(t: Long): String = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(t))
}
