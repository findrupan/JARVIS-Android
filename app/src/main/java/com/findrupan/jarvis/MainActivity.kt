package com.findrupan.jarvis

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.View
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private val prefs by lazy { getSharedPreferences("jarvis_private", MODE_PRIVATE) }
    private lateinit var tts: TextToSpeech
    private lateinit var log: TextView
    private lateinit var input: EditText
    private lateinit var status: TextView
    private var ttsReady = false
    private val bg = Color.rgb(5, 13, 20)
    private val cyan = Color.rgb(0, 220, 255)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        buildUi()
        addLine("J.A.R.V.I.S", "Systems online. Tap the microphone or type a command. Add your API keys in Settings to enable online AI.")
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 28, 20, 18)
            setBackgroundColor(bg)
        }
        val title = TextView(this).apply {
            text = "J.A.R.V.I.S"
            textSize = 30f
            setTextColor(cyan)
            gravity = Gravity.CENTER
            letterSpacing = .18f
        }
        root.addView(title, LinearLayout.LayoutParams(-1, 58))
        status = TextView(this).apply {
            text = "● ONLINE / VOICE READY"
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(90, 230, 180))
        }
        root.addView(status, LinearLayout.LayoutParams(-1, 30))
        val divider = View(this).apply { setBackgroundColor(cyan) }
        root.addView(divider, LinearLayout.LayoutParams(-1, 1))
        log = TextView(this).apply {
            textSize = 15f
            setTextColor(Color.rgb(220, 240, 248))
            setPadding(8, 14, 8, 14)
            gravity = Gravity.BOTTOM
        }
        val scroll = ScrollView(this).apply { addView(log) }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        input = EditText(this).apply {
            hint = "Ask JARVIS..."
            setHintTextColor(Color.GRAY)
            setTextColor(Color.WHITE)
            textSize = 16f
            setSingleLine(true)
            setPadding(12, 10, 12, 10)
            setBackgroundColor(Color.rgb(20, 35, 45))
        }
        root.addView(input, LinearLayout.LayoutParams(-1, 54))
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        row.addView(makeButton("SEND") { sendInput() }, LinearLayout.LayoutParams(0, 52, 1f))
        row.addView(makeButton("🎙 MIC") { listen() }, LinearLayout.LayoutParams(0, 52, 1f))
        row.addView(makeButton("SETTINGS") { settings() }, LinearLayout.LayoutParams(0, 52, 1f))
        root.addView(row)
        setContentView(root)
    }

    private fun makeButton(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        textSize = 11f
        setTextColor(cyan)
        setBackgroundColor(Color.rgb(18, 42, 54))
        setOnClickListener { action() }
    }

    private fun addLine(who: String, message: String) {
        runOnUiThread {
            log.append("\n\n$who\n$message")
            (log.parent as? ScrollView)?.post { (log.parent as ScrollView).fullScroll(View.FOCUS_DOWN) }
        }
    }

    private fun sendInput() {
        val text = input.text.toString().trim()
        if (text.isEmpty()) return
        input.setText("")
        addLine("YOU", text)
        val local = offlineAnswer(text)
        if (local != null) { addLine("J.A.R.V.I.S", local); speak(local); return }
        val provider = prefs.getString("provider", "OpenAI") ?: "OpenAI"
        val key = prefs.getString(if (provider == "Gemini") "gemini_key" else "openai_key", "") ?: ""
        if (key.isBlank()) {
            val msg = "Online AI is not configured yet. Open Settings and add your own $provider API key. Offline time and date commands are ready."
            addLine("J.A.R.V.I.S", msg); speak(msg); return
        }
        status.text = "● THINKING..."
        thread {
            try {
                val answer = if (provider == "Gemini") askGemini(key, text) else askOpenAI(key, text)
                addLine("J.A.R.V.I.S", answer)
                speak(answer)
            } catch (e: Exception) {
                addLine("SYSTEM", "Request failed: ${e.message ?: "network error"}. Check internet and API key.")
            } finally { runOnUiThread { status.text = "● ONLINE / READY" } }
        }
    }

    private fun offlineAnswer(text: String): String? {
        val q = text.lowercase(Locale.ROOT)
        return when {
            q.contains("time") -> "The time is " + SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
            q.contains("date") || q.contains("today") -> "Today is " + SimpleDateFormat("EEEE, dd MMMM yyyy", Locale.getDefault()).format(Date())
            q == "open settings" || q.contains("phone settings") -> {
                startActivity(Intent(android.provider.Settings.ACTION_SETTINGS)); "Opening phone settings."
            }
            q.contains("hello") || q == "hi" -> "Hello. JARVIS is at your service."
            else -> null
        }
    }

    private fun askOpenAI(key: String, prompt: String): String {
        val body = JSONObject().put("model", "gpt-4o-mini")
            .put("messages", JSONArray().put(JSONObject().put("role", "system").put("content", "You are JARVIS, a helpful concise voice assistant.")).put(JSONObject().put("role", "user").put("content", prompt)))
        val json = request("https://api.openai.com/v1/chat/completions", key, body, false)
        return json.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content").trim()
    }

    private fun askGemini(key: String, prompt: String): String {
        val body = JSONObject().put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt)))))
        val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key=$key"
        val conn = (URL(url).openConnection() as HttpURLConnection)
        try {
            conn.requestMethod = "POST"; conn.connectTimeout = 20000; conn.readTimeout = 30000
            conn.setRequestProperty("Content-Type", "application/json")
            conn.doOutput = true; conn.outputStream.use { it.write(body.toString().toByteArray()) }
            val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
            val response = stream.bufferedReader().use { it.readText() }
            if (conn.responseCode !in 200..299) throw Exception("Gemini API ${conn.responseCode}: $response")
            return JSONObject(response).getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text").trim()
        } finally { conn.disconnect() }
    }

    private fun request(endpoint: String, key: String, body: JSONObject, unused: Boolean): JSONObject {
        val conn = URL(endpoint).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"; conn.connectTimeout = 20000; conn.readTimeout = 30000
            conn.setRequestProperty("Authorization", "Bearer $key")
            conn.setRequestProperty("Content-Type", "application/json")
            conn.doOutput = true; conn.outputStream.use { it.write(body.toString().toByteArray()) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val response = stream.bufferedReader().use { it.readText() }
            if (code !in 200..299) throw Exception("OpenAI API $code: $response")
            return JSONObject(response)
        } finally { conn.disconnect() }
    }

    private fun settings() {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(24, 8, 24, 0) }
        val provider = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, listOf("OpenAI", "Gemini"))
            setSelection(if (prefs.getString("provider", "OpenAI") == "Gemini") 1 else 0)
        }
        val openAi = EditText(this).apply { hint = "OpenAI API key"; setText(prefs.getString("openai_key", "")); inputType = 129 }
        val gemini = EditText(this).apply { hint = "Gemini API key"; setText(prefs.getString("gemini_key", "")); inputType = 129 }
        box.addView(TextView(this).apply { text = "AI provider"; setTextColor(Color.WHITE) }); box.addView(provider)
        box.addView(openAi); box.addView(gemini)
        AlertDialog.Builder(this).setTitle("JARVIS SETTINGS").setView(box)
            .setPositiveButton("SAVE") { _, _ ->
                prefs.edit().putString("provider", provider.selectedItem.toString())
                    .putString("openai_key", openAi.text.toString().trim())
                    .putString("gemini_key", gemini.text.toString().trim()).apply()
                Toast.makeText(this, "Settings saved on this device.", Toast.LENGTH_LONG).show()
            }.setNegativeButton("CANCEL", null).show()
    }

    private fun listen() {
        try {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to JARVIS")
            }
            startActivityForResult(intent, 41)
        } catch (_: Exception) {
            Toast.makeText(this, "Voice recognition is not available on this device.", Toast.LENGTH_LONG).show()
        }
    }

    @Deprecated("Legacy speech result callback")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 41 && resultCode == RESULT_OK) {
            val words = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            if (!words.isNullOrEmpty()) { input.setText(words[0]); sendInput() }
        }
    }

    override fun onInit(result: Int) {
        if (result == TextToSpeech.SUCCESS) {
            tts.language = Locale("en", "IN")
            tts.setPitch(0.78f)
            tts.setSpeechRate(0.88f)
            ttsReady = true
        }
    }

    private fun speak(text: String) {
        if (ttsReady) runOnUiThread { tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jarvis_reply") }
    }

    override fun onDestroy() {
        if (::tts.isInitialized) { tts.stop(); tts.shutdown() }
        super.onDestroy()
    }
}
