// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.pernambucopirate.enclosed.i18n

import android.os.LocaleList
import android.os.Build
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/** Idioma escolhido no app ("" = seguir o sistema). */
object LocaleHelper {
    private const val PREFS = "enclosed_locale"
    private const val KEY = "lang"

    /** Código BCP-47 → nome no próprio idioma. */
    val LANGUAGES: List<Pair<String, String>> = listOf(
        "en" to "English",
        "pt" to "Português",
        "es" to "Español",
        "zh-CN" to "中文（简体）",
        "hi" to "हिन्दी",
        "fr" to "Français",
        "ar" to "العربية",
        "bn" to "বাংলা",
        "ru" to "Русский",
        "ur" to "اردو",
    )

    /** No Android 13+ o idioma fica no próprio sistema (Configurações → Idiomas do app). */
    private fun systemManaged() = Build.VERSION.SDK_INT >= 33

    fun lang(ctx: Context): String {
        if (systemManaged()) {
            return try {
                val list = ctx.getSystemService(LocaleManager::class.java)?.applicationLocales
                if (list == null || list.isEmpty) "" else normalize(list[0].toLanguageTag())
            } catch (_: Exception) {
                ""
            }
        }
        return ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "") ?: ""
    }

    /** "zh-Hans-CN" → "zh-CN", "pt-BR" → "pt", etc. */
    private fun normalize(tag: String): String {
        val l = Locale.forLanguageTag(tag)
        if (l.language == "zh") return "zh-CN"
        return LANGUAGES.firstOrNull { it.first == l.language }?.first ?: l.language
    }

    fun setLang(ctx: Context, lang: String) {
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, lang).commit()
        L.clear()
        if (systemManaged()) {
            try {
                ctx.getSystemService(LocaleManager::class.java)?.applicationLocales =
                    if (lang.isEmpty()) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(lang)
            } catch (_: Exception) {
            }
        }
    }

    fun locale(lang: String): Locale = Locale.forLanguageTag(lang)

    /** Contexto com o idioma escolhido (usar em attachBaseContext das Activities e serviços). */
    fun wrap(base: Context): Context {
        if (systemManaged()) return base // o sistema já aplica o idioma do app
        val lang = try {
            base.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "") ?: ""
        } catch (_: Exception) {
            ""
        }
        if (lang.isEmpty()) return base
        val loc = locale(lang)
        Locale.setDefault(loc)
        val conf = Configuration(base.resources.configuration)
        conf.setLocale(loc)
        conf.setLayoutDirection(loc)
        return base.createConfigurationContext(conf)
    }
}
