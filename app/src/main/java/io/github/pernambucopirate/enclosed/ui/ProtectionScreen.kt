// SPDX-License-Identifier: GPL-3.0-or-later
@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.pernambucopirate.enclosed.ui

import io.github.pernambucopirate.enclosed.i18n.Loc
import io.github.pernambucopirate.enclosed.R
import androidx.compose.ui.res.stringResource
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.pernambucopirate.enclosed.core.DAY_MS
import io.github.pernambucopirate.enclosed.core.HOUR_MS
import io.github.pernambucopirate.enclosed.data.AccessibilityKeeper
import io.github.pernambucopirate.enclosed.data.CrashLog
import io.github.pernambucopirate.enclosed.data.OwnerPolicy
import io.github.pernambucopirate.enclosed.data.Perms
import io.github.pernambucopirate.enclosed.data.Store
import kotlinx.coroutines.delay

private val STRICT_OPTIONS = listOf(
    HOUR_MS,
    4 * HOUR_MS,
    12 * HOUR_MS,
    DAY_MS,
    3 * DAY_MS,
    7 * DAY_MS,
    30 * DAY_MS,
)

private const val OWNER_CMD = "adb shell dpm set-device-owner io.github.pernambucopirate.enclosed/.service.AdminReceiver"

@Composable
fun ProtectionScreen(tick: Int) {
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val hasUsage = remember(tick) { Perms.hasUsage(ctx) }
    val hasAcc = remember(tick) { Perms.hasAccessibility(ctx) }
    val isAdmin = remember(tick) { Perms.isAdmin(ctx) }
    val battery = remember(tick) { Perms.ignoresBattery(ctx) }
    val hasNotif = remember(tick) { Perms.hasNotificationAccess(ctx) }
    val canKeep = remember(tick) { AccessibilityKeeper.canWrite(ctx) }
    var crash by remember(tick) { mutableStateOf(CrashLog.last(ctx)) }
    var isOwner by remember(tick) { mutableStateOf(Perms.isOwner(ctx)) }

    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(15_000L)
        }
    }
    val strictUntil = Store.strictUntil
    val strict = now < strictUntil

    var option by remember { mutableIntStateOf(3) }
    var confirmStrict by remember { mutableStateOf(false) }
    var confirmRemoveOwner by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ScreenHeader(stringResource(R.string.tab_protection), stringResource(R.string.protection_subtitle))

        SectionCard(title = stringResource(R.string.permissions), icon = Icons.Filled.Settings) {
            PermRow(stringResource(R.string.perm_usage), stringResource(R.string.perm_usage_desc), hasUsage, stringResource(R.string.action_allow)) {
                Perms.open(ctx, Perms.usageIntent())
            }
            PermRow(stringResource(R.string.perm_accessibility), stringResource(R.string.perm_accessibility_desc), hasAcc, stringResource(R.string.action_enable)) {
                Perms.open(ctx, Perms.accessibilityIntent())
            }
            PermRow(stringResource(R.string.perm_admin), stringResource(R.string.perm_admin_desc), isAdmin, stringResource(R.string.action_enable)) {
                Perms.open(ctx, Perms.adminIntent(ctx))
            }
            PermRow(stringResource(R.string.perm_battery), stringResource(R.string.perm_battery_desc), battery, stringResource(R.string.action_unrestrict)) {
                Perms.open(ctx, Perms.batteryIntent(ctx))
            }
            if (!hasAcc) {
                Text(
                    stringResource(R.string.restricted_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = { Perms.open(ctx, Perms.appDetailsIntent(ctx)) }) { Text(stringResource(R.string.open_app_info)) }
            }
        }

        SectionCard(title = stringResource(R.string.keeper_title), icon = Icons.Filled.Autorenew) {
            if (canKeep) {
                StatusPill(stringResource(R.string.status_on), Good)
                Text(
                    stringResource(R.string.keeper_on_desc),
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                StatusPill(stringResource(R.string.missing_permission), Warn)
                Text(
                    stringResource(R.string.keeper_off_desc),
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(start = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        AccessibilityKeeper.GRANT_CMD,
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        clipboard.setText(AnnotatedString(AccessibilityKeeper.GRANT_CMD))
                        Toast.makeText(ctx, ctx.getString(R.string.command_copied), Toast.LENGTH_SHORT).show()
                    }) { Icon(Icons.Filled.ContentCopy, contentDescription = stringResource(R.string.copy)) }
                }
                Text(
                    stringResource(R.string.keeper_forever),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        val c = crash
        if (c != null) {
            SectionCard(title = stringResource(R.string.last_error), icon = Icons.Filled.Warning) {
                Text(
                    stringResource(if (c.fatal) R.string.error_fatal else R.string.error_handled, Loc.clock(ctx, c.at)),
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    c.trace.lineSequence().take(3).joinToString("\n"),
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 3,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = {
                        clipboard.setText(AnnotatedString(c.trace))
                        Toast.makeText(ctx, ctx.getString(R.string.details_copied), Toast.LENGTH_SHORT).show()
                    }) { Text(stringResource(R.string.copy_details)) }
                    TextButton(onClick = {
                        CrashLog.clear(ctx)
                        crash = null
                    }) { Text(stringResource(R.string.erase)) }
                }
            }
        }

        SectionCard(title = stringResource(R.string.notifications), icon = Icons.Filled.NotificationsOff) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.hide_notifs), style = MaterialTheme.typography.titleSmall)
                    Text(
                        stringResource(R.string.hide_notifs_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = Store.hideNotifications,
                    onCheckedChange = { v ->
                        val err = Store.setHideNotifications(v)
                        if (err != null) Toast.makeText(ctx, err, Toast.LENGTH_LONG).show()
                    }
                )
            }
            if (Store.hideNotifications) {
                PermRow(stringResource(R.string.perm_notifications), stringResource(R.string.perm_notifications_need), hasNotif, stringResource(R.string.action_allow)) {
                    Perms.open(ctx, Perms.notificationAccessIntent())
                }
            }
        }

        SectionCard(title = stringResource(R.string.strict_mode), icon = Icons.Filled.Lock) {
            if (strict) {
                StatusPill(stringResource(R.string.lockdown_active_left, Loc.clock(ctx, strictUntil, now), Loc.duration(ctx, strictUntil - now)), Bad)
            } else {
                StatusPill(stringResource(R.string.status_off), MaterialTheme.colorScheme.outline)
            }
            Bullet(stringResource(R.string.strict_b1))
            Bullet(stringResource(R.string.strict_b2))
            Bullet(stringResource(R.string.strict_b3))
            Bullet(stringResource(R.string.strict_b4))
            Bullet(stringResource(R.string.strict_b5))

            Text(stringResource(if (strict) R.string.extend_by else R.string.duration_colon), style = MaterialTheme.typography.labelLarge)
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                STRICT_OPTIONS.forEachIndexed { i, ms ->
                    val label = Loc.span(ctx, ms)
                    FilterChip(selected = option == i, onClick = { option = i }, label = { Text(label) })
                }
            }
            if (!hasAcc || !hasUsage) {
                Text(
                    stringResource(R.string.strict_need),
                    style = MaterialTheme.typography.bodySmall,
                    color = Bad
                )
            } else if (!isAdmin || !battery) {
                Text(
                    stringResource(R.string.strict_recommend),
                    style = MaterialTheme.typography.bodySmall,
                    color = Warn
                )
            }
            Button(
                enabled = hasAcc && hasUsage,
                onClick = { confirmStrict = true },
                colors = ButtonDefaults.buttonColors(containerColor = Bad),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(if (strict) R.string.strict_extend else R.string.strict_enable))
            }
        }

        SectionCard(title = stringResource(R.string.owner_title), icon = Icons.Filled.Security) {
            if (isOwner) {
                StatusPill(stringResource(R.string.status_on), Good)
                Text(
                    stringResource(R.string.owner_on_desc),
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedButton(
                    enabled = !strict,
                    onClick = { confirmRemoveOwner = true },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(if (strict) R.string.blocked_in_strict else R.string.owner_remove)) }
            } else {
                Text(
                    stringResource(R.string.owner_off_desc),
                    style = MaterialTheme.typography.bodyMedium
                )
                Bullet(stringResource(R.string.owner_step1))
                Bullet(stringResource(R.string.owner_step2))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(start = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        OWNER_CMD,
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        clipboard.setText(AnnotatedString(OWNER_CMD))
                        Toast.makeText(ctx, ctx.getString(R.string.command_copied), Toast.LENGTH_SHORT).show()
                    }) { Icon(Icons.Filled.ContentCopy, contentDescription = stringResource(R.string.copy)) }
                }
                Bullet(stringResource(R.string.owner_step3))
            }
        }

        LanguageCard()
        DonationCard()
    }

    if (confirmStrict) {
        val dur = STRICT_OPTIONS[option]
        val label = Loc.span(ctx, dur)
        val until = maxOf(strictUntil, System.currentTimeMillis() + dur)
        AlertDialog(
            onDismissRequest = { confirmStrict = false },
            title = { Text(stringResource(if (strict) R.string.strict_extend_q else R.string.strict_enable_q, label)) },
            text = {
                Text(
                    stringResource(R.string.strict_confirm, Loc.clock(ctx, until))
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    Store.activateStrict(dur)
                    confirmStrict = false
                }) { Text(stringResource(R.string.action_enable)) }
            },
            dismissButton = { TextButton(onClick = { confirmStrict = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }

    if (confirmRemoveOwner) {
        AlertDialog(
            onDismissRequest = { confirmRemoveOwner = false },
            title = { Text(stringResource(R.string.owner_remove_q)) },
            text = { Text(stringResource(R.string.owner_remove_desc)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmRemoveOwner = false
                    val ok = OwnerPolicy.removeOwner(ctx)
                    isOwner = Perms.isOwner(ctx)
                    Toast.makeText(ctx, ctx.getString(if (ok) R.string.owner_removed else R.string.owner_remove_failed), Toast.LENGTH_LONG).show()
                }) { Text(stringResource(R.string.remove)) }
            },
            dismissButton = { TextButton(onClick = { confirmRemoveOwner = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}

@Composable
private fun Bullet(text: String) {
    Row {
        Text("•  ", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}
