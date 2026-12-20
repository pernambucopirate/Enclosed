// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.pernambucopirate.enclosed.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.pernambucopirate.enclosed.R
import io.github.pernambucopirate.enclosed.i18n.LocaleHelper

/** Endereços públicos do projeto. Troque aqui se o repositório mudar de lugar. */
object Links {
    const val GITHUB = "https://github.com/pernambucopirate/Enclosed"
    const val ISSUES = "$GITHUB/issues"
    const val KOFI = "https://ko-fi.com/pernambucopirate"
    const val PIX_KEY = "7794a7c2-b1c8-4f7a-af95-3ae05116a46c"
}

fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

fun openUrl(ctx: Context, url: String) {
    try {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
        copyText(ctx, url, ctx.getString(R.string.link_copied))
    }
}

fun copyText(ctx: Context, text: String, toast: String) {
    val cm = ctx.getSystemService(ClipboardManager::class.java) ?: return
    cm.setPrimaryClip(ClipData.newPlainText("Enclosed", text))
    // Android 13+ já mostra um aviso próprio ao copiar
    if (Build.VERSION.SDK_INT < 33) Toast.makeText(ctx, toast, Toast.LENGTH_SHORT).show()
}

fun appVersion(ctx: Context): String = try {
    @Suppress("DEPRECATION")
    ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: ""
} catch (_: Exception) {
    ""
}

/** Nome do idioma atual, para mostrar no botão. */
@Composable
fun currentLanguageName(): String {
    val ctx = LocalContext.current
    val lang = LocaleHelper.lang(ctx)
    return if (lang.isEmpty()) stringResource(R.string.language_system)
    else LocaleHelper.LANGUAGES.firstOrNull { it.first == lang }?.second ?: lang
}

/** Lista de idiomas; ao escolher, salva e recria a tela no novo idioma. */
@Composable
fun LanguageDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val current = LocaleHelper.lang(ctx)
    val options = listOf("" to stringResource(R.string.language_system)) + LocaleHelper.LANGUAGES
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.language)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                options.forEach { (code, name) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(
                                selected = code == current,
                                role = Role.RadioButton,
                                onClick = {
                                    onDismiss()
                                    if (code != current) {
                                        LocaleHelper.setLang(ctx, code)
                                        ctx.findActivity()?.recreate()
                                    }
                                }
                            )
                            .padding(vertical = 6.dp)
                    ) {
                        RadioButton(selected = code == current, onClick = null)
                        Spacer(Modifier.width(12.dp))
                        Text(name, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

@Composable
fun LanguageCard() {
    var open by remember { mutableStateOf(false) }
    SectionCard(title = stringResource(R.string.language), icon = Icons.Filled.Language) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                currentLanguageName(),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f)
            )
            FilledTonalButton(onClick = { open = true }) { Text(stringResource(R.string.change)) }
        }
        Text(
            stringResource(R.string.translation_help),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    if (open) LanguageDialog { open = false }
}

/** Seção "Doação": mensagem do autor, Ko-fi, Pix e repositório. */
@Composable
fun DonationCard() {
    val ctx = LocalContext.current
    SectionCard(title = stringResource(R.string.donation), icon = Icons.Filled.Favorite) {
        Text(
            stringResource(R.string.donation_message),
            style = MaterialTheme.typography.bodyLarge,
            fontStyle = FontStyle.Italic
        )
        Text(
            "— pernambucopirate",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.End)
        )
        Button(onClick = { openUrl(ctx, Links.KOFI) }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.LocalCafe, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.donate_kofi))
        }

        Text(stringResource(R.string.pix_key), style = MaterialTheme.typography.labelLarge)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { copyText(ctx, Links.PIX_KEY, ctx.getString(R.string.pix_copied)) }
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 12.dp)) {
                SelectionContainer(Modifier.weight(1f)) {
                    Text(Links.PIX_KEY, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
                }
                IconButton(onClick = { copyText(ctx, Links.PIX_KEY, ctx.getString(R.string.pix_copied)) }) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = stringResource(R.string.copy))
                }
            }
        }

        OutlinedButton(onClick = { openUrl(ctx, Links.GITHUB) }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.Code, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.source_code))
        }
        TextButton(onClick = { openUrl(ctx, Links.ISSUES) }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.report_problem))
        }
        Text(
            stringResource(R.string.about_line, appVersion(ctx)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
    }
}

/** Primeira abertura: idioma + o que o app faz com as permissões. */
object Onboarding {
    private const val PREFS = "enclosed_ui"
    fun done(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("onboarded", false)
    fun finish(ctx: Context) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("onboarded", true).apply()
    }
}

@Composable
fun WelcomeScreen(onContinue: () -> Unit) {
    var langOpen by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("🛡️", style = MaterialTheme.typography.displayMedium)
        Text(
            stringResource(R.string.welcome_title),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )
        Text(stringResource(R.string.welcome_subtitle), style = MaterialTheme.typography.bodyLarge)

        OutlinedButton(onClick = { langOpen = true }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.Language, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.language) + ": " + currentLanguageName())
        }

        SectionCard(title = stringResource(R.string.privacy_title)) {
            WelcomePoint("🔒", stringResource(R.string.privacy_p1))
            WelcomePoint("♿", stringResource(R.string.privacy_p2))
            WelcomePoint("📊", stringResource(R.string.privacy_p3))
            WelcomePoint("🧩", stringResource(R.string.privacy_p4))
        }
        Text(
            stringResource(R.string.welcome_license),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Button(onClick = onContinue, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.welcome_continue))
        }
    }
    if (langOpen) LanguageDialog { langOpen = false }
}

@Composable
private fun WelcomePoint(emoji: String, text: String) {
    Row {
        Text(emoji, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}
