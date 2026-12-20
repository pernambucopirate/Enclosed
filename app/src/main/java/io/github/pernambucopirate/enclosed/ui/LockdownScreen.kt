// SPDX-License-Identifier: GPL-3.0-or-later
@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.pernambucopirate.enclosed.ui

import io.github.pernambucopirate.enclosed.i18n.Loc
import io.github.pernambucopirate.enclosed.R
import androidx.compose.ui.res.stringResource
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.pernambucopirate.enclosed.data.Apps
import io.github.pernambucopirate.enclosed.data.BatterySaver
import io.github.pernambucopirate.enclosed.data.Perms
import io.github.pernambucopirate.enclosed.data.Store
import io.github.pernambucopirate.enclosed.service.GuardService
import kotlin.math.roundToInt

const val LOCKDOWN_MAX_APPS = 3

@Composable
fun LockdownScreen(onClose: () -> Unit) {
    val ctx = LocalContext.current
    val current = Store.lockdownActive()
    var apps by remember { mutableStateOf(current?.chosen ?: emptySet()) }
    var minutes by remember { mutableIntStateOf(120) }
    var locked by remember { mutableStateOf(true) }
    val canSaver = remember { BatterySaver.canControl(ctx) }
    var saver by remember { mutableStateOf(canSaver) }
    var picking by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    val hasAcc = remember { Perms.hasAccessibility(ctx) }

    if (picking) {
        BackHandler { picking = false }
        AppPickerScreen(
            initial = apps,
            onDone = { sel ->
                if (sel.size > LOCKDOWN_MAX_APPS) {
                    Toast.makeText(ctx, ctx.getString(R.string.lockdown_max_apps, LOCKDOWN_MAX_APPS), Toast.LENGTH_LONG).show()
                } else {
                    apps = sel
                    picking = false
                }
            },
            onCancel = { picking = false }
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.lockdown_name)) },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                }
            )
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Button(
                    enabled = hasAcc,
                    onClick = { confirm = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(16.dp)
                ) {
                    Text(
                        if (current != null) stringResource(R.string.extend_until, Loc.clock(ctx, System.currentTimeMillis() + minutes * 60_000L))
                        else stringResource(R.string.start_for, Loc.minutesLabel(ctx, minutes))
                    )
                }
            }
        }
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                stringResource(R.string.lockdown_intro, LOCKDOWN_MAX_APPS),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!hasAcc) {
                InfoBanner(stringResource(R.string.lockdown_need_acc), Bad)
            }
            if (current != null) {
                InfoBanner(stringResource(R.string.active_until, Loc.clock(ctx, current.until)))
            }

            SectionCard(title = stringResource(R.string.duration), icon = Icons.Filled.Timer) {
                Text(
                    Loc.minutesLabel(ctx, minutes),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    stringResource(R.string.ends_at, Loc.clock(ctx, System.currentTimeMillis() + minutes * 60_000L)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Slider(
                    value = minutes.toFloat(),
                    onValueChange = { minutes = ((it / 15f).roundToInt() * 15).coerceIn(15, 1440) },
                    valueRange = 15f..1440f
                )
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(30, 60, 120, 180, 240, 480, 720).forEach { m ->
                        FilterChip(
                            selected = minutes == m,
                            onClick = { minutes = m },
                            label = { Text(Loc.minutesLabel(ctx, m)) }
                        )
                    }
                }
            }

            SectionCard(title = stringResource(R.string.allowed_apps_upto, LOCKDOWN_MAX_APPS), icon = Icons.Filled.Apps) {
                if (apps.isEmpty()) {
                    Text(
                        stringResource(R.string.lockdown_none),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    apps.forEach { p ->
                        val label = remember(p) { Apps.label(ctx, p) }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AppIcon(p, 32.dp)
                            Text(label, modifier = Modifier.padding(start = 12.dp))
                        }
                    }
                }
                if (current?.locked == true || (current != null && Store.isStrict())) {
                    Text(
                        stringResource(R.string.lockdown_locked_apps),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(onClick = { picking = true }) {
                    Text(stringResource(if (apps.isEmpty()) R.string.choose_apps else R.string.change_apps))
                }
            }

            SectionCard(title = stringResource(R.string.battery_saver), icon = Icons.Filled.BatterySaver) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.saver_with_mode), style = MaterialTheme.typography.titleSmall)
                        Text(
                            stringResource(if (canSaver) R.string.saver_desc else R.string.saver_need),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = saver && canSaver, enabled = canSaver, onCheckedChange = { saver = it })
                }
            }

            SectionCard(title = stringResource(R.string.no_way_back), icon = Icons.Filled.Lock) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.no_early_end), style = MaterialTheme.typography.titleSmall)
                        Text(
                            stringResource(R.string.no_early_end_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = locked, onCheckedChange = { locked = it })
                }
            }
        }
    }

    if (confirm) {
        val end = Loc.clock(ctx, System.currentTimeMillis() + minutes * 60_000L)
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(stringResource(R.string.lockdown_confirm_title, end)) },
            text = {
                Text(
                    (if (apps.isEmpty()) stringResource(R.string.lockdown_confirm_calls)
                    else stringResource(R.string.lockdown_confirm_calls_apps, apps.size)) +
                        if (locked) " " + stringResource(R.string.lockdown_confirm_locked) else ""
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        Store.startLockdown(apps, Apps.lockdownEssentials(ctx), minutes, locked, saver && canSaver)
                        confirm = false
                        onClose()
                        // a camada fixa é desenhada pelo serviço; sem ele, usa a tela de cronômetro
                        if (!GuardService.connected) {
                            ctx.startActivity(
                                Intent(ctx, LockdownActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = Bad)
                ) { Text(stringResource(R.string.action_start)) }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}
