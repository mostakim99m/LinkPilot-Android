package com.linkpilot.app

import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.ImageView
import android.widget.TextView

/** Small helpers for building the UI in code (no layout inflation, no libraries: fast start). */
object Ui {
    val MEDIUM: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)

    fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()
    fun Context.dpf(v: Float): Float = v * resources.displayMetrics.density
    fun Context.col(id: Int): Int = getColor(id)
    fun Context.isNight(): Boolean =
        (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    fun round(color: Int, radius: Float): GradientDrawable =
        GradientDrawable().apply { setColor(color); cornerRadius = radius }

    fun roundTop(color: Int, radius: Float): GradientDrawable = GradientDrawable().apply {
        setColor(color)
        cornerRadii = floatArrayOf(radius, radius, radius, radius, 0f, 0f, 0f, 0f)
    }

    /** Ripple on top of [content], clipped to the same rounded shape. */
    fun Context.ripple(content: Drawable?, radius: Float): RippleDrawable {
        val tv = TypedValue()
        theme.resolveAttribute(android.R.attr.colorControlHighlight, tv, true)
        val hl = if (tv.resourceId != 0) getColor(tv.resourceId) else tv.data
        return RippleDrawable(ColorStateList.valueOf(hl), content, round(0xFFFFFFFF.toInt(), radius))
    }

    fun Context.text(size: Float, color: Int, medium: Boolean = false): TextView = TextView(this).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
        setTextColor(color)
        if (medium) typeface = MEDIUM
        includeFontPadding = false
    }

    fun Context.iconButton(icon: Int, tint: Int, desc: String, onClick: () -> Unit): ImageView =
        ImageView(this).apply {
            setImageResource(icon)
            imageTintList = ColorStateList.valueOf(tint)
            scaleType = ImageView.ScaleType.CENTER
            background = ripple(null, dpf(22f))
            contentDescription = desc
            setOnClickListener { onClick() }
        }

    /** A filled pill button. */
    fun Context.pill(label: String, bg: Int, fg: Int, onClick: () -> Unit): TextView =
        text(15f, fg, true).apply {
            text = label
            gravity = Gravity.CENTER
            isSingleLine = true // before minHeight: single line resets the minimum height
            minHeight = dp(48)
            setPadding(dp(12), 0, dp(12), 0)
            background = ripple(round(bg, dpf(24f)), dpf(24f))
            setOnClickListener { onClick() }
        }

    /** Draw behind the system bars and give the bars icons that suit the theme. */
    fun Activity.edgeToEdge(lightBars: Boolean) {
        val decor = window.decorView // creates the decor; the insets controller needs it
        window.statusBarColor = 0
        window.navigationBarColor = 0
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false)
            val mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            window.insetsController?.setSystemBarsAppearance(if (lightBars) mask else 0, mask)
        } else {
            @Suppress("DEPRECATION")
            var f = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            @Suppress("DEPRECATION")
            if (lightBars) f = f or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
            @Suppress("DEPRECATION")
            decor.systemUiVisibility = f
        }
    }

    /** Top and bottom system-bar heights from [insets]. */
    fun bars(insets: WindowInsets): IntArray =
        if (Build.VERSION.SDK_INT >= 30) {
            val i = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            intArrayOf(i.top, i.bottom, i.left, i.right)
        } else {
            @Suppress("DEPRECATION")
            intArrayOf(insets.systemWindowInsetTop, insets.systemWindowInsetBottom,
                insets.systemWindowInsetLeft, insets.systemWindowInsetRight)
        }
}
