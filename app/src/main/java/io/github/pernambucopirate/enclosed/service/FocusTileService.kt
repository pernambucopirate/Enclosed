// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.pernambucopirate.enclosed.service
\nimport android.os.Build

import io.github.pernambucopirate.enclosed.R
import io.github.pernambucopirate.enclosed.i18n.Loc
import io.github.pernambucopirate.enclosed.i18n.L
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import io.github.pernambucopirate.enclosed.data.Store

/** Bloco "Foco" nas Configurações rápidas: um toque inicia o foco com os últimos apps e duração. */
class FocusTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refresh()
    }

    override fun onClick() {
        super.onClick()
        val now = System.currentTimeMillis()
        val f = Store.focus
        val until = f?.until ?: 0L
        if (until > now) {
            Toast.makeText(this, L.s(this, R.string.tile_active_until, Loc.clock(this, until, now)), Toast.LENGTH_SHORT).show()
        } else {
            val pkgs = Store.quickFocusPackages()
            if (pkgs.isEmpty()) {
                Toast.makeText(this, L.s(this, R.string.tile_choose_first), Toast.LENGTH_LONG).show()
            } else {
                Store.startFocus(pkgs, Store.focusMinutes)
                Toast.makeText(
                    this,
                    L.s(this, R.string.tile_started, Loc.minutesLabel(this, Store.focusMinutes), pkgs.size),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
        refresh()
    }

    private fun refresh() {
        val t = qsTile ?: return
        val now = System.currentTimeMillis()
        val until = Store.focus?.until ?: 0L
        val active = until > now
        t.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        t.label = L.s(this, R.string.tile_label)
        if (Build.VERSION.SDK_INT >= 29) {
            t.subtitle = if (active) L.s(this, R.string.until_x, Loc.clock(this, until, now)) else Loc.minutesLabel(this, Store.focusMinutes)
        }
        t.updateTile()
    }
}
