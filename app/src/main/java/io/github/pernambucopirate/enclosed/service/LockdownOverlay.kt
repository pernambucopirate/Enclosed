// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.pernambucopirate.enclosed.service

import io.github.pernambucopirate.enclosed.i18n.Loc
import io.github.pernambucopirate.enclosed.i18n.L
import android.widget.ScrollView
import io.github.pernambucopirate.enclosed.R
import android.accessibilityservice.AccessibilityService
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import io.github.pernambucopirate.enclosed.data.Apps
import io.github.pernambucopirate.enclosed.data.Store
import java.util.Locale

/**
 * Camada fixa do "Fique Fora do Celular", desenhada pelo serviço de Acessibilidade por cima de tudo
 * (tela inicial, apps recentes, outros apps). Gestos de "início" e "recentes" não tiram ela da frente.
 * Só some quando um app liberado/Telefone está aberto, durante chamadas ou com a tela bloqueada.
 */
class LockdownOverlay(
    private val svc: AccessibilityService,
    private val shouldShow: () -> Boolean,
    private val onLaunch: (String) -> Unit,
    private val onPhone: () -> Unit,
    private val onCancel: () -> Unit,
    private val onDone: () -> Unit,
) {
    private val wm = svc.getSystemService(WindowManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private var root: FrameLayout? = null
    private var title: TextView? = null
    private var timer: TextView? = null
    private var until: TextView? = null
    private var subtitle: TextView? = null
    private var shortcuts: LinearLayout? = null
    private var cancel: TextView? = null
    private var done: TextView? = null
    private var shortcutsKey = ""

    val isShown: Boolean get() = root != null

    private val ticker = object : Runnable {
        override fun run() {
            try {
                if (!shouldShow()) {
                    hide()
                    return
                }
                refresh()
            } catch (_: Exception) {
            }
            handler.postDelayed(this, 1_000L)
        }
    }

    private fun dp(v: Int): Int = (v * svc.resources.displayMetrics.density).toInt()

    /** Mostra a camada. Devolve false se o Android não deixou desenhar. */
    fun show(): Boolean {
        if (root != null) {
            refresh()
            return true
        }
        return try {
            val v = build()
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.OPAQUE
            )
            params.gravity = Gravity.TOP or Gravity.START
            wm?.addView(v, params) ?: return false
            root = v
            shortcutsKey = ""
            refresh()
            handler.removeCallbacks(ticker)
            handler.postDelayed(ticker, 1_000L)
            true
        } catch (_: Exception) {
            root = null
            false
        }
    }

    fun hide() {
        handler.removeCallbacks(ticker)
        val r = root ?: return
        root = null
        try {
            wm?.removeView(r)
        } catch (_: Exception) {
        }
    }

    private fun text(size: Float, color: Int, bold: Boolean = false): TextView = TextView(svc).apply {
        textSize = size
        setTextColor(color)
        gravity = Gravity.CENTER
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

    private fun build(): FrameLayout {
        val frame = FrameLayout(svc)
        frame.setBackgroundColor(Color.BLACK)
        frame.isClickable = true // engole toques: nada passa para o que está embaixo

        val col = LinearLayout(svc).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        title = text(16f, Color.argb(180, 255, 255, 255)).apply { text = L.s(svc, R.string.lockdown_name) }
        val shortScreen = svc.resources.configuration.screenHeightDp < 520
        timer = text(if (shortScreen) 44f else 64f, Color.WHITE).apply {
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
            setPadding(0, dp(12), 0, 0)
        }
        until = text(16f, Color.argb(160, 255, 255, 255))
        subtitle = text(14f, Color.argb(130, 255, 255, 255)).apply {
            text = L.s(svc, R.string.enjoy_offscreen)
            setPadding(dp(24), dp(16), dp(24), dp(20))
        }
        shortcuts = LinearLayout(svc).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        done = text(17f, Color.BLACK, bold = true).apply {
            text = L.s(svc, R.string.back_to_phone)
            background = GradientDrawable().apply {
                setColor(Color.WHITE)
                cornerRadius = dp(18).toFloat()
            }
            setPadding(dp(28), dp(16), dp(28), dp(16))
            visibility = View.GONE
            setOnClickListener { onDone() }
        }
        col.addView(title)
        col.addView(timer)
        col.addView(until)
        col.addView(subtitle)
        col.addView(shortcuts)
        col.addView(done, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(24) })

        // Rolável: em telas baixas (paisagem, aparelhos pequenos) nada fica cortado.
        col.setPadding(0, dp(24), 0, dp(110))
        val scroll = ScrollView(svc).apply {
            isFillViewport = true
            isVerticalScrollBarEnabled = false
        }
        val center = FrameLayout(svc)
        center.addView(col, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER
        ))
        scroll.addView(center, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ))
        frame.addView(scroll, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ))

        cancel = text(14f, Color.argb(120, 255, 255, 255)).apply {
            text = L.s(svc, R.string.end_now)
            setPadding(dp(24), dp(16), dp(24), dp(16))
            setOnClickListener { onCancel() }
        }
        frame.addView(cancel, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        ).apply { bottomMargin = dp(48) })
        return frame
    }

    private fun shortcut(label: String, iconView: View, onClick: () -> Unit): LinearLayout =
        LinearLayout(svc).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(10), dp(8), dp(10), dp(8))
            val circle = FrameLayout(svc).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.argb(28, 255, 255, 255))
                }
            }
            circle.addView(iconView, FrameLayout.LayoutParams(dp(36), dp(36), Gravity.CENTER))
            addView(circle, LinearLayout.LayoutParams(dp(58), dp(58)))
            addView(text(12f, Color.argb(200, 255, 255, 255)).apply {
                text = label
                maxLines = 1
                setPadding(0, dp(6), 0, 0)
            }, LinearLayout.LayoutParams(dp(76), LinearLayout.LayoutParams.WRAP_CONTENT))
            setOnClickListener { onClick() }
        }

    private fun rebuildShortcuts(chosen: Set<String>) {
        val row = shortcuts ?: return
        val key = chosen.sorted().joinToString(",")
        if (key == shortcutsKey) return
        shortcutsKey = key
        row.removeAllViews()
        val phoneIcon = ImageView(svc).apply {
            setImageResource(android.R.drawable.sym_action_call)
            setColorFilter(Color.WHITE)
        }
        row.addView(shortcut(L.s(svc, R.string.phone), phoneIcon) { onPhone() })
        for (p in chosen) {
            val icon = ImageView(svc)
            try {
                icon.setImageDrawable(svc.packageManager.getApplicationIcon(p))
            } catch (_: Exception) {
            }
            row.addView(shortcut(Apps.label(svc, p), icon) { onLaunch(p) })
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

    fun refresh() {
        val now = System.currentTimeMillis()
        val ld = Store.lockdown
        if (ld != null && ld.active(now)) {
            title?.text = L.s(svc, R.string.lockdown_name)
            timer?.textSize = if (ld.until - now >= 3_600_000L) 56f else 68f
            timer?.text = hms(ld.until - now)
            until?.text = L.s(svc, R.string.until_x, Loc.clock(svc, ld.until, now))
            subtitle?.visibility = View.VISIBLE
            shortcuts?.visibility = View.VISIBLE
            rebuildShortcuts(ld.chosen)
            done?.visibility = View.GONE
            cancel?.visibility = if (!ld.locked && !Store.isStrict(now)) View.VISIBLE else View.GONE
        } else {
            title?.text = "🎉"
            title?.textSize = 48f
            timer?.textSize = 34f
            timer?.text = L.s(svc, R.string.done)
            until?.text = L.s(svc, R.string.stayed_off)
            subtitle?.visibility = View.GONE
            shortcuts?.visibility = View.GONE
            cancel?.visibility = View.GONE
            done?.visibility = View.VISIBLE
        }
    }
}
