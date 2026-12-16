package com.smart.uakeyboard

import android.content.Context
import android.content.Intent
import android.media.MediaRecorder
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

class VoiceAiManager(private val context: Context, private val prefs: PrefsManager) {
    private var recorder: MediaRecorder? = null
    private var audioFile: File? = null
    private var offlineRecognizer: SpeechRecognizer? = null

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    fun isOnline(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun startRecording(onOfflinePartial: (String) -> Unit, onResult: (String) -> Unit, onError: (String) -> Unit) {
        if (isOnline() && prefs.geminiApiKey.isNotEmpty()) {
            startGeminiAudioCapture(onError)
        } else {
            startOfflineRecognition(onOfflinePartial, onResult, onError)
        }
    }

    private fun startGeminiAudioCapture(onError: (String) -> Unit) {
        try {
            audioFile = File(context.cacheDir, "voice_input.m4a")
            recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(16000)
                setAudioChannels(1)
                setOutputFile(audioFile!!.absolutePath)
                prepare()
                start()
            }
        } catch (e: Exception) {
            onError("Помилка мікрофона: ${e.message}")
        }
    }

    suspend fun stopAndTranscribeGemini(): String = withContext(Dispatchers.IO) {
        try {
            recorder?.stop()
            recorder?.release()
        } catch (_: Exception) {
        } finally {
            recorder = null
        }

        val file = audioFile ?: return@withContext ""
        if (!file.exists() || file.length() == 0L) return@withContext ""

        val base64Audio = Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
        file.delete()

        val systemPrompt = """
            Ти — точний двигун голосового транскрибування для мобільної клавіатури.
            Твоє завдання — максимально точно передати те, що людина сказала на аудіо (українською, англійською, суржиком або з використанням специфічних термінів, прізвищ та імен).
            Правила:
            1. Не вигадуй і не перекручуй слова або прізвища на схожі за звучанням; якщо слово рідкісне чи специфічне — передай його максимально близько до звучання правильним правописом.
            2. Зберігай лексику та суржик мовця без зайвої цензури чи перефразування на канцелярит.
            3. Правильно пиши імена, прізвища, назви міст, брендів та моделей з великої літери.
            4. Розстав логічну пунктуацію (коми, крапки, знаки питання).
            5. Поверни ВИКЛЮЧНО чистий розшифрований текст — без вступів, пояснень, лапок і markdown.
        """.trimIndent()

        val jsonBody = JSONObject().apply {
            put("contents", org.json.JSONArray().put(JSONObject().apply {
                put("parts", org.json.JSONArray().apply {
                    put(JSONObject().put("text", systemPrompt))
                    put(JSONObject().put("inline_data", JSONObject().apply {
                        put("mime_type", "audio/mp4")
                        put("data", base64Audio)
                    }))
                })
            }))
        }

        val request = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=${prefs.geminiApiKey}")
            .post(jsonBody.toString().toRequestBody("application/json".toMediaType()))
            .build()

        return@withContext try {
            client.newCall(request).execute().use { response ->
                val bodyStr = response.body?.string() ?: return@use ""
                val json = JSONObject(bodyStr)
                json.getJSONArray("candidates")
                    .getJSONObject(0)
                    .getJSONObject("content")
                    .getJSONArray("parts")
                    .getJSONObject(0)
                    .getString("text")
                    .trim()
            }
        } catch (e: Exception) {
            ""
        }
    }

    private fun startOfflineRecognition(
        onPartial: (String) -> Unit,
        onResult: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onError("Офлайн розпізнавання недоступне на пристрої")
            return
        }
        offlineRecognizer?.destroy()
        offlineRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onError(error: Int) {
                    onError("Офлайн помилка коду: $error")
                }
                override fun onResults(results: Bundle?) {
                    val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: ""
                    onResult(text)
                }
                override fun onPartialResults(partialResults: Bundle?) {
                    val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: ""
                    if (text.isNotEmpty()) onPartial(text)
                }
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "uk-UA")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        }
        offlineRecognizer?.startListening(intent)
    }

    fun stopOffline() {
        offlineRecognizer?.stopListening()
    }
}
