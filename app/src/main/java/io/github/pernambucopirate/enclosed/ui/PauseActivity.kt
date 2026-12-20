// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.pernambucopirate.enclosed.ui

import io.github.pernambucopirate.enclosed.i18n.LocaleHelper
import android.content.Context
import androidx.compose.ui.res.stringResource
import io.github.pernambucopirate.enclosed.R
import io.github.pernambucopirate.enclosed.i18n.Loc
import io.github.pernambucopirate.enclosed.i18n.L
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.pernambucopirate.enclosed.core.Engine
import io.github.pernambucopirate.enclosed.data.Apps
import io.github.pernambucopirate.enclosed.data.PauseGate
import io.github.pernambucopirate.enclosed.data.PurposeTracker
import io.github.pernambucopirate.enclosed.data.Store
import io.github.pernambucopirate.enclosed.data.UsageCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** "Pausa antes de abrir": respiração + contagem regressiva antes de liberar o app. */
class PauseActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrap(newBase))
    }

    companion object {
        const val EXTRA_PKG = "pkg"
        const val EXTRA_SECONDS = "seconds"
        const val EXTRA_ASK_PURPOSE = "askPurpose"
    }

    private var pausePkg by mutableStateOf<String?>(null)
    private var pauseSeconds by mutableIntStateOf(10)
    private var startedAt by mutableLongStateOf(0L)
    private var askPurpose by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        readIntent(intent)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                quit()
            }
        })
        setContent {
            EnclosedTheme(dark = true) {
                PauseScreen(
                    pkg = pausePkg,
                    seconds = pauseSeconds,
                    startedAt = startedAt,
                    askPurpose = askPurpose,
                    onOpen = { purposeId -> openApp(purposeId) },
                    onQuit = { quit() }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readIntent(intent)
    }

    private fun readIntent(i: Intent?) {
        if (i == null) return
        pausePkg = i.getStringExtra(EXTRA_PKG)
        pauseSeconds = i.getIntExtra(EXTRA_SECONDS, 10).coerceIn(0, 120)
        askPurpose = i.getBooleanExtra(EXTRA_ASK_PURPOSE, false)
        startedAt = SystemClock.elapsedRealtime()
    }

    private fun openApp(purposeId: String?) {
        val p = pausePkg
        if (p == null) {
            finish()
            return
        }
        PauseGate.allow(p)
        if (purposeId != null) PurposeTracker.begin(p, purposeId)
        val launch = packageManager.getLaunchIntentForPackage(p)
        finish()
        if (launch != null) {
            try {
                startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Exception) {
            }
        }
    }

    private fun quit() {
        val p = pausePkg
        if (p != null) {
            PauseGate.forget(p)
            Store.countPauseQuit()
        }
        try {
            startActivity(
                Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_HOME)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) {
        }
        finish()
    }
}

@Composable
private fun PauseScreen(
    pkg: String?,
    seconds: Int,
    startedAt: Long,
    askPurpose: Boolean,
    onOpen: (String?) -> Unit,
    onQuit: () -> Unit,
) {
    var chosen by remember(startedAt) { mutableStateOf<String?>(null) }
    val purposes = Store.purposes
    val ctx = LocalContext.current
    val label = remember(pkg) { if (pkg != null) Apps.label(ctx, pkg) else ctx.getString(R.string.this_app) }

    var left by remember(startedAt) { mutableIntStateOf(seconds) }
    LaunchedEffect(startedAt, seconds) {
        while (true) {
            val elapsed = ((SystemClock.elapsedRealtime() - startedAt) / 1000L).toInt()
            left = (seconds - elapsed).coerceAtLeast(0)
            if (left == 0) break
            delay(200L)
        }
    }

    val info by produceState<String?>(null, pkg) {
        val p = pkg ?: return@produceState
        value = withContext(Dispatchers.Default) {
            val now = System.currentTimeMillis()
            val m = UsageCache.get(ctx, now)
            val used = m[p] ?: 0L
            val rem = Engine.evaluate(p, now, Store.rules, Store.focus) { m }.remainingMs
            L.s(ctx, R.string.today_used, Loc.duration(ctx, used)) + if (rem != null) " · " + L.s(ctx, R.string.remaining_x, Loc.duration(ctx, rem)) else ""
        }
    }

    val transition = rememberInfiniteTransition(label = "respiro")
    val scale by transition.animateFloat(
        initialValue = 0.80f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "escala"
    )
    val accent = Color(0xFF8C9BFF)

    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF16204F), Color(0xFF000000))))
            .systemBarsPadding()
            .padding(horizontal = 24.dp, vertical = 20.dp)
    ) {
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)
        ) {
            if (seconds > 0) {
                Text(stringResource(R.string.breathe), color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.titleMedium)
            }
            val circle = if (askPurpose) 130.dp else 190.dp
            Box(Modifier.size(circle), contentAlignment = Alignment.Center) {
                if (seconds > 0) {
                    Box(
                        Modifier
                            .size(circle)
                            .scale(scale)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.18f))
                    )
                    Box(
                        Modifier
                            .size(circle * 0.65f)
                            .scale(scale)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.30f))
                    )
                } else {
                    Box(
                        Modifier
                            .size(circle * 0.7f)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.22f))
                    )
                }
                if (pkg != null) AppIcon(pkg, 56.dp)
            }
            Text(
                stringResource(if (askPurpose) R.string.pause_ask_purpose else R.string.pause_really, label),
                color = Color.White,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            val i = info
            if (i != null) {
                Text(
                    i,
                    color = Color.White.copy(alpha = 0.75f),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
            }
            if (askPurpose) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    purposes.chunked(2).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { p ->
                                val sel = chosen == p.id
                                Column(
                                    Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(if (sel) Color.White else Color.White.copy(alpha = 0.10f))
                                        .clickable { chosen = p.id }
                                        .padding(vertical = 14.dp, horizontal = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(p.emoji, style = MaterialTheme.typography.headlineSmall)
                                    Text(
                                        Loc.purposeLabel(ctx, p),
                                        color = if (sel) Color(0xFF16204F) else Color.White,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        textAlign = TextAlign.Center,
                                        maxLines = 2
                                    )
                                }
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        if (askPurpose) {
            val sel = purposes.firstOrNull { it.id == chosen }
            Button(
                onClick = { onOpen(chosen) },
                enabled = left == 0 && sel != null,
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = Color(0xFF16204F),
                    disabledContainerColor = Color.White.copy(alpha = 0.25f),
                    disabledContentColor = Color.White.copy(alpha = 0.6f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
            ) {
                Text(
                    when {
                        left > 0 -> stringResource(R.string.open_in, left)
                        sel == null -> stringResource(R.string.choose_purpose)
                        else -> stringResource(R.string.open_with, "${sel.emoji} ${Loc.purposeLabel(ctx, sel)}")
                    },
                    fontWeight = FontWeight.SemiBold
                )
            }
            TextButton(
                onClick = onQuit,
                colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.not_now)) }
        } else {
            Button(
                onClick = onQuit,
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF16204F)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
            ) { Text(stringResource(R.string.not_now), fontWeight = FontWeight.SemiBold) }
            TextButton(
                onClick = { onOpen(null) },
                enabled = left == 0,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = Color.White,
                    disabledContentColor = Color.White.copy(alpha = 0.4f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (left > 0) stringResource(R.string.open_in, left) else stringResource(R.string.open_x, label)) }
        }
    }
}
