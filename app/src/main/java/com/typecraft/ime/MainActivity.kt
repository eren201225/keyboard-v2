package com.typecraft.ime

import android.Manifest
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.GridLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat

class MainActivity : AppCompatActivity() {
    private lateinit var config: ThemeConfig
    private lateinit var dictionary: DictionaryEngine
    private lateinit var container: LinearLayout
    private var lastTestText: String = ""

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun cardBg(color: Int, radiusDp: Int = 14, strokeColor: Int = Color.TRANSPARENT): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radiusDp).toFloat()
            if (strokeColor != Color.TRANSPARENT) setStroke(dp(1), strokeColor)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        config = ThemeConfig.load(this)
        dictionary = DictionaryEngine(this)

        val scroll = ScrollView(this)
        container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(18), dp(16), dp(32))
        }
        scroll.addView(container)
        setContentView(scroll)
        rebuildUi()
    }

    private fun save(newCfg: ThemeConfig, refreshUi: Boolean = false) {
        config = newCfg
        ThemeConfig.save(this, newCfg)
        if (refreshUi) rebuildUi()
    }

    private fun sectionCard(title: String, subtitle: String? = null): LinearLayout {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBg(config.toolbarBg, 14, config.borderColor)
            setPadding(dp(14), dp(14), dp(14), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }
        card.addView(TextView(this).apply {
            text = title
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setTextColor(config.keyText)
        })
        if (!subtitle.isNullOrBlank()) {
            card.addView(TextView(this).apply {
                text = subtitle
                textSize = 11.5f
                setTextColor(config.hintText)
                setPadding(0, dp(2), 0, dp(8))
            })
        }
        return card
    }

    private fun addChipRow(parent: LinearLayout, options: List<Pair<String, String>>, selected: String, onPick: (String) -> Unit) {
        val scroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(6) }
        }
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        options.forEach { (id, label) ->
            val active = id == selected
            row.addView(TextView(this).apply {
                text = label
                textSize = 12f
                gravity = Gravity.CENTER
                setTextColor(if (active) config.accentText else config.keyText)
                background = cardBg(if (active) config.accentBg else config.keyBg, 10, config.borderColor)
                setPadding(dp(14), dp(9), dp(14), dp(9))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { rightMargin = dp(6) }
                setOnClickListener { onPick(id) }
            })
        }
        scroll.addView(row)
        parent.addView(scroll)
    }

    private fun addSwitch(parent: LinearLayout, label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
        val sw = Switch(this).apply {
            text = label
            textSize = 13f
            isChecked = checked
            setTextColor(config.keyText)
            setPadding(0, dp(6), 0, dp(6))
            setOnCheckedChangeListener { _, v -> onChange(v) }
        }
        parent.addView(sw)
    }

    private fun addSlider(
        parent: LinearLayout,
        label: String,
        min: Int,
        max: Int,
        value: Int,
        unit: String,
        onChange: (Int) -> Unit
    ) {
        val tv = TextView(this).apply {
            text = "$label: $value$unit"
            textSize = 12.5f
            setTextColor(config.keyText)
            setPadding(0, dp(6), 0, dp(2))
        }
        val sb = SeekBar(this).apply {
            this.max = (max - min).coerceAtLeast(1)
            progress = (value - min).coerceIn(0, this.max)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, p: Int, fromUser: Boolean) {
                    val v = min + p
                    tv.text = "$label: $v$unit"
                    if (fromUser) onChange(v)
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }
        parent.addView(tv)
        parent.addView(sb)
    }

    private fun rebuildUi() {
        (container.parent as? ScrollView)?.setBackgroundColor(config.canvasBg)
        container.removeAllViews()

        // 1. Header
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(4), dp(4), dp(4), dp(14))
        }
        header.addView(TextView(this).apply {
            text = "My Keyboard"
            textSize = 26f
            setTypeface(null, Typeface.BOLD)
            setTextColor(config.keyText)
        })
        header.addView(TextView(this).apply {
            text = "Theme: ${config.themeId} · Numbers: ${config.topNumberMode.uppercase()} · Lang: ${config.primaryLanguage.uppercase()}"
            textSize = 12f
            setTextColor(config.hintText)
        })
        container.addView(header)

        // 2. Quick Setup & Live Test Box
        val setup = sectionCard("1. Setup & Live Test", "Har badlav turant save hota hai — niche box mein type karke check karein.")
        val btnRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        btnRow.addView(Button(this).apply {
            text = "Enable"
            isAllCaps = false
            setTextColor(config.accentText)
            background = cardBg(config.accentBg, 10)
            layoutParams = LinearLayout.LayoutParams(0, dp(42), 1f).apply { rightMargin = dp(6) }
            setOnClickListener { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) }
        })
        btnRow.addView(Button(this).apply {
            text = "Select"
            isAllCaps = false
            setTextColor(config.keyText)
            background = cardBg(config.keyBg, 10, config.borderColor)
            layoutParams = LinearLayout.LayoutParams(0, dp(42), 1f).apply { rightMargin = dp(6) }
            setOnClickListener {
                (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
            }
        })
        btnRow.addView(Button(this).apply {
            text = "Mic"
            isAllCaps = false
            setTextColor(config.keyText)
            background = cardBg(config.keyBg, 10, config.borderColor)
            layoutParams = LinearLayout.LayoutParams(0, dp(42), 1f)
            setOnClickListener {
                ActivityCompat.requestPermissions(this@MainActivity, arrayOf(Manifest.permission.RECORD_AUDIO), 101)
            }
        })
        setup.addView(btnRow)

        val testInput = EditText(this).apply {
            hint = "Yahan tap karke My Keyboard test karein..."
            setText(lastTestText)
            textSize = 14f
            gravity = Gravity.TOP or Gravity.START
            setTextColor(config.keyText)
            setHintTextColor(config.hintText)
            background = cardBg(config.keyBg, 10, config.borderColor)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(88)).apply { topMargin = dp(10) }
        }
        setup.addView(testInput)
        container.addView(setup)

        // 3. Theme Presets & Accent Colors
        val themeCard = sectionCard("2. Theme & Accent Colors", "8 ready themes — tap karke instant look badlein.")
        val presetGrid = GridLayout(this).apply { columnCount = 2 }
        ThemeConfig.PRESETS.forEach { p ->
            val active = config.themeId == p.id
            val tile = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = cardBg(p.canvasBg, 10, if (active) config.accentBg else p.borderColor)
                setPadding(dp(10), dp(10), dp(10), dp(10))
                layoutParams = GridLayout.LayoutParams().apply {
                    width = 0
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    setMargins(dp(3), dp(3), dp(3), dp(3))
                }
                setOnClickListener {
                    lastTestText = testInput.text.toString()
                    save(config.applyPreset(p), refreshUi = true)
                }
            }
            tile.addView(TextView(this).apply {
                text = "MK"
                textSize = 10f
                gravity = Gravity.CENTER
                setTextColor(p.accentText)
                background = cardBg(p.accentBg, 6)
                layoutParams = LinearLayout.LayoutParams(dp(26), dp(26)).apply { rightMargin = dp(8) }
            })
            tile.addView(TextView(this).apply {
                text = p.name + (if (active) " ✓" else "")
                textSize = 12.5f
                setTextColor(p.keyText)
            })
            presetGrid.addView(tile)
        }
        themeCard.addView(presetGrid)

        themeCard.addView(TextView(this).apply {
            text = "Accent Color"
            textSize = 12f
            setTextColor(config.hintText)
            setPadding(0, dp(10), 0, dp(4))
        })
        val accentRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        ThemeConfig.ACCENT_SWATCHES.forEach { hex ->
            val cInt = Color.parseColor(hex)
            accentRow.addView(TextView(this).apply {
                text = if (ThemeConfig.colorToHex(config.accentBg).equals(hex, true)) "✓" else ""
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                background = cardBg(cInt, 20, config.borderColor)
                layoutParams = LinearLayout.LayoutParams(dp(32), dp(32)).apply { rightMargin = dp(6) }
                setOnClickListener {
                    lastTestText = testInput.text.toString()
                    save(config.copy(accentBg = cInt, trailColor = cInt), refreshUi = true)
                }
            })
        }
        themeCard.addView(accentRow)
        container.addView(themeCard)

        // 4. Top Number Keys & Layout Mode
        val layoutCard = sectionCard("3. Top Number Keys & Layout", "Row, Corner Hints (long-press Q-P), ya Hidden chunein.")
        layoutCard.addView(TextView(this).apply {
            text = "Top Number Keys"
            textSize = 12f
            setTextColor(config.hintText)
        })
        addChipRow(
            layoutCard,
            listOf("row" to "Dedicated Row", "hints" to "Corner Hints", "off" to "Hidden"),
            config.topNumberMode
        ) {
            lastTestText = testInput.text.toString()
            save(config.copy(topNumberMode = it), refreshUi = true)
        }
        if (config.topNumberMode == "row") {
            addSwitch(layoutCard, "Compact Number Row", config.numberRowCompact) {
                save(config.copy(numberRowCompact = it))
            }
        }

        layoutCard.addView(TextView(this).apply {
            text = "Handed Layout"
            textSize = 12f
            setTextColor(config.hintText)
            setPadding(0, dp(10), 0, 0)
        })
        addChipRow(
            layoutCard,
            listOf("full" to "Full", "left" to "Left Hand", "right" to "Right Hand", "split" to "Split"),
            config.handedMode
        ) {
            lastTestText = testInput.text.toString()
            save(config.copy(handedMode = it), refreshUi = true)
        }

        layoutCard.addView(TextView(this).apply {
            text = "Key Shape"
            textSize = 12f
            setTextColor(config.hintText)
            setPadding(0, dp(10), 0, 0)
        })
        addChipRow(
            layoutCard,
            listOf("rounded" to "Rounded", "pill" to "Pill", "square" to "Square", "outlined" to "Outlined", "flat" to "Flat", "raised" to "Raised"),
            config.keyShape
        ) {
            lastTestText = testInput.text.toString()
            save(config.copy(keyShape = it), refreshUi = true)
        }

        addSlider(layoutCard, "Key Height", 38, 64, config.keyHeightDp.toInt(), "dp") {
            save(config.copy(keyHeightDp = it.toFloat()))
        }
        addSlider(layoutCard, "Corner Radius", 0, 22, config.keyRadiusDp.toInt(), "dp") {
            save(config.copy(keyRadiusDp = it.toFloat()))
        }
        addSlider(layoutCard, "Horizontal Gap", 1, 10, config.horizontalGapDp.toInt(), "dp") {
            save(config.copy(horizontalGapDp = it.toFloat()))
        }
        addSlider(layoutCard, "Vertical Gap", 2, 12, config.verticalGapDp.toInt(), "dp") {
            save(config.copy(verticalGapDp = it.toFloat()))
        }
        addSlider(layoutCard, "Key Opacity", 45, 100, config.keyOpacityPercent, "%") {
            save(config.copy(keyOpacityPercent = it))
        }
        addSwitch(layoutCard, "Key Shadows", config.keyShadow) { save(config.copy(keyShadow = it)) }
        container.addView(layoutCard)

        // 5. Typography & Unicode Output Fonts
        val fontCard = sectionCard("4. Fonts & Stylish Output", "Keycap font aur message mein jane wala stylish Unicode text chunein.")
        addChipRow(
            fontCard,
            listOf("dm-sans" to "Sans", "bricolage" to "Bold Sans", "fraunces" to "Serif", "jetbrains-mono" to "Mono"),
            config.keycapFont
        ) {
            lastTestText = testInput.text.toString()
            save(config.copy(keycapFont = it), refreshUi = true)
        }
        addSlider(fontCard, "Key Label Size", 12, 22, config.keyLabelSp.toInt(), "sp") {
            save(config.copy(keyLabelSp = it.toFloat()))
        }
        addSwitch(fontCard, "Always Uppercase Keys", config.uppercaseKeys) { save(config.copy(uppercaseKeys = it)) }

        fontCard.addView(TextView(this).apply {
            text = "Output Text Style (typing font)"
            textSize = 12f
            setTextColor(config.hintText)
            setPadding(0, dp(8), 0, 0)
        })
        addChipRow(
            fontCard,
            UnicodeStyler.STYLES.map { it.id to "${it.name} (${it.preview})" },
            config.outputTextStyle
        ) {
            lastTestText = testInput.text.toString()
            save(config.copy(outputTextStyle = it), refreshUi = true)
        }
        container.addView(fontCard)

        // 6. Bottom Row & Spacebar
        val bottomCard = sectionCard("5. Bottom Row & Spacebar")
        addSwitch(bottomCard, "Show Comma Key (,)", config.showCommaKey) { save(config.copy(showCommaKey = it)) }
        addSwitch(bottomCard, "Show Period Key (.)", config.showPeriodKey) { save(config.copy(showPeriodKey = it)) }
        addSwitch(bottomCard, "Show Globe Language Key", config.showGlobeKey) { save(config.copy(showGlobeKey = it)) }
        addSwitch(bottomCard, "Show Dedicated Emoji Key", config.showEmojiKey) { save(config.copy(showEmojiKey = it)) }
        bottomCard.addView(TextView(this).apply { text = "Spacebar Label"; textSize = 12f; setTextColor(config.hintText); setPadding(0, dp(6), 0, 0) })
        addChipRow(bottomCard, listOf("language" to "Language", "brand" to "My Keyboard", "hidden" to "Blank"), config.spacebarLabelMode) {
            lastTestText = testInput.text.toString()
            save(config.copy(spacebarLabelMode = it), refreshUi = true)
        }
        bottomCard.addView(TextView(this).apply { text = "Spacebar Swipe Gesture"; textSize = 12f; setTextColor(config.hintText); setPadding(0, dp(6), 0, 0) })
        addChipRow(bottomCard, listOf("cursor" to "Cursor Scrub", "language" to "Switch Lang", "off" to "Off"), config.spacebarGestureMode) {
            lastTestText = testInput.text.toString()
            save(config.copy(spacebarGestureMode = it), refreshUi = true)
        }
        container.addView(bottomCard)

        // 7. Smart Typing, Gestures, Sound & Haptics
        val smartCard = sectionCard("6. Smart Typing, Glide & Feedback")
        addSwitch(smartCard, "Top Bar & Word Suggestions", config.showPredictions) { save(config.copy(showPredictions = it)) }
        addSwitch(smartCard, "Auto-Correct", config.autoCorrect) { save(config.copy(autoCorrect = it)) }
        addSwitch(smartCard, "Glide / Swipe Typing", config.glideEnabled) { save(config.copy(glideEnabled = it)) }
        addSwitch(smartCard, "Show Glide Trail", config.showGlideTrail) { save(config.copy(showGlideTrail = it)) }
        addSwitch(smartCard, "Auto-Space After Glide", config.autoSpaceAfterGlide) { save(config.copy(autoSpaceAfterGlide = it)) }
        addSwitch(smartCard, "Auto-Capitalize", config.autoCapitalize) { save(config.copy(autoCapitalize = it)) }
        addSwitch(smartCard, "Swipe Backspace Delete Word", config.swipeBackspaceDeleteWord) { save(config.copy(swipeBackspaceDeleteWord = it)) }
        addSwitch(smartCard, "Key Press Popup Bubble", config.showKeyPopup) { save(config.copy(showKeyPopup = it)) }
        addSwitch(smartCard, "Key Click Sound", config.soundEnabled) { save(config.copy(soundEnabled = it)) }
        addSlider(smartCard, "Haptic Vibration", 0, 50, config.hapticDurationMs.toInt(), "ms") {
            save(config.copy(hapticDurationMs = it.toLong()))
        }
        addSlider(smartCard, "Long-Press Delay", 180, 650, config.longPressMs.toInt(), "ms") {
            save(config.copy(longPressMs = it.toLong()))
        }
        addSlider(smartCard, "Glide Trail Width", 2, 10, config.trailWidthDp.toInt(), "dp") {
            save(config.copy(trailWidthDp = it.toFloat()))
        }
        container.addView(smartCard)

        // 8. Languages & Custom Shortcuts
        val langCard = sectionCard("7. Languages & Custom Dictionary", "Primary bhasha aur custom text shortcuts (jaise 'brb' → 'Be right back').")
        addChipRow(
            langCard,
            ThemeConfig.ALL_LANGUAGES,
            config.primaryLanguage
        ) { code ->
            val enabled = config.enabledLanguages.toMutableList()
            if (!enabled.contains(code)) enabled.add(code)
            lastTestText = testInput.text.toString()
            save(config.copy(primaryLanguage = code, enabledLanguages = enabled), refreshUi = true)
        }

        val addRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(10), 0, dp(6))
        }
        val scInput = EditText(this).apply {
            hint = "Short (brb)"
            textSize = 12f
            setTextColor(config.keyText)
            setHintTextColor(config.hintText)
            background = cardBg(config.keyBg, 8, config.borderColor)
            setPadding(dp(8), dp(6), dp(8), dp(6))
            layoutParams = LinearLayout.LayoutParams(dp(92), dp(38)).apply { rightMargin = dp(6) }
        }
        val wInput = EditText(this).apply {
            hint = "Full word / phrase"
            textSize = 12f
            setTextColor(config.keyText)
            setHintTextColor(config.hintText)
            background = cardBg(config.keyBg, 8, config.borderColor)
            setPadding(dp(8), dp(6), dp(8), dp(6))
            layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f).apply { rightMargin = dp(6) }
        }
        val addWordBtn = Button(this).apply {
            text = "Add"
            isAllCaps = false
            setTextColor(config.accentText)
            background = cardBg(config.accentBg, 8)
            layoutParams = LinearLayout.LayoutParams(dp(60), dp(38))
            setOnClickListener {
                val word = wInput.text.toString().trim()
                if (word.isNotEmpty()) {
                    dictionary.addCustomWord(this@MainActivity, word, config.primaryLanguage, scInput.text.toString())
                    lastTestText = testInput.text.toString()
                    rebuildUi()
                }
            }
        }
        addRow.addView(scInput)
        addRow.addView(wInput)
        addRow.addView(addWordBtn)
        langCard.addView(addRow)

        val words = dictionary.getCustomWords(this)
        words.forEach { cw ->
            val r = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(4), dp(4), dp(4), dp(4))
            }
            r.addView(TextView(this).apply {
                text = (if (cw.shortcut.isNotBlank()) "[${cw.shortcut}] → " else "") + cw.word
                textSize = 12.5f
                setTextColor(config.keyText)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            r.addView(TextView(this).apply {
                text = "Delete"
                textSize = 11.5f
                setTextColor(config.hintText)
                setPadding(dp(8), dp(4), dp(8), dp(4))
                setOnClickListener {
                    dictionary.removeCustomWord(this@MainActivity, cw.word)
                    lastTestText = testInput.text.toString()
                    rebuildUi()
                }
            })
            langCard.addView(r)
        }
        container.addView(langCard)

        // 9. Reset Button
        container.addView(Button(this).apply {
            text = "Reset to Default Settings"
            isAllCaps = false
            setTextColor(config.keyText)
            background = cardBg(config.keyBg, 12, config.borderColor)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46))
            setOnClickListener {
                lastTestText = testInput.text.toString()
                config = ThemeConfig.resetToAssetDefaults(this@MainActivity)
                Toast.makeText(this@MainActivity, "Defaults restored!", Toast.LENGTH_SHORT).show()
                rebuildUi()
            }
        })
    }
}
