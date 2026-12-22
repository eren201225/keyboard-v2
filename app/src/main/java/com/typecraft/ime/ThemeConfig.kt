package com.typecraft.ime

import android.content.Context
import android.graphics.Color
import org.json.JSONArray
import org.json.JSONObject

data class ThemePreset(
    val id: String,
    val name: String,
    val canvasBg: Int,
    val keyBg: Int,
    val keyPressedBg: Int,
    val modifierBg: Int,
    val keyText: Int,
    val hintText: Int,
    val accentBg: Int,
    val accentText: Int,
    val toolbarBg: Int,
    val borderColor: Int,
    val trailColor: Int,
    val keyBorderWidthDp: Float,
    val keyShadow: Boolean
)

data class ThemeConfig(
    val themeId: String,
    val canvasBg: Int,
    val keyBg: Int,
    val keyPressedBg: Int,
    val modifierBg: Int,
    val keyText: Int,
    val hintText: Int,
    val accentBg: Int,
    val accentText: Int,
    val toolbarBg: Int,
    val borderColor: Int,
    val trailColor: Int,
    val keyHeightDp: Float,
    val keyRadiusDp: Float,
    val keyShape: String,
    val horizontalGapDp: Float,
    val verticalGapDp: Float,
    val bottomPaddingDp: Float,
    val keyBorderWidthDp: Float,
    val keyOpacityPercent: Int,
    val keyShadow: Boolean,
    val handedMode: String,
    val topNumberMode: String,
    val numberRowCompact: Boolean,
    val showToolbar: Boolean,
    val showKeyPopup: Boolean,
    val showCommaKey: Boolean,
    val showPeriodKey: Boolean,
    val showGlobeKey: Boolean,
    val showEmojiKey: Boolean,
    val spacebarLabelMode: String,
    val spacebarGestureMode: String,
    val longPressMs: Long,
    val keycapFont: String,
    val keyLabelSp: Float,
    val outputTextStyle: String,
    val uppercaseKeys: Boolean,
    val glideEnabled: Boolean,
    val showGlideTrail: Boolean,
    val trailStyle: String,
    val trailWidthDp: Float,
    val trailFadeMs: Long,
    val autoSpaceAfterGlide: Boolean,
    val swipeSpacebarCursor: Boolean,
    val swipeBackspaceDeleteWord: Boolean,
    val autoCapitalize: Boolean,
    val soundEnabled: Boolean,
    val hapticDurationMs: Long,
    val primaryLanguage: String,
    val enabledLanguages: List<String>,
    val autoCorrect: Boolean,
    val showPredictions: Boolean
) {
    val showNumberRow: Boolean get() = topNumberMode == "row"
    val showSymbolHints: Boolean get() = topNumberMode == "hints"

    fun applyPreset(preset: ThemePreset): ThemeConfig = copy(
        themeId = preset.id,
        canvasBg = preset.canvasBg,
        keyBg = preset.keyBg,
        keyPressedBg = preset.keyPressedBg,
        modifierBg = preset.modifierBg,
        keyText = preset.keyText,
        hintText = preset.hintText,
        accentBg = preset.accentBg,
        accentText = preset.accentText,
        toolbarBg = preset.toolbarBg,
        borderColor = preset.borderColor,
        trailColor = preset.trailColor,
        keyBorderWidthDp = preset.keyBorderWidthDp,
        keyShadow = preset.keyShadow
    )

    fun toJson(): String {
        val c = JSONObject().apply {
            put("canvasBg", colorToHex(canvasBg))
            put("keyBg", colorToHex(keyBg))
            put("keyPressedBg", colorToHex(keyPressedBg))
            put("modifierBg", colorToHex(modifierBg))
            put("keyText", colorToHex(keyText))
            put("hintText", colorToHex(hintText))
            put("accentBg", colorToHex(accentBg))
            put("accentText", colorToHex(accentText))
            put("toolbarBg", colorToHex(toolbarBg))
            put("borderColor", colorToHex(borderColor))
            put("trailColor", colorToHex(trailColor))
        }
        val l = JSONObject().apply {
            put("keyHeightDp", keyHeightDp.toDouble())
            put("keyRadiusDp", keyRadiusDp.toDouble())
            put("keyShape", keyShape)
            put("horizontalGapDp", horizontalGapDp.toDouble())
            put("verticalGapDp", verticalGapDp.toDouble())
            put("bottomPaddingDp", bottomPaddingDp.toDouble())
            put("keyBorderWidthDp", keyBorderWidthDp.toDouble())
            put("keyOpacityPercent", keyOpacityPercent)
            put("keyShadow", keyShadow)
            put("handedMode", handedMode)
            put("topNumberMode", topNumberMode)
            put("showNumberRow", showNumberRow)
            put("numberRowCompact", numberRowCompact)
            put("showToolbar", showToolbar)
            put("showSymbolHints", showSymbolHints)
            put("showKeyPopup", showKeyPopup)
            put("showCommaKey", showCommaKey)
            put("showPeriodKey", showPeriodKey)
            put("showGlobeKey", showGlobeKey)
            put("showEmojiKey", showEmojiKey)
            put("spacebarLabelMode", spacebarLabelMode)
            put("spacebarGestureMode", spacebarGestureMode)
            put("longPressMs", longPressMs)
        }
        val t = JSONObject().apply {
            put("keycapFont", keycapFont)
            put("keyLabelSp", keyLabelSp.toDouble())
            put("outputTextStyle", outputTextStyle)
            put("uppercaseKeys", uppercaseKeys)
        }
        val g = JSONObject().apply {
            put("glideEnabled", glideEnabled)
            put("showGlideTrail", showGlideTrail)
            put("trailStyle", trailStyle)
            put("trailWidthDp", trailWidthDp.toDouble())
            put("trailFadeMs", trailFadeMs)
            put("autoSpaceAfterGlide", autoSpaceAfterGlide)
            put("swipeSpacebarCursor", swipeSpacebarCursor)
            put("swipeBackspaceDeleteWord", swipeBackspaceDeleteWord)
            put("autoCapitalize", autoCapitalize)
        }
        val f = JSONObject().apply {
            put("soundEnabled", soundEnabled)
            put("hapticDurationMs", hapticDurationMs)
        }
        val langArr = JSONArray()
        enabledLanguages.forEach { langArr.put(it) }
        val lang = JSONObject().apply {
            put("primaryLanguage", primaryLanguage)
            put("enabledLanguages", langArr)
            put("autoCorrect", autoCorrect)
            put("showPredictions", showPredictions)
        }
        return JSONObject().apply {
            put("schemaVersion", 2)
            put("themeId", themeId)
            put("colors", c)
            put("layout", l)
            put("typography", t)
            put("gestures", g)
            put("feedback", f)
            put("languages", lang)
        }.toString()
    }

    companion object {
        const val PREFS_NAME = "my_keyboard_prefs"
        private const val KEY_CONFIG_JSON = "saved_config_json"

        val ALL_LANGUAGES = listOf(
            "en" to "English",
            "hi" to "Hindi",
            "es" to "Spanish",
            "fr" to "French",
            "de" to "German",
            "ar" to "Arabic",
            "pt" to "Portuguese",
            "ja" to "Japanese"
        )

        val PRESETS = listOf(
            ThemePreset(
                id = "obsidian-slate", name = "Obsidian",
                canvasBg = Color.parseColor("#12161D"), keyBg = Color.parseColor("#232A36"),
                keyPressedBg = Color.parseColor("#374254"), modifierBg = Color.parseColor("#1A2029"),
                keyText = Color.parseColor("#F1F5F9"), hintText = Color.parseColor("#8A96A8"),
                accentBg = Color.parseColor("#2563EB"), accentText = Color.parseColor("#FFFFFF"),
                toolbarBg = Color.parseColor("#0E1218"), borderColor = Color.parseColor("#313B4B"),
                trailColor = Color.parseColor("#60A5FA"), keyBorderWidthDp = 1f, keyShadow = true
            ),
            ThemePreset(
                id = "chalk-minimal", name = "Chalk",
                canvasBg = Color.parseColor("#E6E9EE"), keyBg = Color.parseColor("#FFFFFF"),
                keyPressedBg = Color.parseColor("#DCE2EB"), modifierBg = Color.parseColor("#D4DAE3"),
                keyText = Color.parseColor("#111827"), hintText = Color.parseColor("#64748B"),
                accentBg = Color.parseColor("#111827"), accentText = Color.parseColor("#FFFFFF"),
                toolbarBg = Color.parseColor("#EEF0F4"), borderColor = Color.parseColor("#CBD2DC"),
                trailColor = Color.parseColor("#2563EB"), keyBorderWidthDp = 0f, keyShadow = true
            ),
            ThemePreset(
                id = "arctic-frost", name = "Arctic",
                canvasBg = Color.parseColor("#DFEBF4"), keyBg = Color.parseColor("#F6FAFD"),
                keyPressedBg = Color.parseColor("#CBE0F0"), modifierBg = Color.parseColor("#C4D9EA"),
                keyText = Color.parseColor("#0E2439"), hintText = Color.parseColor("#4F6D87"),
                accentBg = Color.parseColor("#0284C7"), accentText = Color.parseColor("#FFFFFF"),
                toolbarBg = Color.parseColor("#EAF3FA"), borderColor = Color.parseColor("#BDD5E8"),
                trailColor = Color.parseColor("#0284C7"), keyBorderWidthDp = 1f, keyShadow = false
            ),
            ThemePreset(
                id = "forest-moss", name = "Forest",
                canvasBg = Color.parseColor("#131A16"), keyBg = Color.parseColor("#202B24"),
                keyPressedBg = Color.parseColor("#314237"), modifierBg = Color.parseColor("#18211C"),
                keyText = Color.parseColor("#ECF3EE"), hintText = Color.parseColor("#87A090"),
                accentBg = Color.parseColor("#16A34A"), accentText = Color.parseColor("#FFFFFF"),
                toolbarBg = Color.parseColor("#0F1512"), borderColor = Color.parseColor("#2D3D33"),
                trailColor = Color.parseColor("#4ADE80"), keyBorderWidthDp = 1f, keyShadow = true
            ),
            ThemePreset(
                id = "sunset-copper", name = "Sunset",
                canvasBg = Color.parseColor("#1E1513"), keyBg = Color.parseColor("#2E211D"),
                keyPressedBg = Color.parseColor("#46322C"), modifierBg = Color.parseColor("#251A17"),
                keyText = Color.parseColor("#FBF1ED"), hintText = Color.parseColor("#B79388"),
                accentBg = Color.parseColor("#EA580C"), accentText = Color.parseColor("#FFFFFF"),
                toolbarBg = Color.parseColor("#17100E"), borderColor = Color.parseColor("#422E28"),
                trailColor = Color.parseColor("#FB923C"), keyBorderWidthDp = 1f, keyShadow = true
            ),
            ThemePreset(
                id = "midnight-indigo", name = "Indigo",
                canvasBg = Color.parseColor("#121324"), keyBg = Color.parseColor("#1F223D"),
                keyPressedBg = Color.parseColor("#32365E"), modifierBg = Color.parseColor("#181A30"),
                keyText = Color.parseColor("#EEF0FF"), hintText = Color.parseColor("#8E93C4"),
                accentBg = Color.parseColor("#4F46E5"), accentText = Color.parseColor("#FFFFFF"),
                toolbarBg = Color.parseColor("#0E0F1D"), borderColor = Color.parseColor("#2E3257"),
                trailColor = Color.parseColor("#818CF8"), keyBorderWidthDp = 1f, keyShadow = true
            ),
            ThemePreset(
                id = "paper-warm", name = "Paper",
                canvasBg = Color.parseColor("#EAE4DA"), keyBg = Color.parseColor("#FAF7F2"),
                keyPressedBg = Color.parseColor("#DFD6C7"), modifierBg = Color.parseColor("#D8CEBD"),
                keyText = Color.parseColor("#2A251D"), hintText = Color.parseColor("#756C5E"),
                accentBg = Color.parseColor("#B45309"), accentText = Color.parseColor("#FFFFFF"),
                toolbarBg = Color.parseColor("#F2EDE4"), borderColor = Color.parseColor("#CFC4B2"),
                trailColor = Color.parseColor("#D97706"), keyBorderWidthDp = 1f, keyShadow = true
            ),
            ThemePreset(
                id = "carbon-amber", name = "Carbon",
                canvasBg = Color.parseColor("#0D0E10"), keyBg = Color.parseColor("#1A1C20"),
                keyPressedBg = Color.parseColor("#2C3038"), modifierBg = Color.parseColor("#141518"),
                keyText = Color.parseColor("#F5F5F4"), hintText = Color.parseColor("#9CA3AF"),
                accentBg = Color.parseColor("#D97706"), accentText = Color.parseColor("#0B0C0E"),
                toolbarBg = Color.parseColor("#090A0B"), borderColor = Color.parseColor("#2A2D34"),
                trailColor = Color.parseColor("#FBBF24"), keyBorderWidthDp = 1f, keyShadow = false
            )
        )

        val ACCENT_SWATCHES = listOf(
            "#2563EB", "#06B6D4", "#16A34A", "#EA580C",
            "#E11D48", "#7C3AED", "#D97706", "#111827"
        )

        fun colorToHex(color: Int): String = String.format("#%06X", 0xFFFFFF and color)

        private fun safeColor(str: String?, fallback: String): Int {
            return try {
                if (str.isNullOrBlank()) Color.parseColor(fallback) else Color.parseColor(str)
            } catch (_: Exception) {
                Color.parseColor(fallback)
            }
        }

        fun load(context: Context): ThemeConfig {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val saved = prefs.getString(KEY_CONFIG_JSON, null)
            if (!saved.isNullOrBlank()) {
                try {
                    return parseJson(JSONObject(saved))
                } catch (_: Exception) {
                    // Fallback to bundled asset defaults
                }
            }
            return loadFromAssets(context)
        }

        fun save(context: Context, config: ThemeConfig) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_CONFIG_JSON, config.toJson())
                .apply()
        }

        fun resetToAssetDefaults(context: Context): ThemeConfig {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_CONFIG_JSON)
                .apply()
            return loadFromAssets(context)
        }

        fun loadFromAssets(context: Context): ThemeConfig {
            val raw = context.assets.open("typecraft_config.json").bufferedReader().use { it.readText() }
            return parseJson(JSONObject(raw))
        }

        private fun parseJson(json: JSONObject): ThemeConfig {
            val c = json.optJSONObject("colors") ?: JSONObject()
            val l = json.optJSONObject("layout") ?: JSONObject()
            val t = json.optJSONObject("typography") ?: JSONObject()
            val g = json.optJSONObject("gestures") ?: JSONObject()
            val f = json.optJSONObject("feedback") ?: JSONObject()
            val lang = json.optJSONObject("languages") ?: JSONObject()

            val showNum = l.optBoolean("showNumberRow", true)
            val showHints = l.optBoolean("showSymbolHints", true)
            val topMode = l.optString(
                "topNumberMode",
                when {
                    showNum -> "row"
                    showHints -> "hints"
                    else -> "off"
                }
            )

            val langArr = lang.optJSONArray("enabledLanguages")
            val enabledList = mutableListOf<String>()
            if (langArr != null) {
                for (i in 0 until langArr.length()) {
                    val code = langArr.optString(i, "")
                    if (code.isNotBlank() && !enabledList.contains(code)) enabledList.add(code)
                }
            }
            if (enabledList.isEmpty()) enabledList.addAll(listOf("en", "hi", "es"))

            val soundProfile = f.optString("soundProfile", "soft")
            val soundEnabled = if (f.has("soundEnabled")) f.optBoolean("soundEnabled", true) else soundProfile != "off"
            val primary = lang.optString("primaryLanguage", enabledList.first())
            if (!enabledList.contains(primary)) enabledList.add(0, primary)

            return ThemeConfig(
                themeId = json.optString("themeId", "obsidian-slate"),
                canvasBg = safeColor(c.optString("canvasBg"), "#12161D"),
                keyBg = safeColor(c.optString("keyBg"), "#232A36"),
                keyPressedBg = safeColor(c.optString("keyPressedBg"), "#374254"),
                modifierBg = safeColor(c.optString("modifierBg"), "#1A2029"),
                keyText = safeColor(c.optString("keyText"), "#F1F5F9"),
                hintText = safeColor(c.optString("hintText"), "#8A96A8"),
                accentBg = safeColor(c.optString("accentBg"), "#2563EB"),
                accentText = safeColor(c.optString("accentText"), "#FFFFFF"),
                toolbarBg = safeColor(c.optString("toolbarBg"), "#0E1218"),
                borderColor = safeColor(c.optString("borderColor"), "#313B4B"),
                trailColor = safeColor(c.optString("trailColor"), "#60A5FA"),
                keyHeightDp = l.optDouble("keyHeightDp", 48.0).toFloat().coerceIn(36f, 68f),
                keyRadiusDp = l.optDouble("keyRadiusDp", 8.0).toFloat().coerceIn(0f, 24f),
                keyShape = l.optString("keyShape", "rounded"),
                horizontalGapDp = l.optDouble("horizontalGapDp", 5.0).toFloat().coerceIn(1f, 12f),
                verticalGapDp = l.optDouble("verticalGapDp", 7.0).toFloat().coerceIn(2f, 14f),
                bottomPaddingDp = l.optDouble("bottomPaddingDp", 10.0).toFloat().coerceIn(2f, 24f),
                keyBorderWidthDp = l.optDouble("keyBorderWidthDp", 1.0).toFloat().coerceIn(0f, 3f),
                keyOpacityPercent = l.optInt("keyOpacityPercent", 96).coerceIn(35, 100),
                keyShadow = l.optBoolean("keyShadow", true),
                handedMode = l.optString("handedMode", "full"),
                topNumberMode = if (topMode in listOf("row", "hints", "off")) topMode else "row",
                numberRowCompact = l.optBoolean("numberRowCompact", true),
                showToolbar = l.optBoolean("showToolbar", true),
                showKeyPopup = l.optBoolean("showKeyPopup", true),
                showCommaKey = l.optBoolean("showCommaKey", true),
                showPeriodKey = l.optBoolean("showPeriodKey", true),
                showGlobeKey = l.optBoolean("showGlobeKey", true),
                showEmojiKey = l.optBoolean("showEmojiKey", false),
                spacebarLabelMode = l.optString("spacebarLabelMode", "language"),
                spacebarGestureMode = l.optString("spacebarGestureMode", "cursor"),
                longPressMs = l.optLong("longPressMs", 320L).coerceIn(180L, 700L),
                keycapFont = t.optString("keycapFont", "dm-sans"),
                keyLabelSp = t.optDouble("keyLabelSp", 16.0).toFloat().coerceIn(12f, 22f),
                outputTextStyle = t.optString("outputTextStyle", "normal"),
                uppercaseKeys = t.optBoolean("uppercaseKeys", false),
                glideEnabled = g.optBoolean("glideEnabled", true),
                showGlideTrail = g.optBoolean("showGlideTrail", true),
                trailStyle = g.optString("trailStyle", "glow"),
                trailWidthDp = g.optDouble("trailWidthDp", 5.0).toFloat().coerceIn(2f, 10f),
                trailFadeMs = g.optLong("trailFadeMs", 420L),
                autoSpaceAfterGlide = g.optBoolean("autoSpaceAfterGlide", true),
                swipeSpacebarCursor = g.optBoolean("swipeSpacebarCursor", true),
                swipeBackspaceDeleteWord = g.optBoolean("swipeBackspaceDeleteWord", true),
                autoCapitalize = g.optBoolean("autoCapitalize", true),
                soundEnabled = soundEnabled,
                hapticDurationMs = f.optLong("hapticDurationMs", 12L).coerceIn(0L, 60L),
                primaryLanguage = primary,
                enabledLanguages = enabledList,
                autoCorrect = lang.optBoolean("autoCorrect", true),
                showPredictions = lang.optBoolean("showPredictions", true)
            )
        }
    }
}
