package com.sharmadhiraj.giko.agent

/** What a spoken answer means, or null when it is not clear. Any sign of a no wins. */
fun yesOrNo(words: String): String? {
    val heard = " " + words.lowercase().replace(NOT_WORD, " ").trim() + " "
    return when {
        NO_WORDS.any { " $it " in heard } -> Agent.NO
        YES_WORDS.any { " $it " in heard } -> Agent.YES
        else -> null
    }
}

/** Speech recognition gives its best guess first. A no counts wherever it is, a yes only when it is likely. */
fun yesOrNo(guesses: List<String>): String? {
    val meanings = guesses.map(::yesOrNo)
    return if (Agent.NO in meanings) Agent.NO else meanings.take(LIKELY_GUESSES).firstNotNullOfOrNull { it }
}

private const val LIKELY_GUESSES = 3
private val NOT_WORD = Regex("[^\\p{L}\\p{M}\\p{N}]+")
private val NO_WORDS = listOf("no", "nope", "not", "don", "dont", "never", "stop", "cancel", "wait", "होइन", "हुँदैन", "हुदैन", "छैन", "नगर", "पर्दैन", "नहीं", "मत", "रुको")
private val YES_WORDS = listOf("yes", "yeah", "yep", "yup", "sure", "ok", "okay", "go ahead", "continue", "go on", "do it", "done", "finished", "ready", "हो", "हुन्छ", "हजुर", "ठीक", "गर", "हाँ", "हां", "जी")
