package com.linkpilot.app

import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build

class Browser(val pkg: String, val cls: String, val label: String, private val info: ResolveInfo) {
    fun icon(pm: PackageManager): Drawable = info.loadIcon(pm)
}

/** Installed browsers, the recent-use order and the hidden list. */
object Browsers {
    private const val RECENT = "recent"
    private const val HIDDEN = "hidden"
    private const val MAX_RECENT = 30

    private fun prefs(c: Context) = c.getSharedPreferences("linkpilot", Context.MODE_PRIVATE)

    private fun probe() = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com"))
        .addCategory(Intent.CATEGORY_BROWSABLE)

    fun recent(c: Context): List<String> =
        prefs(c).getString(RECENT, "")!!.split(',').filter { it.isNotEmpty() }

    fun markUsed(c: Context, pkg: String) {
        val l = recent(c).toMutableList()
        l.remove(pkg)
        l.add(0, pkg)
        prefs(c).edit().putString(RECENT, l.take(MAX_RECENT).joinToString(",")).apply()
    }

    fun clearRecent(c: Context) = prefs(c).edit().remove(RECENT).apply()

    fun hidden(c: Context): Set<String> = prefs(c).getStringSet(HIDDEN, emptySet())!!.toSet()

    fun setHidden(c: Context, pkg: String, hide: Boolean) {
        val s = hidden(c).toMutableSet()
        if (hide) s.add(pkg) else s.remove(pkg)
        prefs(c).edit().putStringSet(HIDDEN, s).apply()
    }

    /** Browsers other than LinkPilot, most recently used first, then by name. */
    fun list(c: Context, includeHidden: Boolean): List<Browser> {
        val pm = c.packageManager
        val infos: List<ResolveInfo> = if (Build.VERSION.SDK_INT >= 33)
            pm.queryIntentActivities(probe(), PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong()))
        else @Suppress("DEPRECATION") pm.queryIntentActivities(probe(), PackageManager.MATCH_ALL)
        val hid = if (includeHidden) emptySet() else hidden(c)
        val seen = HashSet<String>()
        val out = ArrayList<Browser>()
        for (ri in infos) {
            val a = ri.activityInfo ?: continue
            if (a.packageName == c.packageName || a.packageName in hid || !seen.add(a.packageName)) continue
            out.add(Browser(a.packageName, a.name, ri.loadLabel(pm).toString(), ri))
        }
        val order = recent(c)
        return out.sortedWith(
            compareBy<Browser> { order.indexOf(it.pkg).let { i -> if (i < 0) Int.MAX_VALUE else i } }
                .thenBy { it.label.lowercase() }
        )
    }

    fun isDefault(c: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 29) {
            val rm = c.getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_BROWSER)) return rm.isRoleHeld(RoleManager.ROLE_BROWSER)
        }
        @Suppress("DEPRECATION")
        val ri = c.packageManager.resolveActivity(probe(), PackageManager.MATCH_DEFAULT_ONLY)
        return ri?.activityInfo?.packageName == c.packageName
    }

    /** The intent that opens [link] in [b]; keeps the original extras (e.g. which app sent the link). */
    fun openIntent(b: Browser, link: Uri, original: Intent?): Intent {
        val i = if (original != null && original.action == Intent.ACTION_VIEW && original.data == link)
            Intent(original) else Intent(Intent.ACTION_VIEW, link)
        i.addCategory(Intent.CATEGORY_BROWSABLE)
        i.component = ComponentName(b.pkg, b.cls)
        i.selector = null
        i.flags = Intent.FLAG_ACTIVITY_NEW_TASK
        return i
    }
}
