// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.pernambucopirate.enclosed.ui

import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import io.github.pernambucopirate.enclosed.i18n.LocaleHelper
import android.content.Context
import androidx.compose.ui.res.stringResource
import io.github.pernambucopirate.enclosed.R
import io.github.pernambucopirate.enclosed.i18n.Loc
import androidx.compose.ui.platform.LocalConfiguration
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.PhonelinkLock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.pernambucopirate.enclosed.data.Apps
import io.github.pernambucopirate.enclosed.data.Store
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * Tela fixa do "Fique Fora do Celular": cronômetro até o fim + atalhos para o Telefone e os apps liberados.
 * Enquanto o modo estiver ativo, ir para a tela inicial ou abrir qualquer app bloqueado traz esta tela de volta.
 */
class LockdownActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                // durante o modo, "voltar" não sai daqui
                if (Store.lockdownActive() == null) goHome()
            }
        })
        setContent {
            EnclosedTheme {
                LockdownTimerScreen(
                    onPhone = { openPhone() },
                    onLaunch = { launch(it) },
                    onDone = { goHome() },
                    onCancel = {
                        val err = Store.cancelLockdown()
                        if (err != null) Toast.makeText(this, err, Toast.LENGTH_LONG).show() else goHome()
                    }
                )
            }
        }
    }

    private fun launch(pkg: String) {
        val intent = packageManager.getLaunchIntentForPackage(pkg) ?: return
        try {
            startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
        }
    }

    private fun openPhone() {
        try {
            startActivity(Intent(Intent.ACTION_DIAL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
        }
    }

    private fun goHome() {
        finish()
        try {
            startActivity(
                Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_HOME)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) {
        }
    }
}

private fun hms(ms: Long): String {
    val total = (ms.coerceAtLeast(0L) + 999L) / 1000L
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%02d:%02d", m, s)
}

@Composable
private fun LockdownTimerScreen(
    onPhone: () -> Unit,
    onLaunch: (String) -> Unit,
    onDone: () -> Unit,
    onCancel: () -> Unit,
) {
    val ctx = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(250L)
        }
    }
    val ld = Store.lockdown
    val active = ld != null && now < ld.until

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .systemBarsPadding()
            .padding(28.dp)
    ) {
        if (ld != null && active) {
            val left = ld.until - now
            val start = if (ld.startedAt > 0L) ld.startedAt else now - 1L
            val total = (ld.until - start).coerceAtLeast(1L)
            Column(
                Modifier
                    .align(Alignment.Center)
                    .padding(bottom = 48.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.PhonelinkLock, contentDescription = null, tint = Color.White.copy(alpha = 0.7f))
                    Text(
                        "  " + stringResource(R.string.lockdown_name),
                        color = Color.White.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                val conf = LocalConfiguration.current
                val ring = minOf(260, (conf.screenWidthDp * 0.72f).toInt(), (conf.screenHeightDp * 0.42f).toInt()).coerceAtLeast(150).dp
                Box(Modifier.size(ring), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        progress = { (left.toFloat() / total.toFloat()).coerceIn(0f, 1f) },
                        modifier = Modifier.size(ring),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = Color.White.copy(alpha = 0.08f),
                        strokeWidth = 8.dp
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            hms(left),
                            color = Color.White,
                            fontSize = (if (left >= 3_600_000L) 52f else 64f).let { if (ring < 220.dp) it * 0.72f else it }.sp,
                            fontWeight = FontWeight.Light,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            stringResource(R.string.until_x, Loc.clock(ctx, ld.until, now)),
                            color = Color.White.copy(alpha = 0.6f),
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
                Text(
                    stringResource(R.string.enjoy_offscreen),
                    color = Color.White.copy(alpha = 0.55f),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    TimerShortcut(stringResource(R.string.phone), onPhone) {
                        Icon(Icons.Filled.Call, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                    ld.chosen.forEach { p ->
                        val label = remember(p) { Apps.label(ctx, p) }
                        TimerShortcut(label, { onLaunch(p) }) { AppIcon(p, 40.dp) }
                    }
                }
            }
            if (!ld.locked && !Store.isStrict(now)) {
                TextButton(
                    onClick = onCancel,
                    modifier = Modifier.align(Alignment.BottomCenter)
                ) { Text(stringResource(R.string.end_now), color = Color.White.copy(alpha = 0.5f)) }
            }
        } else {
            Column(
                Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text("🎉", fontSize = 64.sp)
                Text(
                    stringResource(R.string.done),
                    color = Color.White,
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    stringResource(R.string.stayed_off),
                    color = Color.White.copy(alpha = 0.75f),
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center
                )
            }
            Button(
                onClick = onDone,
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(56.dp)
            ) { Text(stringResource(R.string.back_to_phone), fontWeight = FontWeight.SemiBold) }
        }
    }
}

@Composable
private fun TimerShortcut(label: String, onClick: () -> Unit, icon: @Composable () -> Unit) {
    Column(
        Modifier
            .width(72.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.10f)),
            contentAlignment = Alignment.Center
        ) { icon() }
        Text(
            label,
            color = Color.White.copy(alpha = 0.8f),
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 6.dp)
        )
    }
}
