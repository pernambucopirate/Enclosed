// SPDX-License-Identifier: GPL-3.0-or-later
@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.pernambucopirate.enclosed.ui

import io.github.pernambucopirate.enclosed.i18n.L
import io.github.pernambucopirate.enclosed.i18n.Loc
import androidx.compose.ui.res.stringResource
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon
import android.os.Build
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
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.pernambucopirate.enclosed.R
import io.github.pernambucopirate.enclosed.service.FocusTileService
import io.github.pernambucopirate.enclosed.data.Store
import kotlin.math.roundToInt

@Composable
fun FocusScreen(onClose: () -> Unit) {
    val ctx = LocalContext.current
    val ruleApps = remember { Store.rules.filter { it.enabled }.flatMap { it.packages }.toSet() }
    val current = Store.focus?.takeIf { it.until > System.currentTimeMillis() }
    var pkgs by remember { mutableStateOf(current?.packages ?: ruleApps) }
    var minutes by remember { mutableIntStateOf(45) }
    var picking by remember { mutableStateOf(false) }

    if (picking) {
        BackHandler { picking = false }
        AppPickerScreen(
            initial = pkgs,
            onDone = { pkgs = it; picking = false },
            onCancel = { picking = false }
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.focus_now)) },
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
                    enabled = pkgs.isNotEmpty(),
                    onClick = {
                        Store.startFocus(pkgs, minutes)
                        Toast.makeText(ctx, ctx.getString(R.string.focus_started), Toast.LENGTH_SHORT).show()
                        onClose()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(16.dp)
                ) { Text(stringResource(R.string.focus_start_for, Loc.minutesLabel(ctx, minutes))) }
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
                stringResource(R.string.focus_screen_desc),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            SectionCard(title = stringResource(R.string.duration), icon = Icons.Filled.Timer) {
                Text(
                    Loc.minutesLabel(ctx, minutes),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Slider(
                    value = minutes.toFloat(),
                    onValueChange = { minutes = ((it / 5f).roundToInt() * 5).coerceIn(5, 480) },
                    valueRange = 5f..480f
                )
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(15, 25, 45, 60, 90, 120, 180, 240).forEach { m ->
                        FilterChip(
                            selected = minutes == m,
                            onClick = { minutes = m },
                            label = { Text(Loc.minutesLabel(ctx, m)) }
                        )
                    }
                }
            }

            SectionCard(title = stringResource(R.string.focus_blocked_apps), icon = Icons.Filled.Apps) {
                if (pkgs.isEmpty()) {
                    Text(stringResource(R.string.no_app_chosen), color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    AppIconsRow(pkgs, max = 8)
                    Text(
                        stringResource(R.string.apps_count, pkgs.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(onClick = { picking = true }) { Text(stringResource(R.string.choose_apps)) }
            }

            SectionCard(title = stringResource(R.string.tile_shortcut_title), icon = Icons.Filled.FlashOn) {
                Text(
                    stringResource(R.string.tile_shortcut_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(onClick = { requestTile(ctx) }) { Text(stringResource(R.string.tile_add)) }
            }

            if (current != null) {
                InfoBanner(stringResource(R.string.focus_existing, Loc.clock(ctx, current.until)))
            }
            if (Store.isStrict()) {
                InfoBanner(
                    stringResource(R.string.focus_strict_note),
                    Bad
                )
            }
        }
    }
}

private fun requestTile(ctx: Context) {
    if (Build.VERSION.SDK_INT >= 33) {
        val sbm = ctx.getSystemService(StatusBarManager::class.java)
        if (sbm != null) {
            try {
                sbm.requestAddTileService(
                    ComponentName(ctx, FocusTileService::class.java),
                    L.s(ctx, R.string.tile_label),
                    Icon.createWithResource(ctx, R.drawable.ic_tile),
                    ctx.mainExecutor
                ) { result ->
                    if (result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED) {
                        Toast.makeText(ctx, L.s(ctx, R.string.tile_already), Toast.LENGTH_SHORT).show()
                    }
                }
                return
            } catch (_: Exception) {
            }
        }
    }
    Toast.makeText(
        ctx,
        L.s(ctx, R.string.tile_manual),
        Toast.LENGTH_LONG
    ).show()
}
