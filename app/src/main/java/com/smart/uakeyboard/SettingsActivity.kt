package com.smart.uakeyboard

import android.Manifest
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat

class SettingsActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = PrefsManager(this)

        ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 101)

        val scroll = ScrollView(this)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 48, 48, 48)
        }

        val btnEnable = Button(this).apply {
            text = "1. Увімкнути клавіатуру в налаштуваннях"
            setOnClickListener { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) }
        }
        val btnSelect = Button(this).apply {
            text = "2. Обрати Smart UA Keyboard основною"
            setOnClickListener {
                (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
            }
        }
        layout.addView(btnEnable)
        layout.addView(btnSelect)

        val tvHeight = TextView(this).apply { text = "Висота клавіатури: ${prefs.keyboardHeightPercent}%" }
        val seekHeight = SeekBar(this).apply {
            max = 25
            progress = prefs.keyboardHeightPercent - 25
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    val valPct = p + 25
                    prefs.keyboardHeightPercent = valPct
                    tvHeight.text = "Висота клавіатури: $valPct%"
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        layout.addView(tvHeight)
        layout.addView(seekHeight)

        val tvFont = TextView(this).apply { text = "Розмір тексту кнопок: ${prefs.keyTextSizeSp.toInt()} sp" }
        val seekFont = SeekBar(this).apply {
            max = 16
            progress = (prefs.keyTextSizeSp - 14f).toInt()
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    val sp = p + 14f
                    prefs.keyTextSizeSp = sp
                    tvFont.text = "Розмір тексту кнопок: ${sp.toInt()} sp"
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        layout.addView(tvFont)
        layout.addView(seekFont)

        val swNumbers = Switch(this).apply {
            text = "Верхній рядок з цифрами"
            isChecked = prefs.showNumberRow
            setOnCheckedChangeListener { _, isChecked -> prefs.showNumberRow = isChecked }
        }
        val swVibro = Switch(this).apply {
            text = "Віброотклик клавіш"
            isChecked = prefs.vibrationEnabled
            setOnCheckedChangeListener { _, isChecked -> prefs.vibrationEnabled = isChecked }
        }
        val swSound = Switch(this).apply {
            text = "Звук натискання клавіш"
            isChecked = prefs.soundEnabled
            setOnCheckedChangeListener { _, isChecked -> prefs.soundEnabled = isChecked }
        }
        layout.addView(swNumbers)
        layout.addView(swVibro)
        layout.addView(swSound)

        val tvApi = TextView(this).apply {
            text = "\nGemini API Key (для ШІ-диктування суржику/пунктуації):"
        }
        val etApi = EditText(this).apply {
            hint = "Вставте AIzaSy..."
            setText(prefs.geminiApiKey)
        }
        val btnSaveApi = Button(this).apply {
            text = "Зберегти API ключ"
            setOnClickListener {
                prefs.geminiApiKey = etApi.text.toString()
                Toast.makeText(this@SettingsActivity, "Ключ збережено!", Toast.LENGTH_SHORT).show()
            }
        }
        layout.addView(tvApi)
        layout.addView(etApi)
        layout.addView(btnSaveApi)

        scroll.addView(layout)
        setContentView(scroll)
    }
}
