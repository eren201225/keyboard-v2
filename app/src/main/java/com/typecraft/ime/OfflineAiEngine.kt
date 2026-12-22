package com.typecraft.ime

object OfflineAiEngine {
    private val typos = mapOf(
        "teh" to "the", "dont" to "don't", "cant" to "can't", "wont" to "won't",
        "im" to "I'm", "ive" to "I've", "ill" to "I'll", "u" to "you", "ur" to "your",
        "plz" to "please", "pls" to "please", "thx" to "thanks", "bcz" to "because",
        "msg" to "message", "idk" to "I don't know", "omw" to "on my way",
        "r" to "are", "gud" to "good", "kya" to "kya"
    )

    private val formalMap = listOf(
        Regex("\\bhey\\b", RegexOption.IGNORE_CASE) to "Hello",
        Regex("\\bhi\\b", RegexOption.IGNORE_CASE) to "Hello",
        Regex("\\bthanks\\b", RegexOption.IGNORE_CASE) to "Thank you",
        Regex("\\bthx\\b", RegexOption.IGNORE_CASE) to "Thank you",
        Regex("\\bsorry\\b", RegexOption.IGNORE_CASE) to "My apologies",
        Regex("\\bcan't\\b", RegexOption.IGNORE_CASE) to "cannot",
        Regex("\\bwon't\\b", RegexOption.IGNORE_CASE) to "will not",
        Regex("\\bdon't\\b", RegexOption.IGNORE_CASE) to "do not",
        Regex("\\bi'm\\b", RegexOption.IGNORE_CASE) to "I am",
        Regex("\\basap\\b", RegexOption.IGNORE_CASE) to "at your earliest convenience"
    )

    private val casualMap = listOf(
        Regex("\\bHello\\b") to "Hey",
        Regex("\\bThank you\\b", RegexOption.IGNORE_CASE) to "Thanks!",
        Regex("\\bcannot\\b", RegexOption.IGNORE_CASE) to "can't",
        Regex("\\bdo not\\b", RegexOption.IGNORE_CASE) to "don't",
        Regex("\\bI am\\b") to "I'm",
        Regex("\\bMy apologies\\b", RegexOption.IGNORE_CASE) to "Sorry"
    )

    fun polish(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return "Hello! How are you doing today?"
        val fixed = trimmed.split(Regex("\\s+")).joinToString(" ") { word ->
            val lower = word.lowercase()
            if (lower == "i") "I" else typos[lower] ?: word
        }
        val cap = fixed.replaceFirstChar { it.uppercase() }
        return if (cap.last() in listOf('.', '!', '?')) cap else "$cap."
    }

    fun shorten(raw: String): String {
        val cleaned = polish(raw)
            .replace(Regex("\\b(really|actually|basically|very|just|kind of|maybe)\\s+", RegexOption.IGNORE_CASE), "")
        val words = cleaned.split(Regex("\\s+"))
        return if (words.size > 12) words.take(12).joinToString(" ").trimEnd(',', ';') + "." else cleaned
    }

    fun formalize(raw: String): String {
        var out = polish(raw)
        for ((rx, rep) in formalMap) {
            out = out.replace(rx, rep)
        }
        return out
    }

    fun casual(raw: String): String {
        var out = polish(raw)
        for ((rx, rep) in casualMap) {
            out = out.replace(rx, rep)
        }
        return "$out 😊"
    }

    fun expand(raw: String): String {
        val base = polish(raw).trimEnd('.')
        return "$base. Please let me know what you think and I'll get back to you soon!"
    }

    fun smartReplies(incoming: String, langCode: String): List<String> {
        val lower = incoming.lowercase()
        if (langCode == "hi") {
            return listOf(
                "नमस्ते! कैसे हैं आप?",
                "जी, बिल्कुल ठीक है। 👍",
                "थोड़ी देर में बात करते हैं।",
                "धन्यवाद! बहुत अच्छा लगा।"
            )
        }
        if (lower.contains("thank") || lower.contains("thx")) {
            return listOf("You're welcome! 😊", "Happy to help!", "Anytime!", "Glad I could help!")
        }
        if (lower.contains("?")) {
            return listOf("Yes, sounds good!", "Let me check and confirm.", "Sure thing!", "I'll reply soon.")
        }
        return listOf("Sounds good, thanks!", "On my way! 🚀", "Got it, talk soon!", "Awesome, let's do it! 👍")
    }
}
