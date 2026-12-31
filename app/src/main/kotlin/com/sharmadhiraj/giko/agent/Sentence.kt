package com.sharmadhiraj.giko.agent

/** Starts with a capital letter, but leaves names such as iPhone or google.com alone. */
fun String.asSentence(): String {
    val text = trim()
    return if (PLAIN_WORD.containsMatchIn(text)) text.replaceFirstChar(Char::titlecase) else text
}

private val PLAIN_WORD = Regex("^\\p{Ll}+(?=$|\\s|[,!?:;]|\\.(\\s|$))")
