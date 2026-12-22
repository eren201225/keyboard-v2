package com.typecraft.ime

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs

class KeyboardCanvasView(
    context: Context,
    private var config: ThemeConfig,
    private val dictionary: DictionaryEngine,
    private val onKeyCommit: (String) -> Unit,
    private val onDelete: (Boolean) -> Unit,
    private val onEnter: () -> Unit,
    private val onVoiceClick: () -> Unit,
    private val onEmojiClick: () -> Unit,
    private val onCursorMove: (Int) -> Unit,
    private val onGlideResult: (List<String>) -> Unit,
    private val onLanguageCycle: () -> Unit
) : View(context) {

    private val density = resources.displayMetrics.density
    private fun dp(v: Float): Float = v * density
    private fun sp(v: Float): Float = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, resources.displayMetrics)

    private var shifted = config.autoCapitalize
    private var symbolsMode = false
    private var symbolsPage2 = false
    private var activeLanguage = config.primaryLanguage
    private val keyBoxes = mutableListOf<KeyHitbox>()
    private val activeTrail = mutableListOf<PointF>()
    private var pressedKey: KeyHitbox? = null
    private var touchStartX = 0f
    private var touchStartY = 0f
    private var lastScrubX = 0f
    private var isGliding = false
    private var longPressTriggered = false
    private val handler = Handler(Looper.getMainLooper())
    private val longPressRunnable = Runnable {
        val k = pressedKey
        val h = k?.hint
        if (k != null && !isGliding && !h.isNullOrEmpty()) {
            longPressTriggered = true
            onKeyCommit(h)
            invalidate()
        }
    }

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val keyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.RIGHT }
    private val popupPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val popupTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val trailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val trailGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val qwertyHints = listOf("1","2","3","4","5","6","7","8","9","0")

    private val rowsAlpha = listOf(
        listOf("q","w","e","r","t","y","u","i","o","p"),
        listOf("a","s","d","f","g","h","j","k","l"),
        listOf("SHIFT","z","x","c","v","b","n","m","DEL")
    )

    private val rowsSymbols1 = listOf(
        listOf("1","2","3","4","5","6","7","8","9","0"),
        listOf("@","#","₹","_","&","-","+","(",")","/"),
        listOf("MORE_SYM","*","\"","'",":",";","!","?","DEL")
    )

    private val rowsSymbols2 = listOf(
        listOf("~","`","|","•","√","π","÷","×","¶","Δ"),
        listOf("£","€","¥","¢","^","°","=","{","}","\\"),
        listOf("SYM1","%","©","®","™","✓","[","]","DEL")
    )

    init {
        syncPaints()
    }

    private fun syncPaints() {
        bgPaint.color = config.canvasBg
        shadowPaint.color = Color.argb(55, 0, 0, 0)
        borderPaint.color = config.borderColor
        borderPaint.strokeWidth = dp(if (config.keyShape == "outlined") config.keyBorderWidthDp.coerceAtLeast(1.4f) else config.keyBorderWidthDp)
        textPaint.color = config.keyText
        textPaint.textSize = sp(config.keyLabelSp)
        textPaint.typeface = resolveTypeface()
        hintPaint.color = config.hintText
        hintPaint.textSize = sp(9.5f)
        hintPaint.typeface = Typeface.SANS_SERIF
        popupPaint.color = config.keyPressedBg
        popupTextPaint.color = config.keyText
        popupTextPaint.textSize = sp(config.keyLabelSp + 6f)
        popupTextPaint.typeface = resolveTypeface()
        trailPaint.color = config.trailColor
        trailPaint.strokeWidth = dp(config.trailWidthDp)
        trailGlowPaint.color = config.trailColor
        trailGlowPaint.alpha = 70
        trailGlowPaint.strokeWidth = dp(config.trailWidthDp * 2.1f)
    }

    private fun resolveTypeface(): Typeface {
        return when (config.keycapFont) {
            "jetbrains-mono" -> Typeface.MONOSPACE
            "fraunces", "lora", "playfair" -> Typeface.SERIF
            "bricolage", "outfit" -> Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            else -> Typeface.SANS_SERIF
        }
    }

    fun updateConfig(newConfig: ThemeConfig) {
        config = newConfig
        activeLanguage = config.primaryLanguage
        syncPaints()
        requestLayout()
        invalidate()
    }

    fun setLanguage(code: String) {
        activeLanguage = code
        invalidate()
    }

    fun setShifted(value: Boolean) {
        shifted = value
        invalidate()
    }

    private fun buildBottomRow(): List<String> {
        val row = mutableListOf(if (symbolsMode) "ABC" else "SYM")
        if (config.showEmojiKey) row.add("EMOJI")
        if (config.showCommaKey) row.add(",")
        if (config.showGlobeKey) row.add("LANG")
        row.add("SPACE")
        if (config.showPeriodKey) row.add(".")
        row.add("MIC")
        row.add("ENTER")
        return row
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val hasNumRow = config.showNumberRow && !symbolsMode
        val numH = if (hasNumRow) {
            dp(config.keyHeightDp) * (if (config.numberRowCompact) 0.78f else 1f) + dp(config.verticalGapDp)
        } else 0f
        val bodyH = 4 * dp(config.keyHeightDp) + 5 * dp(config.verticalGapDp) + dp(config.bottomPaddingDp)
        setMeasuredDimension(w, (numH + bodyH).toInt())
    }

    private fun layoutKeys(totalWidth: Int) {
        keyBoxes.clear()
        val gapX = dp(config.horizontalGapDp)
        val gapY = dp(config.verticalGapDp)
        val keyH = dp(config.keyHeightDp)

        val areaWidth = when (config.handedMode) {
            "left", "right" -> totalWidth * 0.80f
            else -> totalWidth.toFloat()
        }
        val offsetX = if (config.handedMode == "right") totalWidth - areaWidth else 0f
        val splitGap = if (config.handedMode == "split") dp(28f) else 0f

        var y = gapY

        if (config.showNumberRow && !symbolsMode) {
            val nh = keyH * (if (config.numberRowCompact) 0.78f else 1f)
            val nums = qwertyHints
            val usableW = areaWidth - gapX * (nums.size + 1) - splitGap
            val kw = usableW / nums.size
            var x = offsetX + gapX
            nums.forEachIndexed { i, n ->
                if (i == 5 && splitGap > 0f) x += splitGap
                keyBoxes.add(KeyHitbox(n, RectF(x, y, x + kw, y + nh)))
                x += kw + gapX
            }
            y += nh + gapY
        }

        val bodyRows = when {
            symbolsMode && symbolsPage2 -> rowsSymbols2
            symbolsMode -> rowsSymbols1
            else -> rowsAlpha
        }

        bodyRows.forEachIndexed { rowIdx, row ->
            val weights = row.map { label ->
                when (label) {
                    "SHIFT", "DEL", "MORE_SYM", "SYM1" -> 1.45f
                    else -> 1f
                }
            }
            val totalWeight = weights.sum()
            val rowPad = if (!symbolsMode && rowIdx == 1) dp(14f) else 0f
            val usableW = areaWidth - rowPad * 2 - gapX * (row.size + 1) - splitGap
            var x = offsetX + rowPad + gapX
            val splitAt = row.size / 2
            row.forEachIndexed { i, label ->
                if (i == splitAt && splitGap > 0f) x += splitGap
                val kw = usableW * (weights[i] / totalWeight)
                val hint = if (!symbolsMode && rowIdx == 0 && config.showSymbolHints) qwertyHints[i] else null
                keyBoxes.add(KeyHitbox(label, RectF(x, y, x + kw, y + keyH), hint))
                x += kw + gapX
            }
            y += keyH + gapY
        }

        val bottomRow = buildBottomRow()
        val bWeights = bottomRow.map { label ->
            when (label) {
                "SPACE" -> 3.6f
                "SYM", "ABC", "ENTER" -> 1.35f
                ",", "." -> 0.85f
                else -> 0.95f
            }
        }
        val bTotal = bWeights.sum()
        val bUsable = areaWidth - gapX * (bottomRow.size + 1) - (if (splitGap > 0f) splitGap * 0.6f else 0f)
        var bx = offsetX + gapX
        bottomRow.forEachIndexed { i, label ->
            val kw = bUsable * (bWeights[i] / bTotal)
            keyBoxes.add(KeyHitbox(label, RectF(bx, y, bx + kw, y + keyH)))
            bx += kw + gapX
            if (label == "SPACE" && splitGap > 0f) bx += splitGap * 0.6f
        }
    }

    private fun resolveRadius(rect: RectF): Float {
        return when (config.keyShape) {
            "pill" -> rect.height() / 2f
            "square" -> dp(2f)
            else -> dp(config.keyRadiusDp)
        }
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)
        layoutKeys(width)

        for (kb in keyBoxes) {
            val r = resolveRadius(kb.rect)
            val isAccent = kb.label == "ENTER"
            val isShiftActive = kb.label == "SHIFT" && shifted
            val isMod = kb.label in listOf("SHIFT", "DEL", "SYM", "ABC", "LANG", "MIC", "EMOJI", "MORE_SYM", "SYM1")

            if (config.keyShadow && config.keyShape != "flat" && config.keyShape != "outlined") {
                val lift = if (config.keyShape == "raised") dp(3.5f) else dp(2f)
                canvas.drawRoundRect(
                    RectF(kb.rect.left, kb.rect.top + lift, kb.rect.right, kb.rect.bottom + lift),
                    r, r, shadowPaint
                )
            }

            if (config.keyShape == "outlined" && !isAccent && kb != pressedKey) {
                keyPaint.color = Color.TRANSPARENT
            } else {
                keyPaint.color = when {
                    kb == pressedKey -> config.keyPressedBg
                    isAccent || isShiftActive -> config.accentBg
                    isMod -> config.modifierBg
                    else -> config.keyBg
                }
                keyPaint.alpha = (255 * (config.keyOpacityPercent / 100f)).toInt()
            }

            canvas.drawRoundRect(kb.rect, r, r, keyPaint)
            if ((config.keyBorderWidthDp > 0f || config.keyShape == "outlined") && !isAccent) {
                canvas.drawRoundRect(kb.rect, r, r, borderPaint)
            }

            textPaint.color = if (isAccent || isShiftActive) config.accentText else config.keyText
            textPaint.textSize = when (kb.label) {
                "SYM", "ABC", "MORE_SYM", "SYM1" -> sp((config.keyLabelSp - 3f).coerceAtLeast(11f))
                "SPACE" -> sp(12f)
                else -> sp(config.keyLabelSp)
            }

            val display = when (kb.label) {
                "SPACE" -> when (config.spacebarLabelMode) {
                    "brand" -> "My Keyboard"
                    "hidden" -> ""
                    else -> dictionary.getLanguageName(activeLanguage)
                }
                "SHIFT" -> if (shifted) "⬆" else "⇧"
                "DEL" -> "⌫"
                "ENTER" -> "↵"
                "MIC" -> "🎙"
                "LANG" -> "🌐"
                "EMOJI" -> "😊"
                "SYM" -> "?123"
                "ABC" -> "ABC"
                "MORE_SYM" -> "=<"
                "SYM1" -> "?123"
                else -> if (kb.label.length == 1 && (shifted || config.uppercaseKeys)) kb.label.uppercase() else kb.label
            }

            if (display.isNotEmpty()) {
                val textY = kb.cy - (textPaint.descent() + textPaint.ascent()) / 2f
                canvas.drawText(display, kb.cx, textY, textPaint)
            }

            if (!kb.hint.isNullOrEmpty()) {
                canvas.drawText(kb.hint, kb.rect.right - dp(4f), kb.rect.top + dp(11f), hintPaint)
            }
        }

        // Smooth glide trail
        if (config.showGlideTrail && activeTrail.size > 1) {
            val p = Path()
            p.moveTo(activeTrail[0].x, activeTrail[0].y)
            for (i in 1 until activeTrail.size) {
                val prev = activeTrail[i - 1]
                val curr = activeTrail[i]
                p.quadTo(prev.x, prev.y, (prev.x + curr.x) / 2f, (prev.y + curr.y) / 2f)
            }
            if (config.trailStyle == "glow") {
                canvas.drawPath(p, trailGlowPaint)
            }
            canvas.drawPath(p, trailPaint)
        }

        // Floating key-press preview popup
        val pk = pressedKey
        if (config.showKeyPopup && pk != null && !isGliding && pk.label.length == 1) {
            val pw = (pk.rect.width() * 1.15f).coerceAtLeast(dp(38f))
            val ph = dp(48f)
            val left = (pk.cx - pw / 2f).coerceIn(dp(2f), (width - pw - dp(2f)).coerceAtLeast(dp(2f)))
            val top = (pk.rect.top - ph - dp(6f)).coerceAtLeast(dp(2f))
            val popRect = RectF(left, top, left + pw, top + ph)
            canvas.drawRoundRect(popRect, dp(10f), dp(10f), popupPaint)
            canvas.drawRoundRect(popRect, dp(10f), dp(10f), borderPaint)
            val popText = if (longPressTriggered && !pk.hint.isNullOrEmpty()) pk.hint
            else if (shifted || config.uppercaseKeys) pk.label.uppercase() else pk.label
            val py = popRect.centerY() - (popupTextPaint.descent() + popupTextPaint.ascent()) / 2f
            canvas.drawText(popText, popRect.centerX(), py, popupTextPaint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x
        val y = event.y
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                touchStartX = x
                touchStartY = y
                lastScrubX = x
                isGliding = false
                longPressTriggered = false
                activeTrail.clear()
                activeTrail.add(PointF(x, y))
                pressedKey = keyBoxes.firstOrNull { it.rect.contains(x, y) }
                if (!pressedKey?.hint.isNullOrEmpty()) {
                    handler.postDelayed(longPressRunnable, config.longPressMs)
                }
                invalidate()
            }
            MotionEvent.ACTION_MOVE -> {
                if (abs(x - touchStartX) > dp(14f) || abs(y - touchStartY) > dp(14f)) {
                    handler.removeCallbacks(longPressRunnable)
                }
                if (pressedKey?.label == "SPACE" && config.spacebarGestureMode == "cursor" && config.swipeSpacebarCursor) {
                    val delta = x - lastScrubX
                    if (abs(delta) > dp(16f)) {
                        onCursorMove(if (delta > 0) 1 else -1)
                        lastScrubX = x
                    }
                    return true
                }
                if (config.glideEnabled && pressedKey != null && pressedKey!!.label.length == 1 && !symbolsMode) {
                    activeTrail.add(PointF(x, y))
                    if (abs(x - touchStartX) > dp(22f) || abs(y - touchStartY) > dp(22f)) {
                        isGliding = true
                    }
                    invalidate()
                }
            }
            MotionEvent.ACTION_UP -> {
                handler.removeCallbacks(longPressRunnable)
                val startKey = pressedKey
                if (longPressTriggered) {
                    // Already inserted corner number hint on long press
                } else if (startKey?.label == "DEL" && config.swipeBackspaceDeleteWord && (touchStartX - x) > dp(40f)) {
                    onDelete(true)
                } else if (startKey?.label == "SPACE" && config.spacebarGestureMode == "language" && abs(x - touchStartX) > dp(32f)) {
                    onLanguageCycle()
                } else if (isGliding && activeTrail.size >= 3 && !symbolsMode) {
                    val matches = GlideDecoder.decode(activeTrail, keyBoxes, dictionary.getAllWords(activeLanguage))
                    if (matches.isNotEmpty()) {
                        onGlideResult(matches)
                    }
                } else if (startKey != null) {
                    when (startKey.label) {
                        "SHIFT" -> shifted = !shifted
                        "DEL" -> onDelete(false)
                        "ENTER" -> onEnter()
                        "SPACE" -> onKeyCommit(" ")
                        "MIC" -> onVoiceClick()
                        "EMOJI" -> onEmojiClick()
                        "LANG" -> onLanguageCycle()
                        "SYM" -> { symbolsMode = true; symbolsPage2 = false }
                        "ABC" -> { symbolsMode = false; symbolsPage2 = false }
                        "MORE_SYM" -> symbolsPage2 = true
                        "SYM1" -> symbolsPage2 = false
                        else -> {
                            val ch = if (startKey.label.length == 1 && shifted) startKey.label.uppercase() else startKey.label
                            onKeyCommit(UnicodeStyler.transform(ch, config.outputTextStyle))
                            if (shifted && !config.uppercaseKeys && startKey.label.length == 1 && startKey.label[0].isLetter()) {
                                shifted = false
                            }
                        }
                    }
                }
                pressedKey = null
                isGliding = false
                longPressTriggered = false
                activeTrail.clear()
                invalidate()
            }
            MotionEvent.ACTION_CANCEL -> {
                handler.removeCallbacks(longPressRunnable)
                pressedKey = null
                isGliding = false
                activeTrail.clear()
                invalidate()
            }
        }
        return true
    }
}
