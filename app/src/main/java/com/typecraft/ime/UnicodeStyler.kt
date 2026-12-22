package com.typecraft.ime

data class StyleOption(val id: String, val name: String, val preview: String)

object UnicodeStyler {
    val STYLES = listOf(
        StyleOption("normal", "Normal", "Hello"),
        StyleOption("sans-bold", "Bold", "𝗛𝗲𝗹𝗹𝗼"),
        StyleOption("sans-italic", "Italic", "𝘏𝘦𝘭𝘭𝘰"),
        StyleOption("serif-bold", "Serif", "𝐇𝐞𝐥𝐥𝐨"),
        StyleOption("script", "Script", "ℋℯ𝓁𝓁ℴ"),
        StyleOption("double-struck", "Double", "ℍ𝕖𝕝𝕝𝕠"),
        StyleOption("monospace", "Mono", "𝙷𝚎𝚕𝚕𝚘"),
        StyleOption("small-caps", "Small Caps", "ʜᴇʟʟᴏ"),
        StyleOption("fullwidth", "Fullwidth", "Ｈｅｌｌｏ"),
        StyleOption("fraktur", "Gothic", "𝕳𝖊𝖑𝖑𝖔")
    )

    private val smallCaps = mapOf(
        'a' to "ᴀ", 'b' to "ʙ", 'c' to "ᴄ", 'd' to "ᴅ", 'e' to "ᴇ", 'f' to "ғ",
        'g' to "ɢ", 'h' to "ʜ", 'i' to "ɪ", 'j' to "ᴊ", 'k' to "ᴋ", 'l' to "ʟ",
        'm' to "ᴍ", 'n' to "ɴ", 'o' to "ᴏ", 'p' to "ᴘ", 'q' to "ǫ", 'r' to "ʀ",
        's' to "s", 't' to "ᴛ", 'u' to "ᴜ", 'v' to "ᴠ", 'w' to "ᴡ", 'x' to "x",
        'y' to "ʏ", 'z' to "ᴢ"
    )

    private val scriptOverrides = mapOf(
        'B' to "ℬ", 'E' to "ℰ", 'F' to "ℱ", 'H' to "ℋ", 'I' to "ℐ", 'L' to "ℒ",
        'M' to "ℳ", 'R' to "ℛ", 'e' to "ℯ", 'g' to "ℊ", 'o' to "ℴ"
    )

    private val doubleOverrides = mapOf(
        'C' to "ℂ", 'H' to "ℍ", 'N' to "ℕ", 'P' to "ℙ", 'Q' to "ℚ", 'R' to "ℝ", 'Z' to "ℤ"
    )

    private fun mapRange(
        input: String,
        upperStart: Int,
        lowerStart: Int,
        digitStart: Int? = null,
        overrides: Map<Char, String> = emptyMap()
    ): String {
        val sb = StringBuilder()
        for (ch in input) {
            val ov = overrides[ch]
            if (ov != null) {
                sb.append(ov)
            } else if (ch in 'A'..'Z') {
                sb.appendCodePoint(upperStart + (ch - 'A'))
            } else if (ch in 'a'..'z') {
                sb.appendCodePoint(lowerStart + (ch - 'a'))
            } else if (digitStart != null && ch in '0'..'9') {
                sb.appendCodePoint(digitStart + (ch - '0'))
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun transform(text: String, styleId: String): String {
        if (text.isEmpty() || styleId == "normal") return text
        return when (styleId) {
            "sans-bold" -> mapRange(text, 0x1D5D4, 0x1D5EE, 0x1D7EC)
            "sans-italic" -> mapRange(text, 0x1D608, 0x1D622)
            "serif-bold" -> mapRange(text, 0x1D400, 0x1D41A, 0x1D7CE)
            "script" -> mapRange(text, 0x1D49C, 0x1D4B6, null, scriptOverrides)
            "double-struck" -> mapRange(text, 0x1D538, 0x1D552, 0x1D7D8, doubleOverrides)
            "monospace" -> mapRange(text, 0x1D670, 0x1D68A, 0x1D7F6)
            "fraktur" -> mapRange(text, 0x1D56C, 0x1D586)
            "small-caps" -> buildString {
                for (ch in text) append(smallCaps[ch.lowercaseChar()] ?: ch.toString())
            }
            "fullwidth" -> buildString {
                for (ch in text) {
                    when {
                        ch == ' ' -> append('　')
                        ch.code in 33..126 -> appendCodePoint(0xFF01 + (ch.code - 33))
                        else -> append(ch)
                    }
                }
            }
            else -> text
        }
    }

    fun cycleNext(current: String): String {
        val idx = STYLES.indexOfFirst { it.id == current }.coerceAtLeast(0)
        return STYLES[(idx + 1) % STYLES.size].id
    }

    fun displayName(styleId: String): String = STYLES.firstOrNull { it.id == styleId }?.name ?: "Normal"
}
