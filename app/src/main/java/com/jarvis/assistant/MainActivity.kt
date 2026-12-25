package com.jarvis.assistant

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.graphics.Color
import android.view.Gravity
import android.widget.*
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.concurrent.thread

class MainActivity : Activity(), TextToSpeech.OnInitListener {
 private lateinit var tts: TextToSpeech
 private lateinit var output: TextView
 private lateinit var input: EditText
 private lateinit var apiKey: EditText
 private lateinit var provider: Spinner
 private var ttsReady = false

 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  tts = TextToSpeech(this, this)
  val root = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(22,28,22,20); setBackgroundColor(Color.rgb(5,12,25)) }
  root.addView(TextView(this).apply { text="J.A.R.V.I.S"; textSize=30f; setTextColor(Color.rgb(80,220,255)) })
  root.addView(TextView(this).apply { text="PERSONAL AI ASSISTANT  •  ONLINE / OFFLINE"; textSize=11f; setTextColor(Color.LTGRAY) })
  output = TextView(this).apply { text="Systems online. Hello, Sir.\n"; textSize=16f; setTextColor(Color.WHITE); setPadding(0,24,0,16) }
  val scroll = ScrollView(this); scroll.addView(output); root.addView(scroll, LinearLayout.LayoutParams(-1,0,1f))
  provider = Spinner(this)
  provider.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, listOf("OpenAI / ChatGPT API","Google Gemini API"))
  root.addView(provider)
  apiKey = EditText(this).apply { hint="API key (kept on this phone)"; setHintTextColor(Color.GRAY); setTextColor(Color.WHITE); setSingleLine(true) }; root.addView(apiKey)
  input = EditText(this).apply { hint="Ask JARVIS anything..."; setHintTextColor(Color.GRAY); setTextColor(Color.WHITE) }; root.addView(input)
  val row=LinearLayout(this).apply { gravity=Gravity.CENTER }
  row.addView(Button(this).apply { text="SEND"; setOnClickListener { sendMessage() } },LinearLayout.LayoutParams(0,-2,1f))
  row.addView(Button(this).apply { text="🎙 SPEAK"; setOnClickListener { listen() } },LinearLayout.LayoutParams(0,-2,1f))
  root.addView(row); setContentView(root)
 }
 override fun onInit(status:Int) { ttsReady=status==TextToSpeech.SUCCESS; if(ttsReady){tts.language=Locale("en","IN");tts.setPitch(0.82f);tts.setSpeechRate(0.88f)} }
 private fun speak(s:String){output.append("\nJARVIS: "+s+"\n");if(ttsReady)tts.speak(s,TextToSpeech.QUEUE_FLUSH,null,"jarvis")}
 private fun sendMessage(){
  val q=input.text.toString().trim();if(q.isEmpty())return
  output.append("\nYOU: "+q+"\n");input.setText("")
  val low=q.lowercase(Locale.ROOT)
  if(low.contains("time")){speak("The time is "+java.text.SimpleDateFormat("hh:mm a",Locale.getDefault()).format(java.util.Date()));return}
  if(low.contains("date")||low.contains("day")){speak("Today is "+java.text.SimpleDateFormat("EEEE, dd MMMM yyyy",Locale.getDefault()).format(java.util.Date()));return}
  if(low.contains("hello")||low.contains("hi jarvis")){speak("Hello, Sir. How may I help you?");return}
  val secret=apiKey.text.toString().trim();if(secret.isEmpty()){speak("Add an API key for online AI. Offline date and time commands are available.");return}
  val gemini=provider.selectedItemPosition==1;speak("One moment, Sir.")
  thread {
   try {
    val endpoint=if(gemini) "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key="+secret else "https://api.openai.com/v1/chat/completions"
    val c=URL(endpoint).openConnection() as HttpURLConnection
    c.requestMethod="POST";c.connectTimeout=20000;c.readTimeout=30000;c.doOutput=true;c.setRequestProperty("Content-Type","application/json")
    if(!gemini)c.setRequestProperty("Authorization","Bearer "+secret)
    val body=if(gemini) JSONObject().put("contents",org.json.JSONArray().put(JSONObject().put("parts",org.json.JSONArray().put(JSONObject().put("text",q))))) else JSONObject().put("model","gpt-4o-mini").put("messages",org.json.JSONArray().put(JSONObject().put("role","user").put("content",q)))
    c.outputStream.use{it.write(body.toString().toByteArray(Charsets.UTF_8))}
    val stream=if(c.responseCode in 200..299)c.inputStream else c.errorStream
    val raw=stream.bufferedReader().use{it.readText()}
    if(c.responseCode !in 200..299)throw Exception("API error: "+raw)
    val j=JSONObject(raw)
    val answer=if(gemini)j.getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text") else j.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
    runOnUiThread{speak(answer)};c.disconnect()
   }catch(e:Exception){runOnUiThread{speak("Connection failed. Check internet and API key.")}}
  }
 }
 private fun listen(){try{val i=Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);i.putExtra(RecognizerIntent.EXTRA_LANGUAGE,"en-IN");startActivityForResult(i,42)}catch(e:Exception){speak("Speech recognition is unavailable.")}}
 @Deprecated("Legacy activity result")
 override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?){super.onActivityResult(requestCode,resultCode,data);if(requestCode==42&&resultCode==RESULT_OK){val s=data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull();if(s!=null){input.setText(s);sendMessage()}}}
 override fun onDestroy(){if(::tts.isInitialized){tts.stop();tts.shutdown()};super.onDestroy()}
}
