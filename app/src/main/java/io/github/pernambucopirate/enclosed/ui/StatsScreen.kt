// SPDX-License-Identifier: GPL-3.0-or-later
@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.pernambucopirate.enclosed.ui

import io.github.pernambucopirate.enclosed.i18n.L
import io.github.pernambucopirate.enclosed.i18n.Loc
import io.github.pernambucopirate.enclosed.R
import androidx.compose.ui.res.stringResource
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.pernambucopirate.enclosed.core.Fmt
import io.github.pernambucopirate.enclosed.core.MINUTE_MS
import io.github.pernambucopirate.enclosed.core.Purpose
import io.github.pernambucopirate.enclosed.core.PurposeMath
import io.github.pernambucopirate.enclosed.core.Weekly
import io.github.pernambucopirate.enclosed.data.Apps
import io.github.pernambucopirate.enclosed.data.HistoryRepo
import io.github.pernambucopirate.enclosed.data.Perms
import io.github.pernambucopirate.enclosed.data.Store
import io.github.pernambucopirate.enclosed.data.UsageRepo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private class TopApp(val pkg: String, val label: String, val time: Long, val opens: Int, val pip: Long = 0L)

private class StatsData(
    val total: Long,
    val unlocks: Int,
    val appsUsed: Int,
    val week: List<Pair<String, Long>>,
    val top: List<TopApp>,
    val bestDay: Pair<String, Long>?,
)

private fun loadStats(ctx: Context): StatsData {
    try {
        HistoryRepo.refresh(ctx)
    } catch (_: Exception) {
    }
    val now = System.currentTimeMillis()
    val home = Apps.homePackages(ctx) + ctx.packageName
    val todayStart = Fmt.startOfDay(now)
    val today = UsageRepo.query(ctx, todayStart, now)
    val week = ArrayList<Pair<String, Long>>()
    for (i in 6 downTo 0) {
        val start = Fmt.startOfDay(Fmt.addDays(todayStart, -i))
        val u = if (i == 0) {
            today
        } else {
            UsageRepo.query(ctx, start, Fmt.startOfDay(Fmt.addDays(start, 1)))
        }
        val total = u.time.filterKeys { it !in home }.values.sum()
        val label = if (i == 0) L.s(ctx, R.string.today) else Loc.dayShort(ctx, Fmt.dayIndex(start))
        week.add(label to total)
    }
    val usedToday = today.time.filterKeys { it !in home }.filterValues { it >= MINUTE_MS / 2 }
    // tempo em janela flutuante (PiP) soma no app, mas não no tempo de tela total (a tela já estava contada)
    val pip = Store.pipUsageToday().filterKeys { it !in home }
    val perApp = HashMap(usedToday)
    pip.forEach { (p, ms) -> perApp[p] = (perApp[p] ?: 0L) + ms }
    val top = perApp.entries
        .filter { it.value >= MINUTE_MS / 2 }
        .sortedByDescending { it.value }
        .take(20)
        .map { TopApp(it.key, Apps.label(ctx, it.key), it.value, today.opens[it.key] ?: 0, pip[it.key] ?: 0L) }
    val bestDay = week.dropLast(1).filter { it.second > 0L }.minByOrNull { it.second }
    return StatsData(
        total = usedToday.values.sum(),
        unlocks = today.unlocks,
        appsUsed = usedToday.size,
        week = week,
        top = top,
        bestDay = bestDay,
    )
}

@Composable
fun StatsScreen(tick: Int, onPurposes: () -> Unit) {
    val ctx = LocalContext.current
    val hasUsage = remember(tick) { Perms.hasUsage(ctx) }

    if (!hasUsage) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            ScreenHeader(stringResource(R.string.tab_stats))
            SectionCard(title = stringResource(R.string.missing_permission), icon = Icons.Filled.BarChart) {
                Text(stringResource(R.string.stats_need_usage))
                Button(onClick = { Perms.open(ctx, Perms.usageIntent()) }) { Text(stringResource(R.string.action_allow)) }
            }
        }
        return
    }

    val data by produceState<StatsData?>(null, tick) {
        value = withContext(Dispatchers.Default) { loadStats(ctx) }
    }
    val d = data
    if (d == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val blocks = Store.blocksToday()
    val purposeToday = Store.purposeUsageToday()
    val ruled = Store.rules.filter { it.enabled }.flatMap { it.packages }.toSet()
    val avg = d.week.map { it.second }.average().toLong()
    val maxApp = (d.top.firstOrNull()?.time ?: 1L).coerceAtLeast(1L)

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { ScreenHeader(stringResource(R.string.tab_stats), stringResource(R.string.stats_on_device)) }

        item {
            SectionCard(title = stringResource(R.string.today), icon = Icons.Filled.PhoneAndroid) {
                Text(
                    Loc.duration(ctx, d.total),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MiniStat("${d.unlocks}", stringResource(R.string.unlocks), Modifier.weight(1f))
                    MiniStat("${blocks.values.sum()}", stringResource(R.string.blocks), Modifier.weight(1f))
                    MiniStat("${d.appsUsed}", stringResource(R.string.apps_used), Modifier.weight(1f))
                }
            }
        }

        item {
            SectionCard(title = stringResource(R.string.last_7_days), icon = Icons.Filled.BarChart) {
                WeekChart(d.week)
                Text(
                    stringResource(R.string.daily_average, Loc.duration(ctx, avg)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item { PurposeCard(d, onPurposes) }

        item { WeeklyCard(d, avg) }

        item {
            Text(
                stringResource(R.string.most_used_today),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 6.dp)
            )
        }

        if (d.top.isEmpty()) {
            item {
                Text(stringResource(R.string.no_usage_today), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        items(d.top, key = { it.pkg }) { app ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                AppIcon(app.pkg, 40.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            app.label,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (app.pkg in ruled) {
                            Icon(
                                Icons.Filled.Shield,
                                contentDescription = stringResource(R.string.has_rule),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .padding(end = 6.dp)
                                    .size(16.dp)
                            )
                        }
                        Text(Loc.duration(ctx, app.time), style = MaterialTheme.typography.labelLarge)
                    }
                    LinearProgressIndicator(
                        progress = { (app.time.toFloat() / maxApp.toFloat()).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                    val b = blocks[app.pkg] ?: 0
                    Text(
                        stringResource(R.string.opens_n, app.opens) + if (b > 0) " · " + stringResource(R.string.blocks_n, b) else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (app.pip >= MINUTE_MS) {
                        Text(
                            "📺 " + stringResource(R.string.pip_time, Loc.duration(ctx, app.pip)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    val parts = PurposeMath.forApp(app.pkg, purposeToday).filter { it.second >= MINUTE_MS }
                    if (parts.isNotEmpty()) {
                        Text(
                            parts.joinToString(" · ") { (id, ms) ->
                                val p = Store.purposes.firstOrNull { it.id == id }
                                "${p?.emoji ?: "•"} ${Loc.purposeLabel(ctx, p)} ${Loc.duration(ctx, ms)}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PurposeCard(d: StatsData, onPurposes: () -> Unit) {
    val ctx = LocalContext.current
    val now = System.currentTimeMillis()
    val purposes = Store.purposes
    val today = Store.purposeUsageToday()
    val apps = Store.purposeApps

    SectionCard(title = stringResource(R.string.usage_by_purpose), icon = Icons.Filled.Category) {
        if (apps.isEmpty() && Store.fixedPurposes.isEmpty()) {
            Text(
                stringResource(R.string.purpose_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(onClick = onPurposes) { Text(stringResource(R.string.setup_purposes)) }
        } else {

        val productive = PurposeMath.productive(today, purposes)
        val tagged = today.values.sum()
        if (tagged < MINUTE_MS) {
            Text(
                stringResource(R.string.no_classified_today),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Text(
                stringResource(R.string.productive_of_classified, Loc.duration(ctx, productive), Loc.duration(ctx, tagged)),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = Good
            )
            PurposeBar(PurposeMath.totals(today), purposes)
            PurposeMath.totals(today).forEach { (id, ms) ->
                val p = purposes.firstOrNull { it.id == id }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${p?.emoji ?: "•"}  ${Loc.purposeLabel(ctx, p)}", modifier = Modifier.weight(1f))
                    Text(Loc.duration(ctx, ms), style = MaterialTheme.typography.labelLarge)
                }
            }

            // por app: "ChatGPT · 5h, 3h estudando"
            val byApp = today.keys.map { PurposeMath.pkgOf(it) }.distinct()
            byApp.forEach { pkg ->
                val parts = PurposeMath.forApp(pkg, today)
                val appTotal = d.top.firstOrNull { it.pkg == pkg }?.time ?: parts.sumOf { it.second }
                val untagged = appTotal - parts.sumOf { it.second }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                    AppIcon(pkg, 28.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        val best = parts.firstOrNull()
                        val bestP = purposes.firstOrNull { it.id == best?.first }
                        Text(
                            Apps.label(ctx, pkg) + " · " + Loc.duration(ctx, appTotal) +
                                if (best != null) ", " + Loc.duration(ctx, best.second) + " " + Loc.purposeLabel(ctx, bestP).lowercase() else "",
                            style = MaterialTheme.typography.titleSmall
                        )
                        val segs = parts + if (untagged >= MINUTE_MS) listOf("" to untagged) else emptyList()
                        PurposeBar(segs, purposes)
                    }
                }
            }
        }

        // semana por objetivo
        val week = HashMap<String, Long>()
        for (i in 0..6) {
            val day = Fmt.dayKey(Fmt.addDays(Fmt.startOfDay(now), -i) + 3_600_000L)
            Store.purposeUsageOn(day).forEach { (k, v) ->
                val id = PurposeMath.purposeOf(k)
                week[id] = (week[id] ?: 0L) + v
            }
        }
        if (week.values.sum() >= MINUTE_MS) {
            Text(stringResource(R.string.last_7_days), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 6.dp))
            Text(
                week.entries.sortedByDescending { it.value }.joinToString(" · ") { (id, ms) ->
                    val p = purposes.firstOrNull { it.id == id }
                    "${p?.emoji ?: "•"} ${Loc.duration(ctx, ms)}"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        TextButton(onClick = onPurposes) { Text(stringResource(R.string.setup_purposes)) }
        }
    }
}

/** Barra empilhada por objetivo (verde = produtivo, azul = neutro, laranja = lazer, cinza = sem classificação). */
@Composable
private fun PurposeBar(segs: List<Pair<String, Long>>, purposes: List<Purpose>) {
    val total = segs.sumOf { it.second }.coerceAtLeast(1L)
    val neutral = MaterialTheme.colorScheme.primary
    val none = MaterialTheme.colorScheme.outlineVariant
    Row(
        Modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(RoundedCornerShape(5.dp))
    ) {
        segs.filter { it.second > 0L }.forEach { (id, ms) ->
            val color = if (id.isEmpty()) none else kindColor(PurposeMath.kindOf(id, purposes), neutral)
            Box(
                Modifier
                    .weight(ms.toFloat() / total.toFloat())
                    .fillMaxHeight()
                    .background(color)
            )
        }
    }
}

@Composable
private fun WeeklyCard(d: StatsData, avgWeek: Long) {
    val ctx = LocalContext.current
    val goal = Store.dailyGoalMin
    val goalMs = goal * MINUTE_MS
    val now = System.currentTimeMillis()
    val back = Weekly.backFromYesterday(Store.effectiveHistory(), now, 90)
    val productiveToday = Store.productiveOn(Fmt.dayKey(now))
    val todayForGoal = if (Store.discountProductive) (d.total - productiveToday).coerceAtLeast(0L) else d.total
    val streak = Weekly.streak(back, goalMs)
    val last6 = back.take(6)
    val known6 = last6.count { it != null }
    val within6 = Weekly.daysWithin(last6, goalMs)
    val prev = back.drop(6).take(7).filterNotNull()
    val change = if (prev.size >= 5) Weekly.changePct(avgWeek, prev.sum() / prev.size) else null
    val quits = Store.pauseQuitsToday()

    SectionCard(title = stringResource(R.string.goal_week_title), icon = Icons.Filled.Flag) {
        Text(stringResource(R.string.daily_goal), style = MaterialTheme.typography.labelLarge)
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(0, 60, 120, 180, 240, 300).forEach { m ->
                FilterChip(
                    selected = goal == m,
                    onClick = { Store.setDailyGoal(m) },
                    label = { Text(if (m == 0) stringResource(R.string.no_goal) else Loc.minutesLabel(ctx, m)) }
                )
            }
        }
        if (goal > 0) {
            val over = todayForGoal > goalMs
            Text(
                stringResource(R.string.today_of_goal, Loc.duration(ctx, todayForGoal), Loc.minutesLabel(ctx, goal)) +
                    (if (Store.discountProductive && productiveToday >= MINUTE_MS) " " + stringResource(R.string.without_productive, Loc.duration(ctx, productiveToday)) else "") +
                    if (over) " — " + stringResource(R.string.over_goal) else "",
                style = MaterialTheme.typography.bodyMedium
            )
            LinearProgressIndicator(
                progress = { (todayForGoal.toFloat() / goalMs.toFloat()).coerceIn(0f, 1f) },
                color = if (over) Bad else Good,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MiniStat("$streak", stringResource(R.string.days_in_a_row), Modifier.weight(1f))
                MiniStat(
                    if (known6 == 0) "–" else "$within6/$known6",
                    stringResource(R.string.days_on_goal),
                    Modifier.weight(1f)
                )
            }
        }
        Text(
            stringResource(R.string.avg_7_days, Loc.duration(ctx, avgWeek)) + when {
                change == null -> ""
                change < 0 -> " " + stringResource(R.string.change_less, -change)
                change > 0 -> " " + stringResource(R.string.change_more, change)
                else -> " " + stringResource(R.string.change_same)
            },
            style = MaterialTheme.typography.bodyMedium
        )
        val best = d.bestDay
        if (best != null) {
            Text(
                stringResource(R.string.best_day, best.first, Loc.duration(ctx, best.second)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (quits > 0) {
            Text(
                stringResource(R.string.pause_quits, quits),
                style = MaterialTheme.typography.bodyMedium,
                color = Good
            )
        }
    }
}

@Composable
private fun MiniStat(value: String, label: String, modifier: Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun shortDuration(ms: Long): String {
    val m = ms / MINUTE_MS
    return if (m < 60) "${m}m" else "${m / 60}h" + (m % 60).toString().padStart(2, '0')
}

@Composable
private fun WeekChart(week: List<Pair<String, Long>>) {
    val max = (week.maxOfOrNull { it.second } ?: 0L).coerceAtLeast(1L)
    Row(
        Modifier
            .fillMaxWidth()
            .height(180.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        week.forEachIndexed { i, (label, v) ->
            val frac = (v.toFloat() / max.toFloat()).coerceIn(0.02f, 1f)
            val isToday = i == week.lastIndex
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    shortDuration(v),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(0.72f)
                            .fillMaxHeight(frac)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (isToday) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                            )
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
            }
        }
    }
}
