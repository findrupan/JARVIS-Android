package com.findrupan.jarvis

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.media.MediaPlayer
import java.io.File
import ai.picovoice.porcupine.Porcupine
import ai.picovoice.porcupine.PorcupineManager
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
    private val prefs by lazy {
        val masterKey = MasterKey.Builder(this).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
        EncryptedSharedPreferences.create(this, "jarvis_secure", masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM)
    }
    private lateinit var tts: TextToSpeech
    private lateinit var log: TextView
    private lateinit var input: EditText
    private lateinit var status: TextView
    private var ttsReady = false
    private var wakeManager: PorcupineManager? = null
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
        val orb = JarvisOrbView(this)
        hero.addView(orb, LinearLayout.LayoutParams(-1, dp(142)))
        hero.addView(TextView(this).apply {
            text = "AT YOUR SERVICE"
            textSize = 20f
            gravity = Gravity.CENTER
            typeface = android.graphics.Typeface.create("sans-serif-medium", 0)
            setTextColor(Color.WHITE)
        })
        hero.addView(TextView(this).apply {
            text = "NEURAL CORE  •  PERSONAL AI SYSTEM"
            textSize = 13f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(157, 188, 205))
            setPadding(0, dp(5), 0, dp(14))
        })
        status = TextView(this).apply {
            text = "●  ALL SYSTEMS STANDBY"
            textSize = 10f
            letterSpacing = .12f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(90, 230, 180))
            background = rounded(Color.rgb(13, 58, 55), 30)
            setPadding(dp(16), dp(9), dp(16), dp(9))
        }
        hero.addView(status)
        content.addView(hero, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(22) })

        content.addView(sectionLabel("COMMAND DECK"))
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        actions.addView(actionTile("◷", "TIME") { runCommand("What time is it?") }, LinearLayout.LayoutParams(0, dp(82), 1f).apply { marginEnd = dp(7) })
        actions.addView(actionTile("▦", "DATE") { runCommand("What's today's date?") }, LinearLayout.LayoutParams(0, dp(82), 1f).apply { marginEnd = dp(7) })
        actions.addView(actionTile("◎", "MAPS") { runCommand("Open Maps") }, LinearLayout.LayoutParams(0, dp(82), 1f).apply { marginEnd = dp(7) })
        actions.addView(actionTile("⚙", "CONFIG") { settings() }, LinearLayout.LayoutParams(0, dp(82), 1f))
        content.addView(actions, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(22) })
        val engineCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(15), dp(13), dp(15), dp(13))
            background = rounded(Color.rgb(9, 29, 44), 18, Color.rgb(24, 70, 91), dp(1))
        }
        engineCard.addView(sectionLabel("AI ENGINE"))
        engineCard.addView(TextView(this).apply {
            text = "CHATGPT  +  GEMINI  •  DUAL INTELLIGENCE"
            textSize = 12f; letterSpacing = .04f
            setTextColor(Color.rgb(179, 225, 240))
        })
        engineCard.addView(TextView(this).apply {
            text = "Configure your API keys in Settings to activate online intelligence."
            textSize = 11f; setTextColor(Color.rgb(112, 157, 178))
            setPadding(0, dp(5), 0, 0)
        })
        content.addView(engineCard, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(22) })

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
        val wake = TextView(this).apply {
            text = "WAKE"
            textSize = 10f
            gravity = Gravity.CENTER
            setTextColor(cyan)
            background = rounded(Color.rgb(18, 58, 78), 12)
            setOnClickListener { toggleWakeWord() }
        }
        composer.addView(wake, LinearLayout.LayoutParams(dp(48), dp(46)).apply { marginEnd = dp(5) })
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

    private fun runCommand(command: String) {
        input.setText(command)
        sendInput()
    }

    private fun sendInput() {
        val text = input.text.toString().trim()
        if (text.isEmpty()) return
        input.setText("")
        addLine("YOU", text)
        val local = offlineAnswer(text)
        if (local != null) { addLine("J.A.R.V.I.S", local); speak(local); return }
        val provider = prefs.getString("provider", "OpenAI") ?: "OpenAI"
        val openAiKey = prefs.getString("openai_key", "") ?: ""
        val geminiKey = prefs.getString("gemini_key", "") ?: ""
        val missing = when (provider) {
            "Gemini" -> geminiKey.isBlank()
            "Both" -> openAiKey.isBlank() || geminiKey.isBlank()
            else -> openAiKey.isBlank()
        }
        if (missing) {
            val required = if (provider == "Both") "both OpenAI and Gemini" else provider
            val msg = "Online AI is not configured. Open Settings and add the $required API key(s)."
            addLine("J.A.R.V.I.S", msg); speak(msg); return
        }
        status.text = "● PROCESSING REQUEST"
        thread {
            try {
                val answer = when (provider) {
                    "Gemini" -> askGemini(geminiKey, text)
                    "Both" -> {
                        val gpt = askOpenAI(openAiKey, text)
                        val gemini = askGemini(geminiKey, text)
                        "CHATGPT\n$gpt\n\nGEMINI\n$gemini"
                    }
                    else -> askOpenAI(openAiKey, text)
                }
                addLine("J.A.R.V.I.S", answer)
                speak(answer)
            } catch (e: Exception) {
                addLine("SYSTEM", "Request failed: ${e.message ?: "network error"}. Check connection and API keys.")
            } finally { runOnUiThread { status.text = "● ALL SYSTEMS STANDBY" } }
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
            q.contains("open camera") || q == "camera" -> {
                startActivity(Intent("android.media.action.IMAGE_CAPTURE")); "Opening camera."
            }
            q.contains("open youtube") || q == "youtube" -> {
                launchPackageOrUrl("com.google.android.youtube", "https://www.youtube.com"); "Opening YouTube."
            }
            q.contains("open maps") || q.contains("open google maps") || q == "maps" -> {
                launchPackageOrUrl("com.google.android.apps.maps", "https://maps.google.com"); "Opening Maps."
            }
            q.contains("open browser") || q == "browser" || q.contains("open internet") -> {
                startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.google.com"))); "Opening browser."
            }
            q.contains("open dialer") || q == "phone" || q == "call" -> {
                startActivity(Intent(Intent.ACTION_DIAL)); "Opening phone dialer."
            }
            q.contains("open messages") || q == "sms" || q == "messages" -> {
                startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MESSAGING)); "Opening messages."
            }
            q.contains("set alarm") || q.contains("wake me") -> {
                val i = Intent(android.provider.AlarmClock.ACTION_SET_ALARM)
                if (i.resolveActivity(packageManager) != null) startActivity(i)
                else return "No compatible alarm app was found."
                "Opening alarm setup. Confirm the time on your phone."
            }
            q.contains("battery") -> "Battery level: ${batteryPercent()} percent."
            q.contains("hello") || q == "hi" -> "Hello. JARVIS is at your service."
            else -> null
        }
    }

    private fun launchPackageOrUrl(packageName: String, fallbackUrl: String) {
        val launch = packageManager.getLaunchIntentForPackage(packageName)
        if (launch != null) startActivity(launch)
        else startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(fallbackUrl)))
    }

    private fun batteryPercent(): Int {
        val manager = getSystemService(BATTERY_SERVICE) as android.os.BatteryManager
        return manager.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY)
    }

    private fun askOpenAI(key: String, prompt: String): String {
        val body = JSONObject().put("model", "gpt-4o-mini")
            .put("messages", JSONArray().put(JSONObject().put("role", "system").put("content", "You are JARVIS, a helpful concise voice assistant.")).put(JSONObject().put("role", "user").put("content", prompt)))
        val json = request("https://api.openai.com/v1/chat/completions", key, body, false)
        return json.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content").trim()
    }

    private fun askGemini(key: String, prompt: String): String {
        val body = JSONObject().put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt)))))
        val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"
        val conn = (URL(url).openConnection() as HttpURLConnection)
        try {
            conn.requestMethod = "POST"; conn.connectTimeout = 20000; conn.readTimeout = 30000
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("x-goog-api-key", key)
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
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, listOf("OpenAI", "Gemini", "Both (ChatGPT + Gemini)"))
            setSelection(when (prefs.getString("provider", "OpenAI")) { "Gemini" -> 1; "Both" -> 2; else -> 0 })
        }
        val openAi = EditText(this).apply { hint = "OpenAI API key"; setText(prefs.getString("openai_key", "")); inputType = 129 }
        val gemini = EditText(this).apply { hint = "Gemini API key"; setText(prefs.getString("gemini_key", "")); inputType = 129 }
        val elevenKey = EditText(this).apply { hint = "ElevenLabs API key (optional)"; setText(prefs.getString("eleven_key", "")); inputType = 129 }
        val elevenVoice = EditText(this).apply { hint = "ElevenLabs Voice ID (optional)"; setText(prefs.getString("eleven_voice_id", "")) }
        val picoKey = EditText(this).apply { hint = "Picovoice AccessKey (hands-free wake word)"; setText(prefs.getString("picovoice_key", "")); inputType = 129 }
        box.addView(TextView(this).apply { text = "AI provider"; setTextColor(Color.WHITE) }); box.addView(provider)
        box.addView(openAi); box.addView(gemini)
        box.addView(TextView(this).apply { text = "REALISTIC VOICE • ELEVENLABS"; setTextColor(Color.CYAN); setPadding(0, 18, 0, 4) })
        box.addView(elevenKey); box.addView(elevenVoice)
        box.addView(TextView(this).apply { text = "HANDS-FREE WAKE WORD"; setTextColor(Color.CYAN); setPadding(0, 18, 0, 4) })
        box.addView(picoKey)
        box.addView(TextView(this).apply { text = "ElevenLabs needs an API key and a voice ID. Leave blank to use the phone voice."; setTextColor(Color.LTGRAY); textSize = 12f })
        box.addView(TextView(this).apply {
            text = "VOICE STYLE: Natural Indian male • warm • clear • conversational"
            setTextColor(Color.rgb(155, 210, 225)); textSize = 12f; setPadding(0, dp(8), 0, dp(4))
        })
        val dialog = AlertDialog.Builder(this).setTitle("JARVIS SETTINGS").setView(box)
            .setPositiveButton("SAVE", null)
            .setNeutralButton("TEST VOICE", null)
            .setNegativeButton("CANCEL", null).create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                prefs.edit().putString("provider", when (provider.selectedItemPosition) { 1 -> "Gemini"; 2 -> "Both"; else -> "OpenAI" })
                    .putString("openai_key", openAi.text.toString().trim())
                    .putString("gemini_key", gemini.text.toString().trim())
                    .putString("eleven_key", elevenKey.text.toString().trim())
                    .putString("eleven_voice_id", elevenVoice.text.toString().trim())
                    .putString("picovoice_key", picoKey.text.toString().trim()).apply()
                Toast.makeText(this, "Settings saved on this device.", Toast.LENGTH_LONG).show()
                dialog.dismiss()
            }
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                val key = elevenKey.text.toString().trim()
                val voice = elevenVoice.text.toString().trim()
                if (key.isBlank() || voice.isBlank()) {
                    Toast.makeText(this, "Enter ElevenLabs API key and Voice ID to test.", Toast.LENGTH_LONG).show()
                } else {
                    speakWithElevenLabs("Hello! Main JARVIS hoon. Aapka personal AI assistant. Bataiye, main aaj aapki kya madad kar sakta hoon?", key, voice)
                }
            }
        }
        dialog.show()
    }

    private fun toggleWakeWord() {
        if (wakeManager != null) {
            try { wakeManager?.stop(); wakeManager?.delete() } catch (_: Exception) {}
            wakeManager = null
            status.text = "● HANDS-FREE OFF"
            return
        }
        val key = prefs.getString("picovoice_key", "")?.trim().orEmpty()
        if (key.isBlank()) {
            AlertDialog.Builder(this).setTitle("Enable hands-free JARVIS")
                .setMessage("A Picovoice AccessKey is required. Create one at console.picovoice.ai and add it in Settings.")
                .setPositiveButton("OPEN SETTINGS") { _, _ -> settings() }
                .setNegativeButton("CANCEL", null).show()
            return
        }
        if (android.os.Build.VERSION.SDK_INT >= 23 && checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(android.Manifest.permission.RECORD_AUDIO), 77)
            return
        }
        try {
            wakeManager = PorcupineManager.Builder().setAccessKey(key)
                .setKeyword(Porcupine.BuiltInKeyword.JARVIS)
                .build(this) {
                    runOnUiThread {
                        status.text = "● JARVIS ACTIVATED"
                        speak("Yes, I'm listening.")
                        listen()
                    }
                }
            wakeManager?.start()
            status.text = "● LISTENING FOR JARVIS"
            addLine("J.A.R.V.I.S", "Hands-free wake word active while the app remains open.")
        } catch (e: Exception) {
            wakeManager = null
            addLine("SYSTEM", "Wake word could not start: " + (e.message ?: "check AccessKey and microphone permission"))
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 77) {
            if (grantResults.isNotEmpty() && grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) toggleWakeWord()
            else addLine("SYSTEM", "Microphone permission is required.")
        }
    }

    private fun listen() {
        try {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale("en", "IN"))
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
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
            tts.setPitch(0.72f)
            tts.setSpeechRate(0.86f)
            ttsReady = true
        }
    }

    private fun speak(text: String) {
        val key = prefs.getString("eleven_key", "")?.trim().orEmpty()
        val voiceId = prefs.getString("eleven_voice_id", "")?.trim().orEmpty()
        if (key.isNotBlank() && voiceId.isNotBlank()) {
            speakWithElevenLabs(text, key, voiceId)
        } else if (ttsReady) {
            runOnUiThread { tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jarvis_reply") }
        }
    }

    private fun speakWithElevenLabs(text: String, key: String, voiceId: String) {
        thread {
            try {
                val url = URL("https://api.elevenlabs.io/v1/text-to-speech/$voiceId?output_format=mp3_44100_128")
                val conn = url.openConnection() as HttpURLConnection
                try {
                    conn.requestMethod = "POST"
                    conn.connectTimeout = 20000
                    conn.readTimeout = 60000
                    conn.setRequestProperty("xi-api-key", key)
                    conn.setRequestProperty("Content-Type", "application/json")
                    conn.setRequestProperty("Accept", "audio/mpeg")
                    conn.doOutput = true
                    val body = JSONObject()
                        .put("text", text.take(4500))
                        .put("model_id", "eleven_multilingual_v2")
                        .put("voice_settings", JSONObject()
                            .put("stability", 0.55)
                            .put("similarity_boost", 0.78)
                            .put("style", 0.15)
                            .put("use_speaker_boost", true))
                    conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                    if (conn.responseCode !in 200..299) {
                        val error = conn.errorStream?.bufferedReader()?.use { it.readText() } ?: "HTTP ${conn.responseCode}"
                        throw Exception("ElevenLabs ${conn.responseCode}: $error")
                    }
                    val audioFile = File(cacheDir, "jarvis_reply.mp3")
                    conn.inputStream.use { source -> audioFile.outputStream().use { target -> source.copyTo(target) } }
                    runOnUiThread {
                        try {
                            val player = MediaPlayer()
                            player.setDataSource(audioFile.absolutePath)
                            player.setOnCompletionListener { it.release() }
                            player.setOnErrorListener { mp, _, _ -> mp.release(); false }
                            player.prepareAsync()
                            player.setOnPreparedListener { it.start() }
                        } catch (e: Exception) {
                            addLine("VOICE", "Audio playback failed: ${e.message ?: "unknown error"}. Using phone voice.")
                            if (ttsReady) tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jarvis_reply")
                        }
                    }
                } finally { conn.disconnect() }
            } catch (e: Exception) {
                addLine("VOICE", "ElevenLabs unavailable: ${e.message ?: "check API key, Voice ID and internet"}. Using phone voice.")
                if (ttsReady) runOnUiThread { tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jarvis_reply") }
            }
        }
    }

    override fun onDestroy() {
        try { wakeManager?.stop(); wakeManager?.delete() } catch (_: Exception) {}
        wakeManager = null
        if (::tts.isInitialized) { tts.stop(); tts.shutdown() }
        super.onDestroy()
    }
}

 
private class JarvisOrbView(context: android.content.Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var rotation = 0f
    private val cyan = Color.rgb(0, 220, 255)
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val radius = minOf(width, height) * 0.27f
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.5f
        paint.color = Color.argb(75, 0, 220, 255)
        canvas.drawCircle(cx, cy, radius * 1.48f, paint)
        canvas.drawCircle(cx, cy, radius * 1.7f, paint)
        val bounds = RectF(cx-radius*1.25f, cy-radius*1.25f, cx+radius*1.25f, cy+radius*1.25f)
        paint.color = cyan
        paint.strokeWidth = 2.4f
        canvas.save()
        canvas.rotate(rotation, cx, cy)
        canvas.drawArc(bounds, 15f, 105f, false, paint)
        canvas.drawArc(bounds, 195f, 105f, false, paint)
        canvas.restore()
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(32, 0, 220, 255)
        canvas.drawCircle(cx, cy, radius, paint)
        paint.color = cyan
        paint.setShadowLayer(25f, 0f, 0f, cyan)
        canvas.drawCircle(cx, cy, radius * .42f, paint)
        paint.clearShadowLayer()
        paint.color = Color.WHITE
        canvas.drawCircle(cx, cy, radius * .12f, paint)
        rotation = (rotation + 1.8f) % 360f
        postInvalidateDelayed(32)
    }
}
