package com.smart.uakeyboard

enum class KeyboardMode { UA, EN, SYMBOLS, EMOJI }

object Layouts {
    val numberRow = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")

    val uaRows = listOf(
        listOf("й", "ц", "у", "к", "е", "н", "г", "ш", "щ", "з", "х", "ї"),
        listOf("ф", "і", "в", "а", "п", "р", "о", "л", "д", "ж", "є", "ґ"),
        listOf("SHIFT", "я", "ч", "с", "м", "и", "т", "ь", "б", "ю", "DEL"),
        listOf("?123", "LANG", "MIC", "SPACE", ",", ".", "ENTER")
    )

    val enRows = listOf(
        listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"),
        listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"),
        listOf("SHIFT", "z", "x", "c", "v", "b", "n", "m", "DEL"),
        listOf("?123", "LANG", "MIC", "SPACE", ",", ".", "ENTER")
    )

    val symbolRows = listOf(
        listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0"),
        listOf("@", "#", "₴", "_", "&", "-", "+", "(", ")", "/"),
        listOf("EMOJI", "*", "\"", "'", ":", ";", "!", "?", "DEL"),
        listOf("АБВ", "LANG", "MIC", "SPACE", ",", ".", "ENTER")
    )

    val emojiRows = listOf(
        listOf("😀", "😂", "🤣", "😊", "😍", "😎", "🤔", "😢", "😭", "😡"),
        listOf("👍", "👎", "👌", "✌️", "🤝", "🙏", "💪", "🔥", "❤️", "🇺🇦"),
        listOf("🎉", "💯", "✅", "❌", "⚠️", "🚀", "🚗", "⚡", "☕", "DEL"),
        listOf("АБВ", "LANG", "MIC", "SPACE", ",", ".", "ENTER")
    )
}
