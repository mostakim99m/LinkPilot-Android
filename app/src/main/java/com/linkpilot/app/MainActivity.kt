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

/** Home: make LinkPilot the default browser and choose which browsers the picker shows. */
class MainActivity : Page() {

    private lateinit var statusBox: LinearLayout
    private lateinit var browserBox: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        scaffold(getString(R.string.app_name), "Pick the browser every time you open a link.", back = false,
            action = Triple(R.drawable.ic_settings, "Settings") { startActivity(Intent(this, SettingsActivity::class.java)) })

        statusBox = card()
        page.addView(statusBox, cardParams())

        page.addView(section("Browsers",
            "The picker shows the browser you used last at the top. Turn off browsers you never want to see."))
        browserBox = card().apply { setPadding(dp(6), dp(6), dp(6), dp(6)) }
        page.addView(browserBox, cardParams())

        firstRunAbout()
    }

    override fun refresh() {
        fillStatus()
        fillBrowsers()
    }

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
        if (Browsers.option(this, Browsers.OPT_GRID)) {
            // same layout as the picker: icons in a grid, three in a row
            all.chunked(GRID_COLUMNS).forEach { chunk ->
                val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; weightSum = GRID_COLUMNS.toFloat() }
                for (b in chunk) line.addView(gridCell(b, b.pkg !in hidden, pm), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
                browserBox.addView(line)
            }
            return
        }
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

    /** Grid cell: tap to show or hide; a hidden browser is faded and marked "Hidden". */
    private fun gridCell(b: Browser, shown: Boolean, pm: android.content.pm.PackageManager): View {
        var on = shown
        val icon = ImageView(this).apply { setImageDrawable(b.icon(pm)) }
        val name = text(14f, col(R.color.on_surface), true).apply {
            text = b.label; gravity = Gravity.CENTER; maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            setPadding(0, dp(8), 0, dp(2))
        }
        val state = text(12f, col(R.color.accent)).apply { gravity = Gravity.CENTER }
        fun paint() {
            icon.alpha = if (on) 1f else 0.35f
            name.alpha = if (on) 1f else 0.5f
            state.text = if (on) "Shown" else "Hidden"
            state.setTextColor(col(if (on) R.color.accent else R.color.muted))
        }
        paint()
        val c = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(4), dp(14), dp(4), dp(12))
            background = ripple(null, dpf(18f))
            contentDescription = b.label
            setOnClickListener {
                on = !on
                Browsers.setHidden(this@MainActivity, b.pkg, !on)
                paint()
            }
        }
        c.addView(icon, LinearLayout.LayoutParams(dp(44), dp(44)))
        c.addView(name, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        c.addView(state, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        return c
    }

    private companion object {
        const val REQ_ROLE = 1
        const val GRID_COLUMNS = 3
    }
}
