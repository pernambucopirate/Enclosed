// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.pernambucopirate.enclosed.core

/** Sites equivalentes aos apps e leitura da barra de endereço dos navegadores. */
object Sites {

    /** Chave usada no mapa de uso para o tempo gasto num site pelo navegador. */
    fun key(domain: String) = "web:$domain"

    private val APP_DOMAINS: Map<String, List<String>> = mapOf(
        "com.instagram.android" to listOf("instagram.com"),
        "com.instagram.lite" to listOf("instagram.com"),
        "com.instagram.barcelona" to listOf("threads.net", "threads.com"),
        "com.facebook.katana" to listOf("facebook.com", "fb.com", "fb.watch"),
        "com.facebook.lite" to listOf("facebook.com", "fb.com", "fb.watch"),
        "com.zhiliaoapp.musically" to listOf("tiktok.com"),
        "com.ss.android.ugc.trill" to listOf("tiktok.com"),
        "com.zhiliaoapp.musically.go" to listOf("tiktok.com"),
        "com.google.android.youtube" to listOf("youtube.com", "youtu.be"),
        "com.google.android.apps.youtube.music" to listOf("music.youtube.com"),
        "com.twitter.android" to listOf("twitter.com", "x.com"),
        "com.reddit.frontpage" to listOf("reddit.com"),
        "com.snapchat.android" to listOf("snapchat.com"),
        "com.pinterest" to listOf("pinterest.com", "pin.it", "br.pinterest.com"),
        "com.netflix.mediaclient" to listOf("netflix.com"),
        "com.kwai.video" to listOf("kwai.com"),
        "com.kwai.bulldog" to listOf("kwai.com"),
        "com.linkedin.android" to listOf("linkedin.com"),
        "com.discord" to listOf("discord.com"),
        "tv.twitch.android.app" to listOf("twitch.tv"),
        "com.amazon.avod.thirdpartyclient" to listOf("primevideo.com"),
        "com.disney.disneyplus" to listOf("disneyplus.com"),
        "com.wbd.stream" to listOf("max.com"),
        "com.hbo.hbonow" to listOf("max.com"),
        "com.globo.globotv" to listOf("globoplay.globo.com"),
        "com.whatsapp" to listOf("web.whatsapp.com"),
        "org.telegram.messenger" to listOf("web.telegram.org"),
        "com.spotify.music" to listOf("open.spotify.com"),
        "com.shopee.br" to listOf("shopee.com.br"),
        "com.mercadolibre" to listOf("mercadolivre.com.br"),
        "com.tinder" to listOf("tinder.com"),
        "com.bumble.app" to listOf("bumble.com"),
        "com.roblox.client" to listOf("roblox.com"),
        "com.tumblr" to listOf("tumblr.com"),
        "com.vkontakte.android" to listOf("vk.com"),
    )

    /** IDs da barra de endereço por navegador. */
    private val URL_BAR_IDS: Map<String, List<String>> = mapOf(
        "com.android.chrome" to listOf("com.android.chrome:id/url_bar"),
        "com.chrome.beta" to listOf("com.chrome.beta:id/url_bar"),
        "com.chrome.dev" to listOf("com.chrome.dev:id/url_bar"),
        "com.chrome.canary" to listOf("com.chrome.canary:id/url_bar"),
        "com.brave.browser" to listOf("com.brave.browser:id/url_bar"),
        "com.microsoft.emmx" to listOf("com.microsoft.emmx:id/url_bar"),
        "com.vivaldi.browser" to listOf("com.vivaldi.browser:id/url_bar"),
        "com.kiwibrowser.browser" to listOf("com.kiwibrowser.browser:id/url_bar"),
        "com.ecosia.android" to listOf("com.ecosia.android:id/url_bar"),
        "org.mozilla.firefox" to listOf(
            "org.mozilla.firefox:id/mozac_browser_toolbar_url_view",
            "org.mozilla.firefox:id/url_bar_title"
        ),
        "org.mozilla.firefox_beta" to listOf("org.mozilla.firefox_beta:id/mozac_browser_toolbar_url_view"),
        "org.mozilla.fenix" to listOf("org.mozilla.fenix:id/mozac_browser_toolbar_url_view"),
        "org.mozilla.focus" to listOf(
            "org.mozilla.focus:id/mozac_browser_toolbar_url_view",
            "org.mozilla.focus:id/display_url"
        ),
        "com.opera.browser" to listOf("com.opera.browser:id/url_field", "com.opera.browser:id/url_bar"),
        "com.opera.gx" to listOf("com.opera.gx:id/url_field"),
        "com.opera.mini.native" to listOf("com.opera.mini.native:id/url_field"),
        "com.sec.android.app.sbrowser" to listOf("com.sec.android.app.sbrowser:id/location_bar_edit_text"),
        "com.duckduckgo.mobile.android" to listOf("com.duckduckgo.mobile.android:id/omnibarTextInput"),
    )

    fun isBrowser(pkg: String?): Boolean = pkg != null && URL_BAR_IDS.containsKey(pkg)

    fun urlBarIds(pkg: String): List<String> = URL_BAR_IDS[pkg] ?: emptyList()

    fun domainsFor(pkg: String): List<String> = APP_DOMAINS[pkg] ?: emptyList()

    /** Pacote da regra a que o domínio pertence (para mostrar o ícone do app). */
    fun ownerPackage(domain: String, packages: Collection<String>): String? =
        packages.firstOrNull { p -> domainsFor(p).any { it == domain } }

    fun ruleDomains(r: Rule): Set<String> {
        val out = LinkedHashSet<String>()
        if (r.blockSites) r.packages.forEach { out.addAll(domainsFor(it)) }
        out.addAll(r.extraSites)
        return out
    }

    fun matches(host: String, domain: String): Boolean = host == domain || host.endsWith(".$domain")

    /** Extrai o host do texto da barra de endereço; null se for uma busca/digitação qualquer. */
    fun hostOf(raw: String?): String? {
        if (raw == null) return null
        var s = raw.trim().lowercase()
        if (s.isEmpty() || s.contains(' ')) return null
        val scheme = s.indexOf("://")
        if (scheme >= 0) s = s.substring(scheme + 3)
        val at = s.indexOf('@')
        if (at >= 0 && at < (s.indexOf('/').takeIf { it >= 0 } ?: s.length)) s = s.substring(at + 1)
        val end = s.indexOfAny(charArrayOf('/', '?', '#', ':'))
        if (end >= 0) s = s.substring(0, end)
        if (s.startsWith("www.")) s = s.substring(4)
        if (s.length < 3 || !s.contains('.') || s.startsWith('.') || s.endsWith('.')) return null
        if (s.any { !(it.isLetterOrDigit() || it == '.' || it == '-') }) return null
        return s
    }

    fun normalizeDomain(input: String): String? = hostOf(input)

    /** Domínio (de alguma regra ativa ou do foco) que cobre este host. */
    fun matchedDomain(host: String, rules: List<Rule>, focus: FocusSession?, now: Long): String? {
        if (focus != null && now < focus.until) {
            for (p in focus.packages) {
                val d = domainsFor(p).firstOrNull { matches(host, it) }
                if (d != null) return d
            }
        }
        for (r in rules) {
            if (!r.enabled) continue
            val d = ruleDomains(r).firstOrNull { matches(host, it) }
            if (d != null) return d
        }
        return null
    }

    fun anySites(rules: List<Rule>, focus: FocusSession?, now: Long): Boolean {
        if (focus != null && now < focus.until && focus.packages.any { domainsFor(it).isNotEmpty() }) return true
        return rules.any { it.enabled && ruleDomains(it).isNotEmpty() }
    }
}
