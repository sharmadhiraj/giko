package com.sharmadhiraj.giko.agent

/** Decides what needs the person's yes. The AI can ask for more care than this, never for less. */
object Guard {
    private val finalWords = listOf(
        "send", "pay", "buy", "purchase", "order", "checkout", "check out", "book", "reserve", "subscribe", "confirm", "submit", "post",
        "publish", "share", "transfer", "donate", "delete", "remove", "erase", "reset", "uninstall", "unsubscribe", "sign out",
        "log out", "call", "accept", "agree", "authorize", "approve", "apply", "register", "withdraw", "recharge", "block", "report",
        "भेजें", "भेजो", "भुगतान", "खरीदें", "हटाएं", "पठाउनुहोस्", "मेटाउनुहोस्", "enviar", "pagar", "comprar", "eliminar",
        "envoyer", "payer", "acheter", "supprimer", "senden", "bezahlen", "kaufen", "löschen",
    )
    private val finalPattern = Regex("(?<!\\p{L})(${finalWords.joinToString("|") { Regex.escape(it) }})(?!\\p{L})", RegexOption.IGNORE_CASE)
    private val clearsMore = Regex(
        "\\bclear\\b.*\\b(all|everything|history|data|chats?|conversations?|messages?|storage|cache|cart|basket|list|calls?|log)\\b", RegexOption.IGNORE_CASE,
    )
    private val pagesNotActions = Regex("(order|call|post|share|report|book)s? (history|status|details|list|settings)", RegexOption.IGNORE_CASE)
    private val searchPattern = Regex("search|find|filter|url|address bar|web address|destination|starting point|where to|location|खोज", RegexOption.IGNORE_CASE)

    /** Long texts are content, such as a message in a list, unless they are on a button. */
    fun needsYes(line: String, label: String, isFinal: Boolean): Boolean {
        if (isFinal) return true
        if (roleOf(line) in setOf("field", "search field", "tab", "checkbox", "radio")) return false
        val isName = label.length <= MAX_BUTTON_LABEL || roleOf(line) in setOf("button", "icon button")
        return isName && (clearsMore.containsMatchIn(label) || finalPattern.containsMatchIn(label.replace(pagesNotActions, "")))
    }

    /** Enter sends a message in many chat apps, but only searches in a search field. */
    fun enterMaySend(line: String, label: String) = roleOf(line) != "search field" && !searchPattern.containsMatchIn(label)

    private fun roleOf(line: String) = line.substringAfter("] ").substringBefore(" \"").substringBefore(" (").substringBefore(" =")

    private const val MAX_BUTTON_LABEL = 60
}
