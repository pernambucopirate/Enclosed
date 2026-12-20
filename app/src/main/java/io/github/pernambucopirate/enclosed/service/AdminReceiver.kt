// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.pernambucopirate.enclosed.service

import io.github.pernambucopirate.enclosed.R
import io.github.pernambucopirate.enclosed.i18n.Loc
import io.github.pernambucopirate.enclosed.i18n.L
import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent
import io.github.pernambucopirate.enclosed.data.Store

class AdminReceiver : DeviceAdminReceiver() {

    override fun onDisableRequested(context: Context, intent: Intent): CharSequence {
        return if (Store.isStrict()) {
            L.s(context, R.string.admin_disable_strict, Loc.clock(context, Store.strictUntil))
        } else {
            L.s(context, R.string.admin_disable_warn)
        }
    }
}
