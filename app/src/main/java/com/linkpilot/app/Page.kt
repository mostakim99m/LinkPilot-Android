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

/** Shared frame for the app's screens: scrolling page, header, cards and rows. */
abstract class Page : Activity() {

    protected lateinit var page: LinearLayout

    /** Builds the page with a header: optional back arrow, title, optional action icon. */
    protected fun scaffold(title: String, subtitle: String?, back: Boolean, action: Triple<Int, String, () -> Unit>?) {
        edgeToEdge(!isNight())
        val scroll = ScrollView(this).apply { isFillViewport = true; overScrollMode = View.OVER_SCROLL_NEVER }
        page = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(page)
        val padH = dp(20)
        scroll.setOnApplyWindowInsetsListener { _, insets ->
            val b = bars(insets)
            page.setPadding(padH + b[2], b[0] + dp(20), padH + b[3], b[1] + dp(24))
            insets
        }
        val head = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        if (back) head.addView(iconButton(R.drawable.ic_back, col(R.color.on_surface), "Back") { finish() },
            LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginStart = -dp(10); marginEnd = dp(4) })
        head.addView(text(if (back) 26f else 30f, col(R.color.on_surface), true).apply { text = title },
            LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        if (action != null) head.addView(iconButton(action.first, col(R.color.on_surface), action.second, action.third),
            LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginEnd = -dp(8) })
        page.addView(head, LinearLayout.LayoutParams(MATCH_PARENT, dp(56)))
        if (subtitle != null) page.addView(text(15f, col(R.color.muted)).apply {
            text = subtitle
            setPadding(0, dp(4), 0, dp(14))
        })
        setContentView(scroll)
    }

    /** The Settings page's last lines: the app's name and version, and who made it. */
    protected fun footer() {
        page.addView(View(this), LinearLayout.LayoutParams(1, 0, 1f))
        page.addView(text(15f, col(R.color.on_surface), true).apply {
            text = getString(R.string.app_name) + " " + packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
            gravity = Gravity.CENTER
            setPadding(0, dp(32), 0, 0)
        }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        page.addView(text(13f, col(R.color.muted)).apply {
            text = "Developed by Mostakim Alam"
            gravity = Gravity.CENTER
            setPadding(0, dp(2), 0, 0)
        }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
    }

    /** Shown once, the first time the app opens: what it is, its version and who made it. */
    protected fun firstRunAbout() {
        val prefs = getSharedPreferences("about", MODE_PRIVATE)
        if (prefs.getBoolean("shown", false)) return
        val dialog = android.app.Dialog(this)
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = Ui.round(col(R.color.surface), dpf(28f))
            setPadding(dp(28), dp(28), dp(28), dp(22))
        }
        box.addView(ImageView(this).apply { setImageDrawable(packageManager.getApplicationIcon(packageName)) },
            LinearLayout.LayoutParams(dp(72), dp(72)))
        box.addView(text(24f, col(R.color.on_surface), true).apply { text = getString(R.string.app_name); gravity = Gravity.CENTER },
            LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { topMargin = dp(14) })
        box.addView(text(14f, col(R.color.muted)).apply {
            text = "Version " + packageManager.getPackageInfo(packageName, 0).versionName.orEmpty(); gravity = Gravity.CENTER
        }, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { topMargin = dp(2) })
        box.addView(text(15f, col(R.color.on_surface)).apply {
            text = "Choose which browser opens each link. The browsers you use most come first."
            gravity = Gravity.CENTER
        }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(16) })
        box.addView(text(13f, col(R.color.muted)).apply { text = "Developed by Mostakim Alam"; gravity = Gravity.CENTER },
            LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { topMargin = dp(16) })
        box.addView(pill("Get started", col(R.color.accent), col(R.color.on_accent)) { dialog.dismiss() },
            LinearLayout.LayoutParams(MATCH_PARENT, dp(48)).apply { topMargin = dp(20) })
        dialog.setContentView(box)
        dialog.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT))
        dialog.window?.setLayout((resources.displayMetrics.widthPixels * 0.86f).toInt().coerceAtMost(dp(380)), WRAP_CONTENT)
        dialog.setOnDismissListener { prefs.edit().putBoolean("shown", true).apply() }
        dialog.show()
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    protected abstract fun refresh()

    protected fun card() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = Ui.round(col(R.color.surface), dpf(24f))
        setPadding(dp(20), dp(20), dp(20), dp(20))
    }

    protected fun cardParams() = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)

    protected fun section(title: String, note: String?): View {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(4), dp(26), dp(4), dp(12)) }
        box.addView(text(14f, col(R.color.accent), true).apply { text = title })
        if (note != null) box.addView(text(13f, col(R.color.muted)).apply { text = note; setPadding(0, dp(4), 0, 0) })
        return box
    }

    protected fun divider(start: Int) = View(this).apply {
        setBackgroundColor(col(R.color.outline))
        layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, 1).apply { marginStart = start; marginEnd = dp(14) }
    }

    protected fun switchView(on: Boolean) = Switch(this).apply {
        isChecked = on
        thumbTintList = ColorStateList(arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
            intArrayOf(col(R.color.accent), col(R.color.surface)))
        trackTintList = ColorStateList(arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
            intArrayOf(col(R.color.accent_container), col(R.color.outline)))
        isClickable = false
    }

    protected fun optionRow(title: String, note: String, key: String): View {
        val sw = switchView(Browsers.option(this, key))
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(64)
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = ripple(null, dpf(18f))
            setOnClickListener { sw.isChecked = !sw.isChecked; Browsers.setOption(this@Page, key, sw.isChecked) }
        }
        val t = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 0, dp(10), 0) }
        t.addView(text(16f, col(R.color.on_surface), true).apply { text = title })
        t.addView(text(13f, col(R.color.muted)).apply { text = note; setPadding(0, dp(4), 0, 0) })
        row.addView(t, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        row.addView(sw)
        return row
    }
}
