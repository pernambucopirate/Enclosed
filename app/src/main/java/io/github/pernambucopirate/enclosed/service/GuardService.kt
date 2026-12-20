// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.pernambucopirate.enclosed.service

import android.os.Build
import io.github.pernambucopirate.enclosed.i18n.Loc
import io.github.pernambucopirate.enclosed.i18n.L
import io.github.pernambucopirate.enclosed.i18n.Texts
import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.media.AudioManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Browser
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.core.content.ContextCompat
import io.github.pernambucopirate.enclosed.R
import io.github.pernambucopirate.enclosed.core.BlockReason
import io.github.pernambucopirate.enclosed.core.Engine
import io.github.pernambucopirate.enclosed.core.Fmt
import io.github.pernambucopirate.enclosed.core.MINUTE_MS
import io.github.pernambucopirate.enclosed.core.Sites
import io.github.pernambucopirate.enclosed.data.AccessibilityKeeper
import io.github.pernambucopirate.enclosed.data.Apps
import io.github.pernambucopirate.enclosed.data.CrashLog
import io.github.pernambucopirate.enclosed.data.OwnerPolicy
import io.github.pernambucopirate.enclosed.data.PauseGate
import io.github.pernambucopirate.enclosed.data.PurposeTracker
import io.github.pernambucopirate.enclosed.data.Perms
import io.github.pernambucopirate.enclosed.data.Store
import io.github.pernambucopirate.enclosed.data.UsageCache
import io.github.pernambucopirate.enclosed.ui.BlockActivity
import io.github.pernambucopirate.enclosed.ui.LockdownActivity
import io.github.pernambucopirate.enclosed.ui.PauseActivity

/**
 * Coração do bloqueio: observa qual app (ou site, no navegador) está em primeiro plano e
 * mostra a tela de bloqueio ou a pausa quando uma regra/foco se aplica.
 * No Modo Rígido também barra telas de Configurações que poderiam desativar o Muralha.
 */
class GuardService : AccessibilityService() {

    companion object {
        @Volatile
        var connected = false
            private set

        private const val TICK_MS = 10_000L
        private const val SLOW_MS = 60_000L

        /** Pacotes do sistema vigiados durante o Modo Rígido. */
        private val PROTECTED_PKGS = setOf(
            "com.android.settings",
            "com.google.android.settings.intelligence",
            "com.google.android.packageinstaller",
            "com.android.packageinstaller",
            "com.google.android.permissioncontroller",
            "com.android.permissioncontroller",
        )

        /** Trechos que só aparecem na tela de Data e hora (para impedir truque do relógio). */
        private val DATE_KEYWORDS = listOf(
            "Fuso horário",
            "Definir horário automaticamente",
            "Time zone",
            "Set time automatically",
            "Zona horaria",
            "Fuseau horaire",
            "Часовой пояс",
            "时区",
            "समय क्षेत्र",
            "المنطقة الزمنية",
            "সময় অঞ্চল",
            "ٹائم زون",
            "منطقہ وقت",
        )
    }

    private val handler = Handler(Looper.getMainLooper())
    private var fgPkg: String? = null
    private var prevFg: String? = null
    private var ignored: Set<String> = emptySet()
    private var homePkgs: Set<String> = emptySet()

    private var lastBlockPkg: String? = null
    private var lastBlockAt = 0L
    private var lastProtectCheck = 0L
    private var lastProtectBlock = 0L
    private var protectPkg: String? = null

    // sites
    private var siteDomain: String? = null
    private var siteSince = 0L
    private var lastSiteCheck = 0L
    private var lastSiteBlock = 0L
    private var sitePkg: String? = null

    // picture-in-picture
    private var hadPip = false
    private var pipPkg: String? = null

    private val warned = HashSet<String>()
    /** Quando cada app saiu do primeiro plano (para não contar "voltei rapidinho" como nova abertura). */
    private val lastLeft = HashMap<String, Long>()
    private var receiverRegistered = false

    private val tick = object : Runnable {
        override fun run() {
            safe {
                checkForeground()
                val p = fgPkg
                if (p != null && Sites.isBrowser(p)) checkSite(p, force = true)
                checkPip()
                PurposeTracker.tick(fgPkg, screenActive(), now())
                if (Store.lockdown != null) updateOverlay()
            }
            handler.postDelayed(this, TICK_MS)
        }
    }

    private val precise = Runnable { safe { checkForeground() } }

    private val slowLoop = object : Runnable {
        override fun run() {
            safe {
                syncOwner()
                NotificationGuard.sweepNow()
                AccessibilityKeeper.ensure(this@GuardService)
            }
            handler.postDelayed(this, SLOW_MS)
        }
    }

    private val protectLater = Runnable {
        safe {
            val p = protectPkg
            if (p != null) checkProtected(p, force = true)
        }
    }

    private val siteLater = Runnable {
        safe {
            val p = sitePkg
            if (p != null && p == fgPkg) checkSite(p, force = true)
        }
    }

    private val storeListener: () -> Unit = {
        handler.post {
            safe {
                UsageCache.invalidate()
                updateOverlay()
                checkForeground()
                syncOwner()
                NotificationGuard.sweepNow()
            }
        }
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = safe {
            when (intent.action) {
                Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> Store.onClockChanged()
                Intent.ACTION_SCREEN_OFF -> {
                    overlay?.hide()
                    flushSite(now(), null)
                    PurposeTracker.flush(now())
                    screenOffAt = now()
                }
                Intent.ACTION_SCREEN_ON -> {
                    PurposeTracker.resetClock(now())
                    UsageCache.invalidate()
                    syncOwner()
                    checkForeground()
                }
                Intent.ACTION_USER_PRESENT -> {
                    val now = now()
                    PurposeTracker.resetClock(now)
                    UsageCache.invalidate()
                    syncOwner()
                    // bloqueado por mais de 30 min = nova sessão (pergunta o objetivo de novo)
                    val longLock = screenOffAt > 0L && now - screenOffAt > 30 * MINUTE_MS
                    if (longLock) PurposeTracker.expire()
                    handler.postDelayed({
                        safe {
                            refreshForeground(longLock)
                            updateOverlay()
                        }
                    }, 400L)
                }
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        connected = true
        safe { setup() }
    }

    private fun setup() {
        Store.recordClockOffset()
        ignored = buildIgnored()
        homePkgs = try {
            Apps.homePackages(this)
        } catch (_: Exception) {
            emptySet()
        }
        if (!receiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_USER_PRESENT)
            }
            ContextCompat.registerReceiver(this, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            receiverRegistered = true
        }
        Store.addListener(storeListener)
        handler.removeCallbacks(tick)
        handler.removeCallbacks(slowLoop)
        handler.postDelayed(tick, TICK_MS)
        handler.post(slowLoop)
    }

    /** Nenhum erro pode derrubar o serviço: se cair, o Android desliga a Acessibilidade do app. */
    private fun safe(block: () -> Unit) {
        try {
            block()
        } catch (t: Throwable) {
            CrashLog.record(this, t)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = safe { handleEvent(event) }

    private fun handleEvent(event: AccessibilityEvent?) {
        val e = event ?: return
        when (e.eventType) {
            AccessibilityEvent.TYPE_WINDOWS_CHANGED -> {
                checkPip()
                return
            }
        }
        val pkg = e.packageName?.toString() ?: return
        when (e.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                if (pkg in PROTECTED_PKGS) {
                    checkProtected(pkg, force = true)
                    scheduleProtectCheck(pkg)
                }
                // teclado, barra de notificações e diálogos do sistema não trocam o app em primeiro plano
                if (pkg in ignored) return
                // pop-ups/janelinhas de outros apps (preenchimento automático, avisos, sobreposições)
                // não são troca de app: só conta quando uma TELA (Activity) de outro app abre
                // (a tela inicial sempre conta: no Moto ela nem sempre informa a Activity)
                if (pkg != fgPkg && pkg !in homePkgs && !isActivity(pkg, e.className?.toString())) return
                // com a tela apagada ou bloqueada nada troca de app (ex.: Moto Unplugged à noite)
                if (!screenActive()) return
                onForeground(pkg)
            }

            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> {
                if (pkg in PROTECTED_PKGS) {
                    checkProtected(pkg, force = false)
                    scheduleProtectCheck(pkg)
                }
                if (pkg == fgPkg && Sites.isBrowser(pkg)) {
                    checkSite(pkg, force = false)
                    sitePkg = pkg
                    handler.removeCallbacks(siteLater)
                    handler.postDelayed(siteLater, 600L)
                }
            }
        }
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        shutdown()
        super.onDestroy()
    }

    private fun shutdown() {
        connected = false
        overlay?.hide()
        flushSite(now(), null)
        PurposeTracker.flush(now())
        handler.removeCallbacksAndMessages(null)
        Store.removeListener(storeListener)
        if (receiverRegistered) {
            try {
                unregisterReceiver(receiver)
            } catch (_: Exception) {
            }
            receiverRegistered = false
        }
    }

    // ------------------------------------------------------------------

    private fun now() = System.currentTimeMillis()

    private fun usage(now: Long): Map<String, Long> = UsageCache.get(this, now)

    private fun buildIgnored(): Set<String> {
        val s = HashSet<String>()
        s.add("com.android.systemui")
        s.add("android")
        try {
            val imm = getSystemService(InputMethodManager::class.java)
            imm?.enabledInputMethodList?.forEach { s.add(it.packageName) }
        } catch (_: Exception) {
        }
        return s
    }

    private fun isInteractive(): Boolean =
        getSystemService(PowerManager::class.java)?.isInteractive ?: true

    /** Tela ligada E desbloqueada. */
    private fun screenActive(): Boolean {
        if (!isInteractive()) return false
        val km = getSystemService(KeyguardManager::class.java) ?: return true
        return !km.isKeyguardLocked
    }

    private var screenOffAt = 0L
    private val activityCache = HashMap<String, Boolean>()

    /** A janela é uma tela (Activity) de verdade do app, e não um pop-up/sobreposição? */
    private fun isActivity(pkg: String, cls: String?): Boolean {
        if (cls.isNullOrEmpty()) return false
        val key = "$pkg/$cls"
        activityCache[key]?.let { return it }
        val r = try {
            @Suppress("DEPRECATION")
            packageManager.getActivityInfo(ComponentName(pkg, cls), 0)
            true
        } catch (_: Exception) {
            false
        }
        if (activityCache.size > 600) activityCache.clear()
        activityCache[key] = r
        return r
    }

    /** Depois de desbloquear, confere qual app está mesmo na tela. */
    private fun refreshForeground(force: Boolean) {
        val root: AccessibilityNodeInfo? = try {
            rootInActiveWindow
        } catch (_: Exception) {
            null
        }
        val pkg = root?.packageName?.toString() ?: fgPkg ?: return
        if (pkg in ignored) return
        if (force && pkg == fgPkg) fgPkg = null // reavalia como entrada nova
        if (pkg != fgPkg) onForeground(pkg) else checkForeground()
    }

    private fun onForeground(pkg: String) {
        val prev = fgPkg
        val changed = pkg != prev
        val now = now()
        if (changed) {
            // telas do próprio Muralha (pausa/bloqueio) não contam como "esteve no app"
            if (prev != null && pkg != packageName) {
                PauseGate.touch(prev, now)
                lastLeft[prev] = now
            }
            if (prev != null && Sites.isBrowser(prev)) flushSite(now, null)
            prevFg = prev
            lastFgChangeAt = now
            fgPkg = pkg
        }
        // objetivo de uso: decidir se pergunta ANTES de atualizar a sessão (volta rápida continua a mesma)
        val fixedPurpose = Store.fixedPurposes[pkg]
        val askPurpose = changed && fixedPurpose == null && pkg in Store.purposeApps && PurposeTracker.needsAsk(pkg, now)
        if (changed) {
            PurposeTracker.onForeground(pkg, now)
            // app com objetivo fixo: começa a sessão sozinho, sem perguntar
            if (fixedPurpose != null && PurposeTracker.needsAsk(pkg, now)) PurposeTracker.begin(pkg, fixedPurpose, now)
        }

        if (Sites.isBrowser(pkg)) checkSite(pkg, force = true)
        if (fgPkg != pkg) return
        // Fique Fora do Celular: camada fixa por cima de tudo, menos os apps liberados e chamadas
        if (handleLockdown(pkg, now)) return
        val ruled = Engine.isRuled(pkg, Store.rules, Store.focus, now)
        if (!ruled && !askPurpose) return

        val wantsPause = ruled && changed &&
            Engine.pauseSecondsFor(pkg, Store.rules) > 0 &&
            PauseGate.needsPause(pkg, now)
        val gate = wantsPause || askPurpose

        // limite de aberturas: conta a entrada no app (a tentativa que passa do limite é bloqueada)
        if (changed && prev != pkg && hasOpenLimit(pkg)) {
            val left = lastLeft[pkg]
            val quickReturn = left != null && now - left < 60_000L
            if (!quickReturn) {
                val exhausted = Engine.opensExhausted(pkg, Store.rules, usage(now))
                // com pausa/pergunta, só conta depois que a pessoa escolher "Abrir" (a menos que já tenha esgotado)
                if (!gate || exhausted) {
                    Store.countOpen(pkg)
                }
            }
        }
        if (ruled) checkForeground()
        if (gate && fgPkg == pkg) {
            // se a pessoa sair da pausa sem escolher, a próxima abertura pede pausa de novo
            if (wantsPause) PauseGate.forget(pkg)
            showPause(pkg, if (wantsPause) Engine.pauseSecondsFor(pkg, Store.rules) else 0, askPurpose)
        }
    }

    private fun hasOpenLimit(pkg: String): Boolean =
        Store.rules.any { it.enabled && it.maxOpens > 0 && pkg in it.packages }

    private fun checkForeground() {
        val pkg = fgPkg ?: return
        if (!isInteractive()) return
        val now = now()
        if (handleLockdown(pkg, now)) return
        if (!Engine.isRuled(pkg, Store.rules, Store.focus, now)) return
        val verdict = Engine.evaluate(pkg, now, Store.rules, Store.focus) { usage(now) }
        val reason = verdict.reason
        if (reason != null) {
            block(pkg, reason)
            return
        }
        PauseGate.touch(pkg, now)
        val left = verdict.remainingMs ?: return
        warnIfNeeded(pkg, left)
        handler.removeCallbacks(precise)
        if (left < TICK_MS + 1_000L) handler.postDelayed(precise, left + 300L)
    }

    private fun warnIfNeeded(pkg: String, left: Long) {
        val threshold = when {
            left <= MINUTE_MS -> 1
            left <= 5 * MINUTE_MS -> 5
            else -> return
        }
        val key = Fmt.dayKey(now()) + "|" + pkg + "|" + threshold
        if (warned.size > 500) warned.clear()
        if (!warned.add(key)) return
        val label = Apps.label(this, pkg)
        val text = if (threshold == 1) L.s(this, R.string.fmt_less_than_min) else Loc.minutesLabel(this, ((left + MINUTE_MS - 1) / MINUTE_MS).toInt())
        Toast.makeText(this, L.s(this, R.string.toast_left, text, label), Toast.LENGTH_LONG).show()
    }

    private fun block(pkg: String, reason: BlockReason) {
        val now = now()
        if (pkg == lastBlockPkg && now - lastBlockAt < 1_500L) return
        lastBlockPkg = pkg
        lastBlockAt = now
        prevFg = pkg
        fgPkg = null
        handler.removeCallbacks(precise)
        Store.countBlock(pkg)
        val (title, msg) = Texts.describe(this, reason, now)
        val shortcuts = if (reason is BlockReason.Lockdown) Store.lockdownActive(now)?.chosen?.toList() ?: emptyList() else emptyList()
        // Sem "voltar ao início": a tela de bloqueio cobre o app direto. Assim o app não
        // entra em picture-in-picture (vídeo flutuante) ao ser bloqueado.
        showBlockScreen(pkg, title, msg, shortcuts, reason is BlockReason.Lockdown)
        NotificationGuard.sweepNow()
    }

    private var overlay: LockdownOverlay? = null

    private fun overlay(): LockdownOverlay {
        overlay?.let { return it }
        val o = LockdownOverlay(
            svc = this,
            shouldShow = { lockdownShouldShow() },
            onLaunch = { p ->
                overlay?.hide()
                fgPkg = p
                try {
                    packageManager.getLaunchIntentForPackage(p)?.let {
                        startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                } catch (_: Exception) {
                }
            },
            onPhone = {
                overlay?.hide()
                try {
                    startActivity(Intent(Intent.ACTION_DIAL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } catch (_: Exception) {
                }
            },
            onCancel = {
                val err = Store.cancelLockdown()
                if (err != null) Toast.makeText(this, err, Toast.LENGTH_LONG).show() else overlay?.hide()
            },
            onDone = {
                overlay?.hide()
                Store.clearEndedLockdown()
            }
        )
        overlay = o
        return o
    }

    /** Ligação tocando ou em andamento (inclui chamadas de voz por app): a camada sai da frente. */
    private fun inCall(): Boolean {
        val am = getSystemService(AudioManager::class.java) ?: return false
        return am.mode == AudioManager.MODE_RINGTONE ||
            am.mode == AudioManager.MODE_IN_CALL ||
            am.mode == AudioManager.MODE_IN_COMMUNICATION
    }

    /** Apps que nunca ficam por baixo da camada: os escolhidos e os de chamada. */
    private fun lockdownAllows(pkg: String?): Boolean {
        val ld = Store.lockdown ?: return true
        if (pkg == null) return false
        if (pkg in ld.chosen) return true
        return pkg in ld.essentials && pkg !in homePkgs && pkg != packageName
    }

    private fun lockdownShouldShow(): Boolean {
        val ld = Store.lockdown ?: return false
        if (!screenActive() || inCall()) return false
        if (!ld.active(now())) return overlay?.isShown == true // fica na tela para mostrar o "Pronto!"
        return !lockdownAllows(fgPkg)
    }

    /** Liga/desliga a camada conforme a situação atual. */
    private fun updateOverlay() {
        Store.restoreSaverIfEnded()
        val ld = Store.lockdown
        if (ld == null) {
            overlay?.hide()
            return
        }
        if (!ld.active(now()) && overlay?.isShown != true) {
            Store.clearEndedLockdown()
            return
        }
        if (lockdownShouldShow()) overlay().show() else overlay?.hide()
    }

    /**
     * Trata o app [pkg] durante o "Fique Fora do Celular". Devolve true se nada mais deve ser feito com ele.
     */
    private fun handleLockdown(pkg: String, now: Long): Boolean {
        val ld = Store.lockdown
        if (ld == null) {
            overlay?.hide()
            return false
        }
        if (!ld.active(now)) {
            updateOverlay()
            return false
        }
        val blocked = ld.blocks(pkg, now)
        if (blocked && !(pkg == lastBlockPkg && now - lastBlockAt < 1_500L)) {
            lastBlockPkg = pkg
            lastBlockAt = now
            Store.countBlock(pkg)
            NotificationGuard.sweepNow()
            // manda o app bloqueado para o fundo (para não continuar tocando vídeo/áudio por baixo)
            performGlobalAction(GLOBAL_ACTION_HOME)
        }
        updateOverlay()
        if (overlay?.isShown != true && (blocked || pkg in homePkgs)) {
            // se o Android não deixar desenhar a camada, usa a tela de cronômetro como reserva
            showLockdown(pkg, false)
        }
        return blocked || pkg in homePkgs || overlay?.isShown == true
    }

    private var lastLockdownShow = 0L

    /** Mostra a tela fixa do "Fique Fora do Celular" (cronômetro + apps liberados). */
    private fun showLockdown(pkg: String, wasBlocked: Boolean) {
        val t = SystemClock.uptimeMillis()
        if (t - lastLockdownShow < 1_000L) return
        lastLockdownShow = t
        prevFg = pkg
        fgPkg = null
        if (wasBlocked) {
            Store.countBlock(pkg)
            NotificationGuard.sweepNow()
        }
        try {
            startActivity(
                Intent(this, LockdownActivity::class.java).addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_NO_USER_ACTION
                )
            )
        } catch (_: Exception) {
        }
    }

    private fun showBlockScreen(
        pkg: String?,
        title: String,
        msg: String,
        shortcuts: List<String> = emptyList(),
        showPhone: Boolean = false,
    ) {
        val i = Intent(this, BlockActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_NO_USER_ACTION
            )
            putExtra(BlockActivity.EXTRA_PKG, pkg)
            putExtra(BlockActivity.EXTRA_TITLE, title)
            putExtra(BlockActivity.EXTRA_MSG, msg)
            putExtra(BlockActivity.EXTRA_SHORTCUTS, shortcuts.toTypedArray())
            putExtra(BlockActivity.EXTRA_PHONE, showPhone)
        }
        try {
            startActivity(i)
        } catch (_: Exception) {
            performGlobalAction(GLOBAL_ACTION_HOME)
        }
    }

    // ---------- Pausa antes de abrir ----------

    private fun showPause(pkg: String, seconds: Int, askPurpose: Boolean) {
        val i = Intent(this, PauseActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_NO_USER_ACTION
            )
            putExtra(PauseActivity.EXTRA_PKG, pkg)
            putExtra(PauseActivity.EXTRA_SECONDS, seconds)
            putExtra(PauseActivity.EXTRA_ASK_PURPOSE, askPurpose)
        }
        try {
            startActivity(i)
        } catch (_: Exception) {
        }
    }

    // ---------- Sites no navegador ----------

    private fun currentHost(pkg: String): String? {
        val ids = Sites.urlBarIds(pkg)
        if (ids.isEmpty()) return null
        val maybeRoot: AccessibilityNodeInfo? = try {
            rootInActiveWindow
        } catch (_: Exception) {
            null
        }
        val root = maybeRoot ?: return null
        if (root.packageName?.toString() != pkg) return null
        for (id in ids) {
            val nodes: List<AccessibilityNodeInfo>? = try {
                root.findAccessibilityNodeInfosByViewId(id)
            } catch (_: Exception) {
                null
            }
            if (nodes == null) continue
            for (n in nodes) {
                val h = Sites.hostOf(n.text?.toString())
                if (h != null) return h
            }
        }
        return null
    }

    /** Soma o tempo do site que estava aberto e passa a contar o novo. */
    private fun flushSite(now: Long, newDomain: String?) {
        val d = siteDomain
        if (d != null) {
            val dt = now - siteSince
            if (dt in 1L..120_000L) Store.addSiteUsage(d, dt)
        }
        siteDomain = newDomain
        siteSince = now
    }

    private fun checkSite(pkg: String, force: Boolean) {
        val t = SystemClock.uptimeMillis()
        if (!force && t - lastSiteCheck < 500L) return
        lastSiteCheck = t
        val now = now()
        if (!isInteractive()) {
            flushSite(now, null)
            return
        }
        val rules = Store.rules
        val focus = Store.focus
        if (!Sites.anySites(rules, focus, now)) {
            flushSite(now, null)
            return
        }
        val host = currentHost(pkg)
        if (host == null) {
            // barra de endereço escondida (rolagem, tela cheia): mantém o site atual contando
            if (siteDomain != null) flushSite(now, siteDomain)
            return
        }
        val domain = Sites.matchedDomain(host, rules, focus, now)
        flushSite(now, domain)
        if (domain == null) return
        val reason = Engine.evaluateSite(host, now, rules, focus) { usage(now) }.reason ?: return
        blockSite(pkg, host, domain, reason)
    }

    private fun blockSite(browser: String, host: String, domain: String, reason: BlockReason) {
        val t = SystemClock.uptimeMillis()
        if (t - lastSiteBlock < 2_000L) return
        lastSiteBlock = t
        val now = now()
        flushSite(now, null)
        Store.countBlock(Sites.key(domain))
        // tira a aba do site da frente, para o navegador não reabrir direto nele
        try {
            val i = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com"))
                .setPackage(browser)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(Browser.EXTRA_APPLICATION_ID, packageName)
            startActivity(i)
        } catch (_: Exception) {
            performGlobalAction(GLOBAL_ACTION_BACK)
        }
        val owner = Store.rules.firstNotNullOfOrNull { Sites.ownerPackage(domain, it.packages) }
        val (title, msg) = Texts.describeSite(this, host, reason, now)
        handler.postDelayed({ showBlockScreen(owner, title, msg) }, 450L)
    }

    // ---------- Picture-in-picture ----------

    private fun pipWindow(): AccessibilityWindowInfo? = if (Build.VERSION.SDK_INT < 26) null else try {
        windows?.firstOrNull { it.isInPictureInPictureMode }
    } catch (_: Exception) {
        null
    }

    private var lastFgChangeAt = 0L
    private var pipSince = 0L
    private var pipPurpose: String? = null

    /** Descobre de qual app é a janela flutuante. */
    private fun pipCandidate(w: AccessibilityWindowInfo): String? {
        val rootPkg = try {
            w.root?.packageName?.toString()
        } catch (_: Exception) {
            null
        }
        if (rootPkg != null && rootPkg !in ignored && rootPkg !in homePkgs && rootPkg != packageName) return rootPkg
        // senão: o app que acabou de sair da tela cheia (entrar em PiP troca o app da frente)
        val fg = fgPkg
        val recent = now() - lastFgChangeAt < 5_000L
        val c = if (recent || fg == null || fg in homePkgs || fg == packageName) prevFg ?: lastBlockPkg else fg
        return c?.takeIf { it !in homePkgs && it != packageName }
    }

    /** Soma o tempo da janela flutuante (só com a tela ligada e desbloqueada). */
    private fun flushPip(now: Long) {
        val p = pipPkg
        if (p != null && screenActive()) {
            val dt = now - pipSince
            if (dt in 1L..120_000L) {
                Store.addPipUsage(p, dt)
                pipPurpose?.let { Store.addPurposeUsage(p, it, dt) }
            }
            // continua "em uso": voltar à tela cheia não pede objetivo/pausa nem conta abertura nova
            PurposeTracker.touch(p, now)
            PauseGate.touch(p, now)
            lastLeft[p] = now
        }
        pipSince = now
    }

    private fun checkPip() {
        val now = now()
        val w = pipWindow()
        if (w == null) {
            if (hadPip) flushPip(now)
            hadPip = false
            pipPkg = null
            pipPurpose = null
            return
        }
        if (!hadPip) {
            hadPip = true
            val c = pipCandidate(w)
            pipPkg = c
            pipSince = now
            pipPurpose = if (c == null) null
            else Store.fixedPurposes[c] ?: (if (!PurposeTracker.needsAsk(c, now)) PurposeTracker.purposeFor(c) else null)
        } else if (now - pipSince >= 5_000L) {
            flushPip(now)
        }
        val p = pipPkg ?: return
        val lockdownHit = Store.lockdownBlocks(p, now)
        if (!lockdownHit) {
            if (!Engine.isRuled(p, Store.rules, Store.focus, now)) return
            if (Engine.evaluate(p, now, Store.rules, Store.focus) { usage(now) }.reason == null) return
        }
        val root: AccessibilityNodeInfo? = try {
            w.root
        } catch (_: Exception) {
            null
        }
        if (root == null) return
        val dismissed = try {
            root.performAction(AccessibilityNodeInfo.ACTION_DISMISS)
        } catch (_: Exception) {
            false
        }
        if (!dismissed) {
            // sem "fechar": expande para tela cheia e o bloqueio normal assume
            try {
                root.performAction(AccessibilityNodeInfo.ACTION_EXPAND)
            } catch (_: Exception) {
            }
        }
    }

    // ---------- Proteção das Configurações (Modo Rígido) ----------

    private fun scheduleProtectCheck(pkg: String) {
        if (!Store.isStrict()) return
        protectPkg = pkg
        handler.removeCallbacks(protectLater)
        handler.postDelayed(protectLater, 400L)
    }

    private fun checkProtected(pkg: String, force: Boolean) {
        if (!Store.isStrict()) return
        val t = SystemClock.uptimeMillis()
        if (!force && t - lastProtectCheck < 300L) return
        lastProtectCheck = t
        val maybeRoot: AccessibilityNodeInfo? = try {
            rootInActiveWindow
        } catch (_: Exception) {
            null
        }
        val root = maybeRoot ?: return
        val rootPkg = root.packageName?.toString()
        if (rootPkg != null && rootPkg != pkg && rootPkg !in PROTECTED_PKGS) return
        val hit = hasText(root, getString(R.string.app_name)) || DATE_KEYWORDS.any { hasText(root, it) }
        if (!hit) return
        if (t - lastProtectBlock < 1_200L) return
        lastProtectBlock = t
        performGlobalAction(GLOBAL_ACTION_HOME)
        val (title, msg) = Texts.protectedScreen(this, Store.strictUntil)
        handler.postDelayed({ showBlockScreen(null, title, msg) }, 250L)
    }

    private fun hasText(root: AccessibilityNodeInfo, text: String): Boolean = try {
        val nodes = root.findAccessibilityNodeInfosByText(text)
        nodes != null && nodes.isNotEmpty()
    } catch (_: Exception) {
        false
    }

    // ---------- Device Owner ----------

    private fun syncOwner() {
        if (!Perms.isOwner(this)) return
        val now = now()
        try {
            OwnerPolicy.sync(this) { usage(now) }
        } catch (_: Exception) {
        }
    }
}
