package com.sharmadhiraj.giko.agent

import android.content.Context
import android.content.Intent
import android.net.Uri

class InstalledApp(val name: String, val component: String)

class InstalledApps(private val context: Context) {
    /** The app that opens this link, or the site when that is just the browser. */
    fun nameFor(link: Uri): String {
        val app = opener(link)
        val site = link.host?.removePrefix("www.")
        return if (app == null || site != null && app.packageName == opener(ANY_PAGE)?.packageName) site ?: "the link"
        else app.loadLabel(context.packageManager).toString()
    }

    private fun opener(link: Uri) = context.packageManager.resolveActivity(Intent(Intent.ACTION_VIEW, link), 0)?.activityInfo

    fun all(): List<InstalledApp> {
        val packages = context.packageManager
        val launchable = packages.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        return launchable.map { it.activityInfo }.filter { it.packageName != context.packageName }
            .map { InstalledApp(it.loadLabel(packages).toString(), "${it.packageName}/${it.name}") }.sortedBy { it.name.lowercase() }
    }
}

/** The best match for a name the AI gave, or null when nothing is close. */
fun List<InstalledApp>.findByName(wanted: String): InstalledApp? {
    val name = wanted.trim().lowercase()
    if (name.isEmpty()) return null
    return find { it.name.lowercase() == name || it.component.substringBefore('/') == name }
        ?: filter { it.name.lowercase().startsWith(name) }.minByOrNull { it.name.length }
        ?: filter { app -> app.name.length >= MIN_PART && (app.name.lowercase() in name || name.length >= MIN_PART && name in app.name.lowercase()) }
            .maxByOrNull { it.name.length }
}

private const val MIN_PART = 4
private val ANY_PAGE: Uri get() = Uri.parse("https://example.com")
