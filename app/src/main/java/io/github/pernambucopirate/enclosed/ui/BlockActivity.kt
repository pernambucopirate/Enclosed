// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.pernambucopirate.enclosed.ui

import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import io.github.pernambucopirate.enclosed.i18n.LocaleHelper
import android.content.Context
import androidx.compose.ui.res.stringResource
import io.github.pernambucopirate.enclosed.R
import io.github.pernambucopirate.enclosed.i18n.L
import io.github.pernambucopirate.enclosed.i18n.Texts
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.material.icons.filled.Call
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.pernambucopirate.enclosed.data.Apps

/** Tela cheia mostrada quando um app (ou uma tela protegida) é bloqueado. */
class BlockActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrap(newBase))
    }

    companion object {
        const val EXTRA_PKG = "pkg"
        const val EXTRA_TITLE = "title"
        const val EXTRA_MSG = "msg"
        const val EXTRA_SHORTCUTS = "shortcuts"
        const val EXTRA_PHONE = "phone"
    }

    private var blockPkg by mutableStateOf<String?>(null)
    private var blockTitle by mutableStateOf("")
    private var blockMsg by mutableStateOf("")
    private var shortcuts by mutableStateOf<List<String>>(emptyList())
    private var showPhone by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        readIntent(intent)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                goHome()
            }
        })
        setContent {
            EnclosedTheme(dark = true) {
                BlockScreen(
                    pkg = blockPkg,
                    title = blockTitle,
                    msg = blockMsg,
                    shortcuts = shortcuts,
                    showPhone = showPhone,
                    onLaunch = { launch(it) },
                    onPhone = { openPhone() },
                    onHome = { goHome() }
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
        blockPkg = i.getStringExtra(EXTRA_PKG)
        blockTitle = i.getStringExtra(EXTRA_TITLE) ?: L.s(this, R.string.blocked)
        blockMsg = i.getStringExtra(EXTRA_MSG) ?: ""
        shortcuts = i.getStringArrayExtra(EXTRA_SHORTCUTS)?.toList() ?: emptyList()
        showPhone = i.getBooleanExtra(EXTRA_PHONE, false)
    }

    private fun launch(pkg: String) {
        val intent = packageManager.getLaunchIntentForPackage(pkg)
        finish()
        if (intent != null) {
            try {
                startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Exception) {
            }
        }
    }

    private fun openPhone() {
        finish()
        try {
            startActivity(Intent(Intent.ACTION_DIAL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
        }
    }

    private fun goHome() {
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
private fun BlockScreen(
    pkg: String?,
    title: String,
    msg: String,
    shortcuts: List<String>,
    showPhone: Boolean,
    onLaunch: (String) -> Unit,
    onPhone: () -> Unit,
    onHome: () -> Unit,
) {
    val ctx = LocalContext.current
    val label = remember(pkg) { if (pkg != null) Apps.label(ctx, pkg) else null }
    val quote = remember { Texts.quote(ctx, System.currentTimeMillis() / 3_600_000L) }

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF1B2366), Color(0xFF000000))))
            .systemBarsPadding()
            .padding(28.dp)
    ) {
        Column(
            Modifier
                .align(Alignment.Center)
                .padding(bottom = 72.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                Modifier
                    .size(116.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f)),
                contentAlignment = Alignment.Center
            ) {
                if (pkg != null) {
                    AppIcon(pkg, 64.dp)
                } else {
                    Icon(
                        Icons.Filled.Shield,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(56.dp)
                    )
                }
            }
            if (label != null) {
                Text(label, color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.titleMedium)
            }
            Text(
                title,
                color = Color.White,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                msg,
                color = Color.White.copy(alpha = 0.88f),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center
            )
            if (shortcuts.isNotEmpty() || showPhone) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(top = 8.dp)
                ) {
                    if (showPhone) {
                        Shortcut(label = stringResource(R.string.phone), onClick = onPhone) {
                            Icon(Icons.Filled.Call, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
                        }
                    }
                    shortcuts.forEach { p ->
                        val l = remember(p) { Apps.label(ctx, p) }
                        Shortcut(label = l, onClick = { onLaunch(p) }) { AppIcon(p, 40.dp) }
                    }
                }
            }
            Text(
                quote,
                color = Color.White.copy(alpha = 0.55f),
                style = MaterialTheme.typography.bodyMedium,
                fontStyle = FontStyle.Italic,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 12.dp)
            )
        }
        Button(
            onClick = onHome,
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF1B2366)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(56.dp)
        ) {
            Text(stringResource(R.string.back_home), fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun Shortcut(label: String, onClick: () -> Unit, icon: @Composable () -> Unit) {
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
