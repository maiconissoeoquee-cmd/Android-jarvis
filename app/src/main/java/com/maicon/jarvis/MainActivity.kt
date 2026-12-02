package com.maicon.jarvis

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.maicon.jarvis.assistant.AiClient
import com.maicon.jarvis.assistant.CommandRouter
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private lateinit var messages: LinearLayout
    private lateinit var chatScroll: ScrollView
    private lateinit var input: EditText
    private lateinit var welcomePanel: LinearLayout
    private lateinit var statusText: TextView
    private lateinit var micButton: Button
    private lateinit var aiClient: AiClient
    private lateinit var commandRouter: CommandRouter
    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var ttsReady = false
    private var listening = false
    private val history = mutableListOf<Pair<String, String>>()
    private val requestAudioPermission = 41

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        messages = findViewById(R.id.messagesContainer)
        chatScroll = findViewById(R.id.chatScroll)
        input = findViewById(R.id.inputMessage)
        welcomePanel = findViewById(R.id.welcomePanel)
        statusText = findViewById(R.id.txtStatus)
        micButton = findViewById(R.id.btnMic)
        aiClient = AiClient(this)
        commandRouter = CommandRouter(this)
        textToSpeech = TextToSpeech(this, this)

        findViewById<Button>(R.id.btnSettings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        findViewById<Button>(R.id.btnSend).setOnClickListener { sendInput() }
        micButton.setOnClickListener { toggleVoiceInput() }
        input.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                sendInput()
                true
            } else false
        }
        restoreHistory()
        prepareSpeechRecognizer()
    }

    private fun prepareSpeechRecognizer() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            statusText.text = "VOZ INDISPONÍVEL • TEXTO ATIVO"
            return
        }
        speechRecognizer = try {
            SpeechRecognizer.createSpeechRecognizer(this).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        listening = true
                        micButton.text = "OUVINDO"
                        statusText.text = "ESCUTANDO • FALE AGORA"
                    }
                    override fun onBeginningOfSpeech() = Unit
                    override fun onRmsChanged(rmsdB: Float) = Unit
                    override fun onBufferReceived(buffer: ByteArray?) = Unit
                    override fun onEndOfSpeech() {
                        listening = false
                        micButton.text = "FALAR"
                        statusText.text = "PROCESSANDO VOZ..."
                    }
                    override fun onError(error: Int) {
                        listening = false
                        micButton.text = "FALAR"
                        statusText.text = "NÚCLEO LOCAL • PRONTO"
                        val message = when (error) {
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Permissão de microfone necessária."
                            SpeechRecognizer.ERROR_NETWORK,
                            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Falha de rede no serviço de reconhecimento."
                            SpeechRecognizer.ERROR_NO_MATCH,
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Não consegui reconhecer. Tente novamente."
                            else -> "O serviço de voz não conseguiu concluir. Tente novamente."
                        }
                        Toast.makeText(this@MainActivity, message, Toast.LENGTH_SHORT).show()
                    }
                    override fun onResults(results: Bundle?) {
                        listening = false
                        micButton.text = "FALAR"
                        statusText.text = "NÚCLEO LOCAL • PRONTO"
                        val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull().orEmpty()
                        if (spoken.isNotBlank()) {
                            input.setText(spoken)
                            sendInput()
                        }
                    }
                    override fun onPartialResults(partialResults: Bundle?) = Unit
                    override fun onEvent(eventType: Int, params: Bundle?) = Unit
                })
            }
        } catch (_: Exception) {
            statusText.text = "VOZ INDISPONÍVEL • TEXTO ATIVO"
            null
        }
    }

    private fun toggleVoiceInput() {
        if (listening) {
            speechRecognizer?.stopListening()
            return
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), requestAudioPermission)
            return
        }
        val recognizer = speechRecognizer
        if (recognizer == null) {
            Toast.makeText(this, "Instale ou habilite um serviço de reconhecimento de voz.", Toast.LENGTH_LONG).show()
            return
        }
        try {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "pt-BR")
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Fale seu comando para o JARVIS")
            }
            recognizer.startListening(intent)
        } catch (_: Exception) {
            Toast.makeText(this, "Não foi possível iniciar o reconhecimento de voz.", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == requestAudioPermission && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            toggleVoiceInput()
        } else if (requestCode == requestAudioPermission) {
            Toast.makeText(this, "Sem permissão, a entrada por voz permanece desativada.", Toast.LENGTH_LONG).show()
        }
    }

    private fun sendInput() {
        val question = input.text.toString().trim()
        if (question.isBlank()) return
        input.text.clear()
        appendMessage("user", question)
        val localResponse = commandRouter.handle(question)
        if (localResponse != null) {
            appendMessage("assistant", localResponse)
            speak(localResponse)
            return
        }
        statusText.text = "CONSULTANDO IA..."
        aiClient.ask(question) { response ->
            statusText.text = "NÚCLEO LOCAL • PRONTO"
            appendMessage("assistant", response)
            speak(response)
        }
    }

    private fun appendMessage(role: String, text: String) {
        welcomePanel.visibility = android.view.View.GONE
        history.add(role to text)
        if (history.size > 60) history.removeAt(0)
        val isUser = role == "user"
        val bubble = TextView(this).apply {
            this.text = (if (isUser) "VOCÊ\n" else "JARVIS\n") + text
            setTextColor(getColor(R.color.text_primary))
            textSize = 14f
            setLineSpacing(3f, 1f)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = getDrawable(if (isUser) R.drawable.bg_input else R.drawable.bg_panel)
            gravity = Gravity.START
        }
        val params = LinearLayout.LayoutParams(
            (resources.displayMetrics.widthPixels * 0.88f).toInt(),
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(5)
            bottomMargin = dp(5)
            gravity = if (isUser) Gravity.END else Gravity.START
        }
        messages.addView(bubble, params)
        chatScroll.post { chatScroll.fullScroll(ScrollView.FOCUS_DOWN) }
        saveHistory()
    }

    private fun saveHistory() {
        val array = JSONArray()
        history.forEach { item ->
            array.put(JSONObject().put("role", item.first).put("text", item.second))
        }
        getSharedPreferences("jarvis_chat", MODE_PRIVATE)
            .edit().putString("history", array.toString()).apply()
    }

    private fun restoreHistory() {
        val saved = getSharedPreferences("jarvis_chat", MODE_PRIVATE).getString("history", "[]") ?: "[]"
        try {
            val array = JSONArray(saved)
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val role = item.optString("role")
                val text = item.optString("text")
                if ((role == "user" || role == "assistant") && text.isNotBlank()) {
                    history.add(role to text)
                    renderRestoredMessage(role, text)
                }
            }
        } catch (_: Exception) {
            getSharedPreferences("jarvis_chat", MODE_PRIVATE).edit().remove("history").apply()
        }
        if (history.isNotEmpty()) welcomePanel.visibility = android.view.View.GONE
    }

    private fun renderRestoredMessage(role: String, text: String) {
        val isUser = role == "user"
        val bubble = TextView(this).apply {
            this.text = (if (isUser) "VOCÊ\n" else "JARVIS\n") + text
            setTextColor(getColor(R.color.text_primary))
            textSize = 14f
            setLineSpacing(3f, 1f)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = getDrawable(if (isUser) R.drawable.bg_input else R.drawable.bg_panel)
        }
        val params = LinearLayout.LayoutParams(
            (resources.displayMetrics.widthPixels * 0.88f).toInt(),
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(5)
            bottomMargin = dp(5)
            gravity = if (isUser) Gravity.END else Gravity.START
        }
        messages.addView(bubble, params)
    }

    private fun speak(text: String) {
        if (ttsReady) textToSpeech?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jarvis_reply")
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = textToSpeech?.setLanguage(Locale("pt", "BR"))
            ttsReady = result != TextToSpeech.LANG_MISSING_DATA &&
                result != TextToSpeech.LANG_NOT_SUPPORTED
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onDestroy() {
        speechRecognizer?.destroy()
        speechRecognizer = null
        textToSpeech?.stop()
        textToSpeech?.shutdown()
        aiClient.close()
        super.onDestroy()
    }
}
