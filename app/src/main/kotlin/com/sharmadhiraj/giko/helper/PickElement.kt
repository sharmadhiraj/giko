package com.sharmadhiraj.giko.helper

/**
 * AIs mix up the number of an element with a digit written on it, so they give both the number and the label.
 * When the two do not fit, the label decides, but only if exactly one element has it.
 */
fun pickElement(labels: Map<Int, String>, id: Int, label: String): Int {
    val wanted = label.simple()
    val given = labels[id]?.simple()
    if (given != null && (wanted.isEmpty() || given.isEmpty() || given == wanted)) return id
    if (wanted.isNotEmpty()) labels.filterValues { it.simple() == wanted }.keys.singleOrNull()?.let { return it }
    val isPartOfIt = given != null && minOf(given.length, wanted.length) >= MIN_PART && (wanted in given || given in wanted)
    if (isPartOfIt) return id
    val found = if (given == null) "not on the screen any more" else "\"${labels[id]}\", not \"$label\""
    throw IllegalArgumentException("Element $id is $found. Use the numbers and labels from the latest screen.")
}

private fun String.simple() = lowercase().replace(SPACES, " ").trim()

private val SPACES = Regex("\\s+")
private const val MIN_PART = 3
