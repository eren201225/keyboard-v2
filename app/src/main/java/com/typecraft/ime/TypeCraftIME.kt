package com.typecraft.ime

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.GridLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.view.inputmethod.EditorInfo
import org.json.JSONArray
import org.json.JSONObject

private enum class ActiveDrawer { NONE, MORE, EMOJI, STICKERS, GIFS, KITCHEN, CLIPBOARD, EDIT, AI }
private data class ClipEntry(val text: String, val pinned: Boolean)

class TypeCraftIME : InputMethodService() {
    private lateinit var config: ThemeConfig
    private lateinit var dictionary: DictionaryEngine
    private lateinit var rootView: LinearLayout
    private lateinit var topBar: LinearLayout
    private lateinit var suggestionScroll: HorizontalScrollView
    private lateinit var suggestionRow: LinearLayout
    private lateinit var drawerContainer: LinearLayout
    private lateinit var keyboardWrapper: LinearLayout
    private lateinit var keyboardView: KeyboardCanvasView
    private var speechRecognizer: SpeechRecognizer? = null
    private var activeLanguage = "en"
    private var currentWord = StringBuilder()
    private var activeDrawer = ActiveDrawer.NONE
    private var suggestionsExpanded = false
    private var lastCandidates: List<String> = emptyList()
    private var activeEmojiCat = 0
    private var kitchenBase = "😀"
    private var kitchenMixer = "🔥"
    private val undoStack = ArrayDeque<String>()
    private val redoStack = ArrayDeque<String>()
    private val clipPrefsKey = "clipboard_history_json"

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun roundedBg(color: Int, radiusDp: Int = 10, strokeColor: Int = Color.TRANSPARENT): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radiusDp).toFloat()
            if (strokeColor != Color.TRANSPARENT) setStroke(dp(1), strokeColor)
        }
    }

    override fun onCreate() {
        super.onCreate()
        config = ThemeConfig.load(this)
        dictionary = DictionaryEngine(this)
        activeLanguage = config.primaryLanguage
        captureSystemClipboard()
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        config = ThemeConfig.load(this)
        dictionary.reloadCustomWords(this)
        activeLanguage = config.primaryLanguage
        captureSystemClipboard()
        if (::rootView.isInitialized) {
            applyThemeToShell()
            keyboardView.updateConfig(config)
            renderTopBar()
            renderDrawer()
            refreshSuggestions()
        }
    }

    override fun onCreateInputView(): View {
        rootView = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(config.toolbarBg)
        }

        // Single clean top bar: More button + Word Suggestions (or Drawer title + ABC)
        topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(6), dp(8), dp(6))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(42)
            )
        }
        rootView.addView(topBar)

        suggestionScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
        }
        suggestionRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        suggestionScroll.addView(suggestionRow)

        drawerContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(240)
            )
        }
        rootView.addView(drawerContainer)

        keyboardWrapper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        keyboardView = KeyboardCanvasView(
            context = this,
            config = config,
            dictionary = dictionary,
            onKeyCommit = { text -> handleCommit(text) },
            onDelete = { deleteWord -> handleDelete(deleteWord) },
            onEnter = {
                vibrateAndClick()
                currentInputConnection?.commitText("\n", 1)
                currentWord.clear()
                refreshSuggestions()
            },
            onVoiceClick = { startVoiceTyping() },
            onEmojiClick = { toggleDrawer(ActiveDrawer.EMOJI) },
            onCursorMove = { dir ->
                val ic = currentInputConnection ?: return@KeyboardCanvasView
                if (dir > 0) sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_RIGHT)
                else sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_LEFT)
                ic.finishComposingText()
            },
            onGlideResult = { matches ->
                val top = matches.firstOrNull() ?: return@KeyboardCanvasView
                val out = UnicodeStyler.transform(top, config.outputTextStyle)
                val suffix = if (config.autoSpaceAfterGlide) " " else ""
                currentInputConnection?.commitText(out + suffix, 1)
                currentWord.clear()
                lastCandidates = matches
                renderSuggestions(matches)
            },
            onLanguageCycle = { cycleLanguage() }
        )

        keyboardWrapper.addView(keyboardView)
        rootView.addView(keyboardWrapper)

        applyThemeToShell()
        renderTopBar()
        refreshSuggestions()
        return rootView
    }

    private fun applyThemeToShell() {
        rootView.setBackgroundColor(config.toolbarBg)
        topBar.setBackgroundColor(config.toolbarBg)
        drawerContainer.setBackgroundColor(config.canvasBg)
        topBar.visibility = if (config.showToolbar) View.VISIBLE else View.GONE
    }

    private fun saveAndApply(newCfg: ThemeConfig) {
        config = newCfg
        ThemeConfig.save(this, newCfg)
        applyThemeToShell()
        keyboardView.updateConfig(newCfg)
        renderTopBar()
        renderDrawer()
        refreshSuggestions()
    }

    private fun cycleLanguage() {
        val list = config.enabledLanguages.ifEmpty { listOf("en", "hi") }
        val idx = list.indexOf(activeLanguage).coerceAtLeast(0)
        activeLanguage = list[(idx + 1) % list.size]
        saveAndApply(config.copy(primaryLanguage = activeLanguage))
    }

    private fun toggleDrawer(target: ActiveDrawer) {
        activeDrawer = if (activeDrawer == target) ActiveDrawer.NONE else target
        suggestionsExpanded = false
        renderTopBar()
        renderDrawer()
    }

    private fun renderTopBar() {
        topBar.removeAllViews()

        // Left button: More (⋮/⊞)
        val moreBtn = TextView(this).apply {
            text = if (activeDrawer == ActiveDrawer.MORE) "✕" else "⊞"
            textSize = 18f
            gravity = Gravity.CENTER
            setTextColor(if (activeDrawer == ActiveDrawer.MORE) config.accentText else config.keyText)
            background = roundedBg(if (activeDrawer == ActiveDrawer.MORE) config.accentBg else config.keyBg, 8)
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(30)).apply { rightMargin = dp(8) }
            setOnClickListener { toggleDrawer(ActiveDrawer.MORE) }
        }
        topBar.addView(moreBtn)

        if (activeDrawer != ActiveDrawer.NONE && activeDrawer != ActiveDrawer.MORE) {
            val title = TextView(this).apply {
                text = when (activeDrawer) {
                    ActiveDrawer.EMOJI -> "Emoji"
                    ActiveDrawer.STICKERS -> "Stickers"
                    ActiveDrawer.GIFS -> "GIFs"
                    ActiveDrawer.KITCHEN -> "Emoji Kitchen"
                    ActiveDrawer.CLIPBOARD -> "Clipboard"
                    ActiveDrawer.EDIT -> "Edit Pad"
                    ActiveDrawer.AI -> "Offline AI Writer"
                    else -> "More"
                }
                textSize = 14f
                setTextColor(config.keyText)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            topBar.addView(title)

            val abcBtn = TextView(this).apply {
                text = "ABC"
                textSize = 12f
                gravity = Gravity.CENTER
                setTextColor(config.accentText)
                background = roundedBg(config.accentBg, 8)
                setPadding(dp(12), dp(4), dp(12), dp(4))
                setOnClickListener { toggleDrawer(ActiveDrawer.NONE) }
            }
            topBar.addView(abcBtn)
            return
        }

        // Default clean suggestion strip
        if (suggestionScroll.parent != null) (suggestionScroll.parent as ViewGroup).removeView(suggestionScroll)
        topBar.addView(suggestionScroll)

        if (config.showPredictions && lastCandidates.size > 3) {
            val exp = TextView(this).apply {
                text = if (suggestionsExpanded) "▴" else "▾"
                textSize = 14f
                gravity = Gravity.CENTER
                setTextColor(config.hintText)
                layoutParams = LinearLayout.LayoutParams(dp(28), dp(28))
                setOnClickListener {
                    suggestionsExpanded = !suggestionsExpanded
                    renderTopBar()
                    renderDrawer()
                }
            }
            topBar.addView(exp)
        }

        if (config.handedMode == "left" || config.handedMode == "right") {
            val fullBtn = TextView(this).apply {
                text = "⤢"
                textSize = 14f
                gravity = Gravity.CENTER
                setTextColor(config.keyText)
                layoutParams = LinearLayout.LayoutParams(dp(28), dp(28)).apply { leftMargin = dp(4) }
                setOnClickListener { saveAndApply(config.copy(handedMode = "full")) }
            }
            topBar.addView(fullBtn)
        }
    }

    private fun renderSuggestions(candidates: List<String>) {
        suggestionRow.removeAllViews()
        if (!config.showPredictions) {
            val tv = TextView(this).apply {
                text = "Suggestions off"
                textSize = 12f
                setTextColor(config.hintText)
                setPadding(dp(8), 0, dp(8), 0)
            }
            suggestionRow.addView(tv)
            return
        }
        candidates.take(6).forEachIndexed { i, word ->
            val tv = TextView(this).apply {
                text = word
                textSize = 13.5f
                setTextColor(if (i == 0) config.accentBg else config.keyText)
                setPadding(dp(12), dp(4), dp(12), dp(4))
                background = roundedBg(if (i == 0) config.keyBg else Color.TRANSPARENT, 8)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { rightMargin = dp(6) }
                setOnClickListener { applySuggestion(word) }
            }
            suggestionRow.addView(tv)
        }
    }

    private fun applySuggestion(word: String) {
        vibrateAndClick()
        val ic = currentInputConnection ?: return
        if (currentWord.isNotEmpty()) {
            ic.deleteSurroundingText(currentWord.length, 0)
        }
        val out = UnicodeStyler.transform(word, config.outputTextStyle)
        ic.commitText("$out ", 1)
        currentWord.clear()
        lastCandidates = dictionary.predictNext(word, activeLanguage)
        renderSuggestions(lastCandidates)
        if (suggestionsExpanded) {
            suggestionsExpanded = false
            renderDrawer()
        }
    }

    private fun renderDrawer() {
        drawerContainer.removeAllViews()

        if (suggestionsExpanded && activeDrawer == ActiveDrawer.NONE) {
            drawerContainer.visibility = View.VISIBLE
            keyboardWrapper.visibility = View.VISIBLE
            drawerContainer.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(96))
            val scroll = ScrollView(this)
            val grid = GridLayout(this).apply {
                columnCount = 3
                setPadding(dp(8), dp(6), dp(8), dp(6))
            }
            lastCandidates.take(12).forEach { w ->
                val b = Button(this).apply {
                    text = w
                    isAllCaps = false
                    textSize = 12f
                    setTextColor(config.keyText)
                    background = roundedBg(config.keyBg, 8)
                    layoutParams = GridLayout.LayoutParams().apply {
                        width = 0
                        columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                        setMargins(dp(4), dp(3), dp(4), dp(3))
                        height = dp(36)
                    }
                    setOnClickListener { applySuggestion(w) }
                }
                grid.addView(b)
            }
            scroll.addView(grid)
            drawerContainer.addView(scroll)
            return
        }

        if (activeDrawer == ActiveDrawer.NONE) {
            drawerContainer.visibility = View.GONE
            keyboardWrapper.visibility = View.VISIBLE
            return
        }

        drawerContainer.visibility = View.VISIBLE
        keyboardWrapper.visibility = View.GONE
        drawerContainer.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(255))

        when (activeDrawer) {
            ActiveDrawer.MORE -> buildMoreDrawer()
            ActiveDrawer.EMOJI, ActiveDrawer.STICKERS, ActiveDrawer.GIFS -> buildMediaDrawer()
            ActiveDrawer.KITCHEN -> buildKitchenDrawer()
            ActiveDrawer.CLIPBOARD -> buildClipboardDrawer()
            ActiveDrawer.EDIT -> buildEditDrawer()
            ActiveDrawer.AI -> buildAiDrawer()
            ActiveDrawer.NONE -> {}
        }
    }

    private fun buildMoreDrawer() {
        val scroll = ScrollView(this)
        val wrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(8), dp(8), dp(10))
        }

        val tiles = listOf(
            Triple("😊", "Emoji", ActiveDrawer.EMOJI),
            Triple("🏷️", "Stickers", ActiveDrawer.STICKERS),
            Triple("🎞️", "GIFs", ActiveDrawer.GIFS),
            Triple("🧪", "Kitchen", ActiveDrawer.KITCHEN),
            Triple("📋", "Clipboard", ActiveDrawer.CLIPBOARD),
            Triple("✥", "Edit Pad", ActiveDrawer.EDIT),
            Triple("✨", "AI Writer", ActiveDrawer.AI)
        )

        val grid = GridLayout(this).apply { columnCount = 3 }
        tiles.forEach { (icon, label, target) ->
            grid.addView(makeTile("$icon\n$label") { toggleDrawer(target) })
        }
        grid.addView(makeTile("🎙\nVoice") {
            activeDrawer = ActiveDrawer.NONE
            renderTopBar()
            renderDrawer()
            startVoiceTyping()
        })
        grid.addView(makeTile("⚙️\nSettings") {
            val intent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        })
        wrap.addView(grid)

        // Quick Toggles Strip
        val toggleHeader = TextView(this).apply {
            text = "QUICK TOGGLES"
            textSize = 10f
            setTextColor(config.hintText)
            setPadding(dp(4), dp(10), dp(4), dp(4))
        }
        wrap.addView(toggleHeader)

        val tGrid = GridLayout(this).apply { columnCount = 2 }
        tGrid.addView(makeToggleChip("Suggestions: ${if (config.showPredictions) "ON" else "OFF"}", config.showPredictions) {
            saveAndApply(config.copy(showPredictions = !config.showPredictions))
        })
        tGrid.addView(makeToggleChip("Glide: ${if (config.glideEnabled) "ON" else "OFF"}", config.glideEnabled) {
            saveAndApply(config.copy(glideEnabled = !config.glideEnabled))
        })
        tGrid.addView(makeToggleChip("Numbers: ${config.topNumberMode.uppercase()}", config.topNumberMode != "off") {
            val next = when (config.topNumberMode) {
                "row" -> "hints"
                "hints" -> "off"
                else -> "row"
            }
            saveAndApply(config.copy(topNumberMode = next))
        })
        tGrid.addView(makeToggleChip("Sound: ${if (config.soundEnabled) "ON" else "OFF"}", config.soundEnabled) {
            saveAndApply(config.copy(soundEnabled = !config.soundEnabled))
        })
        tGrid.addView(makeToggleChip("Layout: ${config.handedMode.uppercase()}", config.handedMode != "full") {
            val next = when (config.handedMode) {
                "full" -> "left"
                "left" -> "right"
                "right" -> "split"
                else -> "full"
            }
            saveAndApply(config.copy(handedMode = next))
        })
        tGrid.addView(makeToggleChip("Lang: ${activeLanguage.uppercase()}", true) {
            cycleLanguage()
        })
        tGrid.addView(makeToggleChip("Auto-Correct: ${if (config.autoCorrect) "ON" else "OFF"}", config.autoCorrect) {
            saveAndApply(config.copy(autoCorrect = !config.autoCorrect))
        })
        tGrid.addView(makeToggleChip("Style: ${UnicodeStyler.displayName(config.outputTextStyle)}", config.outputTextStyle != "normal") {
            val next = UnicodeStyler.cycleNext(config.outputTextStyle)
            saveAndApply(config.copy(outputTextStyle = next))
        })
        wrap.addView(tGrid)

        scroll.addView(wrap)
        drawerContainer.addView(scroll)
    }

    private fun makeTile(label: String, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(config.keyText)
            background = roundedBg(config.keyBg, 10, config.borderColor)
            setPadding(dp(6), dp(10), dp(6), dp(10))
            layoutParams = GridLayout.LayoutParams().apply {
                width = 0
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(dp(4), dp(4), dp(4), dp(4))
            }
            setOnClickListener {
                vibrateAndClick()
                onClick()
            }
        }
    }

    private fun makeToggleChip(label: String, active: Boolean, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            textSize = 11.5f
            gravity = Gravity.CENTER
            setTextColor(if (active) config.accentText else config.keyText)
            background = roundedBg(if (active) config.accentBg else config.keyBg, 8)
            setPadding(dp(8), dp(8), dp(8), dp(8))
            layoutParams = GridLayout.LayoutParams().apply {
                width = 0
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(dp(4), dp(3), dp(4), dp(3))
            }
            setOnClickListener {
                vibrateAndClick()
                onClick()
            }
        }
    }

    private fun buildMediaDrawer() {
        val tabs = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(8), dp(6), dp(8), dp(4))
        }
        val modeDefs = listOf(
            "Emoji" to ActiveDrawer.EMOJI,
            "Stickers" to ActiveDrawer.STICKERS,
            "GIFs" to ActiveDrawer.GIFS,
            "Mix" to ActiveDrawer.KITCHEN
        )
        modeDefs.forEach { (name, target) ->
            val tv = TextView(this).apply {
                text = name
                textSize = 12f
                gravity = Gravity.CENTER
                setTextColor(if (activeDrawer == target) config.accentText else config.keyText)
                background = roundedBg(if (activeDrawer == target) config.accentBg else config.keyBg, 8)
                layoutParams = LinearLayout.LayoutParams(0, dp(30), 1f).apply { rightMargin = dp(4) }
                setOnClickListener {
                    activeDrawer = target
                    renderTopBar()
                    renderDrawer()
                }
            }
            tabs.addView(tv)
        }
        drawerContainer.addView(tabs)

        if (activeDrawer == ActiveDrawer.EMOJI) {
            val searchBox = EditText(this).apply {
                hint = "Search emoji (happy, love, fire, party...)"
                textSize = 12f
                setTextColor(config.keyText)
                setHintTextColor(config.hintText)
                background = roundedBg(config.keyBg, 8)
                setPadding(dp(10), dp(4), dp(10), dp(4))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(32)).apply {
                    setMargins(dp(8), dp(2), dp(8), dp(4))
                }
            }
            drawerContainer.addView(searchBox)

            val catScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
            val catRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(dp(8), 0, dp(8), dp(4))
            }
            val emojiGridScroll = ScrollView(this).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
            }
            val emojiGrid = GridLayout(this).apply {
                columnCount = 7
                setPadding(dp(6), dp(4), dp(6), dp(8))
            }
            emojiGridScroll.addView(emojiGrid)

            fun fillGrid(items: List<String>) {
                emojiGrid.removeAllViews()
                items.forEach { e ->
                    val cell = TextView(this).apply {
                        text = e
                        textSize = 23f
                        gravity = Gravity.CENTER
                        layoutParams = GridLayout.LayoutParams().apply {
                            width = 0
                            columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                            height = dp(38)
                        }
                        setOnClickListener {
                            vibrateAndClick()
                            EmojiData.pushRecent(this@TypeCraftIME, e)
                            currentInputConnection?.commitText(e, 1)
                        }
                    }
                    emojiGrid.addView(cell)
                }
            }

            // Recent button
            val recBtn = TextView(this).apply {
                text = "🕒"
                textSize = 16f
                gravity = Gravity.CENTER
                setPadding(dp(8), dp(2), dp(8), dp(2))
                background = roundedBg(if (activeEmojiCat == -1) config.accentBg else config.keyBg, 6)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(28)).apply { rightMargin = dp(4) }
                setOnClickListener {
                    activeEmojiCat = -1
                    fillGrid(EmojiData.getRecents(this@TypeCraftIME))
                }
            }
            catRow.addView(recBtn)

            EmojiData.CATEGORIES.forEachIndexed { idx, cat ->
                val cb = TextView(this).apply {
                    text = cat.icon
                    textSize = 16f
                    gravity = Gravity.CENTER
                    setPadding(dp(8), dp(2), dp(8), dp(2))
                    background = roundedBg(if (activeEmojiCat == idx) config.accentBg else config.keyBg, 6)
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(28)).apply { rightMargin = dp(4) }
                    setOnClickListener {
                        activeEmojiCat = idx
                        fillGrid(cat.emojis)
                    }
                }
                catRow.addView(cb)
            }
            catScroll.addView(catRow)
            drawerContainer.addView(catScroll)
            drawerContainer.addView(emojiGridScroll)

            fillGrid(if (activeEmojiCat == -1) EmojiData.getRecents(this) else EmojiData.CATEGORIES[activeEmojiCat].emojis)

            searchBox.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    val q = s?.toString() ?: ""
                    fillGrid(if (q.isBlank()) EmojiData.CATEGORIES[activeEmojiCat.coerceAtLeast(0)].emojis else EmojiData.search(q))
                }
                override fun afterTextChanged(s: Editable?) {}
            })
        } else if (activeDrawer == ActiveDrawer.STICKERS) {
            val scroll = ScrollView(this)
            val grid = GridLayout(this).apply {
                columnCount = 3
                setPadding(dp(8), dp(6), dp(8), dp(8))
            }
            EmojiData.STICKERS.forEach { st ->
                val card = TextView(this).apply {
                    text = "${st.emoji}\n${st.title}"
                    textSize = 13f
                    gravity = Gravity.CENTER
                    setTextColor(Color.WHITE)
                    background = roundedBg(Color.parseColor(st.bgHex), 12)
                    setPadding(dp(6), dp(12), dp(6), dp(12))
                    layoutParams = GridLayout.LayoutParams().apply {
                        width = 0
                        columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                        setMargins(dp(4), dp(4), dp(4), dp(4))
                    }
                    setOnClickListener {
                        vibrateAndClick()
                        currentInputConnection?.commitText("${st.text} ", 1)
                    }
                }
                grid.addView(card)
            }
            scroll.addView(grid)
            drawerContainer.addView(scroll)
        } else if (activeDrawer == ActiveDrawer.GIFS) {
            val scroll = ScrollView(this)
            val grid = GridLayout(this).apply {
                columnCount = 3
                setPadding(dp(8), dp(6), dp(8), dp(8))
            }
            EmojiData.GIFS.forEach { gf ->
                val card = TextView(this).apply {
                    text = "${gf.emoji}\n${gf.label}"
                    textSize = 13f
                    gravity = Gravity.CENTER
                    setTextColor(Color.WHITE)
                    background = roundedBg(Color.parseColor(gf.bgHex), 12)
                    setPadding(dp(6), dp(12), dp(6), dp(12))
                    layoutParams = GridLayout.LayoutParams().apply {
                        width = 0
                        columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                        setMargins(dp(4), dp(4), dp(4), dp(4))
                    }
                    // Subtle animated pulse like reaction GIF card
                    ObjectAnimator.ofFloat(this, "alpha", 1f, 0.78f).apply {
                        duration = 900
                        repeatMode = ValueAnimator.REVERSE
                        repeatCount = ValueAnimator.INFINITE
                        start()
                    }
                    setOnClickListener {
                        vibrateAndClick()
                        currentInputConnection?.commitText("${gf.payload} ", 1)
                    }
                }
                grid.addView(card)
            }
            scroll.addView(grid)
            drawerContainer.addView(scroll)
        }
    }

    private fun buildKitchenDrawer() {
        val wrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(8))
        }
        val preview = TextView(this).apply {
            text = EmojiData.combine(kitchenBase, kitchenMixer)
            textSize = 26f
            gravity = Gravity.CENTER
            setTextColor(config.keyText)
            background = roundedBg(config.keyBg, 12)
            setPadding(dp(10), dp(14), dp(10), dp(14))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        wrap.addView(preview)

        fun rowLabel(t: String) = TextView(this).apply {
            text = t
            textSize = 10f
            setTextColor(config.hintText)
            setPadding(dp(2), dp(8), dp(2), dp(3))
        }

        wrap.addView(rowLabel("BASE EMOJI"))
        val baseScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val baseRow = LinearLayout(this)
        EmojiData.KITCHEN_BASES.forEach { e ->
            baseRow.addView(TextView(this).apply {
                text = e
                textSize = 22f
                setPadding(dp(8), dp(4), dp(8), dp(4))
                background = roundedBg(if (e == kitchenBase) config.accentBg else config.keyBg, 8)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { rightMargin = dp(4) }
                setOnClickListener {
                    kitchenBase = e
                    renderDrawer()
                }
            })
        }
        baseScroll.addView(baseRow)
        wrap.addView(baseScroll)

        wrap.addView(rowLabel("MIX WITH"))
        val mixScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val mixRow = LinearLayout(this)
        EmojiData.KITCHEN_MIXERS.forEach { e ->
            mixRow.addView(TextView(this).apply {
                text = e
                textSize = 22f
                setPadding(dp(8), dp(4), dp(8), dp(4))
                background = roundedBg(if (e == kitchenMixer) config.accentBg else config.keyBg, 8)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { rightMargin = dp(4) }
                setOnClickListener {
                    kitchenMixer = e
                    renderDrawer()
                }
            })
        }
        mixScroll.addView(mixRow)
        wrap.addView(mixScroll)

        val insertBtn = Button(this).apply {
            text = "Insert Combo"
            isAllCaps = false
            setTextColor(config.accentText)
            background = roundedBg(config.accentBg, 10)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(42)).apply { topMargin = dp(10) }
            setOnClickListener {
                vibrateAndClick()
                currentInputConnection?.commitText(EmojiData.combine(kitchenBase, kitchenMixer) + " ", 1)
            }
        }
        wrap.addView(insertBtn)
        drawerContainer.addView(wrap)
    }

    private fun loadClips(): MutableList<ClipEntry> {
        val raw = getSharedPreferences(ThemeConfig.PREFS_NAME, Context.MODE_PRIVATE)
            .getString(clipPrefsKey, null) ?: return mutableListOf()
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<ClipEntry>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(ClipEntry(o.optString("text", ""), o.optBoolean("pinned", false)))
            }
            list.filter { it.text.isNotBlank() }.toMutableList()
        } catch (_: Exception) {
            mutableListOf()
        }
    }

    private fun saveClips(list: List<ClipEntry>) {
        val sorted = (list.filter { it.pinned } + list.filter { !it.pinned }).take(25)
        val arr = JSONArray()
        sorted.forEach {
            arr.put(JSONObject().apply {
                put("text", it.text)
                put("pinned", it.pinned)
            })
        }
        getSharedPreferences(ThemeConfig.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(clipPrefsKey, arr.toString()).apply()
    }

    private fun captureSystemClipboard() {
        try {
            val cm = getSystemService(CLIPBOARD_SERVICE) as? ClipboardManager ?: return
            val txt = cm.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString()?.trim() ?: return
            if (txt.isEmpty()) return
            val clips = loadClips()
            if (clips.none { it.text == txt }) {
                clips.add(0, ClipEntry(txt, false))
                saveClips(clips)
            }
        } catch (_: Exception) {}
    }

    private fun buildClipboardDrawer() {
        captureSystemClipboard()
        val wrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(6), dp(8), dp(8))
        }
        val addRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val input = EditText(this).apply {
            hint = "Add quick snippet..."
            textSize = 12f
            setTextColor(config.keyText)
            setHintTextColor(config.hintText)
            background = roundedBg(config.keyBg, 8)
            setPadding(dp(10), dp(4), dp(10), dp(4))
            layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f).apply { rightMargin = dp(6) }
        }
        val addBtn = Button(this).apply {
            text = "Save"
            isAllCaps = false
            setTextColor(config.accentText)
            background = roundedBg(config.accentBg, 8)
            layoutParams = LinearLayout.LayoutParams(dp(72), dp(36))
            setOnClickListener {
                val txt = input.text.toString().trim()
                if (txt.isNotEmpty()) {
                    val clips = loadClips()
                    clips.add(0, ClipEntry(txt, false))
                    saveClips(clips)
                    renderDrawer()
                }
            }
        }
        addRow.addView(input)
        addRow.addView(addBtn)
        wrap.addView(addRow)

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f).apply { topMargin = dp(6) }
        }
        val listCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val clips = loadClips()
        if (clips.isEmpty()) {
            listCol.addView(TextView(this).apply {
                text = "Copy any text or add a snippet above to save it here."
                textSize = 12f
                setTextColor(config.hintText)
                setPadding(dp(8), dp(20), dp(8), dp(20))
                gravity = Gravity.CENTER
            })
        } else {
            clips.forEach { clip ->
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = roundedBg(config.keyBg, 8)
                    setPadding(dp(10), dp(8), dp(6), dp(8))
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(5) }
                }
                val textTv = TextView(this).apply {
                    text = (if (clip.pinned) "📌 " else "") + clip.text
                    maxLines = 2
                    textSize = 12.5f
                    setTextColor(config.keyText)
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    setOnClickListener {
                        vibrateAndClick()
                        currentInputConnection?.commitText(clip.text, 1)
                    }
                }
                val pinBtn = TextView(this).apply {
                    text = if (clip.pinned) "★" else "☆"
                    textSize = 16f
                    setTextColor(config.accentBg)
                    setPadding(dp(8), dp(2), dp(8), dp(2))
                    setOnClickListener {
                        val next = loadClips().map { if (it.text == clip.text) it.copy(pinned = !it.pinned) else it }
                        saveClips(next)
                        renderDrawer()
                    }
                }
                val delBtn = TextView(this).apply {
                    text = "✕"
                    textSize = 14f
                    setTextColor(config.hintText)
                    setPadding(dp(8), dp(2), dp(8), dp(2))
                    setOnClickListener {
                        saveClips(loadClips().filterNot { it.text == clip.text })
                        renderDrawer()
                    }
                }
                row.addView(textTv)
                row.addView(pinBtn)
                row.addView(delBtn)
                listCol.addView(row)
            }
        }
        scroll.addView(listCol)
        wrap.addView(scroll)
        drawerContainer.addView(wrap)
    }

    private fun buildEditDrawer() {
        val grid = GridLayout(this).apply {
            columnCount = 4
            setPadding(dp(8), dp(12), dp(8), dp(10))
        }
        val actions = listOf<Pair<String, () -> Unit>>(
            "↖ Start" to { sendDownUpKeyEvents(KeyEvent.KEYCODE_MOVE_HOME) },
            "↑ Up" to { sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_UP) },
            "End ↗" to { sendDownUpKeyEvents(KeyEvent.KEYCODE_MOVE_END) },
            "⌫ Word" to { handleDelete(true) },
            "← Left" to { sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_LEFT) },
            "↓ Down" to { sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_DOWN) },
            "→ Right" to { sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_RIGHT) },
            "Select All" to { currentInputConnection?.performContextMenuAction(android.R.id.selectAll) },
            "Copy" to { currentInputConnection?.performContextMenuAction(android.R.id.copy) },
            "Cut" to { currentInputConnection?.performContextMenuAction(android.R.id.cut) },
            "Paste" to { currentInputConnection?.performContextMenuAction(android.R.id.paste) },
            "Undo" to {
                val ic = currentInputConnection
                val prev = undoStack.removeLastOrNull()
                if (ic != null && prev != null) {
                    val now = ic.getTextBeforeCursor(500, 0)?.toString() ?: ""
                    redoStack.addLast(now)
                    ic.deleteSurroundingText(now.length, 0)
                    ic.commitText(prev, 1)
                }
            }
        )
        actions.forEach { (label, fn) ->
            grid.addView(makeTile(label) { fn() })
        }
        drawerContainer.addView(grid)
    }

    private fun buildAiDrawer() {
        val scroll = ScrollView(this)
        val wrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(6), dp(8), dp(10))
        }
        val input = EditText(this).apply {
            hint = "Optional text (or uses text in your box)..."
            textSize = 12f
            setTextColor(config.keyText)
            setHintTextColor(config.hintText)
            background = roundedBg(config.keyBg, 8)
            setPadding(dp(10), dp(6), dp(10), dp(6))
        }
        wrap.addView(input)

        val resultBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(8), 0, 0)
        }

        fun showResults(items: List<String>, replaceMode: Boolean) {
            resultBox.removeAllViews()
            items.forEach { item ->
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = roundedBg(config.keyBg, 8)
                    setPadding(dp(10), dp(8), dp(8), dp(8))
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(5) }
                }
                val tv = TextView(this).apply {
                    text = item
                    textSize = 12.5f
                    setTextColor(config.keyText)
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                val btn = Button(this).apply {
                    text = if (replaceMode) "Replace" else "Insert"
                    isAllCaps = false
                    textSize = 11f
                    setTextColor(config.accentText)
                    background = roundedBg(config.accentBg, 8)
                    layoutParams = LinearLayout.LayoutParams(dp(74), dp(32))
                    setOnClickListener {
                        vibrateAndClick()
                        val ic = currentInputConnection ?: return@setOnClickListener
                        if (replaceMode && input.text.isNullOrBlank()) {
                            val before = ic.getTextBeforeCursor(200, 0)?.toString() ?: ""
                            if (before.isNotEmpty()) {
                                undoStack.addLast(before)
                                ic.deleteSurroundingText(before.length, 0)
                            }
                        }
                        ic.commitText("$item ", 1)
                    }
                }
                card.addView(tv)
                card.addView(btn)
                resultBox.addView(card)
            }
        }

        val chipGrid = GridLayout(this).apply {
            columnCount = 3
            setPadding(0, dp(6), 0, 0)
        }
        fun currentSource(): String {
            val typed = input.text.toString().trim()
            if (typed.isNotEmpty()) return typed
            return currentInputConnection?.getTextBeforeCursor(200, 0)?.toString()?.trim() ?: ""
        }

        chipGrid.addView(makeToggleChip("💬 Reply", true) {
            showResults(OfflineAiEngine.smartReplies(currentSource(), activeLanguage), false)
        })
        chipGrid.addView(makeToggleChip("✨ Polish", false) {
            showResults(listOf(OfflineAiEngine.polish(currentSource())), true)
        })
        chipGrid.addView(makeToggleChip("✂️ Shorten", false) {
            showResults(listOf(OfflineAiEngine.shorten(currentSource())), true)
        })
        chipGrid.addView(makeToggleChip("😊 Casual", false) {
            showResults(listOf(OfflineAiEngine.casual(currentSource())), true)
        })
        chipGrid.addView(makeToggleChip("👔 Formal", false) {
            showResults(listOf(OfflineAiEngine.formalize(currentSource())), true)
        })
        chipGrid.addView(makeToggleChip("📝 Expand", false) {
            showResults(listOf(OfflineAiEngine.expand(currentSource())), true)
        })

        wrap.addView(chipGrid)
        wrap.addView(resultBox)
        showResults(OfflineAiEngine.smartReplies(currentSource(), activeLanguage), false)
        scroll.addView(wrap)
        drawerContainer.addView(scroll)
    }

    private fun handleCommit(text: String) {
        vibrateAndClick()
        val ic = currentInputConnection ?: return
        if (text == " ") {
            val wordRaw = currentWord.toString()
            val expanded = dictionary.expandShortcut(wordRaw)
            if (expanded != null) {
                ic.deleteSurroundingText(wordRaw.length, 0)
                ic.commitText(UnicodeStyler.transform(expanded, config.outputTextStyle) + " ", 1)
            } else {
                ic.commitText(" ", 1)
            }
            val prev = wordRaw
            currentWord.clear()
            lastCandidates = dictionary.predictNext(prev, activeLanguage)
            renderSuggestions(lastCandidates)
            return
        }
        ic.commitText(text, 1)
        if (text.length == 1 && text[0].isLetterOrDigit()) {
            currentWord.append(text)
        } else {
            currentWord.clear()
        }
        refreshSuggestions()
    }

    private fun handleDelete(deleteWord: Boolean) {
        vibrateAndClick()
        val ic = currentInputConnection ?: return
        if (deleteWord) {
            val before = ic.getTextBeforeCursor(40, 0)?.toString() ?: ""
            val trimmed = before.trimEnd()
            val lastSpace = trimmed.lastIndexOf(' ')
            val count = before.length - (if (lastSpace >= 0) lastSpace + 1 else 0)
            ic.deleteSurroundingText(count.coerceAtLeast(1), 0)
            currentWord.clear()
        } else {
            ic.deleteSurroundingText(1, 0)
            if (currentWord.isNotEmpty()) currentWord.deleteCharAt(currentWord.length - 1)
        }
        refreshSuggestions()
    }

    private fun refreshSuggestions() {
        lastCandidates = dictionary.predict(currentWord.toString(), activeLanguage, 12)
        renderSuggestions(lastCandidates)
    }

    private fun startVoiceTyping() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) return
        speechRecognizer?.destroy()
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onError(error: Int) {}
                override fun onResults(results: Bundle?) {
                    val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    if (!spoken.isNullOrBlank()) {
                        currentInputConnection?.commitText("$spoken ", 1)
                    }
                }
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, dictionary.getSpeechLocale(activeLanguage))
        }
        speechRecognizer?.startListening(intent)
    }

    private fun vibrateAndClick() {
        if (config.soundEnabled) {
            try {
                val am = getSystemService(AUDIO_SERVICE) as? AudioManager
                am?.playSoundEffect(AudioManager.FX_KEY_CLICK, 0.5f)
            } catch (_: Exception) {}
        }
        if (config.hapticDurationMs <= 0L) return
        val v = getSystemService(VIBRATOR_SERVICE) as? Vibrator ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            v.vibrate(VibrationEffect.createOneShot(config.hapticDurationMs, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            v.vibrate(config.hapticDurationMs)
        }
    }

    override fun onDestroy() {
        speechRecognizer?.destroy()
        super.onDestroy()
    }
}
