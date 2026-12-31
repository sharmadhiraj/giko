package com.sharmadhiraj.giko.agent

/** Starts with a capital letter, but leaves names such as iPhone or google.com alone. */
fun String.asSentence(): String {
    val text = replace(MARKS, "").trim()
    return if (PLAIN_WORD.containsMatchIn(text)) text.replaceFirstChar(Char::titlecase) else text
}

/** Some AIs decorate their answers, which would show up as stars and hashes. */
private val MARKS = Regex("\\*\\*|`|(?m)^#{1,6} ")
private val PLAIN_WORD = Regex("^\\p{Ll}+(?=$|\\s|[,!?:;]|\\.(\\s|$))")
