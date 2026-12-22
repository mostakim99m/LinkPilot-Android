package com.linkpilot.app

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.TextUtils
import android.util.Patterns
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.ViewTreeObserver
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.linkpilot.app.Ui.bars
import com.linkpilot.app.Ui.col
import com.linkpilot.app.Ui.dp
import com.linkpilot.app.Ui.dpf
import com.linkpilot.app.Ui.edgeToEdge
import com.linkpilot.app.Ui.iconButton
import com.linkpilot.app.Ui.isNight
import com.linkpilot.app.Ui.ripple
import com.linkpilot.app.Ui.text
import kotlin.math.min

/** The bottom sheet that asks which browser should open a link. */
class PickActivity : Activity() {

    private lateinit var scrim: View
    private lateinit var sheet: LinearLayout
    private var link: Uri? = null
    private var removed: List<String> = emptyList()
    private var closing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        var uri = linkFrom(intent)
        if (uri == null) {
            Toast.makeText(this, "No link found", Toast.LENGTH_SHORT).show()
            finish(); return
        }
        if (Browsers.option(this, Browsers.OPT_CLEAN)) {
            val (cleaned, names) = Cleaner.clean(uri)
            uri = cleaned; removed = names
        }
        link = uri
        // a site rule, then "always open in one browser", opens the link without showing the sheet
        for (pkg in listOfNotNull(Browsers.ruleFor(this, uri), Browsers.always(this))) {
            val b = Browsers.resolveIn(this, pkg, uri) ?: continue
            try { startActivity(Browsers.openIntent(b, uri, intent)); finishNow(); return } catch (_: Exception) { }
        }
        edgeToEdge(!isNight())
        val browsers = Browsers.forLink(this, uri)
        setContentView(build(uri, browsers))
        loadIcons(browsers)
        animateIn()
    }

    // ------------------------------------------------------------------ link
    private fun linkFrom(i: Intent?): Uri? {
        if (i == null) return null
        if (i.action == Intent.ACTION_VIEW) {
            val d = i.data ?: return null
            return if (d.scheme == "http" || d.scheme == "https") d else null
        }
        if (i.action == Intent.ACTION_SEND) {
            val t = i.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString() ?: return null
            val m = Patterns.WEB_URL.matcher(t)
            if (!m.find()) return null
            val s = m.group()
            return Uri.parse(if (s.startsWith("http://", true) || s.startsWith("https://", true)) s else "https://$s")
        }
        return null
    }

    // ------------------------------------------------------------------ views
    private val iconViews = ArrayList<ImageView>()

    private fun build(uri: Uri, browsers: List<Browser>): View {
        val surface = col(R.color.surface)
        val onSurface = col(R.color.on_surface)
        val muted = col(R.color.muted)
        val accent = col(R.color.accent)

        val root = FrameLayout(this)
        scrim = View(this).apply {
            setBackgroundColor(col(R.color.scrim))
            alpha = 0f
            setOnClickListener { dismiss() }
        }
        root.addView(scrim, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))

        sheet = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = Ui.roundTop(surface, dpf(28f))
            elevation = dpf(8f)
            isClickable = true
            visibility = View.INVISIBLE
        }
        val maxW = dp(560)
        val sw = resources.displayMetrics.widthPixels
        root.addView(sheet, FrameLayout.LayoutParams(if (sw > maxW) maxW else MATCH_PARENT, WRAP_CONTENT,
            Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL))

        // drag handle
        sheet.addView(View(this).apply { background = Ui.round(col(R.color.outline), dpf(2f)) },
            LinearLayout.LayoutParams(dp(36), dp(4)).apply {
                gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(12); bottomMargin = dp(18)
            })

        // link header: badge, host + full link, copy, share
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(20), 0, dp(10), 0)
        }
        val host = (uri.host ?: uri.toString()).removePrefix("www.")
        head.addView(text(18f, col(R.color.on_accent_container), true).apply {
            text = host.firstOrNull()?.uppercase() ?: "?"
            gravity = Gravity.CENTER
            background = Ui.round(col(R.color.accent_container), dpf(14f))
        }, LinearLayout.LayoutParams(dp(44), dp(44)))
        val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), 0, dp(6), 0) }
        texts.addView(text(17f, onSurface, true).apply {
            text = host; maxLines = 1; ellipsize = TextUtils.TruncateAt.END
        })
        texts.addView(text(13f, muted).apply {
            text = uri.toString(); maxLines = 2; ellipsize = TextUtils.TruncateAt.END
            setPadding(0, dp(4), 0, 0)
        })
        if (removed.isNotEmpty()) texts.addView(text(12f, accent).apply {
            text = "Tracking removed: " + removed.joinToString(", ")
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            setPadding(0, dp(4), 0, 0)
        })
        head.addView(texts, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        head.addView(iconButton(R.drawable.ic_copy, muted, "Copy link") { copy(uri) }, LinearLayout.LayoutParams(dp(44), dp(44)))
        head.addView(iconButton(R.drawable.ic_share, muted, "Share link") { share(uri) }, LinearLayout.LayoutParams(dp(44), dp(44)))
        sheet.addView(head)

        val label = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.BOTTOM
            setPadding(dp(24), dp(22), dp(24), dp(8))
        }
        label.addView(text(13f, muted, true).apply { text = "Open with"; letterSpacing = 0.04f },
            LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        if (browsers.isNotEmpty()) label.addView(text(12f, muted).apply { text = "Hold for more" })
        sheet.addView(label)

        // browser list (scrolls when there are many)
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), 0, dp(12), 0) }
        val recent = Browsers.recent(this)
        if (browsers.isEmpty()) {
            list.addView(text(15f, muted).apply {
                text = "No browser to show. Install a browser, or turn one back on in LinkPilot."
                setPadding(dp(12), dp(12), dp(12), dp(20))
            })
        }
        val grid = Browsers.option(this, Browsers.OPT_GRID)
        if (grid) {
            // icons in rows of four
            browsers.chunked(GRID_COLUMNS).forEachIndexed { r, chunk ->
                val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; weightSum = GRID_COLUMNS.toFloat() }
                chunk.forEachIndexed { k, b ->
                    val last = r == 0 && k == 0 && recent.firstOrNull() == b.pkg
                    line.addView(cell(b, last, onSurface, accent), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
                }
                list.addView(line, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = dp(4) })
            }
        } else {
            browsers.forEachIndexed { i, b -> list.addView(row(b, i == 0 && recent.firstOrNull() == b.pkg, onSurface, accent)) }
        }
        val scroll = object : ScrollView(this) {
            override fun onMeasure(w: Int, h: Int) {
                val cap = (resources.displayMetrics.heightPixels * 0.6f).toInt()
                super.onMeasure(w, MeasureSpec.makeMeasureSpec(cap, MeasureSpec.AT_MOST))
            }
        }.apply { isVerticalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER }
        scroll.addView(list)
        sheet.addView(scroll, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        // keep the sheet above the navigation bar
        root.setOnApplyWindowInsetsListener { _, insets ->
            val b = bars(insets)
            sheet.setPadding(0, 0, 0, b[1] + dp(14))
            insets
        }
        return root
    }

    private fun row(b: Browser, last: Boolean, onSurface: Int, accent: Int): View {
        val r = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(64)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            val bg = if (last) Ui.round(col(R.color.accent_container), dpf(20f)) else null
            background = ripple(bg, dpf(20f))
            setOnClickListener { open(b) }
            setOnLongClickListener { more(this, b); true }
        }
        val icon = ImageView(this)
        iconViews.add(icon)
        r.addView(icon, LinearLayout.LayoutParams(dp(44), dp(44)))
        val t = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), 0, 0, 0) }
        t.addView(text(16f, if (last) col(R.color.on_accent_container) else onSurface, true).apply {
            text = b.label; maxLines = 1; ellipsize = TextUtils.TruncateAt.END
        })
        val sub = when {
            last && b.isApp -> "Last used · App"
            last -> "Last used"
            b.isApp -> "App"
            else -> null
        }
        if (sub != null) t.addView(text(12f, if (last) accent else col(R.color.muted)).apply { text = sub; setPadding(0, dp(4), 0, 0) })
        r.addView(t, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        r.layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = dp(4) }
        return r
    }

    /** Grid cell: icon over a short name; the last used one is tinted. */
    private fun cell(b: Browser, last: Boolean, onSurface: Int, accent: Int): View {
        val c = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(4), dp(12), dp(4), dp(10))
            val bg = if (last) Ui.round(col(R.color.accent_container), dpf(20f)) else null
            background = ripple(bg, dpf(20f))
            contentDescription = if (last) "${b.label}, last used" else b.label
            setOnClickListener { open(b) }
            setOnLongClickListener { more(this, b); true }
        }
        val icon = ImageView(this)
        iconViews.add(icon)
        c.addView(icon, LinearLayout.LayoutParams(dp(48), dp(48)))
        c.addView(text(12.5f, if (last) col(R.color.on_accent_container) else onSurface, last).apply {
            text = b.label
            gravity = Gravity.CENTER
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            setPadding(0, dp(8), 0, 0)
        }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        if (b.isApp || last) c.addView(text(11f, if (last) accent else col(R.color.muted)).apply {
            text = if (last) "Last used" else "App"
            gravity = Gravity.CENTER
            setPadding(0, dp(2), 0, 0)
        }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        return c
    }

    /** Icons are the slow part of the package manager, so they load off the main thread. */
    private fun loadIcons(browsers: List<Browser>) {
        if (browsers.isEmpty()) return
        val pm = packageManager
        Thread {
            val icons = ArrayList<Drawable?>(browsers.size)
            for (b in browsers) icons.add(try { b.icon(pm) } catch (e: Exception) { null })
            runOnUiThread {
                for (i in icons.indices) {
                    val v = iconViews.getOrNull(i) ?: continue
                    v.alpha = 0f
                    v.setImageDrawable(icons[i])
                    v.animate().alpha(1f).setDuration(120).start()
                }
            }
        }.start()
    }

    // ------------------------------------------------------------------ actions
    /** Long press: always use it for this site, private tab, hide. */
    private fun more(anchor: View, b: Browser) {
        val uri = link ?: return
        val site = Browsers.siteOf(uri)
        val m = PopupMenu(this, anchor, Gravity.END)
        if (site.isNotEmpty()) m.menu.add(0, 1, 0, "Always use for this site")
        if (b.canPrivate) m.menu.add(0, 2, 0, "Open in private tab")
        if (!b.isApp) m.menu.add(0, 3, 0, "Hide ${b.label}")
        m.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                1 -> { Browsers.setRule(this, site, b.pkg); open(b) }
                2 -> open(b, private = true)
                3 -> { Browsers.setHidden(this, b.pkg, true); recreateList() }
            }
            true
        }
        m.show()
    }

    private fun recreateList() {
        val uri = link ?: return
        iconViews.clear()
        val browsers = Browsers.forLink(this, uri)
        val root = build(uri, browsers)
        setContentView(root)
        sheet.visibility = View.VISIBLE
        scrim.alpha = 1f
        loadIcons(browsers)
    }

    private fun open(b: Browser, private: Boolean = false) {
        val uri = link ?: return
        try {
            startActivity(Browsers.openIntent(b, uri, intent, private))
            Browsers.markUsed(this, b.pkg)
            finishNow()
        } catch (e: Exception) {
            Toast.makeText(this, "Could not open ${b.label}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun copy(uri: Uri) {
        getSystemService(ClipboardManager::class.java)
            ?.setPrimaryClip(ClipData.newPlainText("Link", uri.toString()))
        // Android 13+ shows its own confirmation
        if (Build.VERSION.SDK_INT < 33) Toast.makeText(this, "Link copied", Toast.LENGTH_SHORT).show()
        dismiss()
    }

    private fun share(uri: Uri) {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, uri.toString())
        val chooser = Intent.createChooser(send, null)
            .putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, arrayOf(ComponentName(this, PickActivity::class.java)))
        startActivity(chooser)
        finishNow()
    }

    // ------------------------------------------------------------------ motion
    private fun animateIn() {
        sheet.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                sheet.viewTreeObserver.removeOnPreDrawListener(this)
                sheet.translationY = sheet.height.toFloat()
                sheet.visibility = View.VISIBLE
                sheet.animate().translationY(0f).setDuration(260).setInterpolator(DecelerateInterpolator(2.2f)).start()
                scrim.animate().alpha(1f).setDuration(200).start()
                return true
            }
        })
    }

    private fun dismiss() {
        if (closing) return
        closing = true
        val d = min(200L, 120L + sheet.height / 12)
        sheet.animate().translationY(sheet.height.toFloat()).setDuration(d).setInterpolator(AccelerateInterpolator(1.6f)).start()
        scrim.animate().alpha(0f).setDuration(d).withEndAction { finishNow() }.start()
    }

    private fun finishNow() {
        closing = true
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() = dismiss()

    private companion object { const val GRID_COLUMNS = 4 }
}
