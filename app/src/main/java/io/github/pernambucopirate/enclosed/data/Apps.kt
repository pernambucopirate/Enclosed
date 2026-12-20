// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.pernambucopirate.enclosed.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.telecom.TelecomManager
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import java.util.concurrent.ConcurrentHashMap

data class AppEntry(val pkg: String, val label: String)

object Apps {
    private val labels = ConcurrentHashMap<String, String>()
    private val icons = LruCache<String, ImageBitmap>(250)

    /** Apps que nunca devem entrar em regras (quebraria a configuração do próprio Muralha). */
    private val NEVER_BLOCK = setOf(
        "com.android.settings",
        "com.android.systemui",
        "com.google.android.packageinstaller",
        "com.android.packageinstaller",
        "com.android.dialer",
        "com.google.android.dialer",
        "com.android.phone",
        "com.android.emergency",
    )

    fun launchable(ctx: Context): List<AppEntry> {
        val pm = ctx.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        @Suppress("DEPRECATION")
        val infos = pm.queryIntentActivities(intent, 0)
        val seen = HashSet<String>()
        val out = ArrayList<AppEntry>()
        for (ri in infos) {
            val pkg = ri.activityInfo?.packageName ?: continue
            if (pkg == ctx.packageName || pkg in NEVER_BLOCK || !seen.add(pkg)) continue
            val label = ri.loadLabel(pm)?.toString() ?: pkg
            labels[pkg] = label
            out.add(AppEntry(pkg, label))
        }
        return out.sortedBy { it.label.lowercase() }
    }

    fun homePackages(ctx: Context): Set<String> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        @Suppress("DEPRECATION")
        val infos = ctx.packageManager.queryIntentActivities(intent, 0)
        return infos.mapNotNull { it.activityInfo?.packageName }.toSet() +
            setOf("com.android.systemui", "android")
    }

    /** O que nunca é bloqueado no "Fique Fora do Celular": telefone/chamadas, tela inicial, sistema, Muralha. */
    fun lockdownEssentials(ctx: Context): Set<String> {
        val s = HashSet<String>()
        s.addAll(homePackages(ctx))
        s.add(ctx.packageName)
        s.addAll(
            listOf(
                "com.android.systemui", "android", "com.android.phone", "com.android.server.telecom",
                "com.google.android.dialer", "com.android.dialer", "com.android.incallui",
                "com.android.emergency", "com.google.android.apps.safetyhub",
            )
        )
        try {
            ctx.getSystemService(TelecomManager::class.java)?.defaultDialerPackage?.let { s.add(it) }
        } catch (_: Exception) {
        }
        try {
            @Suppress("DEPRECATION")
            ctx.packageManager.queryIntentActivities(Intent(Intent.ACTION_DIAL), 0)
                .mapNotNull { it.activityInfo?.packageName }
                .forEach { s.add(it) }
        } catch (_: Exception) {
        }
        return s
    }

    fun label(ctx: Context, pkg: String): String {
        labels[pkg]?.let { return it }
        val l = try {
            val pm = ctx.packageManager
            @Suppress("DEPRECATION")
            val ai = pm.getApplicationInfo(pkg, 0)
            pm.getApplicationLabel(ai).toString()
        } catch (e: PackageManager.NameNotFoundException) {
            pkg
        } catch (e: Exception) {
            pkg
        }
        labels[pkg] = l
        return l
    }

    fun cachedIcon(pkg: String): ImageBitmap? = icons.get(pkg)

    fun icon(ctx: Context, pkg: String, sizePx: Int): ImageBitmap? {
        icons.get(pkg)?.let { return it }
        return try {
            val d = ctx.packageManager.getApplicationIcon(pkg)
            val s = sizePx.coerceIn(24, 256)
            val bmp = d.toBitmap(s, s).asImageBitmap()
            icons.put(pkg, bmp)
            bmp
        } catch (e: Exception) {
            null
        }
    }
}
