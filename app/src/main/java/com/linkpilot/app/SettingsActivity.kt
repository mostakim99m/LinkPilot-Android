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
import android.widget.Toast

/** Settings: options, site rules, reset of the recent order. */
class SettingsActivity : Page() {

    private lateinit var ruleBox: LinearLayout
    private lateinit var alwaysRow: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        scaffold("Settings", null, back = true, action = null)

        page.addView(section("Options", null))
        val opts = card().apply { setPadding(dp(6), dp(6), dp(6), dp(6)) }
        alwaysRow = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        opts.addView(alwaysRow)
        opts.addView(divider(dp(14)))
        opts.addView(optionRow("Remove tracking from links", "utm_source, fbclid, gclid and similar", Browsers.OPT_CLEAN))
        opts.addView(divider(dp(14)))
        opts.addView(optionRow("Show apps for the link", "e.g. YouTube or Play Store, next to the browsers", Browsers.OPT_APPS))
        opts.addView(divider(dp(14)))
        opts.addView(optionRow("Grid layout", "Browsers as icons: four in a row in the picker, three on the main screen", Browsers.OPT_GRID))
        page.addView(opts, cardParams())

        page.addView(section("Site rules", "Links to these sites open straight away, without asking. " +
            "Add one by holding a browser in the picker."))
        ruleBox = card().apply { setPadding(dp(6), dp(6), dp(6), dp(6)) }
        page.addView(ruleBox, cardParams())

        page.addView(section("Recent order", "The picker puts the browser you used last at the top."))
        page.addView(text(14f, col(R.color.accent), true).apply {
            text = "Reset recent order"
            gravity = Gravity.CENTER
            minHeight = dp(44)
            setPadding(dp(16), 0, dp(16), 0)
            background = ripple(null, dpf(22f))
            setOnClickListener {
                Browsers.clearRecent(this@SettingsActivity)
                Toast.makeText(this@SettingsActivity, "Recent order cleared", Toast.LENGTH_SHORT).show()
            }
        }, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { gravity = Gravity.START })

        footer(about = true)
    }

    override fun refresh() {
        fillAlways()
        fillRules()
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
                Browsers.removeRule(this@SettingsActivity, site); fillRules()
            }, LinearLayout.LayoutParams(dp(44), dp(44)))
            ruleBox.addView(row)
        }
    }
}
