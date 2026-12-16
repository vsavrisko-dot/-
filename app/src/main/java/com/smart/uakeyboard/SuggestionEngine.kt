package com.smart.uakeyboard

object SuggestionEngine {
    private val commonWords = listOf(
        "привіт", "дякую", "будь ласка", "добре", "зараз", "завтра", "сьогодні",
        "треба", "можна", "буде", "якщо", "тому", "дуже", "Україна", "Київ",
        "Львів", "документи", "перевірити", "відправити", "телефон", "машина",
        "hello", "thanks", "please", "today", "tomorrow", "meeting", "check"
    )

    private val autoFixes = mapOf(
        "шо" to "що",
        "щас" to "зараз",
        "спс" to "дякую",
        "прівет" to "привіт",
        "teh" to "the"
    )

    fun getSuggestions(currentWord: String): List<String> {
        if (currentWord.isBlank()) return listOf("І", "В", "На")
        val lower = currentWord.lowercase()
        val fixed = autoFixes[lower]
        val matches = commonWords.filter {
            it.lowercase().startsWith(lower) && it.lowercase() != lower
        }.take(3)

        val result = mutableListOf<String>()
        if (fixed != null) result.add(fixed)
        result.addAll(matches)
        return result.distinct().take(3)
    }
}
