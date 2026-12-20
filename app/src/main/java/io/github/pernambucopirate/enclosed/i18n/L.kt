// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.pernambucopirate.enclosed.i18n

import android.content.Context
import android.content.res.Configuration

/**
 * Textos traduzidos fora das telas (serviços, avisos, mensagens de erro).
 * Sempre usa o idioma escolhido no momento, mesmo que ele tenha mudado depois do serviço iniciar.
 */
object L {
    private var cachedLang: String? = null
    private var cachedCtx: Context? = null

    @Synchronized
    fun clear() {
        cachedLang = null
        cachedCtx = null
    }

    @Synchronized
    fun ctx(any: Context): Context {
        val app = any.applicationContext ?: any
        val lang = LocaleHelper.lang(app)
        if (lang.isEmpty()) return app
        val c = cachedCtx
        if (c != null && cachedLang == lang) return c
        val loc = LocaleHelper.locale(lang)
        val conf = Configuration(app.resources.configuration)
        conf.setLocale(loc)
        conf.setLayoutDirection(loc)
        val made = app.createConfigurationContext(conf)
        cachedLang = lang
        cachedCtx = made
        return made
    }

    fun s(ctx: Context, id: Int, vararg args: Any): String =
        if (args.isEmpty()) ctx(ctx).getString(id) else ctx(ctx).getString(id, *args)

    fun arr(ctx: Context, id: Int): Array<String> = ctx(ctx).resources.getStringArray(id)
}
