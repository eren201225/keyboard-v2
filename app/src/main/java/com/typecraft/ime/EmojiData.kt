package com.typecraft.ime

import android.content.Context

data class EmojiCategory(val id: String, val icon: String, val label: String, val emojis: List<String>)
data class StickerItem(val emoji: String, val title: String, val text: String, val bgHex: String)
data class GifReaction(val emoji: String, val label: String, val payload: String, val bgHex: String)

object EmojiData {
    private const val KEY_RECENTS = "recent_emojis"

    val CATEGORIES = listOf(
        EmojiCategory(
            "smileys", "😀", "Smileys",
            listOf(
                "😀","😃","😄","😁","😆","😅","🤣","😂","🙂","🙃","😉","😊","😇","🥰","😍","🤩",
                "😘","😗","😚","😋","😛","😜","🤪","😝","🤑","🤗","🤭","🤫","🤔","🤐","🤨","😐",
                "😑","😶","😏","😒","🙄","😬","😮‍💨","😌","😔","😪","🤤","😴","😷","🤒","🤕","🤢",
                "🤮","🤧","🥵","🥶","🥴","😵","🤯","🤠","🥳","🥸","😎","🤓","🧐","😕","😟","🙁",
                "😮","😯","😲","😳","🥺","😦","😧","😨","😰","😥","😢","😭","😱","😖","😣","😞",
                "😓","😩","😫","🥱","😤","😡","😠","🤬","😈","👿","💀","☠️","💩","🤡","👻","👽",
                "🤖","❤️","🧡","💛","💚","💙","💜","🖤","🤍","🤎","💔","❣️","💕","💞","💓","💗",
                "💖","💘","💝","💟","🔥","✨","⭐","🌟","💫","💥","💯","💢","💦","💨","💤"
            )
        ),
        EmojiCategory(
            "people", "👍", "Gestures",
            listOf(
                "👋","🤚","🖐️","✋","🖖","👌","🤌","🤏","✌️","🤞","🤟","🤘","🤙","👈","👉","👆",
                "👇","☝️","👍","👎","✊","👊","🤛","🤜","👏","🙌","👐","🤲","🤝","🙏","✍️","💪",
                "🦾","🦵","🦶","👂","👃","🧠","👀","👁️","👅","👄","👶","👦","👧","👨","👩","🧑",
                "👴","👵","🙋","💁","🙅","🙆","🤦","🤷","🙇","💃","🕺","🏃","🚶","🧘","🫂"
            )
        ),
        EmojiCategory(
            "animals", "🐶", "Animals",
            listOf(
                "🐶","🐱","🐭","🐹","🐰","🦊","🐻","🐼","🐨","🐯","🦁","🐮","🐷","🐸","🐵","🙈",
                "🙉","🙊","🐔","🐧","🐦","🐤","🦆","🦅","🦉","🦇","🐺","🐗","🐴","🦄","🐝","🦋",
                "🐌","🐞","🐢","🐍","🦎","🦖","🦕","🐙","🦑","🦐","🦀","🐡","🐠","🐟","🐬","🐳",
                "🦈","🐊","🐘","🦒","🦓","🐎","🐕","🐈","🐓","🦚","🦜","🌸","🌺","🌻","🌹","🌷",
                "🌼","🌱","🌲","🌳","🌴","🌵","🍀","🍁","🍂","🍃","☀️","🌙","⭐","☁️","🌧️","⛈️","🌈"
            )
        ),
        EmojiCategory(
            "food", "🍕", "Food",
            listOf(
                "🍎","🍐","🍊","🍋","🍌","🍉","🍇","🍓","🫐","🍈","🍒","🍑","🥭","🍍","🥥","🥝",
                "🍅","🍆","🥑","🥦","🥬","🥒","🌶️","🌽","🥕","🧄","🧅","🥔","🥐","🍞","🥖","🧀",
                "🥚","🍳","🥞","🧇","🥓","🥩","🍗","🍖","🌭","🍔","🍟","🍕","🥪","🌮","🌯","🥗",
                "🍜","🍝","🍣","🍱","🍛","🍚","🍙","🥟","🍦","🍧","🍨","🍩","🍪","🎂","🍰","🧁",
                "🍫","🍬","🍭","☕","🍵","🧋","🥤","🧃","🍺","🍻","🥂","🍷","🍸","🍹"
            )
        ),
        EmojiCategory(
            "travel", "🚀", "Travel",
            listOf(
                "🚗","🚕","🚙","🚌","🚎","🏎️","🚓","🚑","🚒","🚐","🚚","🚜","🛵","🏍️","🚲","🛴",
                "🚂","🚆","🚇","✈️","🛫","🛬","🚀","🛸","🚁","⛵","🚢","⚓","⛽","🚦","🗺️","🧭",
                "🏔️","🌋","🏕️","🏖️","🏜️","🏝️","🏟️","🏛️","🏗️","🏠","🏡","🏢","🏥","🏦","🏨","🏫",
                "🕌","🛕","⛪","🌆","🌇","🌉","🌃","🌌","🎆","🎇","🗽","🗼","🏰"
            )
        ),
        EmojiCategory(
            "activities", "⚽", "Fun",
            listOf(
                "⚽","🏀","🏈","⚾","🥎","🎾","🏐","🏉","🥏","🎱","🏓","🏸","🏒","🏏","🎯","🎮",
                "🕹️","🎲","♟️","🧩","🎨","🎬","🎤","🎧","🎼","🎹","🥁","🎷","🎺","🎸","🎻","🎪",
                "🎭","🎟️","🎫","🏆","🥇","🥈","🥉","🏅","🎖️","🎉","🎊","🎈","🎁","🎀","🎂","🎄","🎆"
            )
        ),
        EmojiCategory(
            "objects", "💡", "Objects",
            listOf(
                "⌚","📱","📲","💻","⌨️","🖥️","🖨️","🖱️","📷","📹","🎥","📞","☎️","📺","📻","🎙️",
                "⏰","🔋","🔌","💡","🔦","🕯️","💸","💵","💳","💎","⚖️","🔧","🔨","⚙️","🔒","🔓",
                "🔑","🗝️","✂️","📌","📍","📎","📏","📐","📚","📖","📝","✏️","🖊️","📦","📫","💌","📅"
            )
        ),
        EmojiCategory(
            "symbols", "❤️", "Symbols",
            listOf(
                "✅","❌","⭕","❓","❗","⚠️","🚫","⛔","♻️","✳️","❇️","‼️","⁉️","💯","➕","➖","✖️","➗",
                "♾️","💲","🔔","🔕","🔊","🔇","🎵","🎶","💬","💭","🗨️","🗯️","💤","🔁","🔂","▶️","⏸️","⏹️",
                "⏺️","⬆️","⬇️","⬅️","➡️","↗️","↘️","↙️","↖️","↕️","↔️","🔄","🔙","🔚","🔛","🔜","🔝","🇮🇳","🇺🇸","🇬🇧"
            )
        )
    )

    private val searchKeywords = mapOf(
        "happy" to listOf("😀","😃","😄","😁","😊","🥰","😍","🤩","🥳"),
        "love" to listOf("❤️","😍","🥰","😘","💕","💖","💘","💝","🫶"),
        "laugh" to listOf("😂","🤣","😆","😅","😹"),
        "sad" to listOf("😢","😭","😔","😞","🥺","💔"),
        "fire" to listOf("🔥","💯","✨","⚡","💥"),
        "ok" to listOf("👍","👌","✅","🤝","💯"),
        "hi" to listOf("👋","🙏","😊","🤗"),
        "india" to listOf("🇮🇳","🙏","🪔","🎉"),
        "party" to listOf("🥳","🎉","🎊","🎈","🎁","🍻"),
        "cool" to listOf("😎","🤩","🔥","💯","👌"),
        "food" to listOf("🍕","🍔","🍟","🌮","🍜","☕","🍰"),
        "music" to listOf("🎵","🎶","🎧","🎤","🎸")
    )

    val STICKERS = listOf(
        StickerItem("🔥", "LIT!", "🔥 LIT! 🔥", "#EA580C"),
        StickerItem("😂", "ROFL", "😂🤣 LOL!!", "#D97706"),
        StickerItem("❤️", "LOVE U", "💖 Love you! 💖", "#E11D48"),
        StickerItem("🙏", "NAMASTE", "🙏 Namaste! ✨", "#7C3AED"),
        StickerItem("🎉", "PARTY", "🎉 Let's celebrate! 🥳", "#2563EB"),
        StickerItem("👍", "NICE", "👍 Awesome! ✅", "#16A34A"),
        StickerItem("😎", "COOL", "😎 Smooth! ✨", "#0284C7"),
        StickerItem("🥺", "PLS", "🥺 Pretty please!", "#DB2777"),
        StickerItem("💯", "100%", "💯 Facts only!", "#DC2626"),
        StickerItem("🚀", "BOOM", "🚀 To the moon! ✨", "#4F46E5"),
        StickerItem("☕", "CHAI", "☕ Chai time!", "#92400E"),
        StickerItem("😴", "SLEEPY", "😴 Good night 🌙", "#334155")
    )

    val GIFS = listOf(
        GifReaction("🕺", "DANCE", "🕺💃🎶✨", "#7C3AED"),
        GifReaction("🤣", "HAHA", "😂😂🤣🤣", "#D97706"),
        GifReaction("👏", "CLAP", "👏👏👏🎉", "#16A34A"),
        GifReaction("❤️", "HEARTS", "❤️💕💖💗", "#E11D48"),
        GifReaction("🔥", "HYPE", "🔥🔥💯⚡", "#EA580C"),
        GifReaction("🤯", "WHOA", "🤯💥✨", "#2563EB"),
        GifReaction("👋", "BYE", "👋😊✨", "#0284C7"),
        GifReaction("😭", "CRYING", "😭😭💔", "#475569"),
        GifReaction("🤩", "STAR", "🤩🌟⭐✨", "#CA8A04"),
        GifReaction("🙏", "THANKS", "🙏💛✨", "#0D9488"),
        GifReaction("💪", "STRONG", "💪🔥🏆", "#DC2626"),
        GifReaction("🍕", "HUNGRY", "🍕🍔🍟😋", "#B45309")
    )

    val KITCHEN_BASES = listOf("😀","😂","😍","😎","🥺","😭","😡","🤯","🥳","👻","🤖","❤️","🔥","🐶","🐱")
    val KITCHEN_MIXERS = listOf("🔥","❤️","✨","💯","🎉","⚡","🌈","💎","👑","🌟","💥","🚀","🍕","☕","😎")

    fun combine(base: String, mixer: String): String = when {
        base == mixer -> "$base$base$base"
        mixer == "❤️" -> "$base💕$mixer"
        mixer == "🔥" -> "🔥$base🔥"
        mixer == "👑" -> "👑\n$base"
        else -> "$base + $mixer ✨"
    }

    fun search(query: String): List<String> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return CATEGORIES.first().emojis
        val hits = linkedSetOf<String>()
        searchKeywords.forEach { (k, list) ->
            if (k.contains(q) || q.contains(k)) hits.addAll(list)
        }
        if (hits.isEmpty()) {
            CATEGORIES.forEach { cat ->
                if (cat.label.lowercase().contains(q)) hits.addAll(cat.emojis)
            }
        }
        return if (hits.isEmpty()) CATEGORIES.first().emojis.take(24) else hits.toList()
    }

    fun getRecents(context: Context): List<String> {
        val raw = context.getSharedPreferences(ThemeConfig.PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_RECENTS, "") ?: ""
        return if (raw.isBlank()) listOf("😀","😂","❤️","🔥","👍","🙏","🎉","😎")
        else raw.split("|").filter { it.isNotBlank() }
    }

    fun pushRecent(context: Context, emoji: String) {
        val list = getRecents(context).toMutableList()
        list.remove(emoji)
        list.add(0, emoji)
        context.getSharedPreferences(ThemeConfig.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_RECENTS, list.take(18).joinToString("|"))
            .apply()
    }
}
