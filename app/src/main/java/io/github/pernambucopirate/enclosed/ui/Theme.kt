// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.pernambucopirate.enclosed.ui

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

val Good = Color(0xFF2EAD5B)
val Warn = Color(0xFFE09B00)
val Bad = Color(0xFFE5484D)

private val AmoledBlack = Color(0xFF000000)

/**
 * Tema escuro com preto profundo (AMOLED): fundo 100% preto, cartões em cinzas bem escuros
 * e as cores de destaque do sistema (Material You).
 */
@Composable
fun EnclosedTheme(
    @Suppress("UNUSED_PARAMETER") dark: Boolean = true,
    content: @Composable () -> Unit,
) {
    val ctx = LocalContext.current
    val base = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        dynamicDarkColorScheme(ctx)
    } else {
        darkColorScheme(
            primary = Color(0xFFA9B4FF),
            secondary = Color(0xFF8BD6C1),
            tertiary = Color(0xFFFFB4A8),
        )
    }
    val scheme = base.copy(
        background = AmoledBlack,
        onBackground = Color(0xFFEDEDED),
        surface = AmoledBlack,
        onSurface = Color(0xFFEDEDED),
        surfaceVariant = Color(0xFF1C1C1E),
        surfaceTint = Color.Transparent,
        surfaceDim = AmoledBlack,
        surfaceBright = Color(0xFF242426),
        surfaceContainerLowest = AmoledBlack,
        surfaceContainerLow = Color(0xFF0E0E0F),
        surfaceContainer = Color(0xFF0A0A0B),
        surfaceContainerHigh = Color(0xFF161618),
        surfaceContainerHighest = Color(0xFF1E1E20),
        outlineVariant = Color(0xFF2C2C2E),
    )
    MaterialTheme(colorScheme = scheme, content = content)
}
