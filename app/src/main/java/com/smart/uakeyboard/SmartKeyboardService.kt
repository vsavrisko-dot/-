package com.smart.uakeyboard

import android.content.Context
import android.inputmethodservice.InputMethodService
import android.media.AudioManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import kotlinx.coroutines.*

class SmartKeyboardService : InputMethodService() {

    private lateinit var prefs: PrefsManager
    private lateinit var keyboardView: KeyboardView
    private lateinit var suggestionBar: LinearLayout
    private lateinit var voiceAi: VoiceAiManager
    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    override fun onCreate() {
        super.onCreate()
        prefs = PrefsManager(this)
        voiceAi = VoiceAiManager(this, prefs)
    }

    override fun onCreateInputView(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF131314.toInt())
        }

        suggestionBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dpToPx(42)
            )
            setBackgroundColor(0xFF1E1F20.toInt())
            gravity = Gravity.CENTER_VERTICAL
        }
        root.addView(suggestionBar)

        val screenHeight = resources.displayMetrics.heightPixels
        val kbHeight = (screenHeight * (prefs.keyboardHeightPercent / 100f)).toInt()

        keyboardView = KeyboardView(
            context = this,
            prefs = prefs,
            onKeyTap = { code -> handleKey(code) },
            onDeleteChar = {
                feedback()
                currentInputConnection?.deleteSurroundingText(1, 0)
                updateSuggestions()
            },
            onDeleteWord = {
                feedback()
                deletePreviousWord()
                updateSuggestions()
            },
            onDeleteAll = {
                feedback()
                val ic = currentInputConnection ?: return@KeyboardView
                val before = ic.getTextBeforeCursor(5000, 0)?.length ?: 0
                val after = ic.getTextAfterCursor(5000, 0)?.length ?: 0
                ic.deleteSurroundingText(before, after)
                updateSuggestions()
            },
            onMicToggle = { start -> handleVoiceInput(start) }
        ).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                kbHeight
            )
        }

        root.addView(keyboardView)
        updateSuggestions()
        return root
    }

    override fun onStartInputView(info: android.view.inputmethod.EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        val screenHeight = resources.displayMetrics.heightPixels
        val kbHeight = (screenHeight * (prefs.keyboardHeightPercent / 100f)).toInt()
        keyboardView.layoutParams.height = kbHeight
        keyboardView.buildKeyRects()
        keyboardView.invalidate()
        updateSuggestions()
    }

    private fun handleKey(code: String) {
        feedback()
        val ic = currentInputConnection ?: return

        when (code) {
            "SHIFT" -> keyboardView.isShifted = !keyboardView.isShifted
            "?123" -> keyboardView.mode = KeyboardMode.SYMBOLS
            "АБВ" -> keyboardView.mode = KeyboardMode.UA
            "EMOJI" -> keyboardView.mode = KeyboardMode.EMOJI
            "LANG" -> {
                keyboardView.mode = if (keyboardView.mode == KeyboardMode.UA) KeyboardMode.EN else KeyboardMode.UA
            }
            "SPACE" -> {
                ic.commitText(" ", 1)
                updateSuggestions()
            }
            "ENTER" -> {
                ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
                ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
            }
            else -> {
                ic.commitText(code, 1)
                if (keyboardView.isShifted) {
                    keyboardView.isShifted = false
                }
                updateSuggestions()
            }
        }
    }

    private fun handleVoiceInput(start: Boolean) {
        feedback()
        if (start) {
            keyboardView.isRecording = true
            showStatusInBar(if (voiceAi.isOnline()) "🎙 Gemini слухає..." else "🎙 Офлайн диктування...")
            voiceAi.startRecording(
                onOfflinePartial = { partial -> showStatusInBar(partial) },
                onResult = { text ->
                    keyboardView.isRecording = false
                    if (text.isNotEmpty()) currentInputConnection?.commitText("$text ", 1)
                    updateSuggestions()
                },
                onError = { err ->
                    keyboardView.isRecording = false
                    Toast.makeText(this, err, Toast.LENGTH_SHORT).show()
                    updateSuggestions()
                }
            )
        } else {
            keyboardView.isRecording = false
            if (voiceAi.isOnline() && prefs.geminiApiKey.isNotEmpty()) {
                showStatusInBar("⏳ Розпізнавання...")
                serviceScope.launch {
                    val result = voiceAi.stopAndTranscribeGemini()
                    if (result.isNotEmpty()) {
                        currentInputConnection?.commitText("$result ", 1)
                    }
                    updateSuggestions()
                }
            } else {
                voiceAi.stopOffline()
                updateSuggestions()
            }
        }
    }

    private fun deletePreviousWord() {
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(60, 0)?.toString() ?: return
        if (before.isEmpty()) return
        val trimmed = before.trimEnd()
        val lastSpace = trimmed.lastIndexOf(' ')
        val charsToDelete = if (lastSpace == -1) before.length else before.length - lastSpace - 1
        ic.deleteSurroundingText(charsToDelete.coerceAtLeast(1), 0)
    }

    private fun updateSuggestions() {
        suggestionBar.removeAllViews()
        val before = currentInputConnection?.getTextBeforeCursor(40, 0)?.toString() ?: ""
        val currentWord = before.substringAfterLast(' ').substringAfterLast('\n')
        val suggestions = SuggestionEngine.getSuggestions(currentWord)

        suggestions.forEach { word ->
            val tv = TextView(this).apply {
                text = word
                setTextColor(0xFFE5E5EA.toInt())
                textSize = 15f
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                setOnClickListener {
                    feedback()
                    val ic = currentInputConnection ?: return@setOnClickListener
                    if (currentWord.isNotEmpty()) {
                        ic.deleteSurroundingText(currentWord.length, 0)
                    }
                    ic.commitText("$word ", 1)
                    updateSuggestions()
                }
            }
            suggestionBar.addView(tv)
        }
    }

    private fun showStatusInBar(text: String) {
        suggestionBar.removeAllViews()
        val tv = TextView(this).apply {
            this.text = text
            setTextColor(0xFF32D74B.toInt())
            textSize = 14f
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        suggestionBar.addView(tv)
    }

    private fun feedback() {
        if (prefs.vibrationEnabled) {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            vibrator.vibrate(VibrationEffect.createOneShot(18, VibrationEffect.DEFAULT_AMPLITUDE))
        }
        if (prefs.soundEnabled) {
            val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            am.playSoundEffect(AudioManager.FX_KEY_CLICK, 0.85f)
        }
    }

    private fun dpToPx(dp: Int): Int = (dp * resources.displayMetrics.density).toInt()

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
