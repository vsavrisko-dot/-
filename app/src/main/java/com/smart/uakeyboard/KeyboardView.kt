package com.smart.uakeyboard

import android.content.Context
import android.graphics.*
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View

class KeyboardView(
    context: Context,
    private val prefs: PrefsManager,
    private val onKeyTap: (String) -> Unit,
    private val onDeleteChar: () -> Unit,
    private val onDeleteWord: () -> Unit,
    private val onDeleteAll: () -> Unit,
    private val onMicToggle: (Boolean) -> Unit
) : View(context) {

    var mode: KeyboardMode = KeyboardMode.UA
        set(value) {
            field = value
            buildKeyRects()
            invalidate()
        }

    var isShifted: Boolean = false
        set(value) {
            field = value
            invalidate()
        }

    var isRecording: Boolean = false
        set(value) {
            field = value
            invalidate()
        }

    private data class KeyBox(val code: String, val rect: RectF, val isSpecial: Boolean, val isAccent: Boolean = false)
    private val keys = mutableListOf<KeyBox>()
    private var pressedKey: KeyBox? = null

    private val bgPaint = Paint().apply { color = Color.parseColor("#131314") }
    private val keyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#282A2C") }
    private val specialKeyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1E1F20") }
    private val accentKeyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#4285F4") }
    private val pressedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#444746") }
    private val micActivePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#D93025") }
    private val popupPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#37393B") }
    private val popupBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#5F6368")
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
    }

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E3E3E3")
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
    }

    private val handler = Handler(Looper.getMainLooper())
    private var lastDelTapTime = 0L
    private var isDelHeld = false
    private var isDoubleTapHold = false

    private val deleteRunnable = object : Runnable {
        override fun run() {
            if (!isDelHeld) return
            if (isDoubleTapHold) {
                onDeleteAll()
            } else {
                onDeleteWord()
                handler.postDelayed(this, 130L)
            }
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        buildKeyRects()
    }

    fun buildKeyRects() {
        keys.clear()
        if (width == 0 || height == 0) return

        val baseRows = when (mode) {
            KeyboardMode.UA -> Layouts.uaRows
            KeyboardMode.EN -> Layouts.enRows
            KeyboardMode.SYMBOLS -> Layouts.symbolRows
            KeyboardMode.EMOJI -> Layouts.emojiRows
        }

        val allRows = if (prefs.showNumberRow && (mode == KeyboardMode.UA || mode == KeyboardMode.EN)) {
            listOf(Layouts.numberRow) + baseRows
        } else {
            baseRows
        }

        val padX = width * 0.007f
        val padY = height * 0.014f
        val rowHeight = (height - padY * (allRows.size + 1)) / allRows.size

        allRows.forEachIndexed { rIdx, row ->
            val top = padY + rIdx * (rowHeight + padY)
            val bottom = top + rowHeight

            val weights = row.map { code ->
                when (code) {
                    "SPACE" -> 4.3f
                    "SHIFT", "DEL", "?123", "АБВ", "ENTER" -> 1.45f
                    "LANG", "MIC" -> 1.15f
                    else -> 1.0f
                }
            }
            val totalWeight = weights.sum()
            val unitWidth = (width - padX * (row.size + 1)) / totalWeight

            var curX = padX
            row.forEachIndexed { cIdx, code ->
                val w = unitWidth * weights[cIdx]
                val isSpec = code in listOf("SHIFT", "DEL", "?123", "АБВ", "LANG", "MIC", "ENTER", "EMOJI")
                val isAcc = code == "ENTER"
                keys.add(KeyBox(code, RectF(curX, top, curX + w, bottom), isSpec, isAcc))
                curX += w + padX
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)
        val radius = 18f
        textPaint.textSize = prefs.keyTextSizeSp * resources.displayMetrics.scaledDensity

        for (key in keys) {
            val paint = when {
                key.code == "MIC" && isRecording -> micActivePaint
                key == pressedKey -> pressedPaint
                key.isAccent -> accentKeyPaint
                key.isSpecial -> specialKeyPaint
                else -> keyPaint
            }
            canvas.drawRoundRect(key.rect, radius, radius, paint)

            val label = formatLabel(key.code)
            val fontMetrics = textPaint.fontMetrics
            val textY = key.rect.centerY() - (fontMetrics.ascent + fontMetrics.descent) / 2f
            canvas.drawText(label, key.rect.centerX(), textY, textPaint)
        }

        pressedKey?.let { pk ->
            if (!pk.isSpecial && pk.code != "SPACE") {
                val popWidth = pk.rect.width() * 1.25f
                val popHeight = pk.rect.height() * 1.25f
                val left = (pk.rect.centerX() - popWidth / 2f).coerceAtLeast(6f)
                val right = (pk.rect.centerX() + popWidth / 2f).coerceAtMost(width - 6f)
                val bottom = (pk.rect.top - 8f).coerceAtLeast(popHeight + 8f)
                val top = bottom - popHeight

                val popRect = RectF(left, top, right, bottom)
                canvas.drawRoundRect(popRect, 22f, 22f, popupPaint)
                canvas.drawRoundRect(popRect, 22f, 22f, popupBorderPaint)

                val oldSize = textPaint.textSize
                textPaint.textSize = oldSize * 1.4f
                val fm = textPaint.fontMetrics
                val popY = popRect.centerY() - (fm.ascent + fm.descent) / 2f
                canvas.drawText(formatLabel(pk.code), popRect.centerX(), popY, textPaint)
                textPaint.textSize = oldSize
            }
        }
    }

    private fun formatLabel(code: String): String {
        return when (code) {
            "SHIFT" -> if (isShifted) "⬆" else "⇧"
            "DEL" -> "⌫"
            "LANG" -> "🌐"
            "MIC" -> if (isRecording) "⏹" else "🎙"
            "SPACE" -> if (mode == KeyboardMode.UA) "Українська" else "English"
            "ENTER" -> "↵"
            "EMOJI" -> "😊"
            else -> if (isShifted && code.length == 1) code.uppercase() else code
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val hit = keys.find { it.rect.contains(event.x, event.y) }
                pressedKey = hit
                invalidate()

                if (hit?.code == "DEL") {
                    val now = System.currentTimeMillis()
                    isDoubleTapHold = (now - lastDelTapTime) < 320L
                    lastDelTapTime = now
                    isDelHeld = true

                    if (isDoubleTapHold) {
                        handler.postDelayed(deleteRunnable, 220L)
                    } else {
                        onDeleteChar()
                        handler.postDelayed(deleteRunnable, 400L)
                    }
                } else if (hit != null) {
                    if (hit.code == "MIC") {
                        onMicToggle(!isRecording)
                    } else {
                        val out = if (isShifted && hit.code.length == 1) hit.code.uppercase() else hit.code
                        onKeyTap(out)
                    }
                }
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val hit = keys.find { it.rect.contains(event.x, event.y) }
                if (hit != pressedKey) {
                    pressedKey = hit
                    invalidate()
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                isDelHeld = false
                isDoubleTapHold = false
                handler.removeCallbacks(deleteRunnable)
                pressedKey = null
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}
