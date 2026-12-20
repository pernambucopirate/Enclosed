// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.pernambucopirate.enclosed

import android.app.Application
import io.github.pernambucopirate.enclosed.data.AccessibilityKeeper
import io.github.pernambucopirate.enclosed.data.CrashLog
import io.github.pernambucopirate.enclosed.data.Store
import io.github.pernambucopirate.enclosed.service.KeeperJob

class EnclosedApp : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashLog.install(this)
        Store.init(this)
        AccessibilityKeeper.markStart()
        AccessibilityKeeper.ensure(this)
        KeeperJob.schedule(this)
    }
}
