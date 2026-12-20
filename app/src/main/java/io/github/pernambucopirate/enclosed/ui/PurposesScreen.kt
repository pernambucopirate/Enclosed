// SPDX-License-Identifier: GPL-3.0-or-later
@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.pernambucopirate.enclosed.ui

import io.github.pernambucopirate.enclosed.i18n.Loc
import io.github.pernambucopirate.enclosed.R
import androidx.compose.ui.res.stringResource
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.pernambucopirate.enclosed.core.Purpose
import io.github.pernambucopirate.enclosed.core.PurposeKind
import io.github.pernambucopirate.enclosed.data.Apps
import io.github.pernambucopirate.enclosed.data.Store
import java.util.UUID

fun kindColor(kind: Int, fallback: Color): Color = when (kind) {
    PurposeKind.PRODUTIVO -> Good
    PurposeKind.LAZER -> Warn
    else -> fallback
}

@Composable
fun PurposesScreen(onClose: () -> Unit) {
    val ctx = LocalContext.current
    var picking by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Purpose?>(null) }
    var creating by remember { mutableStateOf(false) }
    var pickingFixed by remember { mutableStateOf(false) }
    var assignApps by remember { mutableStateOf<Set<String>?>(null) }
    val fixed = Store.fixedPurposes
    val apps = Store.purposeApps
    val purposes = Store.purposes

    if (pickingFixed) {
        BackHandler { pickingFixed = false }
        AppPickerScreen(
            initial = emptySet(),
            onDone = { sel ->
                pickingFixed = false
                if (sel.isNotEmpty()) assignApps = sel
            },
            onCancel = { pickingFixed = false }
        )
        return
    }

    if (picking) {
        BackHandler { picking = false }
        AppPickerScreen(
            initial = apps,
            onDone = { Store.updatePurposeApps(it); picking = false },
            onCancel = { picking = false }
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.purposes_title)) },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                }
            )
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
                stringResource(R.string.purposes_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            SectionCard(title = stringResource(R.string.ask_on_open), icon = Icons.Filled.Apps) {
                if (apps.isEmpty()) {
                    Text(stringResource(R.string.no_app_chosen_yet), color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    AppIconsRow(apps, max = 8)
                    Text(
                        stringResource(R.string.ask_apps_count, apps.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(onClick = { picking = true }) {
                    Text(stringResource(if (apps.isEmpty()) R.string.choose_apps else R.string.change_apps))
                }
            }

            SectionCard(title = stringResource(R.string.fixed_purpose), icon = Icons.Filled.Bookmark) {
                Text(
                    stringResource(R.string.fixed_purpose_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                fixed.entries.sortedBy { it.key }.forEach { (pkg, id) ->
                    key(pkg) {
                        FixedRow(
                            pkg = pkg,
                            purpose = purposes.firstOrNull { it.id == id },
                            onChange = { assignApps = setOf(pkg) },
                            onRemove = { Store.updateFixedPurposes(fixed - pkg) }
                        )
                    }
                }
                OutlinedButton(onClick = { pickingFixed = true }) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.add_apps))
                }
            }

            SectionCard(title = stringResource(R.string.purposes), icon = Icons.Filled.Category) {
                purposes.forEach { p ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(start = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(p.emoji, style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(Loc.purposeLabel(ctx, p), style = MaterialTheme.typography.titleSmall)
                            Text(
                                Loc.kindLabel(ctx, p.kind),
                                style = MaterialTheme.typography.labelMedium,
                                color = kindColor(p.kind, MaterialTheme.colorScheme.primary)
                            )
                        }
                        IconButton(onClick = { editing = p }) {
                            Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.edit))
                        }
                        IconButton(
                            enabled = purposes.size > 1,
                            onClick = {
                                Store.updatePurposes(purposes.filterNot { it.id == p.id })
                                Store.updateFixedPurposes(Store.fixedPurposes.filterValues { it != p.id })
                            }
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.delete))
                        }
                    }
                }
                OutlinedButton(onClick = { creating = true }) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.add_purpose))
                }
            }

            SectionCard(title = stringResource(R.string.daily_goal_short), icon = Icons.Filled.Flag) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.discount_productive), style = MaterialTheme.typography.titleSmall)
                        Text(
                            stringResource(R.string.discount_productive_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = Store.discountProductive,
                        onCheckedChange = { Store.updateDiscountProductive(it) }
                    )
                }
            }
        }
    }

    val toAssign = assignApps
    if (toAssign != null) {
        AlertDialog(
            onDismissRequest = { assignApps = null },
            title = {
                Text(if (toAssign.size == 1) stringResource(R.string.purpose_of_app) else stringResource(R.string.purpose_of_apps, toAssign.size))
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    purposes.forEach { p ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .clickable {
                                    Store.updateFixedPurposes(Store.fixedPurposes + toAssign.associateWith { p.id })
                                    // objetivo fixo substitui a pergunta ao abrir
                                    Store.updatePurposeApps(Store.purposeApps - toAssign)
                                    assignApps = null
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(p.emoji, style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.width(12.dp))
                            Text(Loc.purposeLabel(ctx, p), modifier = Modifier.weight(1f))
                            Text(
                                Loc.kindLabel(ctx, p.kind),
                                style = MaterialTheme.typography.labelMedium,
                                color = kindColor(p.kind, MaterialTheme.colorScheme.primary)
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { assignApps = null }) { Text(stringResource(R.string.cancel)) } }
        )
    }

    val e = editing
    if (e != null || creating) {
        PurposeDialog(
            initial = e,
            onDismiss = { editing = null; creating = false },
            onSave = { p ->
                val list = Store.purposes
                Store.updatePurposes(if (list.any { it.id == p.id }) list.map { if (it.id == p.id) p else it } else list + p)
                editing = null
                creating = false
            }
        )
    }
}

@Composable
private fun FixedRow(pkg: String, purpose: Purpose?, onChange: () -> Unit, onRemove: () -> Unit) {
    val ctx = LocalContext.current
    val label = remember(pkg) { Apps.label(ctx, pkg) }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onChange)
            .padding(start = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIcon(pkg, 32.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.titleSmall)
            Text(
                if (purpose != null) "${purpose.emoji} ${Loc.purposeLabel(ctx, purpose)}" else stringResource(R.string.purpose_deleted),
                style = MaterialTheme.typography.labelMedium,
                color = if (purpose != null) kindColor(purpose.kind, MaterialTheme.colorScheme.primary)
                else MaterialTheme.colorScheme.error
            )
        }
        IconButton(onClick = onRemove) { Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.remove)) }
    }
}

@Composable
private fun PurposeDialog(initial: Purpose?, onDismiss: () -> Unit, onSave: (Purpose) -> Unit) {
    var emoji by remember { mutableStateOf(initial?.emoji ?: "⭐") }
    val ctx = LocalContext.current
    var label by remember { mutableStateOf(initial?.let { Loc.purposeLabel(ctx, it) } ?: "") }
    var kind by remember { mutableIntStateOf(initial?.kind ?: PurposeKind.NEUTRO) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (initial == null) R.string.new_purpose else R.string.edit_purpose)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = emoji,
                        onValueChange = { if (it.length <= 4) emoji = it },
                        label = { Text(stringResource(R.string.icon)) },
                        singleLine = true,
                        modifier = Modifier.width(90.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    OutlinedTextField(
                        value = label,
                        onValueChange = { if (it.length <= 24) label = it },
                        label = { Text(stringResource(R.string.name)) },
                        placeholder = { Text(stringResource(R.string.purpose_name_hint)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text(stringResource(R.string.type), style = MaterialTheme.typography.labelLarge)
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(PurposeKind.PRODUTIVO, PurposeKind.NEUTRO, PurposeKind.LAZER).forEach { k ->
                        FilterChip(
                            selected = kind == k,
                            onClick = { kind = k },
                            label = { Text(Loc.kindLabel(ctx, k)) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = label.isNotBlank(),
                onClick = {
                    onSave(
                        Purpose(
                            id = initial?.id ?: UUID.randomUUID().toString().take(8),
                            emoji = emoji.trim().ifBlank { "⭐" },
                            label = label.trim(),
                            kind = kind
                        )
                    )
                }
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}
