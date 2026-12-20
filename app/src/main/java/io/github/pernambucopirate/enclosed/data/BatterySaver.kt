// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.pernambucopirate.enclosed.data

import android.content.Context
import android.provider.Settings

/**
 * Liga/desliga a Economia de bateria do Android. Usa a mesma permissão do PC (WRITE_SECURE_SETTINGS)
 * que religa a Acessibilidade sozinha.
 */
object BatterySaver {
    private const val KEY = "low_power"

    fun canControl(ctx: Context) = AccessibilityKeeper.canWrite(ctx)

    fun isOn(ctx: Context): Boolean =
        try { Settings.Global.getInt(ctx.contentResolver, KEY, 0) == 1 } catch (_: Exception) { false }

    fun set(ctx: Context, on: Boolean): Boolean =
        try { Settings.Global.putInt(ctx.contentResolver, KEY, if (on) 1 else 0) } catch (_: Exception) { false }
}
