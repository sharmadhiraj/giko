package com.sharmadhiraj.giko.agent

import android.content.Context
import android.content.Intent
import android.net.Uri

class InstalledApp(val name: String, val component: String) {
    val packageName get() = component.substringBefore('/')
}

class InstalledApps(private val context: Context) {
    /** The app that opens this link, or the site when that is just the browser. */
    fun nameFor(link: Uri): String {
        val app = opener(link)
        val site = link.host?.removePrefix("www.")
        return if (app == null || site != null && app.packageName == opener(ANY_PAGE)?.packageName) site ?: "the link"
        else app.loadLabel(context.packageManager).toString()
    }

    /** Null when Android would show its own list of apps to choose from. */
    private fun opener(link: Uri) =
        context.packageManager.resolveActivity(Intent(Intent.ACTION_VIEW, link), 0)?.activityInfo?.takeIf { it.packageName != "android" }

    fun all(): List<InstalledApp> {
        val packages = context.packageManager
        val launchable = packages.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        return launchable.map { it.activityInfo }.filter { it.packageName != context.packageName }
            .map { InstalledApp(it.loadLabel(packages).toString(), "${it.packageName}/${it.name}") }.sortedBy { it.name.lowercase() }
    }
}

/**
 * The app the AI means. Opening a wrong app is worse than asking once more, so a name only counts when all its words fit.
 * Otherwise the answer lists the closest apps with their packages, and the AI picks one or asks the person.
 */
fun List<InstalledApp>.named(wanted: String): InstalledApp {
    find { it.packageName == wanted.trim() }?.let { return it }
    val words = wanted.nameWords()
    val same = filter { it.name.nameWords().joinToString("") == words.joinToString("") }.ifEmpty { filter { it.name.nameWords() == words - EXTRA_WORDS } }
    if (words.isNotEmpty() && same.size == 1) return same.single()
    val close = same.ifEmpty { filter { app -> app.name.nameWords().any { it in words } || words.any { it.length >= MIN_PART && it in app.name.lowercase() } } }
    require(close.isNotEmpty()) { "No app called $wanted. Installed: ${joinToString(", ") { it.name }}" }
    val only = close.singleOrNull()
    if (only != null && only.name.nameWords().containsAll(words - EXTRA_WORDS)) return only
    val list = close.take(MAX_CLOSE).joinToString(", ") { "${it.name} (${it.packageName})" }
    throw IllegalArgumentException(
        "Nothing was opened: \"$wanted\" does not name exactly one app. Close: $list. " +
            "Use the package name of the one the task means. When the task does not make that clear, use ask_user with them as options.",
    )
}

private fun String.nameWords() = lowercase().split(NOT_IN_NAME).filter(String::isNotEmpty)

private const val MIN_PART = 4
private const val MAX_CLOSE = 12
private val EXTRA_WORDS = setOf("app", "application", "browser", "the")
private val NOT_IN_NAME = Regex("[^\\p{L}\\p{M}\\p{N}]+")
private val ANY_PAGE: Uri get() = Uri.parse("https://example.com")
