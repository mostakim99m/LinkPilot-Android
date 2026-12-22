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
    private var closing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        link = linkFrom(intent)
        val uri = link
        if (uri == null) {
            Toast.makeText(this, "No link found", Toast.LENGTH_SHORT).show()
            finish(); return
        }
        edgeToEdge(!isNight())
        val browsers = Browsers.list(this, includeHidden = false)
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
        head.addView(texts, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        head.addView(iconButton(R.drawable.ic_copy, muted, "Copy link") { copy(uri) }, LinearLayout.LayoutParams(dp(44), dp(44)))
        head.addView(iconButton(R.drawable.ic_share, muted, "Share link") { share(uri) }, LinearLayout.LayoutParams(dp(44), dp(44)))
        sheet.addView(head)

        sheet.addView(text(13f, muted, true).apply {
            text = "Open with"
            letterSpacing = 0.04f
            setPadding(dp(24), dp(22), dp(24), dp(8))
        })

        // browser list (scrolls when there are many)
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), 0, dp(12), 0) }
        val recent = Browsers.recent(this)
        if (browsers.isEmpty()) {
            list.addView(text(15f, muted).apply {
                text = "No browser to show. Install a browser, or turn one back on in LinkPilot."
                setPadding(dp(12), dp(12), dp(12), dp(20))
            })
        }
        browsers.forEachIndexed { i, b -> list.addView(row(b, i == 0 && recent.firstOrNull() == b.pkg, onSurface, accent)) }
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
        }
        val icon = ImageView(this)
        iconViews.add(icon)
        r.addView(icon, LinearLayout.LayoutParams(dp(42), dp(42)))
        val t = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), 0, 0, 0) }
        t.addView(text(16f, if (last) col(R.color.on_accent_container) else onSurface, true).apply {
            text = b.label; maxLines = 1; ellipsize = TextUtils.TruncateAt.END
        })
        if (last) t.addView(text(12f, accent).apply { text = "Last used"; setPadding(0, dp(4), 0, 0) })
        r.addView(t, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        r.layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = dp(4) }
        return r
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
    private fun open(b: Browser) {
        val uri = link ?: return
        try {
            startActivity(Browsers.openIntent(b, uri, intent))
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
}
