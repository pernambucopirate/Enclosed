// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.pernambucopirate.enclosed.service

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import io.github.pernambucopirate.enclosed.data.AccessibilityKeeper

/** Vigia periódica (a cada ~15 min, sobrevive a reinício) que religa a Acessibilidade se cair. */
class KeeperJob : JobService() {

    companion object {
        private const val ID = 4242

        fun schedule(ctx: Context) {
            try {
                val js = ctx.getSystemService(JobScheduler::class.java) ?: return
                if (js.getPendingJob(ID) != null) return
                val job = JobInfo.Builder(ID, ComponentName(ctx, KeeperJob::class.java))
                    .setPeriodic(15 * 60_000L)
                    .setPersisted(true)
                    .build()
                js.schedule(job)
            } catch (_: Exception) {
            }
        }
    }

    override fun onStartJob(params: JobParameters?): Boolean {
        AccessibilityKeeper.ensure(this)
        NotificationGuard.sweepNow()
        io.github.pernambucopirate.enclosed.data.Store.restoreSaverIfEnded()
        return false
    }

    override fun onStopJob(params: JobParameters?): Boolean = true
}

/** Ao ligar o celular ou atualizar o app: religa a Acessibilidade e agenda a vigia. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        AccessibilityKeeper.ensure(context)
        KeeperJob.schedule(context)
    }
}
