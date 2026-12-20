// SPDX-License-Identifier: GPL-3.0-or-later
@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.pernambucopirate.enclosed.ui

import android.content.Context
import io.github.pernambucopirate.enclosed.i18n.Loc
import io.github.pernambucopirate.enclosed.i18n.L
import io.github.pernambucopirate.enclosed.R
import androidx.compose.ui.res.stringResource
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhonelinkLock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.pernambucopirate.enclosed.core.Engine
import io.github.pernambucopirate.enclosed.core.FocusSession
import io.github.pernambucopirate.enclosed.core.Fmt
import io.github.pernambucopirate.enclosed.core.MINUTE_MS
import io.github.pernambucopirate.enclosed.core.Rule
import io.github.pernambucopirate.enclosed.core.Sites
import io.github.pernambucopirate.enclosed.core.Weekly
import io.github.pernambucopirate.enclosed.data.Apps
import io.github.pernambucopirate.enclosed.data.Perms
import io.github.pernambucopirate.enclosed.data.Store
import io.github.pernambucopirate.enclosed.data.HistoryRepo
import io.github.pernambucopirate.enclosed.data.UsageCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun HomeScreen(
    tick: Int,
    onEdit: (String?) -> Unit,
    onFocus: () -> Unit,
    onProtection: () -> Unit,
    onLockdown: () -> Unit,
) {
    val ctx = LocalContext.current
    val hasUsage = remember(tick) { Perms.hasUsage(ctx) }
    val hasAcc = remember(tick) { Perms.hasAccessibility(ctx) }
    val isAdmin = remember(tick) { Perms.isAdmin(ctx) }
    val battery = remember(tick) { Perms.ignoresBattery(ctx) }
    val hasNotif = remember(tick) { Perms.hasNotificationAccess(ctx) }
    val home = remember { Apps.homePackages(ctx) + ctx.packageName }

    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var usage by remember { mutableStateOf<Map<String, Long>>(emptyMap()) }
    LaunchedEffect(tick, hasUsage) {
        while (true) {
            now = System.currentTimeMillis()
            if (hasUsage) {
                val t = now
                usage = withContext(Dispatchers.Default) { UsageCache.get(ctx, t) }
            }
            delay(30_000L)
        }
    }
    LaunchedEffect(hasUsage) {
        if (hasUsage) {
            try {
                withContext(Dispatchers.IO) { HistoryRepo.refresh(ctx) }
            } catch (_: Exception) {
            }
        }
    }

    val rules = Store.rules
    val focus = Store.focus
    val strict = Store.isStrict(now)
    val strictUntil = Store.strictUntil
    val screenTime = usage.filterKeys { it !in home && !it.contains(':') }.values.sum()
    val goalMin = Store.dailyGoalMin
    val streak = Weekly.streak(Weekly.backFromYesterday(Store.effectiveHistory(), now, 90), goalMin * MINUTE_MS)
    val productiveToday = Store.productiveOn(Fmt.dayKey(now))
    val needNotif = Store.hideNotifications && !hasNotif
    val blocks = Store.blocksToday().values.sum()
    val ready = hasUsage && hasAcc

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { ScreenHeader(stringResource(R.string.app_name), Loc.todayLabel(ctx)) }

        item {
            HeroCard(
                ready = ready,
                screenTime = screenTime,
                blocks = blocks,
                activeRules = rules.count { it.enabled },
                strict = strict,
                strictUntil = strictUntil,
                now = now,
                streak = if (goalMin > 0) streak else null,
                productive = productiveToday,
            )
        }

        if (!ready || !isAdmin || !battery || needNotif) {
            item {
                SectionCard(title = stringResource(if (ready) R.string.home_reinforce else R.string.home_setup_title), icon = Icons.Filled.Settings) {
                    if (!ready) {
                        Text(
                            stringResource(R.string.home_setup_intro),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    PermRow(stringResource(R.string.perm_usage), stringResource(R.string.perm_usage_desc), hasUsage, stringResource(R.string.action_allow)) {
                        Perms.open(ctx, Perms.usageIntent())
                    }
                    PermRow(stringResource(R.string.perm_accessibility), stringResource(R.string.perm_accessibility_desc), hasAcc, stringResource(R.string.action_enable)) {
                        Perms.open(ctx, Perms.accessibilityIntent())
                    }
                    if (!hasAcc) {
                        Text(
                            stringResource(R.string.restricted_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(onClick = { Perms.open(ctx, Perms.appDetailsIntent(ctx)) }) {
                            Text(stringResource(R.string.open_app_info))
                        }
                    }
                    PermRow(stringResource(R.string.perm_admin), stringResource(R.string.recommended), isAdmin, stringResource(R.string.action_enable)) {
                        Perms.open(ctx, Perms.adminIntent(ctx))
                    }
                    PermRow(stringResource(R.string.perm_battery), stringResource(R.string.perm_battery_desc), battery, stringResource(R.string.action_unrestrict)) {
                        Perms.open(ctx, Perms.batteryIntent(ctx))
                    }
                    if (Store.hideNotifications) {
                        PermRow(stringResource(R.string.perm_notifications), stringResource(R.string.perm_notifications_desc), hasNotif, stringResource(R.string.action_allow)) {
                            Perms.open(ctx, Perms.notificationAccessIntent())
                        }
                    }
                }
            }
        }

        item { LockdownCard(now = now, onOpen = onLockdown) }

        item { FocusCard(focus = focus, now = now, strict = strict, onFocus = onFocus) }

        if (ready && !strict && rules.isNotEmpty()) {
            item {
                InfoBanner(stringResource(R.string.home_strict_tip))
            }
        }

        item {
            Text(
                stringResource(R.string.home_your_rules),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 6.dp)
            )
        }

        if (rules.isEmpty()) {
            item {
                SectionCard {
                    Text(stringResource(R.string.home_no_rules), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(R.string.home_rule_explain),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(onClick = { onEdit(null) }) { Text(stringResource(R.string.home_create_first)) }
                }
            }
        } else {
            items(rules, key = { it.id }) { r ->
                RuleCard(r, now, usage) { onEdit(r.id) }
            }
        }

        if (strict) {
            item {
                TextButton(onClick = onProtection) { Text(stringResource(R.string.strict_active_until, Loc.clock(ctx, strictUntil, now))) }
            }
        }
    }
}

@Composable
private fun HeroCard(
    ready: Boolean,
    screenTime: Long,
    blocks: Int,
    activeRules: Int,
    strict: Boolean,
    strictUntil: Long,
    now: Long,
    streak: Int?,
    productive: Long,
) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val brush = if (ready) {
        Brush.linearGradient(listOf(cs.primary, cs.tertiary))
    } else {
        Brush.linearGradient(listOf(Color(0xFFB45309), Color(0xFFDC2626)))
    }
    val onColor = if (ready) cs.onPrimary else Color.White
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(brush)
            .padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(if (strict) Icons.Filled.Lock else Icons.Filled.Shield, contentDescription = null, tint = onColor)
            Spacer(Modifier.width(8.dp))
            Text(
                when {
                    !ready -> stringResource(R.string.hero_incomplete)
                    strict -> stringResource(R.string.hero_strict_until, Loc.clock(ctx, strictUntil, now))
                    else -> stringResource(R.string.hero_active)
                },
                color = onColor,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            Loc.duration(ctx, screenTime),
            color = onColor,
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold
        )
        Text(stringResource(R.string.hero_screen_today), color = onColor.copy(alpha = 0.85f), style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (productive >= MINUTE_MS) HeroChip(stringResource(R.string.hero_productive, Loc.duration(ctx, productive)), onColor)
            if (streak != null) HeroChip(stringResource(R.string.hero_streak, streak), onColor)
            HeroChip(stringResource(R.string.hero_blocks, blocks), onColor)
            HeroChip(stringResource(R.string.hero_rules, activeRules), onColor)
        }
    }
}

@Composable
private fun HeroChip(text: String, color: Color) {
    Text(
        text,
        color = color,
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.18f))
            .padding(horizontal = 12.dp, vertical = 6.dp)
    )
}

@Composable
private fun LockdownCard(now: Long, onOpen: () -> Unit) {
    val ctx = LocalContext.current
    val ld = Store.lockdownActive(now)
    SectionCard(title = stringResource(R.string.lockdown_name), icon = Icons.Filled.PhonelinkLock) {
        if (ld != null) {
            Text(
                stringResource(R.string.lockdown_active_left, Loc.clock(ctx, ld.until, now), Loc.duration(ctx, ld.until - now)),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = Bad
            )
            Text(
                stringResource(if (ld.chosen.isEmpty()) R.string.lockdown_allowed_calls else R.string.lockdown_allowed_calls_apps),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (ld.chosen.isNotEmpty()) AppIconsRow(ld.chosen)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!ld.locked && !Store.isStrict(now)) {
                    OutlinedButton(onClick = {
                        val err = Store.cancelLockdown()
                        if (err != null) Toast.makeText(ctx, err, Toast.LENGTH_LONG).show()
                    }) { Text(stringResource(R.string.action_end)) }
                }
                TextButton(onClick = onOpen) { Text(stringResource(R.string.action_extend)) }
            }
        } else {
            Text(
                stringResource(R.string.lockdown_card_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(onClick = onOpen) { Text(stringResource(R.string.lockdown_setup_start)) }
        }
    }
}

@Composable
private fun FocusCard(focus: FocusSession?, now: Long, strict: Boolean, onFocus: () -> Unit) {
    val ctx = LocalContext.current
    val active = focus != null && focus.until > now
    SectionCard(title = stringResource(if (active) R.string.focus_active else R.string.focus_now), icon = Icons.Filled.Timer) {
        if (active && focus != null) {
            Text(
                stringResource(R.string.focus_until_apps, Loc.clock(ctx, focus.until, now), focus.packages.size),
                style = MaterialTheme.typography.bodyLarge
            )
            AppIconsRow(focus.packages)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    enabled = !strict,
                    onClick = {
                        val err = Store.cancelFocus()
                        if (err != null) Toast.makeText(ctx, err, Toast.LENGTH_LONG).show()
                    }
                ) { Text(stringResource(if (strict) R.string.locked_by_strict else R.string.action_end)) }
                TextButton(onClick = onFocus) { Text(stringResource(R.string.action_extend)) }
            }
        } else {
            Text(
                stringResource(R.string.focus_card_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(onClick = onFocus) { Text(stringResource(R.string.focus_start)) }
        }
    }
}

private fun ruleSummary(ctx: Context, r: Rule): String {
    val parts = ArrayList<String>()
    if (r.dailyLimitMin > 0) {
        parts.add(L.s(ctx, if (r.limitPerApp) R.string.sum_per_day_app else R.string.sum_per_day, Loc.minutesLabel(ctx, r.dailyLimitMin)))
    }
    if (r.windows.isNotEmpty()) {
        val first = Loc.window(ctx, r.windows.first())
        parts.add(if (r.windows.size > 1) "$first +${r.windows.size - 1}" else first)
    }
    val sites = Sites.ruleDomains(r).size
    if (sites > 0) parts.add(L.s(ctx, R.string.sum_sites, sites))
    if (r.maxOpens > 0) parts.add(L.s(ctx, R.string.sum_opens, r.maxOpens))
    if (r.pauseSeconds > 0) parts.add(L.s(ctx, R.string.sum_pause, r.pauseSeconds))
    if (parts.isEmpty()) parts.add(L.s(ctx, R.string.sum_none))
    return parts.joinToString(" · ")
}

@Composable
private fun RuleCard(r: Rule, now: Long, usage: Map<String, Long>, onClick: () -> Unit) {
    val ctx = LocalContext.current
    val st = Engine.ruleState(r, now, usage)
    val until = st.blockedUntil
    val left = st.limitMs - st.usedMs
    val (statusText, statusColor) = when {
        !r.enabled -> stringResource(R.string.st_disabled) to MaterialTheme.colorScheme.outline
        until != null -> stringResource(R.string.st_blocked_until, Loc.clock(ctx, until, now)) to Bad
        st.limitReached -> stringResource(R.string.st_limit_reached) to Bad
        st.maxOpens > 0 && st.opensUsed >= st.maxOpens -> stringResource(R.string.st_opens_used) to Bad
        st.limitMs > 0L -> stringResource(R.string.st_left_today, Loc.duration(ctx, left)) to (if (left < 10 * MINUTE_MS) Warn else Good)
        else -> stringResource(R.string.st_free_now) to Good
    }

    ElevatedCard(onClick = onClick, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        r.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        ruleSummary(ctx, r),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = r.enabled,
                    onCheckedChange = { v ->
                        val err = Store.setRuleEnabled(r.id, v)
                        if (err != null) Toast.makeText(ctx, err, Toast.LENGTH_LONG).show()
                    }
                )
            }
            if (r.packages.isNotEmpty()) {
                AppIconsRow(r.packages, size = 28.dp)
            } else {
                Text(
                    r.extraSites.joinToString(", "),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (r.enabled && st.limitMs > 0L) {
                val frac = (st.usedMs.toFloat() / st.limitMs.toFloat()).coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { frac },
                    color = statusColor,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                )
            }
            // selos empilhados: lado a lado, o segundo era espremido quando o texto do primeiro é longo
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusPill(statusText, statusColor)
                if (r.enabled && st.maxOpens > 0) {
                    StatusPill(
                        stringResource(R.string.st_opens_count, minOf(st.opensUsed, st.maxOpens), st.maxOpens),
                        if (st.opensUsed >= st.maxOpens) Bad else MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}
