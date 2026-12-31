package com.sharmadhiraj.giko.agent

/** Sends only what changed when most of the screen stayed the same: quicker and cheaper for every step. */
class ScreenText {
    private var last = emptyList<String>()

    fun next(screen: String): String {
        val lines = screen.lines()
        val before = last
        last = lines
        if (lines == before) return "The screen did not change."
        val isSameApp = before.isNotEmpty() && lines.first() == before.first()
        val kept = lines.toSet().intersect(before.toSet()).size
        if (!isSameApp || kept * 2 < lines.size) return screen
        val added = lines.filter { it !in before }
        val gone = before.map(::idOf).toSet() - lines.map(::idOf).toSet()
        return buildString {
            append("Same screen as before, with these changes:")
            added.forEach { append('\n').append(it) }
            if (gone.isNotEmpty()) append("\nGone: ").append(gone.filter(String::isNotEmpty).joinToString(" "))
        }
    }

    private fun idOf(line: String) = if (line.startsWith("[")) line.substringBefore("]") + "]" else ""
}
