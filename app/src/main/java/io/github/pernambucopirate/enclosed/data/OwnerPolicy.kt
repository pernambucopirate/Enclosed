// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.pernambucopirate.enclosed.data

import android.app.admin.DevicePolicyManager
import android.content.Context
import android.os.UserManager
import io.github.pernambucopirate.enclosed.core.Engine

/**
 * Recursos extras quando o Muralha é Device Owner (configurado via adb):
 * - apps bloqueados ficam "suspensos" pelo próprio sistema;
 * - no Modo Rígido: não dá para desinstalar, entrar em modo seguro, mudar data/hora ou trocar de usuário.
 */
object OwnerPolicy {

    private val STRICT_RESTRICTIONS = listOf(
        UserManager.DISALLOW_SAFE_BOOT,
        UserManager.DISALLOW_CONFIG_DATE_TIME,
        UserManager.DISALLOW_ADD_USER,
        UserManager.DISALLOW_USER_SWITCH,
        UserManager.DISALLOW_DEBUGGING_FEATURES,
    )

    private var lastStrictApplied: Boolean? = null

    private fun dpm(ctx: Context): DevicePolicyManager? = ctx.getSystemService(DevicePolicyManager::class.java)

    fun applyStrict(ctx: Context, strict: Boolean) {
        if (!Perms.isOwner(ctx)) return
        if (lastStrictApplied == strict) return
        val dpm = dpm(ctx) ?: return
        val admin = Perms.adminComponent(ctx)
        try {
            dpm.setUninstallBlocked(admin, ctx.packageName, strict)
        } catch (_: Exception) {
        }
        for (r in STRICT_RESTRICTIONS) {
            try {
                if (strict) dpm.addUserRestriction(admin, r) else dpm.clearUserRestriction(admin, r)
            } catch (_: Exception) {
            }
        }
        lastStrictApplied = strict
    }

    fun syncSuspended(ctx: Context, desired: Set<String>) {
        if (!Perms.isOwner(ctx)) return
        val dpm = dpm(ctx) ?: return
        val admin = Perms.adminComponent(ctx)
        val current = Store.ownerSuspended
        val toSuspend = desired - current
        val toRelease = current - desired
        val failed = HashSet<String>()
        if (toSuspend.isNotEmpty()) {
            try {
                val f = dpm.setPackagesSuspended(admin, toSuspend.toTypedArray(), true)
                if (f != null) failed.addAll(f)
            } catch (_: Exception) {
                failed.addAll(toSuspend)
            }
        }
        if (toRelease.isNotEmpty()) {
            try {
                dpm.setPackagesSuspended(admin, toRelease.toTypedArray(), false)
            } catch (_: Exception) {
            }
        }
        Store.ownerSuspended = desired - failed
    }

    /** Recalcula tudo (chamado pelo serviço a cada minuto e quando o app abre). */
    fun sync(ctx: Context, usage: () -> Map<String, Long>) {
        if (!Perms.isOwner(ctx)) return
        val now = System.currentTimeMillis()
        applyStrict(ctx, Store.isStrict(now))
        syncSuspended(ctx, Engine.blockedNow(Store.rules, Store.focus, now, usage))
    }

    /** Remove o modo Device Owner (só permitido fora do Modo Rígido). */
    fun removeOwner(ctx: Context): Boolean {
        if (!Perms.isOwner(ctx) || Store.isStrict()) return false
        val dpm = dpm(ctx) ?: return false
        syncSuspended(ctx, emptySet())
        lastStrictApplied = null
        applyStrict(ctx, false)
        return try {
            @Suppress("DEPRECATION")
            dpm.clearDeviceOwnerApp(ctx.packageName)
            lastStrictApplied = null
            true
        } catch (_: Exception) {
            false
        }
    }
}
