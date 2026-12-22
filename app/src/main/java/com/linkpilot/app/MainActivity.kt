package com.linkpilot.app

import android.app.Activity
import android.app.AlertDialog
import android.app.role.RoleManager
import android.content.Intent
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import com.linkpilot.app.Ui.bars
import com.linkpilot.app.Ui.col
import com.linkpilot.app.Ui.dp
import com.linkpilot.app.Ui.dpf
import com.linkpilot.app.Ui.edgeToEdge
import com.linkpilot.app.Ui.iconButton
import com.linkpilot.app.Ui.isNight
import com.linkpilot.app.Ui.pill
import com.linkpilot.app.Ui.ripple
import com.linkpilot.app.Ui.text

/** Setup screen: make LinkPilot the default browser and choose which browsers the picker shows. */
class MainActivity : Activity() {

    private lateinit var statusBox: LinearLayout
    private lateinit var browserBox: LinearLayout
    private lateinit var ruleBox: LinearLayout
    private lateinit var alwaysRow: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        edgeToEdge(!isNight())
        val scroll = ScrollView(this).apply { isFillViewport = true; overScrollMode = View.OVER_SCROLL_NEVER }
        val page = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(page)
        val padH = dp(20)
        scroll.setOnApplyWindowInsetsListener { _, insets ->
            val b = bars(insets)
            page.setPadding(padH + b[2], b[0] + dp(28), padH + b[3], b[1] + dp(24))
            insets
        }

        page.addView(text(30f, col(R.color.on_surface), true).apply { text = getString(R.string.app_name) })
        page.addView(text(15f, col(R.color.muted)).apply {
            text = "Pick the browser every time you open a link."
            setPadding(0, dp(8), 0, dp(22))
        })

        statusBox = card()
        page.addView(statusBox, cardParams())

        page.addView(section("Browsers",
            "The picker shows the browser you used last at the top. Turn off browsers you never want to see."))
        browserBox = card().apply { setPadding(dp(6), dp(6), dp(6), dp(6)) }
        page.addView(browserBox, cardParams())

        page.addView(section("Site rules", "Links to these sites open straight away, without asking. " +
            "Add one by holding a browser in the picker."))
        ruleBox = card().apply { setPadding(dp(6), dp(6), dp(6), dp(6)) }
        page.addView(ruleBox, cardParams())

        page.addView(section("Options", null))
        val opts = card().apply { setPadding(dp(6), dp(6), dp(6), dp(6)) }
        alwaysRow = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        opts.addView(alwaysRow)
        opts.addView(divider(dp(14)))
        opts.addView(optionRow("Remove tracking from links", "utm_source, fbclid, gclid and similar", Browsers.OPT_CLEAN))
        opts.addView(divider(dp(14)))
        opts.addView(optionRow("Show apps for the link", "e.g. YouTube or Play Store, next to the browsers", Browsers.OPT_APPS))
        page.addView(opts, cardParams())

        page.addView(text(14f, col(R.color.accent), true).apply {
            text = "Reset recent order"
            gravity = Gravity.CENTER
            minHeight = dp(44)
            setPadding(dp(16), 0, dp(16), 0)
            background = ripple(null, dpf(22f))
            setOnClickListener { Browsers.clearRecent(this@MainActivity); refresh() }
        }, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply {
            gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(10)
        })

        page.addView(View(this), LinearLayout.LayoutParams(1, 0, 1f))
        page.addView(text(13f, col(R.color.muted)).apply {
            text = "Developed by Mostakim Alam"
            gravity = Gravity.CENTER
            setPadding(0, dp(28), 0, 0)
        }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        setContentView(scroll)
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun card() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = Ui.round(col(R.color.surface), dpf(24f))
        setPadding(dp(20), dp(20), dp(20), dp(20))
    }

    private fun cardParams() = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)

    private fun refresh() {
        fillStatus()
        fillBrowsers()
        fillRules()
        fillAlways()
    }

    /** "Always open in one browser": off by default; the picker is skipped while it is on. */
    private fun fillAlways() {
        alwaysRow.removeAllViews()
        val pm = packageManager
        val pkg = Browsers.always(this)
        val name = pkg?.let { p -> try { pm.getApplicationLabel(pm.getApplicationInfo(p, 0)).toString() } catch (_: Exception) { null } }
        val sw = switchView(pkg != null)
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(64)
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = ripple(null, dpf(18f))
            setOnClickListener { chooseAlways() }
        }
        val t = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 0, dp(10), 0) }
        t.addView(text(16f, col(R.color.on_surface), true).apply { text = "Always open in one browser" })
        t.addView(text(13f, col(R.color.muted)).apply {
            text = when {
                pkg == null -> "Off — ask every time"
                name == null -> "The chosen browser is not installed — asking every time"
                else -> "Every link opens in $name without asking (site rules still apply)"
            }
            setPadding(0, dp(4), 0, 0)
        })
        row.addView(t, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        row.addView(sw)
        alwaysRow.addView(row)
    }

    private fun chooseAlways() {
        val all = Browsers.list(this, includeHidden = true)
        val labels = arrayOf("Off — ask every time") + all.map { it.label }.toTypedArray()
        val cur = Browsers.always(this)
        val checked = if (cur == null) 0 else all.indexOfFirst { it.pkg == cur } + 1
        AlertDialog.Builder(this)
            .setTitle("Always open in")
            .setSingleChoiceItems(labels, checked) { d, which ->
                Browsers.setAlways(this, if (which == 0) null else all[which - 1].pkg)
                d.dismiss()
                fillAlways()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun section(title: String, note: String?): View {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(4), dp(26), dp(4), dp(12)) }
        box.addView(text(14f, col(R.color.accent), true).apply { text = title })
        if (note != null) box.addView(text(13f, col(R.color.muted)).apply { text = note; setPadding(0, dp(4), 0, 0) })
        return box
    }

    private fun divider(start: Int) = View(this).apply {
        setBackgroundColor(col(R.color.outline))
        layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, 1).apply { marginStart = start; marginEnd = dp(14) }
    }

    private fun switchView(on: Boolean) = Switch(this).apply {
        isChecked = on
        thumbTintList = ColorStateList(arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
            intArrayOf(col(R.color.accent), col(R.color.surface)))
        trackTintList = ColorStateList(arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
            intArrayOf(col(R.color.accent_container), col(R.color.outline)))
        isClickable = false
    }

    private fun optionRow(title: String, note: String, key: String): View {
        val sw = switchView(Browsers.option(this, key))
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(64)
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = ripple(null, dpf(18f))
            setOnClickListener { sw.isChecked = !sw.isChecked; Browsers.setOption(this@MainActivity, key, sw.isChecked) }
        }
        val t = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 0, dp(10), 0) }
        t.addView(text(16f, col(R.color.on_surface), true).apply { text = title })
        t.addView(text(13f, col(R.color.muted)).apply { text = note; setPadding(0, dp(4), 0, 0) })
        row.addView(t, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        row.addView(sw)
        return row
    }

    private fun fillRules() {
        ruleBox.removeAllViews()
        val rules = Browsers.rules(this)
        if (rules.isEmpty()) {
            ruleBox.addView(text(15f, col(R.color.muted)).apply {
                text = "No rules yet."
                setPadding(dp(14), dp(14), dp(14), dp(14))
            })
            return
        }
        val pm = packageManager
        rules.forEachIndexed { i, (site, pkg) ->
            if (i > 0) ruleBox.addView(divider(dp(68)))
            val info = try { pm.getApplicationInfo(pkg, 0) } catch (_: Exception) { null }
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                minimumHeight = dp(64)
                setPadding(dp(14), dp(8), dp(4), dp(8))
            }
            row.addView(ImageView(this).apply { info?.let { setImageDrawable(pm.getApplicationIcon(it)) } },
                LinearLayout.LayoutParams(dp(40), dp(40)))
            val t = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), 0, dp(10), 0) }
            t.addView(text(16f, col(R.color.on_surface), true).apply {
                text = site; maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            })
            t.addView(text(13f, col(R.color.muted)).apply {
                text = info?.let { "Opens in " + pm.getApplicationLabel(it) } ?: "App not installed — rule is skipped"
                setPadding(0, dp(4), 0, 0)
            })
            row.addView(t, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            row.addView(iconButton(R.drawable.ic_close, col(R.color.muted), "Remove rule for $site") {
                Browsers.removeRule(this@MainActivity, site); fillRules()
            }, LinearLayout.LayoutParams(dp(44), dp(44)))
            ruleBox.addView(row)
        }
    }

    // ------------------------------------------------------------------ default browser
    private fun fillStatus() {
        statusBox.removeAllViews()
        val ok = Browsers.isDefault(this)
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        row.addView(ImageView(this).apply {
            setImageResource(if (ok) R.drawable.ic_check else R.drawable.ic_link)
            imageTintList = ColorStateList.valueOf(col(if (ok) R.color.on_accent else R.color.on_accent_container))
            background = Ui.round(col(if (ok) R.color.accent else R.color.accent_container), dpf(22f))
            scaleType = ImageView.ScaleType.CENTER
        }, LinearLayout.LayoutParams(dp(44), dp(44)))
        val t = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), 0, 0, 0) }
        t.addView(text(17f, col(R.color.on_surface), true).apply {
            text = if (ok) "Ready" else "Not set up yet"
        })
        t.addView(text(14f, col(R.color.muted)).apply {
            text = if (ok) "Links from other apps now ask which browser to use."
            else "Set LinkPilot as the default browser so links come here first."
            setPadding(0, dp(4), 0, 0)
        })
        row.addView(t, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        statusBox.addView(row)

        val buttons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; isBaselineAligned = false; setPadding(0, dp(18), 0, 0)
        }
        if (!ok) {
            buttons.addView(pill("Set as default", col(R.color.accent), col(R.color.on_accent)) { askDefault() },
                LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginEnd = dp(10) })
        }
        buttons.addView(pill("Try a link", col(R.color.accent_container), col(R.color.on_accent_container)) {
            startActivity(Intent(this, PickActivity::class.java)
                .setAction(Intent.ACTION_VIEW).setData(Uri.parse("https://github.com/mostakim99m")))
        }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        statusBox.addView(buttons)
    }

    private fun askDefault() {
        if (Build.VERSION.SDK_INT >= 29) {
            val rm = getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_BROWSER) && !rm.isRoleHeld(RoleManager.ROLE_BROWSER)) {
                try {
                    @Suppress("DEPRECATION")
                    startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_BROWSER), REQ_ROLE)
                    return
                } catch (_: Exception) { }
            }
        }
        openDefaultAppsSettings()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        // Android hides the prompt after it was declined twice; then only Settings can do it.
        if (requestCode == REQ_ROLE && resultCode != RESULT_OK && !Browsers.isDefault(this)) openDefaultAppsSettings()
    }

    private fun openDefaultAppsSettings() {
        try { startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)) }
        catch (_: Exception) { startActivity(Intent(Settings.ACTION_SETTINGS)) }
    }

    // ------------------------------------------------------------------ browser list
    private fun fillBrowsers() {
        browserBox.removeAllViews()
        val all = Browsers.list(this, includeHidden = true)
        val hidden = Browsers.hidden(this)
        if (all.isEmpty()) {
            browserBox.addView(text(15f, col(R.color.muted)).apply {
                text = "No other browser is installed."
                setPadding(dp(14), dp(14), dp(14), dp(14))
            })
            return
        }
        val pm = packageManager
        all.forEachIndexed { i, b ->
            if (i > 0) browserBox.addView(divider(dp(68)))
            val sw = switchView(b.pkg !in hidden)
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                minimumHeight = dp(64)
                setPadding(dp(14), dp(8), dp(14), dp(8))
                background = ripple(null, dpf(18f))
                setOnClickListener {
                    sw.isChecked = !sw.isChecked
                    Browsers.setHidden(this@MainActivity, b.pkg, !sw.isChecked)
                }
            }
            row.addView(ImageView(this).apply { setImageDrawable(b.icon(pm)) }, LinearLayout.LayoutParams(dp(40), dp(40)))
            row.addView(text(16f, col(R.color.on_surface), true).apply {
                text = b.label; maxLines = 1; ellipsize = TextUtils.TruncateAt.END; setPadding(dp(14), 0, dp(10), 0)
            }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            row.addView(sw)
            browserBox.addView(row)
        }
    }

    private companion object { const val REQ_ROLE = 1 }
}
