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

/** Something that can open a link: a browser, or an app for that site (YouTube, Play Store...). */
class Browser(val pkg: String, val cls: String, val label: String, private val info: ResolveInfo, val isApp: Boolean = false) {
    fun icon(pm: PackageManager): Drawable = info.loadIcon(pm)

    /** Firefox and browsers built on it open a private tab when asked (Firefox 112+). */
    val canPrivate: Boolean get() = !isApp && pkg in FIREFOX_FAMILY

    companion object {
        val FIREFOX_FAMILY = setOf(
            "org.mozilla.firefox", "org.mozilla.firefox_beta", "org.mozilla.fenix",
            "org.mozilla.fennec_fdroid", "us.spotco.fennec_dos", "io.github.forkmaintainers.iceraven",
        )
        const val EXTRA_PRIVATE = "private_browsing_mode"
    }
}

/** Installed browsers, the recent-use order, hidden browsers, site rules and options. */
object Browsers {
    private const val RECENT = "recent"
    private const val HIDDEN = "hidden"
    private const val MAX_RECENT = 30
    const val OPT_CLEAN = "clean_links"
    const val OPT_APPS = "show_apps"
    const val OPT_GRID = "grid"
    private const val ALWAYS = "always_pkg"

    private fun prefs(c: Context) = c.getSharedPreferences("linkpilot", Context.MODE_PRIVATE)
    private fun rulePrefs(c: Context) = c.getSharedPreferences("site_rules", Context.MODE_PRIVATE)

    private fun probe() = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com"))
        .addCategory(Intent.CATEGORY_BROWSABLE)

    private fun query(pm: PackageManager, i: Intent): List<ResolveInfo> =
        if (Build.VERSION.SDK_INT >= 33)
            pm.queryIntentActivities(i, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong()))
        else @Suppress("DEPRECATION") pm.queryIntentActivities(i, PackageManager.MATCH_ALL)

    // ------------------------------------------------------------------ options
    /** Options are on by default, except the grid layout. */
    fun option(c: Context, key: String): Boolean = prefs(c).getBoolean(key, key != OPT_GRID)
    fun setOption(c: Context, key: String, on: Boolean) = prefs(c).edit().putBoolean(key, on).apply()

    /** The browser that opens every link without asking; null = ask (the default). */
    fun always(c: Context): String? = prefs(c).getString(ALWAYS, null)?.takeIf { it.isNotEmpty() }
    fun setAlways(c: Context, pkg: String?) = prefs(c).edit().putString(ALWAYS, pkg ?: "").apply()

    // ------------------------------------------------------------------ recent / hidden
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

    // ------------------------------------------------------------------ site rules
    /** "en.m.wikipedia.org" -> "en.m.wikipedia.org" minus a leading "www.". */
    fun siteOf(uri: Uri): String = (uri.host ?: "").lowercase().removePrefix("www.")

    /** Rules as site -> package, sorted by site. */
    fun rules(c: Context): List<Pair<String, String>> =
        rulePrefs(c).all.mapNotNull { (k, v) -> (v as? String)?.let { k to it } }.sortedBy { it.first }

    fun setRule(c: Context, site: String, pkg: String) = rulePrefs(c).edit().putString(site, pkg).apply()
    fun removeRule(c: Context, site: String) = rulePrefs(c).edit().remove(site).apply()

    /** The package a rule picks for [uri]; a rule for "example.com" also covers "news.example.com". */
    fun ruleFor(c: Context, uri: Uri): String? {
        var h = siteOf(uri)
        val all = rulePrefs(c).all
        while (h.isNotEmpty()) {
            (all[h] as? String)?.let { return it }
            val dot = h.indexOf('.')
            if (dot < 0) break
            h = h.substring(dot + 1)
        }
        return null
    }

    // ------------------------------------------------------------------ lists
    /** Browsers other than LinkPilot, most recently used first, then by name. */
    fun list(c: Context, includeHidden: Boolean): List<Browser> {
        val pm = c.packageManager
        val hid = if (includeHidden) emptySet() else hidden(c)
        val seen = HashSet<String>()
        val out = ArrayList<Browser>()
        for (ri in query(pm, probe())) {
            val a = ri.activityInfo ?: continue
            if (a.packageName == c.packageName || a.packageName in hid || !seen.add(a.packageName)) continue
            out.add(Browser(a.packageName, a.name, ri.loadLabel(pm).toString(), ri))
        }
        return sorted(c, out)
    }

    /** Browsers plus the apps that can open this particular link. */
    fun forLink(c: Context, uri: Uri): List<Browser> {
        val browsers = list(c, includeHidden = false)
        if (!option(c, OPT_APPS)) return browsers
        val pm = c.packageManager
        val browserPkgs = HashSet<String>()
        for (ri in query(pm, probe())) ri.activityInfo?.let { browserPkgs.add(it.packageName) }
        val seen = HashSet<String>()
        val apps = ArrayList<Browser>()
        for (ri in query(pm, Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE))) {
            val a = ri.activityInfo ?: continue
            if (a.packageName == c.packageName || a.packageName in browserPkgs || !seen.add(a.packageName)) continue
            apps.add(Browser(a.packageName, a.name, ri.loadLabel(pm).toString(), ri, isApp = true))
        }
        return sorted(c, apps + browsers)
    }

    /** Recent first; among the rest, apps for the link before browsers; then by name. */
    private fun sorted(c: Context, l: List<Browser>): List<Browser> {
        val order = recent(c)
        return l.sortedWith(
            compareBy<Browser> { order.indexOf(it.pkg).let { i -> if (i < 0) Int.MAX_VALUE else i } }
                .thenBy { if (it.isApp) 0 else 1 }
                .thenBy { it.label.lowercase() }
        )
    }

    /** The activity of [pkg] that opens [uri], or null when it is not installed / cannot. */
    fun resolveIn(c: Context, pkg: String, uri: Uri): Browser? {
        val pm = c.packageManager
        val i = Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE).setPackage(pkg)
        val ri = query(pm, i).firstOrNull() ?: return null
        val a = ri.activityInfo ?: return null
        return Browser(a.packageName, a.name, ri.loadLabel(pm).toString(), ri)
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
    fun openIntent(b: Browser, link: Uri, original: Intent?, private: Boolean = false): Intent {
        val i = if (original != null && original.action == Intent.ACTION_VIEW) Intent(original) else Intent(Intent.ACTION_VIEW)
        i.action = Intent.ACTION_VIEW
        i.setDataAndType(link, null) // the link may have been cleaned
        i.addCategory(Intent.CATEGORY_BROWSABLE)
        i.component = ComponentName(b.pkg, b.cls)
        i.selector = null
        i.flags = Intent.FLAG_ACTIVITY_NEW_TASK
        if (private) i.putExtra(Browser.EXTRA_PRIVATE, true)
        return i
    }
}

/** Removes tracking parameters (utm_*, fbclid, ...) from links. */
object Cleaner {
    private val ANY_SITE = setOf(
        "fbclid", "gclid", "dclid", "gbraid", "wbraid", "msclkid", "yclid", "twclid", "ttclid", "li_fat_id",
        "mc_cid", "mc_eid", "igshid", "_hsenc", "_hsmi", "mkt_tok", "oly_anon_id", "oly_enc_id", "vero_id",
        "wickedid", "rb_clickid", "s_cid", "ref_src", "ref_url", "_gl", "srsltid", "si_source",
    )
    private val BY_SITE = mapOf(
        "youtube.com" to setOf("si", "feature", "pp"),
        "youtu.be" to setOf("si", "feature"),
        "spotify.com" to setOf("si", "context"),
        "x.com" to setOf("s", "t"),
        "twitter.com" to setOf("s", "t"),
        "instagram.com" to setOf("igsh", "img_index"),
        "facebook.com" to setOf("mibextid", "rdid"),
        "tiktok.com" to setOf("_r", "_t", "is_from_webapp", "sender_device"),
    )

    /** The cleaned link and the names of the parameters that were removed. */
    fun clean(u: Uri): Pair<Uri, List<String>> {
        val q = u.encodedQuery ?: return u to emptyList()
        val host = (u.host ?: "").lowercase()
        val site = BY_SITE.entries.filter { host == it.key || host.endsWith("." + it.key) }.flatMap { it.value }.toSet()
        val removed = ArrayList<String>()
        val kept = ArrayList<String>()
        for (part in q.split('&')) {
            if (part.isEmpty()) continue
            val name = Uri.decode(part.substringBefore('=')).lowercase()
            if (name.startsWith("utm_") || name in ANY_SITE || name in site) removed.add(name) else kept.add(part)
        }
        if (removed.isEmpty()) return u to removed
        val nu = u.buildUpon().encodedQuery(if (kept.isEmpty()) null else kept.joinToString("&")).build()
        return nu to removed.distinct()
    }
}
