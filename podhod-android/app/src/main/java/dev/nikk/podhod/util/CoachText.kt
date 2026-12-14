package dev.nikk.podhod.util

/**
 * Разбивает ответ тренера на абзацы и убирает простое markdown-оформление,
 * чтобы текст читался как обычные абзацы.
 */
fun coachParagraphs(raw: String): List<String> {
    if (raw.isBlank()) return emptyList()
    return raw.replace("\r\n", "\n")
        .replace('\r', '\n')
        .split('\n')
        .map { cleanCoachLine(it) }
        .filter { it.isNotBlank() }
}

private fun cleanCoachLine(line: String): String {
    var text = line.trim().replace("**", "").replace("__", "")
    while (text.startsWith("#")) text = text.removePrefix("#").trim()
    if (text.startsWith("- ")) {
        text = "• " + text.removePrefix("- ").trim()
    } else if (text.startsWith("* ")) {
        text = "• " + text.removePrefix("* ").trim()
    }
    return text.trim()
}
