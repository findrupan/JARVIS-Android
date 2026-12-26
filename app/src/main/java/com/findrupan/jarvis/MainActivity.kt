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
            setPadding(dp(20), dp(22), dp(20), dp(16))
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(5, 12, 24), Color.rgb(8, 25, 42), Color.rgb(4, 13, 25))
            )
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val brand = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        brand.addView(TextView(this).apply {
            text = "J.A.R.V.I.S"
            textSize = 25f
            letterSpacing = .20f
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD)
            setTextColor(Color.WHITE)
        })
        brand.addView(TextView(this).apply {
            text = "PERSONAL AI ASSISTANT"
            textSize = 9f
            letterSpacing = .22f
            setTextColor(Color.rgb(105, 173, 201))
        })
        header.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        val settingsButton = TextView(this).apply {
            text = "⚙"
            textSize = 23f
            gravity = Gravity.CENTER
            setTextColor(cyan)
            background = rounded(Color.rgb(15, 39, 57), 18)
            setOnClickListener { settings() }
        }
        header.addView(settingsButton, LinearLayout.LayoutParams(dp(48), dp(48)))
        root.addView(header)

        val scroll = ScrollView(this).apply { isFillViewport = false }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(22), 0, dp(16))
        }

        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(18), dp(22), dp(18), dp(22))
            background = rounded(Color.rgb(11, 35, 53), 24, Color.rgb(23, 83, 111), dp(1))
        }
        val orb = TextView(this).apply {
            text = "◉"
            textSize = 58f
            gravity = Gravity.CENTER
            setTextColor(cyan)
            paint.setShadowLayer(22f, 0f, 0f, Color.rgb(0, 190, 255))
        }
        hero.addView(orb, LinearLayout.LayoutParams(-1, dp(78)))
        hero.addView(TextView(this).apply {
            text = "Good day. I'm JARVIS."
            textSize = 20f
            gravity = Gravity.CENTER
            typeface = android.graphics.Typeface.create("sans-serif-medium", 0)
            setTextColor(Color.WHITE)
        })
        hero.addView(TextView(this).apply {
            text = "Your personal assistant is ready."
            textSize = 13f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(157, 188, 205))
            setPadding(0, dp(5), 0, dp(14))
        })
        status = TextView(this).apply {
            text = "●  SYSTEM READY"
            textSize = 10f
            letterSpacing = .12f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(90, 230, 180))
            background = rounded(Color.rgb(13, 58, 55), 30)
            setPadding(dp(16), dp(9), dp(16), dp(9))
        }
        hero.addView(status)
        content.addView(hero, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(22) })

        content.addView(sectionLabel("QUICK ACTIONS"))
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        actions.addView(actionTile("◷", "Time") { input.setText("What time is it?"); sendInput() },
            LinearLayout.LayoutParams(0, dp(82), 1f).apply { marginEnd = dp(8) })
        actions.addView(actionTile("▦", "Date") { input.setText("What's today's date?"); sendInput() },
            LinearLayout.LayoutParams(0, dp(82), 1f).apply { marginEnd = dp(8) })
        actions.addView(actionTile("⌘", "Settings") { settings() },
            LinearLayout.LayoutParams(0, dp(82), 1f))
        content.addView(actions, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(22) })

        content.addView(sectionLabel("ASSISTANT CONVERSATION"))
        val chatCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(12))
            background = rounded(Color.rgb(10, 25, 40), 20, Color.rgb(27, 57, 76), dp(1))
        }
        log = TextView(this).apply {
            textSize = 14f
            setTextColor(Color.rgb(220, 235, 244))
            setLineSpacing(dp(3).toFloat(), 1f)
            setPadding(0, dp(4), 0, dp(8))
        }
        chatCard.addView(log, LinearLayout.LayoutParams(-1, -2))
        content.addView(chatCard, LinearLayout.LayoutParams(-1, -2))
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val composer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(5), dp(5), dp(5))
            background = rounded(Color.rgb(15, 35, 51), 18, Color.rgb(31, 76, 99), dp(1))
        }
        input = EditText(this).apply {
            hint = "Message JARVIS..."
            setHintTextColor(Color.rgb(112, 143, 160))
            setTextColor(Color.WHITE)
            textSize = 14f
            setSingleLine(true)
            setPadding(dp(10), dp(8), dp(6), dp(8))
            background = null
        }
        composer.addView(input, LinearLayout.LayoutParams(0, dp(48), 1f))
        val mic = TextView(this).apply {
            text = "🎙"
            textSize = 18f
            gravity = Gravity.CENTER
            setTextColor(cyan)
            background = rounded(Color.rgb(18, 58, 78), 14)
            setOnClickListener { listen() }
        }
        composer.addView(mic, LinearLayout.LayoutParams(dp(46), dp(46)).apply { marginEnd = dp(6) })
        val send = TextView(this).apply {
            text = "➤"
            textSize = 21f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(3, 19, 29))
            background = rounded(cyan, 14)
            setOnClickListener { sendInput() }
        }
        composer.addView(send, LinearLayout.LayoutParams(dp(46), dp(46)))
        root.addView(composer, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        setContentView(root)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int, radius: Int, strokeColor: Int? = null, strokeWidth: Int = 0) =
        android.graphics.drawable.GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
            if (strokeColor != null) setStroke(strokeWidth, strokeColor)
        }

    private fun sectionLabel(label: String) = TextView(this).apply {
        text = label
        textSize = 10f
        letterSpacing = .16f
        typeface = android.graphics.Typeface.create("sans-serif-medium", 0)
        setTextColor(Color.rgb(111, 160, 184))
        setPadding(dp(2), 0, 0, dp(10))
    }

    private fun actionTile(symbol: String, label: String, action: () -> Unit) =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = rounded(Color.rgb(13, 33, 49), 17, Color.rgb(28, 66, 87), dp(1))
            addView(TextView(this@MainActivity).apply {
                text = symbol
                textSize = 23f
                gravity = Gravity.CENTER
                setTextColor(cyan)
            })
            addView(TextView(this@MainActivity).apply {
                text = label
                textSize = 11f
                gravity = Gravity.CENTER
                setTextColor(Color.rgb(205, 224, 235))
                setPadding(0, dp(4), 0, 0)
            })
            setOnClickListener { action() }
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
