package com.typecraft.ime

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.min

data class SavedCustomWord(val word: String, val language: String, val shortcut: String)

class DictionaryEngine(private val context: Context) {
    private val wordLists = mutableMapOf<String, List<String>>()
    private val locales = mutableMapOf<String, String>()
    private val names = mutableMapOf<String, String>()
    private val shortcuts = mutableMapOf<String, String>()
    private val bigrams = mutableMapOf<String, Map<String, List<String>>>()
    private val customWordTexts = mutableListOf<String>()

    companion object {
        private const val KEY_CUSTOM_WORDS = "custom_words_json"
    }

    init {
        val raw = context.assets.open("dictionaries.json").bufferedReader().use { it.readText() }
        val json = JSONObject(raw)
        val keys = json.keys()
        while (keys.hasNext()) {
            val lang = keys.next()
            val entry = json.getJSONObject(lang)
            locales[lang] = entry.optString("locale", "en-US")
            names[lang] = entry.optString("name", lang.uppercase())
            val wordsArr = entry.getJSONArray("words")
            val list = mutableListOf<String>()
            for (i in 0 until wordsArr.length()) {
                list.add(wordsArr.getString(i))
            }
            wordLists[lang] = list

            val biObj = entry.optJSONObject("bigrams")
            if (biObj != null) {
                val biMap = mutableMapOf<String, List<String>>()
                val biKeys = biObj.keys()
                while (biKeys.hasNext()) {
                    val bk = biKeys.next()
                    val bArr = biObj.getJSONArray(bk)
                    val targets = mutableListOf<String>()
                    for (j in 0 until bArr.length()) targets.add(bArr.getString(j))
                    biMap[bk] = targets
                }
                bigrams[lang] = biMap
            }
        }
        reloadCustomWords(context)
    }

    fun reloadCustomWords(ctx: Context = context) {
        shortcuts.clear()
        customWordTexts.clear()

        // Asset defaults first
        try {
            val cfgRaw = ctx.assets.open("typecraft_config.json").bufferedReader().use { it.readText() }
            val arr = JSONObject(cfgRaw).optJSONObject("languages")?.optJSONArray("customWords")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val sc = obj.optString("shortcut", "")
                    val w = obj.optString("word", "")
                    if (w.isNotBlank()) customWordTexts.add(w)
                    if (sc.isNotBlank() && w.isNotBlank()) shortcuts[sc.lowercase()] = w
                }
            }
        } catch (_: Exception) {}

        // User-added words in SharedPreferences override/append
        val saved = getCustomWords(ctx)
        for (item in saved) {
            if (!customWordTexts.contains(item.word)) customWordTexts.add(0, item.word)
            if (item.shortcut.isNotBlank()) shortcuts[item.shortcut.lowercase()] = item.word
        }
    }

    fun getCustomWords(ctx: Context = context): List<SavedCustomWord> {
        val raw = ctx.getSharedPreferences(ThemeConfig.PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_CUSTOM_WORDS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<SavedCustomWord>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val w = o.optString("word", "")
                if (w.isNotBlank()) {
                    list.add(SavedCustomWord(w, o.optString("language", "en"), o.optString("shortcut", "")))
                }
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun addCustomWord(ctx: Context, word: String, language: String, shortcut: String) {
        val cleanW = word.trim()
        if (cleanW.isEmpty()) return
        val current = getCustomWords(ctx).toMutableList()
        current.removeAll { it.word.equals(cleanW, ignoreCase = true) }
        current.add(0, SavedCustomWord(cleanW, language, shortcut.trim().lowercase()))
        saveCustomWords(ctx, current)
        reloadCustomWords(ctx)
    }

    fun removeCustomWord(ctx: Context, word: String) {
        val current = getCustomWords(ctx).toMutableList()
        current.removeAll { it.word == word }
        saveCustomWords(ctx, current)
        reloadCustomWords(ctx)
    }

    private fun saveCustomWords(ctx: Context, list: List<SavedCustomWord>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().apply {
                put("word", it.word)
                put("language", it.language)
                put("shortcut", it.shortcut)
            })
        }
        ctx.getSharedPreferences(ThemeConfig.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CUSTOM_WORDS, arr.toString())
            .apply()
    }

    fun getSpeechLocale(lang: String): String = locales[lang] ?: "en-US"
    fun getLanguageName(lang: String): String = names[lang] ?: lang.uppercase()

    fun getAllWords(activeLang: String): List<String> {
        val primary = wordLists[activeLang] ?: emptyList()
        val others = wordLists.filterKeys { it != activeLang }.values.flatten()
        return (customWordTexts.filter { !it.contains(" ") } + primary + others).distinct()
    }

    fun expandShortcut(input: String): String? = shortcuts[input.lowercase()]

    private fun editDistance(a: String, b: String): Int {
        if (abs(a.length - b.length) > 2) return 99
        val dp = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var prev = dp[0]
            dp[0] = i
            for (j in 1..b.length) {
                val tmp = dp[j]
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                dp[j] = min(min(dp[j] + 1, dp[j - 1] + 1), prev + cost)
                prev = tmp
            }
        }
        return dp[b.length]
    }

    fun predict(prefix: String, activeLang: String, maxResults: Int = 10): List<String> {
        val clean = prefix.trim().lowercase()
        val primary = wordLists[activeLang] ?: emptyList()
        if (clean.isEmpty()) {
            return (customWordTexts.take(2) + primary).distinct().take(maxResults)
        }
        val capFirst = prefix.firstOrNull()?.isUpperCase() == true
        fun matchCase(w: String): String = if (capFirst && w.isNotEmpty()) w.replaceFirstChar { it.uppercase() } else w

        val out = linkedSetOf<String>()
        shortcuts[clean]?.let { out.add(it) }
        val vocab = getAllWords(activeLang)
        for (w in vocab) {
            if (w.lowercase().startsWith(clean)) {
                out.add(matchCase(w))
                if (out.size >= maxResults) return out.toList()
            }
        }
        if (clean.length >= 3) {
            val fuzzy = mutableListOf<Pair<String, Int>>()
            for (w in vocab.take(350)) {
                val d = editDistance(clean, w.lowercase())
                if (d in 1..2 && !out.contains(matchCase(w))) {
                    fuzzy.add(matchCase(w) to d)
                }
            }
            fuzzy.sortedBy { it.second }.take(maxResults - out.size).forEach { out.add(it.first) }
        }
        if (out.isEmpty()) out.add(prefix)
        return out.toList().take(maxResults)
    }

    fun predictNext(previousWord: String, activeLang: String, maxResults: Int = 8): List<String> {
        val hit = bigrams[activeLang]?.get(previousWord.lowercase())
        if (!hit.isNullOrEmpty()) return (hit + (wordLists[activeLang] ?: emptyList())).distinct().take(maxResults)
        return (wordLists[activeLang] ?: emptyList()).take(maxResults)
    }
}
