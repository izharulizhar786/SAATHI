package com.saathi.assistant

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { SaathiApp() }
    }
}

data class ChatMessage(val role: String, val text: String)

private val navy = Color(0xFF063B46)
private val teal = Color(0xFF087E83)
private val pale = Color(0xFFF1F7F8)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaathiApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("saathi_settings", Context.MODE_PRIVATE) }
    var serverUrl by remember { mutableStateOf(prefs.getString("server_url", "http://10.0.2.2:8000") ?: "") }
    var language by remember { mutableStateOf("hi-IN") }
    var input by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Ready") }
    val messages = remember {
        mutableStateListOf(
            ChatMessage("model", "Namaste! Main SAATHI hoon. Aap Hindi, Hinglish ya English mein bolkar ya likhkar sawal pooch sakte hain. Main simple steps mein madad karunga.")
        )
    }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(Unit) {
        val engine = TextToSpeech(context) { }
        tts = engine
        onDispose { engine.stop(); engine.shutdown() }
    }

    fun speak(text: String) {
        val locale = if (language == "en-US") Locale.US else Locale("hi", "IN")
        tts?.language = locale
        tts?.speak(text.take(3500), TextToSpeech.QUEUE_FLUSH, null, "saathi_reply")
    }

    suspend fun sendMessage(text: String) {
        val clean = text.trim()
        if (clean.isEmpty() || loading) return
        messages.add(ChatMessage("user", clean))
        input = ""
        loading = true
        status = "SAATHI soch raha hai..."
        try {
            val history = JSONArray()
            messages.dropLast(1).takeLast(12).forEach { m ->
                history.put(JSONObject().put("role", if (m.role == "user") "user" else "model").put("text", m.text))
            }
            val payload = JSONObject()
                .put("message", clean)
                .put("history", history)
                .put("language", language)
            val body = withContext(Dispatchers.IO) {
                val client = OkHttpClient.Builder()
                    .connectTimeout(15, TimeUnit.SECONDS)
                    .readTimeout(100, TimeUnit.SECONDS)
                    .writeTimeout(20, TimeUnit.SECONDS)
                    .build()
                val req = Request.Builder()
                    .url(serverUrl.trimEnd('/') + "/chat")
                    .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()
                client.newCall(req).execute().use { response ->
                    val raw = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        val detail = runCatching { JSONObject(raw).optString("detail") }.getOrDefault(raw)
                        throw Exception("Server ${response.code}: $detail")
                    }
                    JSONObject(raw).optString("reply", "Mujhe jawab nahi mila. Dobara try karein.")
                }
            }
            messages.add(ChatMessage("model", body))
            status = "Connected"
            speak(body)
        } catch (e: Exception) {
            val msg = when {
                e.message?.contains("timeout", true) == true ->
                    "Server se jawab aane mein der ho rahi hai. Laptop par backend aur internet connection check karein."
                e.message?.contains("Failed to connect", true) == true ->
                    "Backend se connection nahi ho raha. Server URL aur laptop ka Wi-Fi check karein."
                else -> "Connection issue: ${e.message ?: "Please try again."}"
            }
            messages.add(ChatMessage("model", msg))
            status = "Connection issue"
        } finally {
            loading = false
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) status = "Mic ready" else status = "Microphone permission required"
    }

    fun startVoice() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            status = "Speech recognition is not available on this phone"
            return
        }
        val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }
        recognizer.setRecognitionListener(object : android.speech.RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { status = "Sun raha hoon..." }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { status = "Processing..." }
            override fun onError(error: Int) { status = "Voice error ($error). Dobara try karein."; recognizer.destroy() }
            override fun onResults(results: Bundle?) {
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                recognizer.destroy()
                if (!spoken.isNullOrBlank()) {
                    input = spoken
                    scope.launch { sendMessage(spoken) }
                } else status = "Awaaz samajh nahi aayi."
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        recognizer.startListening(intent)
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }

    MaterialTheme(colorScheme = lightColorScheme(primary = teal, secondary = navy, background = pale)) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("SAATHI", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 25.sp)
                            Text("Aapka AI digital saathi", color = Color(0xFFD2ECEE), fontSize = 12.sp)
                        }
                    },
                    actions = {
                        IconButton(onClick = { showSettings = true }) {
                            Icon(Icons.Default.Settings, "Settings", tint = Color.White)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = navy)
                )
            },
            bottomBar = {
                Column(Modifier.fillMaxWidth().background(Color.White).navigationBarsPadding().imePadding().padding(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = input,
                            onValueChange = { input = it },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text("Yahan apna sawal likhein...") },
                            maxLines = 4,
                            shape = RoundedCornerShape(22.dp)
                        )
                        IconButton(onClick = { startVoice() }, modifier = Modifier.size(48.dp).background(pale, RoundedCornerShape(50))) {
                            Icon(Icons.Default.Mic, "Speak", tint = teal)
                        }
                        IconButton(
                            onClick = { scope.launch { sendMessage(input) } },
                            enabled = !loading && input.isNotBlank(),
                            modifier = Modifier.size(48.dp).background(teal, RoundedCornerShape(50))
                        ) {
                            Icon(Icons.Default.Send, "Send", tint = Color.White)
                        }
                    }
                    Text(status, color = Color.Gray, fontSize = 11.sp, modifier = Modifier.padding(start = 8.dp, top = 3.dp))
                }
            },
            containerColor = pale
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = language == "hi-IN", onClick = { language = "hi-IN" }, label = { Text("Hindi / Hinglish") })
                    FilterChip(selected = language == "en-US", onClick = { language = "en-US" }, label = { Text("English") })
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { messages.clear(); messages.add(ChatMessage("model", "Namaste! Main SAATHI hoon. Aap kya poochna chahenge?")) }) { Text("New chat") }
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(messages) { message ->
                        val user = message.role == "user"
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = if (user) Arrangement.End else Arrangement.Start) {
                            Surface(
                                color = if (user) Color(0xFFD6F3E8) else Color.White,
                                shape = RoundedCornerShape(20.dp),
                                shadowElevation = 1.dp,
                                modifier = Modifier.widthIn(max = 330.dp)
                            ) {
                                Column(Modifier.padding(15.dp)) {
                                    Text(if (user) "Aap" else "SAATHI", color = teal, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    Spacer(Modifier.height(5.dp))
                                    Text(message.text, color = Color(0xFF1D292B), fontSize = 16.sp, lineHeight = 23.sp)
                                    if (!user) {
                                        TextButton(onClick = { speak(message.text) }, contentPadding = PaddingValues(0.dp)) {
                                            Icon(Icons.Default.VolumeUp, null, tint = teal, modifier = Modifier.size(17.dp))
                                            Spacer(Modifier.width(5.dp))
                                            Text("Sunayein")
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (loading) item { Text("SAATHI jawab taiyar kar raha hai...", color = teal, modifier = Modifier.padding(8.dp)) }
                }
            }
        }

        if (showSettings) {
            AlertDialog(
                onDismissRequest = { showSettings = false },
                title = { Text("Backend settings") },
                text = {
                    Column {
                        Text("Laptop par chal rahe SAATHI backend ka URL daalein. Phone aur laptop same Wi-Fi par hone chahiye.")
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = serverUrl,
                            onValueChange = { serverUrl = it },
                            label = { Text("Backend URL") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                            singleLine = true
                        )
                        Spacer(Modifier.height(6.dp))
                        Text("Emulator: http://10.0.2.2:8000\nPhysical phone: http://LAPTOP-IP:8000", fontSize = 12.sp, color = Color.Gray)
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        prefs.edit().putString("server_url", serverUrl.trim()).apply()
                        showSettings = false
                    }) { Text("Save") }
                },
                dismissButton = { TextButton(onClick = { showSettings = false }) { Text("Cancel") } }
            )
        }
    }
}
