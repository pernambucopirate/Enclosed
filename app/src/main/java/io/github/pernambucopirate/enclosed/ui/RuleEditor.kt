// SPDX-License-Identifier: GPL-3.0-or-later
@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.pernambucopirate.enclosed.ui

import androidx.compose.ui.platform.LocalContext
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.pernambucopirate.enclosed.core.ALL_DAYS
import io.github.pernambucopirate.enclosed.core.Rule
import io.github.pernambucopirate.enclosed.core.Sites
import io.github.pernambucopirate.enclosed.core.TimeWindow
import io.github.pernambucopirate.enclosed.core.WEEKDAYS
import io.github.pernambucopirate.enclosed.core.WEEKEND
import io.github.pernambucopirate.enclosed.data.Store
import java.util.UUID
import kotlin.math.roundToInt

@Composable
fun RuleEditorScreen(ruleId: String?, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val original = remember(ruleId) { Store.rules.firstOrNull { it.id == ruleId } }
    val strict = Store.isStrict()

    var name by remember { mutableStateOf(original?.name ?: "") }
    var packages by remember { mutableStateOf(original?.packages ?: emptySet()) }
    var enabled by remember { mutableStateOf(original?.enabled ?: true) }
    var limitOn by remember { mutableStateOf((original?.dailyLimitMin ?: 30) > 0) }
    var limitMin by remember { mutableIntStateOf(original?.dailyLimitMin?.takeIf { it > 0 } ?: 30) }
    var perApp by remember { mutableStateOf(original?.limitPerApp ?: false) }
    var limitDays by remember { mutableIntStateOf(original?.limitDays ?: ALL_DAYS) }
    var windows by remember { mutableStateOf(original?.windows ?: emptyList()) }
    var blockSites by remember { mutableStateOf(original?.blockSites ?: true) }
    var extraSites by remember { mutableStateOf(original?.extraSites ?: emptyList()) }
    var pauseSeconds by remember { mutableIntStateOf(original?.pauseSeconds ?: 0) }
    var maxOpens by remember { mutableIntStateOf(original?.maxOpens ?: 0) }
    var siteInput by remember { mutableStateOf("") }

    var picking by remember { mutableStateOf(false) }
    var editingWindow by remember { mutableStateOf<Int?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    if (picking) {
        BackHandler { picking = false }
        AppPickerScreen(
            initial = packages,
            onDone = { packages = it; picking = false },
            onCancel = { picking = false }
        )
        return
    }

    fun save() {
        if (packages.isEmpty() && extraSites.isEmpty()) {
            error = ctx.getString(R.string.err_need_app)
            return
        }
        if (!limitOn && windows.isEmpty() && maxOpens == 0) {
            error = ctx.getString(R.string.err_need_limit)
            return
        }
        if (limitOn && limitDays == 0) {
            error = ctx.getString(R.string.err_need_days)
            return
        }
        val rule = Rule(
            id = original?.id ?: UUID.randomUUID().toString(),
            name = name.trim().ifBlank { ctx.getString(R.string.rule_default_name) },
            packages = packages,
            enabled = enabled,
            dailyLimitMin = if (limitOn) limitMin else 0,
            limitPerApp = perApp,
            limitDays = limitDays,
            windows = windows,
            blockSites = blockSites,
            extraSites = extraSites,
            pauseSeconds = pauseSeconds,
            maxOpens = maxOpens,
        )
        val err = Store.upsertRule(rule)
        if (err != null) error = err else onClose()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (original == null) R.string.new_rule else R.string.edit_rule)) },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                actions = {
                    if (original != null) {
                        IconButton(onClick = { confirmDelete = true }, enabled = !strict) {
                            Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.delete))
                        }
                    }
                }
            )
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Button(
                    onClick = { save() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(16.dp)
                ) { Text(stringResource(R.string.save_rule)) }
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
            if (strict && original != null) {
                InfoBanner(
                    stringResource(R.string.rule_strict_banner, Loc.clock(ctx, Store.strictUntil)),
                    Bad
                )
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.rule_name)) },
                placeholder = { Text(stringResource(R.string.rule_name_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            SectionCard(title = stringResource(R.string.apps), icon = Icons.Filled.Apps) {
                if (packages.isEmpty()) {
                    Text(stringResource(R.string.no_app_chosen_yet), color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    AppIconsRow(packages, max = 8)
                    Text(
                        stringResource(R.string.apps_in_rule, packages.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(onClick = { picking = true }) {
                    Text(stringResource(if (packages.isEmpty()) R.string.choose_apps else R.string.change_apps))
                }
            }

            SectionCard(title = stringResource(R.string.daily_limit), icon = Icons.Filled.Timer) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.limit_time_per_day), modifier = Modifier.weight(1f))
                    Switch(checked = limitOn, onCheckedChange = { limitOn = it })
                }
                if (limitOn) {
                    Text(
                        stringResource(R.string.per_day, Loc.minutesLabel(ctx, limitMin)),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Slider(
                        value = limitMin.toFloat(),
                        onValueChange = { limitMin = ((it / 5f).roundToInt() * 5).coerceIn(5, 480) },
                        valueRange = 5f..480f
                    )
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(10, 15, 30, 45, 60, 90, 120).forEach { m ->
                            FilterChip(
                                selected = limitMin == m,
                                onClick = { limitMin = m },
                                label = { Text(Loc.minutesLabel(ctx, m)) }
                            )
                        }
                    }
                    Text(stringResource(R.string.how_count), style = MaterialTheme.typography.labelLarge)
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = !perApp,
                            onClick = { perApp = false },
                            label = { Text(stringResource(R.string.count_shared)) }
                        )
                        FilterChip(
                            selected = perApp,
                            onClick = { perApp = true },
                            label = { Text(stringResource(R.string.count_each)) }
                        )
                    }
                    Text(
                        stringResource(if (perApp) R.string.count_each_desc else R.string.count_shared_desc, Loc.minutesLabel(ctx, limitMin)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(stringResource(R.string.limit_days), style = MaterialTheme.typography.labelLarge)
                    DayPicker(limitDays) { limitDays = it }
                    DayPresets { limitDays = it }
                }
            }

            SectionCard(title = stringResource(R.string.open_limit), icon = Icons.Filled.TouchApp) {
                Text(
                    stringResource(R.string.open_limit_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    if (maxOpens == 0) stringResource(R.string.no_open_limit) else stringResource(R.string.opens_per_day, maxOpens),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (maxOpens == 0) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
                )
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0, 1, 3, 5, 10, 15, 20, 30).forEach { n ->
                        FilterChip(
                            selected = maxOpens == n,
                            onClick = { maxOpens = n },
                            label = { Text(if (n == 0) stringResource(R.string.no_limit) else stringResource(R.string.times_n, n)) }
                        )
                    }
                }
                if (maxOpens > 0) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.fine_tune), modifier = Modifier.weight(1f))
                        OutlinedButton(onClick = { if (maxOpens > 1) maxOpens -= 1 }) { Text("−") }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(onClick = { if (maxOpens < 200) maxOpens += 1 }) { Text("+") }
                    }
                }
            }

            SectionCard(title = stringResource(R.string.block_periods), icon = Icons.Filled.Schedule) {
                Text(
                    stringResource(R.string.block_periods_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                windows.forEachIndexed { i, w ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { editingWindow = i }
                            .padding(start = 14.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(Loc.window(ctx, w), style = MaterialTheme.typography.titleMedium)
                            Text(
                                Loc.days(ctx, w.days),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { windows = windows.filterIndexed { j, _ -> j != i } }) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.remove_period))
                        }
                    }
                }
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val presets = listOf(
                        stringResource(R.string.preset_night) to TimeWindow(22 * 60, 7 * 60, ALL_DAYS),
                        stringResource(R.string.preset_work) to TimeWindow(9 * 60, 18 * 60, WEEKDAYS),
                        stringResource(R.string.preset_study) to TimeWindow(19 * 60, 22 * 60, WEEKDAYS),
                        stringResource(R.string.preset_late) to TimeWindow(0, 6 * 60, ALL_DAYS),
                    )
                    presets.forEach { (label, w) ->
                        AssistChip(
                            onClick = { if (w !in windows) windows = windows + w },
                            label = { Text("$label " + Loc.window(ctx, w)) }
                        )
                    }
                }
                OutlinedButton(onClick = { editingWindow = -1 }) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.add_period))
                }
            }

            SectionCard(title = stringResource(R.string.sites_title), icon = Icons.Filled.Language) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.sites_block_too), modifier = Modifier.weight(1f))
                    Switch(checked = blockSites, onCheckedChange = { blockSites = it })
                }
                val auto = packages.flatMap { Sites.domainsFor(it) }.distinct()
                if (blockSites) {
                    Text(
                        if (auto.isNotEmpty()) stringResource(R.string.sites_blocks, auto.joinToString(", "))
                        else stringResource(R.string.sites_none_known),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(stringResource(R.string.other_sites), style = MaterialTheme.typography.labelLarge)
                extraSites.forEach { d ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(start = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(d, modifier = Modifier.weight(1f))
                        IconButton(onClick = { extraSites = extraSites - d }) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.remove_site))
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = siteInput,
                        onValueChange = { siteInput = it },
                        placeholder = { Text(stringResource(R.string.site_hint)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    FilledTonalButton(onClick = {
                        val d = Sites.normalizeDomain(siteInput)
                        if (d != null && d !in extraSites) extraSites = extraSites + d
                        if (d != null) siteInput = ""
                        if (d == null) error = ctx.getString(R.string.err_site)
                    }) { Text(stringResource(R.string.add)) }
                }
                Text(
                    stringResource(R.string.sites_browsers),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            SectionCard(title = stringResource(R.string.pause_title), icon = Icons.Filled.HourglassEmpty) {
                Text(
                    stringResource(R.string.pause_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0, 5, 10, 15, 30).forEach { sec ->
                        FilterChip(
                            selected = pauseSeconds == sec,
                            onClick = { pauseSeconds = sec },
                            label = { Text(if (sec == 0) stringResource(R.string.off) else stringResource(R.string.seconds_n, sec)) }
                        )
                    }
                }
            }

            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.rule_enabled), style = MaterialTheme.typography.titleSmall)
                        Text(
                            stringResource(R.string.rule_enabled_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }
            }
        }
    }

    val ew = editingWindow
    if (ew != null) {
        WindowDialog(
            initial = windows.getOrNull(ew),
            onDismiss = { editingWindow = null },
            onSave = { w ->
                windows = if (ew in windows.indices) {
                    windows.mapIndexed { j, old -> if (j == ew) w else old }
                } else {
                    if (w in windows) windows else windows + w
                }
                editingWindow = null
            }
        )
    }

    val err = error
    if (err != null) {
        AlertDialog(
            onDismissRequest = { error = null },
            confirmButton = { TextButton(onClick = { error = null }) { Text(stringResource(R.string.ok)) } },
            title = { Text(stringResource(R.string.cant_save)) },
            text = { Text(err) }
        )
    }

    if (confirmDelete && original != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    val e = Store.deleteRule(original.id)
                    if (e == null) onClose()
                    error = e
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
            title = { Text(stringResource(R.string.delete_rule_q, original.name)) },
            text = { Text(stringResource(R.string.delete_rule_desc)) }
        )
    }
}

@Composable
private fun DayPresets(onPick: (Int) -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        TextButton(onClick = { onPick(ALL_DAYS) }) { Text(stringResource(R.string.days_all)) }
        TextButton(onClick = { onPick(WEEKDAYS) }) { Text(stringResource(R.string.fmt_weekdays)) }
        TextButton(onClick = { onPick(WEEKEND) }) { Text(stringResource(R.string.days_weekend)) }
    }
}

@Composable
private fun WindowDialog(initial: TimeWindow?, onDismiss: () -> Unit, onSave: (TimeWindow) -> Unit) {
    var start by remember { mutableIntStateOf(initial?.start ?: (22 * 60)) }
    var end by remember { mutableIntStateOf(initial?.end ?: (7 * 60)) }
    var days by remember { mutableIntStateOf(initial?.days ?: ALL_DAYS) }
    var picking by remember { mutableIntStateOf(0) } // 0 = nenhum, 1 = início, 2 = fim

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (initial == null) R.string.new_period else R.string.edit_period)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TimeBox(stringResource(R.string.start), start, Modifier.weight(1f)) { picking = 1 }
                    TimeBox(stringResource(R.string.end), end, Modifier.weight(1f)) { picking = 2 }
                }
                val hint = when {
                    start == end -> stringResource(R.string.period_all_day)
                    start > end -> stringResource(R.string.period_overnight)
                    else -> ""
                }
                if (hint.isNotEmpty()) {
                    Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(stringResource(R.string.period_days), style = MaterialTheme.typography.labelLarge)
                DayPicker(days) { days = it }
            }
        },
        confirmButton = {
            TextButton(enabled = days != 0, onClick = { onSave(TimeWindow(start, end, days)) }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )

    if (picking != 0) {
        TimePickDialog(
            title = stringResource(if (picking == 1) R.string.block_start else R.string.block_end),
            initialMin = if (picking == 1) start else end,
            onDismiss = { picking = 0 },
            onPick = { v ->
                if (picking == 1) start = v else end = v
                picking = 0
            }
        )
    }
}

@Composable
private fun TimeBox(label: String, minutes: Int, modifier: Modifier, onClick: () -> Unit) {
    OutlinedCard(onClick = onClick, modifier = modifier) {
        Column(Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(Loc.hm(LocalContext.current, minutes), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun TimePickDialog(title: String, initialMin: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val state = rememberTimePickerState(
        initialHour = initialMin / 60,
        initialMinute = initialMin % 60,
        is24Hour = android.text.format.DateFormat.is24HourFormat(LocalContext.current)
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { TimePicker(state = state) },
        confirmButton = { TextButton(onClick = { onPick(state.hour * 60 + state.minute) }) { Text(stringResource(R.string.ok)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}
