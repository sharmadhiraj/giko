package com.sharmadhiraj.giko.agent

/** The option the person said, also inside a sentence such as "the second one, Mail". Null when it is none or more than one. */
fun pickOption(guesses: List<String>, options: List<String>): String? = guesses.firstNotNullOfOrNull { guess ->
    val said = guess.spokenWords()
    options.filter { it.spokenWords() == said }.ifEmpty { options.filter { option -> option.spokenWords().let { it.isNotEmpty() && said.containsAll(it) } } }.singleOrNull()
}

private fun String.spokenWords() = lowercase().split(NOT_SPOKEN).filter(String::isNotEmpty)

private val NOT_SPOKEN = Regex("[^\\p{L}\\p{M}\\p{N}]+")
