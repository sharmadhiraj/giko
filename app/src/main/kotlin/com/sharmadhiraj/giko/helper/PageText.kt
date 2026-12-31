package com.sharmadhiraj.giko.helper

/** The lines that match the wanted words best, in their own order, or the start of the text when nothing is wanted. */
fun pickLines(text: String, find: String): String {
    val lines = text.lines().map { it.replace(SPACES, " ").trim() }.filter(String::isNotEmpty)
    val words = find.lowercase().split(NOT_WORD).filter { it.length > 1 }.toSet()
    if (words.isEmpty()) return lines.joinToString("\n").let { if (it.length > MAX_TEXT) it.take(MAX_TEXT) + "\n(cut here, use find for the rest)" else it }
    val scores = lines.map { line -> line.lowercase().let { lower -> words.count { it in lower } } }
    val best = lines.indices.filter { scores[it] > 0 }.sortedByDescending { scores[it] }.take(MAX_MATCHES).sorted()
    if (best.isEmpty()) return "Nothing on this page matches \"$find\"."
    return best.joinToString("\n") { lines[it].take(MAX_LINE) }
}

private val SPACES = Regex("\\s+")
private val NOT_WORD = Regex("[^\\p{L}\\p{M}\\p{N}]+")
private const val MAX_TEXT = 12_000
private const val MAX_MATCHES = 15
private const val MAX_LINE = 900
