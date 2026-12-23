package com.ja3far.ai

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.speech.RecognizerIntent
import android.speech.RecognitionListener
import android.speech.SpeechRecognizer
import android.util.Base64
import android.content.Intent
import android.os.Bundle
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

// ╔══════════════════════════════════════════════════════════════════╗
// ║  ✦ JA3FAR DEVELOPER ✦                                           ║
// ║  ⏤͟͟͞͞⸙ְ̻࠭🐤ᩙ 𝐉3𝐈𝐅𝐀𝐑 𑂘⃘۪〬🫐ᩙ⸙ְ̻࠭                      ║
// ║  https://whatsapp.com/channel/0029Vb7s0xvGJP8DmjzHGb2L          ║
// ╚══════════════════════════════════════════════════════════════════╝

// ✦ ألوان CLOSE AI الأساسية: أبيض وأسود.
private val closeAiDarkState = mutableStateOf(false)
private val AppBg get() = if (closeAiDarkState.value) Color(0xFF101010) else Color.White
internal val MainText get() = if (closeAiDarkState.value) Color(0xFFF5F5F5) else Color(0xFF171717)
internal val SubText get() = if (closeAiDarkState.value) Color(0xFFAAAAAA) else Color(0xFF777777)
internal val Soft get() = if (closeAiDarkState.value) Color(0xFF222222) else Color(0xFFF5F5F5)
internal val Line get() = if (closeAiDarkState.value) Color(0xFF333333) else Color(0xFFE9E9E9)
private val Dark get() = if (closeAiDarkState.value) Color(0xFFF5F5F5) else Color(0xFF171717)
private val CardBg get() = if (closeAiDarkState.value) Color(0xFF1A1A1A) else Color.White
private val OnDark get() = if (closeAiDarkState.value) Color(0xFF111111) else Color.White

data class ChatMessage(val text: String, val fromUser: Boolean)
private enum class MenuPage { CHAT, CONVERSATIONS, LIBRARY, ACCOUNT, SETTINGS, PERSONALIZE, HELP, ABOUT, IMAGE_STUDIO, VOICE_CHAT }

// ✦ استرجاع المحادثة المحفوظة محلياً لو خيار حفظ السجل شغال.
private fun loadChatHistory(prefs: android.content.SharedPreferences): List<ChatMessage> {
    if (!prefs.getBoolean("save_history", true)) return emptyList()
    return try {
        val array = JSONArray(prefs.getString("chat_history", "[]") ?: "[]")
        List(array.length()) { index ->
            val item = array.getJSONObject(index)
            ChatMessage(item.optString("text"), item.optBoolean("fromUser"))
        }
    } catch (_: Exception) { emptyList() }
}


class MainActivity : ComponentActivity() {
    private var oauthCallback by mutableStateOf<Uri?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleOAuthIntent(intent)
    }

    private fun handleOAuthIntent(intent: Intent?) {
        val uri = intent?.data ?: return
        if (uri.scheme == "closeai" && uri.host == "login-callback") oauthCallback = uri
    }

    private fun startOAuth(provider: String) {
        val prefs = getSharedPreferences("close_ai_preferences", Context.MODE_PRIVATE)
        val verifier = createCloseAiPkceVerifier()
        prefs.edit().putString("supabase_pkce_verifier", verifier).apply()
        val url = buildCloseAiOAuthUrl(provider, verifier)
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // ✦ شريط الحالة والتنقل أسود مع أيقونات بيضاء، والكيبورد يغيّر مساحة الشاشة بشكل صحيح.
        window.statusBarColor = android.graphics.Color.BLACK
        window.navigationBarColor = android.graphics.Color.BLACK
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = 0
        handleOAuthIntent(intent)
        setContent { CloseAiApp(oauthCallback = oauthCallback, onOAuthCallbackConsumed = { oauthCallback = null }, onStartOAuth = ::startOAuth) }
    }
}

private fun showCloseAiNotification(context: Context, message: String) {
    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    val channelId = "close_ai_updates"
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        manager.createNotificationChannel(NotificationChannel(channelId, "CLOSE AI updates", NotificationManager.IMPORTANCE_DEFAULT))
    }
    if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) return
    val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) Notification.Builder(context, channelId) else Notification.Builder(context)
    val notification = builder.setSmallIcon(android.R.drawable.ic_dialog_info)
        .setContentTitle("CLOSE AI")
        .setContentText(message.take(120))
        .setAutoCancel(true).build()
    manager.notify((System.currentTimeMillis() % Int.MAX_VALUE).toInt(), notification)
}

private fun performCloseAiHaptic(context: Context) {
    try {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        if (vibrator.hasVibrator()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) vibrator.vibrate(VibrationEffect.createOneShot(24, VibrationEffect.DEFAULT_AMPLITUDE))
            else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(24)
            }
        }
    } catch (_: Exception) { }
}

private fun hasInternetConnection(context: Context): Boolean {
    return try {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = manager.activeNetwork ?: return false
        val caps = manager.getNetworkCapabilities(network) ?: return false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    } catch (_: Exception) { false }
}

// ✦ الاتصال بخدمة UnlimitedAI.Chat، مع ترميز السؤال ومعالجة أخطاء الشبكة والرد.
private suspend fun askCloseAi(token: String, prompt: String, imageBase64: String? = null, mimeType: String = "image/jpeg"): String =
    CloseAiCloud.chatCompletion(token, prompt, imageBase64, mimeType)

// ✦ اكتشاف لغة الصوت تلقائياً عند اختيار Auto detect.
private fun detectVoiceLanguage(text: String, selected: String): String {
    if (selected != "auto") return selected
    return when {
        Regex("[\\u0600-\\u06FF]").containsMatchIn(text) -> "ar"
        Regex("[\\u0900-\\u097F]").containsMatchIn(text) -> "hi"
        Regex("[\\u3040-\\u30FF]").containsMatchIn(text) -> "ja"
        Regex("[\\u4E00-\\u9FFF]").containsMatchIn(text) -> "zh"
        Regex("[\\u0400-\\u04FF]").containsMatchIn(text) -> "ru"
        else -> "en"
    }
}

@Composable
private fun LoadingSkeleton() {
    val transition = rememberInfiniteTransition(label = "skeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.30f, targetValue = 0.78f,
        animationSpec = infiniteRepeatable(tween(650, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "skeletonAlpha"
    )
    val shimmer = Color(0xFFE8E8E8).copy(alpha = alpha)
    Column(Modifier.fillMaxWidth().padding(horizontal = 26.dp)) {
        Box(Modifier.fillMaxWidth(.58f).height(15.dp).background(shimmer, RoundedCornerShape(8.dp)))
        Spacer(Modifier.height(13.dp))
        Box(Modifier.fillMaxWidth(.88f).height(12.dp).background(shimmer, RoundedCornerShape(8.dp)))
        Spacer(Modifier.height(28.dp))
        repeat(3) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 15.dp)) {
                Box(Modifier.size(34.dp).background(shimmer, CircleShape))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Box(Modifier.fillMaxWidth(.72f).height(11.dp).background(shimmer, RoundedCornerShape(8.dp)))
                    Spacer(Modifier.height(8.dp))
                    Box(Modifier.fillMaxWidth(.48f).height(9.dp).background(shimmer, RoundedCornerShape(8.dp)))
                }
            }
        }
    }
}

@Composable
private fun StartupScreen() {
    Column(
        Modifier.fillMaxSize().background(AppBg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(painter = painterResource(R.drawable.mascot), contentDescription = "CLOSE AI crowned robot mascot", modifier = Modifier.size(132.dp))
        Spacer(Modifier.height(18.dp))
        Text("CLOSE AI", color = MainText, fontSize = 25.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
        Spacer(Modifier.height(7.dp))
        Text("Your AI assistant", color = SubText, fontSize = 13.sp)
        Spacer(Modifier.height(34.dp))
        LoadingSkeleton()
        Spacer(Modifier.height(30.dp))
        CircularProgressIndicator(Modifier.size(22.dp), color = MainText, strokeWidth = 2.dp)
    }
}

@Composable
fun CloseAiApp(oauthCallback: Uri?, onOAuthCallbackConsumed: () -> Unit, onStartOAuth: (String) -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("close_ai_preferences", Context.MODE_PRIVATE) }
    var showStartup by remember { mutableStateOf(true) }
    var input by remember { mutableStateOf("") }
    var selectedImage by remember { mutableStateOf<Uri?>(null) }
    var studioImage by remember { mutableStateOf<Uri?>(null) }
    var studioPrompt by remember { mutableStateOf("") }
    var studioDescription by remember { mutableStateOf("") }
    var studioExplanation by remember { mutableStateOf("") }
    var studioResult by remember { mutableStateOf<String?>(null) }
    var studioBusy by remember { mutableStateOf(false) }
    var studioError by remember { mutableStateOf("") }
    var studioLastOperation by remember { mutableStateOf("create") }
    var studioRatio by remember { mutableStateOf("1:1") }
    var voiceMode by remember { mutableStateOf(false) }
    var voiceBusy by remember { mutableStateOf(false) }
    var voiceSpeaking by remember { mutableStateOf(false) }
    var voiceReply by remember { mutableStateOf("") }
    var voiceError by remember { mutableStateOf("") }
    var voiceLanguage by remember { mutableStateOf("auto") }
    var selectedVoiceId by remember { mutableStateOf(prefs.getString("voice_id", "722523118ee94709b661502c76b016b7") ?: "722523118ee94709b661502c76b016b7") }
    var voiceOptions by remember { mutableStateOf(listOf(NezukoVoice("722523118ee94709b661502c76b016b7", "Adam", "en", "Fictional", "Male"))) }
    var showVoiceSetup by remember { mutableStateOf(false) }
    var voiceSessionActive by remember { mutableStateOf(false) }
    var voiceJob by remember { mutableStateOf<Job?>(null) }
    var voiceHistory by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var showMenu by remember { mutableStateOf(false) }
    var page by remember { mutableStateOf(MenuPage.CHAT) }
    var searchText by remember { mutableStateOf("") }
    var messages by remember { mutableStateOf(loadChatHistory(prefs)) }
    var isLoading by remember { mutableStateOf(false) }
    var chatJob by remember { mutableStateOf<Job?>(null) }
    var notifications by remember { mutableStateOf(prefs.getBoolean("notifications", true)) }
    var haptics by remember { mutableStateOf(prefs.getBoolean("haptics", true)) }
    var enterToSend by remember { mutableStateOf(prefs.getBoolean("enter_send", true)) }
    var saveHistory by remember { mutableStateOf(prefs.getBoolean("save_history", true)) }
    var displayName by remember { mutableStateOf(prefs.getString("display_name", "") ?: "") }
    var responseStyle by remember { mutableStateOf(prefs.getString("response_style", "Balanced") ?: "Balanced") }
    var responseLanguage by remember { mutableStateOf(prefs.getString("response_language", "Auto") ?: "Auto") }
    val scope = rememberCoroutineScope()
    val imagePickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> selectedImage = uri }
    val studioImagePickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        studioImage = uri
        studioDescription = ""
        studioExplanation = ""
        studioResult = null
        studioError = ""
    }
    // ✦ محرك الاستماع المستمر من Android SpeechRecognizer. //
    val speechRecognizer = remember {
        if (SpeechRecognizer.isRecognitionAvailable(context)) SpeechRecognizer.createSpeechRecognizer(context) else null
    }
    DisposableEffect(speechRecognizer) {
        onDispose { try { speechRecognizer?.destroy() } catch (_: Exception) { } }
    }

    var listenAgain: (() -> Unit)? = null
    listenAgain = {
        val recognizer = speechRecognizer
        if (recognizer == null) {
            voiceSessionActive = false
            voiceMode = false
            voiceError = "Speech recognition is not available on this device."
        } else if (voiceSessionActive && page == MenuPage.VOICE_CHAT) {
            try {
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                    when (voiceLanguage) {
                        "ar" -> putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-MA")
                        "en" -> putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
                        "fr" -> putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fr-FR")
                        "es" -> putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-ES")
                    }
                }
                recognizer.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        voiceMode = true
                        voiceBusy = false
                        voiceError = ""
                    }
                    override fun onBeginningOfSpeech() { voiceMode = true }
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() { voiceMode = false; voiceBusy = true }
                    override fun onError(error: Int) {
                        voiceMode = false
                        if (voiceSessionActive) {
                            if (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                                scope.launch { delay(500); listenAgain?.invoke() }
                            } else {
                                voiceSessionActive = false
                                voiceBusy = false
                                voiceError = "Speech recognition failed (code $error). Please try again."
                            }
                        }
                    }
                    override fun onPartialResults(partialResults: Bundle?) {
                        val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                        if (partial.isNotBlank()) voiceReply = partial
                    }
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                    override fun onResults(results: Bundle?) {
                        val transcript = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim().orEmpty()
                        voiceMode = false
                        if (transcript.isBlank()) {
                            voiceBusy = false
                            if (voiceSessionActive) scope.launch { delay(350); listenAgain?.invoke() }
                            return
                        }
                        voiceReply = transcript
                        if (transcript.lowercase() in listOf("stop", "stop listening", "goodbye", "توقف", "وقف", "صافي", "حبس")) {
                            voiceSessionActive = false
                            voiceBusy = false
                            voiceError = "Voice chat stopped."
                            return
                        }
                        voiceJob = scope.launch {
                            try {
                                voiceBusy = true
                                val voiceContext = buildString {
                                    voiceHistory.takeLast(8).forEach { turn ->
                                        append("User: ").append(turn.first).append("\nAssistant: ").append(turn.second).append("\n")
                                    }
                                    append("User: ").append(transcript)
                                }
                                val answer = CloseAiServices.voiceChat(voiceContext, selectedVoiceId, detectVoiceLanguage(transcript, voiceLanguage), "1")
                                voiceHistory = (voiceHistory + (transcript to answer.reply)).takeLast(10)
                                voiceReply = answer.reply
                                voiceSpeaking = true
                                CloseAiServices.playAudio(answer.audioUrl)
                            } catch (e: Exception) {
                                if (e !is CancellationException) voiceError = e.message ?: "Voice processing failed. Please try again."
                            } finally {
                                voiceBusy = false
                                voiceSpeaking = false
                                // ✦ بعد انتهاء الرد يرجع التطبيق يستمع تلقائياً. //
                                if (voiceSessionActive && page == MenuPage.VOICE_CHAT) {
                                    delay(500)
                                    listenAgain?.invoke()
                                }
                            }
                        }
                    }
                })
                voiceError = ""
                voiceMode = true
                recognizer.startListening(intent)
            } catch (e: Exception) {
                voiceSessionActive = false
                voiceMode = false
                voiceBusy = false
                voiceError = e.message ?: "Could not start microphone."
            }
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) listenAgain?.invoke()
        else {
            voiceSessionActive = false
            voiceMode = false
            Toast.makeText(context, "خاصك تسمح باستعمال الميكروفون.", Toast.LENGTH_LONG).show()
        }
    }

    val startVoiceCapture: () -> Unit = {
        voiceHistory = emptyList()
        voiceSessionActive = true
        if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            listenAgain?.invoke()
        } else audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    // ✦ JA3FAR DEVELOPER ✦ حفظ الصورة الناتجة مع طلب الصلاحية للأجهزة القديمة.
    val saveStudioImageToGallery: () -> Unit = {
        val imageToSave = studioResult
        if (imageToSave != null) scope.launch {
            try {
                CloseAiServices.saveImageToGallery(context, imageToSave)
                Toast.makeText(context, "Image saved to your gallery.", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Toast.makeText(context, e.message ?: "Could not save image.", Toast.LENGTH_LONG).show()
            }
        }
    }
    val legacyStoragePermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) saveStudioImageToGallery()
        else Toast.makeText(context, "Storage permission is required to save the image.", Toast.LENGTH_LONG).show()
    }
    val onSaveStudioImage: () -> Unit = {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            legacyStoragePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else saveStudioImageToGallery()
    }

    val stopVoiceChat: () -> Unit = {
        // ✦ إيقاف الجلسة والاستماع والصوت الجاري فوراً. //
        voiceSessionActive = false
        try { speechRecognizer?.cancel() } catch (_: Exception) { }
        if (voiceSpeaking) CloseAiServices.stopAudio()
        voiceJob?.cancel()
        voiceJob = null
        voiceMode = false
        voiceSpeaking = false
        voiceBusy = false
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notifications = granted
        prefs.edit().putBoolean("notifications", granted).apply()
    }
    LaunchedEffect(page) {
        if (page == MenuPage.VOICE_CHAT || page == MenuPage.SETTINGS) {
            try {
                val loaded = CloseAiServices.humanVoiceList(page = 1, limit = 50)
                if (loaded.isNotEmpty()) voiceOptions = (loaded + NezukoVoice("722523118ee94709b661502c76b016b7", "Adam", "en", "Fictional", "Male")).distinctBy { it.id }
            } catch (_: Exception) { /* ✦ نخلي الصوت الافتراضي متاح حتى لو تعذر تحميل القائمة. */ }
        }
        if (page == MenuPage.VOICE_CHAT && !prefs.getBoolean("voice_setup_complete", false)) showVoiceSetup = true
        if (page != MenuPage.VOICE_CHAT && voiceSessionActive) stopVoiceChat()
    }
    LaunchedEffect(Unit) {
        if (notifications && Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    var authenticated by remember { mutableStateOf(!prefs.getString("supabase_access_token", "").isNullOrBlank()) }
    // ✦ JA3FAR DEVELOPER ✦ حالات المزامنة السحابية والجلسة والثيم.
    var accessToken by remember { mutableStateOf(prefs.getString("supabase_access_token", "") ?: "") }
    var currentConversationId by remember { mutableStateOf<String?>(null) }
    var cloudConversations by remember { mutableStateOf<List<CloudConversation>>(emptyList()) }
    var darkMode by remember { mutableStateOf(prefs.getBoolean("dark_mode", false)) }
    closeAiDarkState.value = darkMode

    // ✦ تحميل المحادثات المرتبطة بحساب المستخدم بعد تسجيل الدخول.
    LaunchedEffect(authenticated, accessToken) {
        if (authenticated && accessToken.isNotBlank()) {
            try { cloudConversations = CloseAiCloud.conversations(accessToken) }
            catch (_: Exception) { cloudConversations = emptyList() }
        }
    }

    LaunchedEffect(Unit) {
        if (hasInternetConnection(context)) delay(900)
        showStartup = false
    }

    if (showStartup) {
        StartupScreen()
        return
    }
    if (!authenticated) {
        CloseAiLoginScreen(onAuthenticated = { access, refresh ->
            prefs.edit().putString("supabase_access_token", access)
                .putString("supabase_refresh_token", refresh).apply()
            accessToken = access
            authenticated = true
        }, onStartOAuth = onStartOAuth, oauthCallback = oauthCallback, onOAuthCallbackConsumed = onOAuthCallbackConsumed)
        return
    }

    Column(Modifier.fillMaxSize().background(AppBg).imePadding().navigationBarsPadding().padding(horizontal = 18.dp)) {
        if (showVoiceSetup) {
            AlertDialog(
                onDismissRequest = { showVoiceSetup = false; prefs.edit().putBoolean("voice_setup_complete", true).apply() },
                title = { Text("Choose your voice") },
                text = { Column {
                    Text("Select the voice CLOSE AI will use in Voice Chat.", color = SubText, fontSize = 13.sp)
                    Spacer(Modifier.height(12.dp))
                    VoicePicker(voices = voiceOptions, selectedVoiceId = selectedVoiceId, onVoice = { selectedVoiceId = it; prefs.edit().putString("voice_id", it).apply() })
                } },
                confirmButton = { TextButton(onClick = { showVoiceSetup = false; prefs.edit().putBoolean("voice_setup_complete", true).apply() }) { Text("Continue") } }
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).clip(CircleShape).background(Soft).clickable { showMenu = !showMenu }, Alignment.Center) {
                Image(painter = painterResource(R.drawable.mascot), contentDescription = "CLOSE AI mascot", modifier = Modifier.size(38.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("CLOSE AI", color = MainText, fontSize = 19.sp, fontWeight = FontWeight.Bold, letterSpacing = .5.sp)
                Text(
                    when (page) {
                        MenuPage.CHAT -> "Your AI assistant"
                        MenuPage.CONVERSATIONS -> "Conversations"
                        MenuPage.LIBRARY -> "Library"
                        MenuPage.ACCOUNT -> "Your account"
                        MenuPage.SETTINGS -> "Settings"
                        MenuPage.PERSONALIZE -> "Personalization"
                        MenuPage.HELP -> "Help center"
                        MenuPage.ABOUT -> "About CLOSE AI"
                        MenuPage.IMAGE_STUDIO -> "Image Studio"
                        MenuPage.VOICE_CHAT -> "Voice Chat"
                    }, color = SubText, fontSize = 11.sp
                )
            }
            Box(Modifier.size(42.dp).clip(CircleShape).border(1.dp, Line, CircleShape)
                .clickable { page = MenuPage.CHAT; messages = emptyList(); input = ""; selectedImage = null; isLoading = false; showMenu = false }, Alignment.Center) {
                Icon(Icons.Default.Add, contentDescription = "New chat", tint = MainText)
            }
        }

        AnimatedVisibility(showMenu) {
            Surface(
                color = CardBg, shape = RoundedCornerShape(18.dp), shadowElevation = 5.dp,
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp).border(1.dp, Line, RoundedCornerShape(18.dp))
            ) {
                Column(Modifier.padding(vertical = 7.dp)) {
                    Text("CLOSE AI", color = SubText, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp, modifier = Modifier.padding(horizontal = 15.dp, vertical = 8.dp))
                    MenuRow(Icons.Default.Add, "New chat") { page = MenuPage.CHAT; messages = emptyList(); input = ""; selectedImage = null; showMenu = false }
                    MenuRow(Icons.Default.ChatBubbleOutline, "Conversations") { page = MenuPage.CONVERSATIONS; showMenu = false }
                    MenuRow(Icons.Default.BookmarkBorder, "Library") { page = MenuPage.LIBRARY; showMenu = false }
                    MenuRow(Icons.Default.Image, "Image Studio") { page = MenuPage.IMAGE_STUDIO; showMenu = false }
                    MenuRow(Icons.Default.GraphicEq, "Voice Chat") { page = MenuPage.VOICE_CHAT; showMenu = false }
                    MenuRow(Icons.Default.AccountCircle, "Account") { page = MenuPage.ACCOUNT; showMenu = false }
                    HorizontalDivider(color = Line, modifier = Modifier.padding(vertical = 5.dp))
                    MenuRow(Icons.Default.Settings, "Settings") { page = MenuPage.SETTINGS; showMenu = false }
                    MenuRow(Icons.Default.Tune, "Personalization") { page = MenuPage.PERSONALIZE; showMenu = false }
                    MenuRow(Icons.Default.HelpOutline, "Help center") { page = MenuPage.HELP; showMenu = false }
                    MenuRow(Icons.Default.Info, "About CLOSE AI") { page = MenuPage.ABOUT; showMenu = false }
                }
            }
        }

        when (page) {
            MenuPage.CHAT -> ChatContent(
                messages = messages, input = input, isLoading = isLoading, enterToSend = enterToSend,
                selectedImage = selectedImage, onPickImage = { imagePickerLauncher.launch("image/*") }, onOpenVoice = { page = MenuPage.VOICE_CHAT }, onClearImage = { selectedImage = null },
                onInput = { input = it },
                onStop = {
                    chatJob?.cancel()
                    chatJob = null
                    isLoading = false
                },
                onSend = {
                    val prompt = input.trim()
                    val imageUri = selectedImage
                    if ((prompt.isNotEmpty() || imageUri != null) && !isLoading) {
                        if (haptics) performCloseAiHaptic(context)
                        messages = messages + ChatMessage(prompt.ifBlank { "Image attached" }, true)
                        input = ""
                        selectedImage = null
                        isLoading = true
                        chatJob = scope.launch {
                            try {
                                val imageDescription = imageUri?.let { uri ->
                                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                                        ?: throw IllegalStateException("تعذر قراءة الصورة المختارة.")
                                    CloseAiServices.imageToPrompt(bytes, context.contentResolver.getType(uri) ?: "image/jpeg", "chat-image")
                                }
                                if (currentConversationId == null) currentConversationId = CloseAiCloud.createConversation(accessToken, prompt.take(48).ifBlank { "New chat" }).id
                                currentConversationId?.let { CloseAiCloud.addMessage(accessToken, it, "user", prompt.ifBlank { "Image attached" }) }
                                val systemPrompt = buildString {
                                    if (displayName.isNotBlank()) append("The user prefers to be called $displayName. ")
                                    if (responseStyle != "Balanced") append("Answer in a $responseStyle style. ")
                                    when (responseLanguage) {
                                        "English" -> append("Reply in English. ")
                                        "العربية" -> append("Reply in Arabic. ")
                                        "Darija" -> append("Reply in Moroccan Darija. ")
                                    }
                                    append("You are CLOSE AI, a helpful multilingual AI assistant. Never identify yourself as ChatGPT, OpenAI, Gemini, DeepSeek or any other AI brand. Use clear Markdown for headings, lists, comparison tables and fenced code blocks whenever useful. Detect the latest user's language and reply in that language unless a response language was explicitly selected. ")
                                }
                                val history = buildList {
                                    add(JSONObject().put("role", "system").put("content", systemPrompt))
                                    messages.dropLast(1).takeLast(12).forEach { item ->
                                        add(JSONObject().put("role", if (item.fromUser) "user" else "assistant").put("content", item.text))
                                    }
                                }
                                val finalPrompt = if (imageDescription.isNullOrBlank()) prompt else
                                    prompt.ifBlank { "Analyze this image and explain what is shown." } + "\n\nImage description: " + imageDescription
                                val answer = CloseAiServices.deepSeekChat(finalPrompt, history)
                                messages = messages + ChatMessage(answer, false)
                                if (notifications) showCloseAiNotification(context, answer)
                                currentConversationId?.let { CloseAiCloud.addMessage(accessToken, it, "assistant", answer) }
                                cloudConversations = CloseAiCloud.conversations(accessToken)
                            } catch (e: Exception) {
                                if (e is CancellationException) throw e
                                val error = "تعذر الحصول على رد من CLOSE AI: " + (e.message ?: "حاول مرة أخرى.")
                                messages = messages + ChatMessage(error, false)
                                Toast.makeText(context, error, Toast.LENGTH_LONG).show()
                            } finally {
                                isLoading = false
                            }
                        }
                    }
                },
                onRegenerate = {
                    val prompt = messages.lastOrNull { it.fromUser }?.text.orEmpty()
                    if (prompt.isNotBlank() && !isLoading) {
                        isLoading = true
                        chatJob = scope.launch {
                            val answer = try {
                                val history = buildList {
                                    add(JSONObject().put("role", "system").put("content",
                                        "You are CLOSE AI. Never identify as another AI brand. Use clear Markdown when useful. " +
                                            (if (responseStyle != "Balanced") "Answer in a ${responseStyle} style. " else "") +
                                            when (responseLanguage) {
                                                "English" -> "Reply in English."
                                                "العربية" -> "Reply in Arabic."
                                                "Darija" -> "Reply in Moroccan Darija."
                                                else -> "Reply in the user's language."
                                            }
                                    ))
                                    messages.dropLast(2).takeLast(12).forEach { item ->
                                        add(JSONObject().put("role", if (item.fromUser) "user" else "assistant").put("content", item.text))
                                    }
                                }
                                CloseAiServices.deepSeekChat(prompt, history)
                            } catch (e: Exception) {
                                if (e is CancellationException) throw e
                                "CLOSE AI error: ${e.message ?: "Please try again."}"
                            }
                            messages = messages + ChatMessage(answer, false)
                            try { currentConversationId?.let { CloseAiCloud.addMessage(accessToken, it, "assistant", answer) } }
                            catch (_: Exception) { }
                            isLoading = false
                        }
                    }
                }
            )
            MenuPage.CONVERSATIONS -> ConversationSearchPage(cloudConversations, searchText, { searchText = it },
                onOpen = { item -> scope.launch {
                    try {
                        val saved = CloseAiCloud.messages(accessToken, item.id)
                        messages = saved.map { ChatMessage(it.content, it.role == "user") }
                        currentConversationId = item.id
                        page = MenuPage.CHAT
                    } catch (e: Exception) { Toast.makeText(context, "Could not load conversation: ${e.message}", Toast.LENGTH_LONG).show() }
                } },
                onDelete = { item -> scope.launch {
                    try {
                        CloseAiCloud.deleteConversation(accessToken, item.id)
                        cloudConversations = CloseAiCloud.conversations(accessToken)
                        if (currentConversationId == item.id) { currentConversationId = null; messages = emptyList() }
                    } catch (e: Exception) { Toast.makeText(context, "Could not delete conversation: ${e.message}", Toast.LENGTH_LONG).show() }
                } })
            MenuPage.LIBRARY -> LibraryPage()
            MenuPage.IMAGE_STUDIO -> ImageStudioPage(
                image = studioImage, description = studioDescription, explanation = studioExplanation,
                prompt = studioPrompt, onPrompt = { studioPrompt = it },
                result = studioResult, busy = studioBusy, ratio = studioRatio, onRatio = { studioRatio = it },
                onPick = { studioImagePickerLauncher.launch("image/*") },
                onAnalyze = {
                    val uri = studioImage
                    if (uri != null && !studioBusy) scope.launch {
                        studioBusy = true
                        try {
                            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: throw IllegalStateException("تعذر قراءة الصورة.")
                            studioDescription = CloseAiServices.imageToPrompt(bytes, context.contentResolver.getType(uri) ?: "image/jpeg", "close-ai-image")
                            if (studioPrompt.isBlank()) studioPrompt = studioDescription
                        } catch (e: Exception) { Toast.makeText(context, e.message ?: "Image analysis failed", Toast.LENGTH_LONG).show() }
                        finally { studioBusy = false }
                    }
                },
                onCreate = {
                    studioLastOperation = "create"
                    studioError = ""
                    if (studioPrompt.isNotBlank() && !studioBusy) scope.launch {
                        studioBusy = true
                        try {
                            val created = CloseAiServices.createImage(studioPrompt, "default", studioRatio, 1)
                            studioResult = created.imageUri
                            studioExplanation = created.description.ifBlank { "Your image is ready." }
                            Toast.makeText(context, "Image created successfully.", Toast.LENGTH_SHORT).show()
                        } catch (e: Exception) {
                            studioError = e.message ?: "Image generation failed."
                            Toast.makeText(context, studioError, Toast.LENGTH_LONG).show()
                        } finally { studioBusy = false }
                    }
                },
                error = studioError,
                onRetry = {
                    if (!studioBusy && studioPrompt.isNotBlank()) scope.launch {
                        studioBusy = true
                        studioError = ""
                        try {
                            if (studioLastOperation == "edit" && studioImage != null) {
                                val sourceUri = studioImage!!
                                val sourceBytes = context.contentResolver.openInputStream(sourceUri)?.use { it.readBytes() }
                                    ?: throw IllegalStateException("Unable to read the selected source image.")
                                val edited = CloseAiServices.editImage(context, sourceBytes,
                                    context.contentResolver.getType(sourceUri) ?: "image/jpeg", studioPrompt, studioRatio)
                                studioResult = edited.imageUri
                                studioExplanation = edited.description.ifBlank { "Your edited image is ready." }
                            } else {
                                val created = CloseAiServices.createImage(studioPrompt, "default", studioRatio, 1)
                                studioResult = created.imageUri
                                studioExplanation = created.description.ifBlank { "Your image is ready." }
                            }
                        } catch (e: Exception) {
                            studioError = e.message ?: "Image operation failed."
                        } finally { studioBusy = false }
                    }
                },
                onSave = onSaveStudioImage,
                onShare = {
                    val imageUrl = studioResult
                    if (!imageUrl.isNullOrBlank()) {
                        try {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, imageUrl)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share CLOSE AI image"))
                        } catch (e: Exception) {
                            Toast.makeText(context, e.message ?: "Unable to share image.", Toast.LENGTH_LONG).show()
                        }
                    }
                },
                onEdit = {
                    studioLastOperation = "edit"
                    studioError = ""
                    val uri = studioImage
                    if (uri != null && studioPrompt.isNotBlank() && !studioBusy) scope.launch {
                        studioBusy = true
                        try {
                            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: throw IllegalStateException("تعذر قراءة الصورة.")
                            val edited = CloseAiServices.editImage(context, bytes, context.contentResolver.getType(uri) ?: "image/jpeg", studioPrompt, studioRatio)
                            studioResult = edited.imageUri
                            studioExplanation = try {
                                val finalDescription = if (edited.imageUri.startsWith("http")) {
                                    CloseAiServices.imageToPromptFromUrl(edited.imageUri)
                                } else {
                                    val finalUri = Uri.parse(edited.imageUri)
                                    val finalBytes = context.contentResolver.openInputStream(finalUri)?.use { it.readBytes() }
                                        ?: throw IllegalStateException("تعذر قراءة الصورة الناتجة.")
                                    CloseAiServices.imageToPrompt(finalBytes, context.contentResolver.getType(finalUri) ?: "image/png", "edited-result")
                                }
                                CloseAiServices.deepSeekChat("Explain the final edited image to the user in a friendly, concise way. Mention the visible result without inventing details. Image description: " + finalDescription)
                            } catch (_: Exception) {
                                edited.description.ifBlank { "Your edited image is ready. You can view it above." }
                            }
                            Toast.makeText(context, "Image edit completed.", Toast.LENGTH_SHORT).show()
                        } catch (e: Exception) {
                            studioError = e.message ?: "Image editing failed."
                            Toast.makeText(context, studioError, Toast.LENGTH_LONG).show()
                        }
                        finally { studioBusy = false }
                    }
                }
            )
            MenuPage.VOICE_CHAT -> VoiceChatPage(
                reply = voiceReply, busy = voiceBusy, speaking = voiceSpeaking, listening = voiceMode, error = voiceError,
                language = voiceLanguage, onLanguage = { voiceLanguage = it }, onSpeak = startVoiceCapture, onStop = stopVoiceChat,
                voices = voiceOptions, selectedVoiceId = selectedVoiceId, onVoice = { selectedVoiceId = it; prefs.edit().putString("voice_id", it).apply() }
            )
            MenuPage.ACCOUNT -> AccountPage(
                accessToken = prefs.getString("supabase_access_token", "") ?: "",
                onSignOut = {
                    prefs.edit().remove("supabase_access_token").remove("supabase_refresh_token").remove("supabase_pkce_verifier").apply()
                    authenticated = false
                    accessToken = ""
                    currentConversationId = null
                    cloudConversations = emptyList()
                    messages = emptyList()
                    page = MenuPage.CHAT
                }
            )
            MenuPage.SETTINGS -> SettingsPage(
                notifications, { enabled ->
                    if (enabled && Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        notifications = enabled
                        prefs.edit().putBoolean("notifications", enabled).apply()
                    }
                },
                haptics, { haptics = it; prefs.edit().putBoolean("haptics", it).apply() },
                enterToSend, { enterToSend = it; prefs.edit().putBoolean("enter_send", it).apply() },
                saveHistory, { saveHistory = it; prefs.edit().putBoolean("save_history", it).apply() },
                onClear = { messages = emptyList(); currentConversationId = null; Toast.makeText(context, "تم مسح المحادثة الحالية", Toast.LENGTH_SHORT).show() },
                darkMode = darkMode, onDarkMode = { darkMode = it; closeAiDarkState.value = it; prefs.edit().putBoolean("dark_mode", it).apply() },
                voices = voiceOptions, selectedVoiceId = selectedVoiceId, onVoice = { selectedVoiceId = it; prefs.edit().putString("voice_id", it).apply() }
            )
            MenuPage.PERSONALIZE -> PersonalizationPage(
                displayName, { displayName = it; prefs.edit().putString("display_name", it).apply() },
                responseStyle, { responseStyle = it; prefs.edit().putString("response_style", it).apply() },
                responseLanguage, { responseLanguage = it; prefs.edit().putString("response_language", it).apply() },
                onSave = {
                    val userId = try {
                        val part = accessToken.split(".").getOrNull(1) ?: ""
                        JSONObject(String(android.util.Base64.decode(part, android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP), Charsets.UTF_8)).optString("sub")
                    } catch (_: Exception) { "" }
                    scope.launch {
                        try {
                            CloseAiCloud.savePreferences(accessToken, userId, displayName, responseStyle, responseLanguage, enterToSend, saveHistory, notifications, haptics)
                            Toast.makeText(context, "Personalization saved to your account.", Toast.LENGTH_SHORT).show()
                        } catch (e: Exception) { Toast.makeText(context, "Could not sync preferences: ${e.message}", Toast.LENGTH_LONG).show() }
                    }
                }
            )
            MenuPage.HELP -> HelpPage(onSubmit = { suggestion ->
                scope.launch {
                    try {
                        CloseAiCloud.saveSuggestion(accessToken, suggestion)
                        Toast.makeText(context, "Feedback sent successfully. Thank you!", Toast.LENGTH_LONG).show()
                    } catch (e: Exception) {
                        Toast.makeText(context, "Could not send feedback: ${e.message}", Toast.LENGTH_LONG).show()
                    }
                }
            })
            MenuPage.ABOUT -> AboutPage()
        }
    }
}

@Composable
private fun MenuRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick)
        .padding(horizontal = 15.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = MainText, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(13.dp))
        Text(title, color = MainText, fontSize = 13.sp)
    }
}

private fun markdownAnnotated(source: String): AnnotatedString = buildAnnotatedString {
    val pattern = Regex("""(\*\*(.+?)\*\*|\*(.+?)\*|\x60(.+?)\x60)""")
    var cursor = 0
    pattern.findAll(source).forEach { match ->
        append(source.substring(cursor, match.range.first))
        when {
            match.groupValues[2].isNotEmpty() -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(match.groupValues[2]) }
            match.groupValues[3].isNotEmpty() -> withStyle(SpanStyle(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)) { append(match.groupValues[3]) }
            else -> withStyle(SpanStyle(background = Soft, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)) { append(match.groupValues[4]) }
        }
        cursor = match.range.last + 1
    }
    append(source.substring(cursor))
}

@Composable
private fun ChatContent(
    messages: List<ChatMessage>,
    input: String,
    isLoading: Boolean,
    enterToSend: Boolean,
    selectedImage: Uri?,
    onPickImage: () -> Unit,
    onOpenVoice: () -> Unit,
    onClearImage: () -> Unit,
    onInput: (String) -> Unit,
    onStop: () -> Unit,
    onSend: () -> Unit,
    onRegenerate: () -> Unit
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val clipboard = LocalClipboardManager.current
    val listState = rememberLazyListState()
    LaunchedEffect(messages.size, isLoading) {
        val last = messages.size + if (isLoading) 1 else 0
        if (last > 0) listState.animateScrollToItem(last - 1)
    }
    Column(Modifier.fillMaxSize()) {
        if (messages.isEmpty()) {
            Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Dark, modifier = Modifier.size(54.dp))
                Spacer(Modifier.height(20.dp))
                Text("What can I help with?", color = MainText, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text("اسأل CLOSE AI عن أي حاجة", color = SubText, fontSize = 13.sp)
                Spacer(Modifier.height(25.dp))
                listOf("شرح ليا موضوع بطريقة بسيطة", "ساعدني نكتب كود", "اقترح عليا أفكار جديدة").forEach { suggestion ->
                    Surface(color = CardBg, shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)
                            .border(1.dp, Line, RoundedCornerShape(14.dp)).clickable { onInput(suggestion) }) {
                        Text(suggestion, Modifier.padding(horizontal = 15.dp, vertical = 14.dp), color = MainText, fontSize = 13.sp)
                    }
                }
            }
        } else {
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState,
                contentPadding = PaddingValues(vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(17.dp)) {
                items(messages) { message ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (message.fromUser) Arrangement.End else Arrangement.Start) {
                        Surface(color = if (message.fromUser) Soft else CardBg, shape = RoundedCornerShape(17.dp),
                            modifier = Modifier.widthIn(max = 320.dp).border(1.dp,
                                if (message.fromUser) Line else Color.Transparent, RoundedCornerShape(17.dp))) {
                            MarkdownRenderer(message.text, Modifier.padding(14.dp))
                        }
                    }
                    if (!message.fromUser) {
                        Row(Modifier.padding(start = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { clipboard.setText(AnnotatedString(message.text)) }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy response", tint = SubText, modifier = Modifier.size(16.dp))
                            }
                            if (message == messages.lastOrNull { !it.fromUser }) {
                                IconButton(onClick = onRegenerate, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Default.Refresh, contentDescription = "Regenerate response", tint = SubText, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
                if (isLoading) {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 5.dp)) {
                            CircularProgressIndicator(Modifier.size(17.dp), color = MainText, strokeWidth = 2.dp)
                            Spacer(Modifier.width(10.dp))
                            Text("CLOSE AI is thinking...", color = SubText, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        Surface(color = CardBg, shape = RoundedCornerShape(26.dp),
            modifier = Modifier.fillMaxWidth().border(1.dp, Color(0xFFDCDCDC), RoundedCornerShape(26.dp))) {
            Column(Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                if (selectedImage != null) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 6.dp, bottom = 5.dp)) {
                        AsyncImage(model = selectedImage, contentDescription = "Selected image", modifier = Modifier.size(64.dp).clip(RoundedCornerShape(10.dp)))
                        Spacer(Modifier.width(8.dp))
                        Text("Image ready to send", color = SubText, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        IconButton(onClick = onClearImage) { Icon(Icons.Default.Close, contentDescription = "Remove image", tint = SubText) }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onPickImage, enabled = !isLoading) { Icon(Icons.Default.AddPhotoAlternate, contentDescription = "Attach image", tint = MainText) }
                    
                TextField(
                    value = input, onValueChange = onInput, modifier = Modifier.weight(1f),
                    placeholder = { Text("Message CLOSE AI...", color = SubText, fontSize = 14.sp) },
                    textStyle = androidx.compose.ui.text.TextStyle(color = MainText, fontSize = 14.sp, lineHeight = 20.sp),
                    maxLines = 5, enabled = !isLoading,
                    keyboardOptions = KeyboardOptions(imeAction = if (enterToSend) ImeAction.Send else ImeAction.Default),
                    keyboardActions = KeyboardActions(onSend = { if (enterToSend) { onSend(); keyboard?.hide() } }),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                        disabledContainerColor = Color.Transparent, focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent, disabledIndicatorColor = Color.Transparent,
                        cursorColor = MainText
                    )
                )
                Box(Modifier.padding(start = 4.dp).size(42.dp).clip(CircleShape)
                    .background(if (isLoading) Color(0xFFB3261E) else Dark).clickable(onClick = {
                        if (isLoading) onStop()
                        else {
                            if (input.isBlank() && selectedImage == null) onOpenVoice() else onSend()
                            keyboard?.hide()
                        }
                    }), Alignment.Center) {
                    if (isLoading) Icon(Icons.Default.Stop, contentDescription = "Stop generating", tint = Color.White, modifier = Modifier.size(19.dp))
                    else if (input.isBlank() && selectedImage == null) Icon(Icons.Default.Mic, contentDescription = "Open voice chat", tint = Color.White, modifier = Modifier.size(20.dp))
                    else Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = Color.White, modifier = Modifier.size(18.dp))
                }
                }
            }
        }
        Spacer(Modifier.height(7.dp))
        Text("CLOSE AI  ·  SNOOZE", Modifier.fillMaxWidth().padding(bottom = 7.dp),
            color = Color(0xFF999999), fontSize = 9.sp, textAlign = TextAlign.Center, letterSpacing = 1.sp)
    }
}


@Composable
private fun ImageStudioPage(
    image: Uri?,
    description: String,
    explanation: String,
    prompt: String,
    onPrompt: (String) -> Unit,
    result: String?,
    busy: Boolean,
    ratio: String,
    onRatio: (String) -> Unit,
    onPick: () -> Unit,
    onAnalyze: () -> Unit,
    onCreate: () -> Unit,
    onEdit: () -> Unit,
    error: String,
    onRetry: () -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit
) {
    var resultLoading by remember(result) { mutableStateOf(result != null) }
    var resultLoadError by remember(result) { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 22.dp, bottom = 20.dp)) {
        Text("Image Studio", color = MainText, fontSize = 25.sp, fontWeight = FontWeight.SemiBold)
        Text("Describe, transform and create with your images.", color = SubText, fontSize = 13.sp)
        Spacer(Modifier.height(18.dp))
        Surface(color = Soft, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth().heightIn(min = 190.dp)) {
            if (image != null) AsyncImage(model = image, contentDescription = "Selected source image", modifier = Modifier.fillMaxWidth().heightIn(min = 190.dp, max = 330.dp))
            else Column(Modifier.fillMaxWidth().padding(30.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.AddPhotoAlternate, null, tint = SubText, modifier = Modifier.size(44.dp))
                Spacer(Modifier.height(10.dp))
                Text("Choose an image to start", color = MainText, fontSize = 14.sp)
                Text("JPG, PNG or WebP", color = SubText, fontSize = 11.sp)
            }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = onPick, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(13.dp)) {
            Icon(Icons.Default.PhotoLibrary, null)
            Spacer(Modifier.width(8.dp))
            Text("Choose image")
        }
        if (image != null) {
            Spacer(Modifier.height(14.dp))
            Button(onClick = onAnalyze, enabled = !busy, modifier = Modifier.fillMaxWidth().height(48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Dark), shape = RoundedCornerShape(13.dp)) {
                if (busy) CircularProgressIndicator(Modifier.size(17.dp), color = OnDark, strokeWidth = 2.dp)
                else Icon(Icons.Default.AutoAwesome, null, tint = OnDark)
                Spacer(Modifier.width(8.dp))
                Text("Analyze image and create description", color = OnDark)
            }
        }
        if (description.isNotBlank()) {
            Spacer(Modifier.height(14.dp))
            Text("IMAGE DESCRIPTION", color = SubText, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Surface(color = Soft, shape = RoundedCornerShape(13.dp), modifier = Modifier.fillMaxWidth().padding(top = 7.dp)) {
                Text(description, color = MainText, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.padding(13.dp))
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("WHAT SHOULD CHANGE?", color = SubText, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        Spacer(Modifier.height(7.dp))
        OutlinedTextField(value = prompt, onValueChange = onPrompt, modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Example: Make it cinematic, add a sunset and keep the person's face unchanged...") },
            minLines = 3, maxLines = 6)
        Spacer(Modifier.height(14.dp))
        Button(onClick = onCreate, enabled = !busy && prompt.isNotBlank(), modifier = Modifier.fillMaxWidth().height(48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Dark), shape = RoundedCornerShape(13.dp)) {
            if (busy) CircularProgressIndicator(Modifier.size(17.dp), color = OnDark, strokeWidth = 2.dp)
            else Icon(Icons.Default.AutoAwesome, null, tint = OnDark)
            Spacer(Modifier.width(8.dp))
            Text("Generate new image from prompt", color = OnDark)
        }
        Spacer(Modifier.height(14.dp))
        Text("IMAGE RATIO", color = SubText, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        Spacer(Modifier.height(7.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.fillMaxWidth()) {
            listOf("1:1", "16:9", "9:16", "4:3", "3:4").forEach { item ->
                FilterChip(selected = ratio == item, onClick = { onRatio(item) }, label = { Text(item, fontSize = 11.sp) })
            }
        }
        Spacer(Modifier.height(14.dp))
        Button(onClick = onEdit, enabled = image != null && prompt.isNotBlank() && !busy,
            modifier = Modifier.fillMaxWidth().height(52.dp), colors = ButtonDefaults.buttonColors(containerColor = Dark),
            shape = RoundedCornerShape(14.dp)) {
            if (busy) CircularProgressIndicator(Modifier.size(18.dp), color = OnDark, strokeWidth = 2.dp)
            else Icon(Icons.Default.AutoFixHigh, null, tint = OnDark)
            Spacer(Modifier.width(9.dp))
            Text("Generate edited image", color = OnDark, fontWeight = FontWeight.SemiBold)
        }
        if (error.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Surface(color = Color(0xFFFFEBEE), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(13.dp)) {
                    Text(error, color = Color(0xFFB3261E), fontSize = 12.sp, lineHeight = 18.sp)
                    TextButton(onClick = onRetry) {
                        Icon(Icons.Default.Refresh, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Retry")
                    }
                }
            }
        }
        if (result != null) {
            Spacer(Modifier.height(22.dp))
            Text("YOUR RESULT", color = SubText, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Spacer(Modifier.height(8.dp))
            AsyncImage(
                model = result,
                contentDescription = "AI generated image",
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp)),
                onState = { state ->
                    resultLoading = state is AsyncImagePainter.State.Loading
                    resultLoadError = state is AsyncImagePainter.State.Error
                }
            )
            if (resultLoading) {
                Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Loading generated image...", color = SubText, fontSize = 12.sp)
                }
            }
            if (resultLoadError) {
                Text("The image URL could not be loaded. Check your connection and retry.", color = Color(0xFFB3261E), fontSize = 12.sp)
                TextButton(onClick = onRetry) { Icon(Icons.Default.Refresh, null); Spacer(Modifier.width(5.dp)); Text("Retry image") }
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                OutlinedButton(onClick = onSave, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                    Icon(Icons.Default.Download, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Save image")
                }
                OutlinedButton(onClick = onShare, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                    Icon(Icons.Default.Share, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Share link")
                }
            }
            if (explanation.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                Surface(color = Soft, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(13.dp)) {
                        Text("CLOSE AI", color = SubText, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        Spacer(Modifier.height(5.dp))
                        Text(explanation, color = MainText, fontSize = 13.sp, lineHeight = 19.sp)
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("✦ JA3FAR DEVELOPER ✦", color = SubText, fontSize = 9.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun VoiceChatPage(
    reply: String,
    busy: Boolean,
    speaking: Boolean,
    listening: Boolean,
    error: String,
    language: String,
    onLanguage: (String) -> Unit,
    onSpeak: () -> Unit,
    onStop: () -> Unit,
    voices: List<NezukoVoice>,
    selectedVoiceId: String,
    onVoice: (String) -> Unit
) {
    val transition = rememberInfiniteTransition(label = "voiceOrb")
    val pulse by transition.animateFloat(
        initialValue = 0.94f, targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "voicePulse"
    )
    val active = busy || speaking || listening
    Column(Modifier.fillMaxSize().padding(top = 24.dp, bottom = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Voice Chat", color = MainText, fontSize = 25.sp, fontWeight = FontWeight.SemiBold)
            Text("Talk naturally with CLOSE AI", color = SubText, fontSize = 13.sp)
            Spacer(Modifier.height(35.dp))
            Box(Modifier.size(if (active) 190.dp * pulse else 178.dp).clip(CircleShape)
                .background(Soft).border(1.dp, Line, CircleShape), Alignment.Center) {
                Box(Modifier.size(if (active) 146.dp * pulse else 136.dp).clip(CircleShape).background(Dark), Alignment.Center) {
                    Icon(Icons.Default.GraphicEq, contentDescription = "Voice chat", tint = OnDark, modifier = Modifier.size(58.dp))
                }
            }
            Spacer(Modifier.height(22.dp))
            Text(when { busy -> "CLOSE AI IS THINKING"; speaking -> "CLOSE AI IS SPEAKING"; listening -> "LISTENING TO YOU"; else -> "READY TO LISTEN" },
                color = MainText, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
            Text(when { busy -> "Preparing your voice response..."; speaking -> "Listen to the answer"; listening -> "Speak naturally. Say Stop to end the conversation."; else -> "Tap the microphone and start talking" },
                color = SubText, fontSize = 12.sp)
        }
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            if (reply.isNotBlank()) {
                Surface(color = Soft, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                    Text(reply, color = MainText, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(14.dp))
                }
            }
            if (error.isNotBlank()) Text(error, color = Color(0xFFB3261E), fontSize = 12.sp, modifier = Modifier.padding(bottom = 10.dp))
            VoicePicker(voices = voices, selectedVoiceId = selectedVoiceId, onVoice = onVoice)
            Spacer(Modifier.height(8.dp))
            var languageMenu by remember { mutableStateOf(false) }
            Box {
                OutlinedButton(onClick = { languageMenu = true }, shape = RoundedCornerShape(12.dp)) {
                    Icon(Icons.Default.Language, null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(7.dp))
                    Text(if (language == "auto") "Auto detect" else language.uppercase())
                    Icon(Icons.Default.ArrowDropDown, null)
                }
                DropdownMenu(expanded = languageMenu, onDismissRequest = { languageMenu = false }) {
                    listOf("auto", "ar", "en", "fr", "es", "de", "pt", "hi", "zh", "ja", "ru", "tr", "it", "ko").forEach { code ->
                        DropdownMenuItem(text = { Text(if (code == "auto") "Auto detect" else code.uppercase()) },
                            onClick = { onLanguage(code); languageMenu = false })
                    }
                }
            }
            Spacer(Modifier.height(13.dp))
            Box(Modifier.size(66.dp).clip(CircleShape).background(Dark)
                .clickable(onClick = { if (listening || speaking || busy) onStop() else onSpeak() }), Alignment.Center) {
                if (busy && !speaking) CircularProgressIndicator(Modifier.size(25.dp), color = OnDark, strokeWidth = 2.dp)
                else Icon(if (listening || speaking) Icons.Default.Stop else Icons.Default.Mic, contentDescription = if (listening || speaking) "Stop voice" else "Start voice chat", tint = OnDark, modifier = Modifier.size(29.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text(when { listening -> "Tap to stop recording"; speaking -> "Tap to stop speaking"; busy -> "Please wait..."; else -> "Tap to speak" }, color = SubText, fontSize = 11.sp)
        }
    }
}

@Composable
private fun ConversationSearchPage(
    conversations: List<CloudConversation>,
    value: String,
    onValue: (String) -> Unit,
    onOpen: (CloudConversation) -> Unit,
    onDelete: (CloudConversation) -> Unit
) {
    val matches = conversations.filter { it.title.contains(value, ignoreCase = true) }
    Column(Modifier.fillMaxSize().padding(top = 24.dp)) {
        Text("Your conversations", color = MainText, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(value, onValue, modifier = Modifier.fillMaxWidth(), singleLine = true,
            placeholder = { Text("Search your chats...") }, leadingIcon = { Icon(Icons.Default.Search, null) })
        Spacer(Modifier.height(12.dp))
        if (matches.isEmpty()) {
            Text("No saved conversations yet. Start a chat and it will appear here.", color = SubText, fontSize = 13.sp)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(matches, key = { it.id }) { item ->
                    Surface(color = Soft, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth().clickable { onOpen(item) }.padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 5.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.ChatBubbleOutline, null, tint = MainText)
                            Spacer(Modifier.width(11.dp))
                            Column(Modifier.weight(1f)) {
                                Text(item.title, color = MainText, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 2)
                                Text(item.updatedAt.take(10), color = SubText, fontSize = 10.sp)
                            }
                            IconButton(onClick = { onDelete(item) }) { Icon(Icons.Default.DeleteOutline, "Delete conversation", tint = SubText) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchPage(messages: List<ChatMessage>, value: String, onValue: (String) -> Unit) {
    val matches = messages.filter { it.text.contains(value, ignoreCase = true) && value.isNotBlank() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 28.dp)) {
        Text("Search conversations", color = MainText, fontSize = 23.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(value, onValue, modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search in this chat...") }, singleLine = true)
        Spacer(Modifier.height(14.dp))
        if (value.isNotBlank()) {
            if (matches.isEmpty()) Text("No matches in the current conversation.", color = SubText, fontSize = 13.sp)
            else matches.forEach { Text(it.text, Modifier.fillMaxWidth().padding(vertical = 8.dp), color = MainText, fontSize = 13.sp) }
        } else Text("Search messages in your current conversation.", color = SubText, fontSize = 13.sp)
    }
}

@Composable
private fun AccountPage(accessToken: String, onSignOut: () -> Unit) {
    val context = LocalContext.current
    val payload = remember(accessToken) {
        try {
            val part = accessToken.split(".").getOrNull(1) ?: ""
            val decoded = android.util.Base64.decode(part, android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP)
            JSONObject(String(decoded, Charsets.UTF_8))
        } catch (_: Exception) { JSONObject() }
    }
    val email = payload.optString("email", "Signed-in account")
    val userId = payload.optString("sub", "")
    val metadata = payload.optJSONObject("user_metadata") ?: JSONObject()
    val displayName = metadata.optString("full_name").ifBlank { metadata.optString("name") }
        .ifBlank { metadata.optString("user_name") }.ifBlank { email.substringBefore("@") }
    val avatarUrl = metadata.optString("avatar_url").ifBlank { metadata.optString("picture") }
    val provider = payload.optJSONObject("app_metadata")?.optString("provider", "OAuth") ?: "OAuth"
    val initials = displayName.trim().split(Regex("\\s+")).take(2).mapNotNull { it.firstOrNull()?.toString() }.joinToString("").uppercase()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 24.dp)) {
        Text("Your account", color = MainText, fontSize = 25.sp, fontWeight = FontWeight.SemiBold)
        Text("Manage your CLOSE AI session.", color = SubText, fontSize = 13.sp)
        Spacer(Modifier.height(22.dp))
        Surface(color = Soft, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp)) {
                if (avatarUrl.isNotBlank()) {
                    AsyncImage(model = avatarUrl, contentDescription = "Profile photo", modifier = Modifier.size(78.dp).clip(CircleShape))
                } else {
                    Box(Modifier.size(78.dp).clip(CircleShape).background(Soft), Alignment.Center) {
                        Text(initials.ifBlank { "U" }, color = MainText, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(13.dp))
                Text(displayName, color = MainText, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(email, color = SubText, fontSize = 13.sp)
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Sign-in provider", color = SubText, fontSize = 11.sp, modifier = Modifier.weight(1f))
                    Text(provider.replaceFirstChar { it.uppercase() }, color = MainText, fontSize = 11.sp)
                }
                HorizontalDivider(color = Line)
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Account ID", color = SubText, fontSize = 11.sp, modifier = Modifier.weight(1f))
                    Text(userId.ifBlank { "Unavailable" }, color = MainText, fontSize = 10.sp, maxLines = 1)
                }
                HorizontalDivider(color = Line)
                Text("Connected account", color = SubText, fontSize = 11.sp)
            }
        }
        Spacer(Modifier.height(18.dp))
        Button(onClick = onSignOut, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF171717)),
            shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Icon(Icons.Default.Logout, null)
            Spacer(Modifier.width(9.dp))
            Text("Sign out")
        }
        Spacer(Modifier.height(12.dp))
        Text("Account deletion is not available in this app build yet. Contact support to request deletion so your account and associated data can be removed safely.",
            color = SubText, fontSize = 11.sp, lineHeight = 17.sp)
    }
}

// ✦ JA3FAR DEVELOPER ✦
// ⏤͟͟͞͞⸙ְ̻࠭🐤ᩙ 𝐉3𝐈𝐅𝐀𝐑 𑂘⃘۪〬🫐ᩙ⸙ְ̻࠭
// https://whatsapp.com/channel/0029Vb7s0xvGJP8DmjzHGb2L

@Composable
private fun LibraryPage() {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 30.dp)) {
        Text("Your library", color = MainText, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(10.dp))
        Text("Your saved items", color = SubText, fontSize = 13.sp)
        Spacer(Modifier.height(22.dp))
        Icon(Icons.Default.BookmarkBorder, contentDescription = null, tint = SubText, modifier = Modifier.size(38.dp))
        Spacer(Modifier.height(12.dp))
        Text("Your library is empty", color = MainText, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(6.dp))
        Text("Saved chats and files will appear here when saving and file support are added.", color = SubText, fontSize = 13.sp, lineHeight = 20.sp)
    }
}

@Composable
private fun SettingsPage(
    notifications: Boolean, onNotifications: (Boolean) -> Unit,
    haptics: Boolean, onHaptics: (Boolean) -> Unit,
    enterToSend: Boolean, onEnterToSend: (Boolean) -> Unit,
    saveHistory: Boolean, onSaveHistory: (Boolean) -> Unit,
    onClear: () -> Unit,
    darkMode: Boolean, onDarkMode: (Boolean) -> Unit,
    voices: List<NezukoVoice>, selectedVoiceId: String, onVoice: (String) -> Unit
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 24.dp)) {
        Text("Settings", color = MainText, fontSize = 25.sp, fontWeight = FontWeight.SemiBold)
        Text("Manage your CLOSE AI app preferences.", color = SubText, fontSize = 13.sp)
        Spacer(Modifier.height(18.dp))
        SettingSwitchRow("Notifications", "Allow CLOSE AI to notify you about updates and completed tasks.", notifications, onNotifications)
        SettingSwitchRow("Haptic feedback", "Use subtle vibration for supported actions.", haptics, onHaptics)
        SettingSwitchRow("Enter to send", "Use the keyboard send action to send messages.", enterToSend, onEnterToSend)
        SettingSwitchRow("Save chat history", "Save and sync your conversations with your account.", saveHistory, onSaveHistory)
        SettingSwitchRow("Dark mode", "Use a dark interface throughout CLOSE AI.", darkMode, onDarkMode)
        Spacer(Modifier.height(16.dp))
        HorizontalDivider(color = Line)
        Spacer(Modifier.height(12.dp))
        Text("VOICE CHAT", color = SubText, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        Text("Choose the voice used for spoken replies.", color = SubText, fontSize = 11.sp)
        Spacer(Modifier.height(8.dp))
        VoicePicker(voices = voices, selectedVoiceId = selectedVoiceId, onVoice = onVoice)
        Spacer(Modifier.height(15.dp))
        HorizontalDivider(color = Line)
        Spacer(Modifier.height(12.dp))
        Text("DATA & PRIVACY", color = SubText, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        TextButton(onClick = onClear) {
            Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = MainText)
            Spacer(Modifier.width(8.dp))
            Text("Clear current conversation", color = MainText)
        }
        Text("Your conversations are synced to your signed-in Supabase account.",
            color = SubText, fontSize = 11.sp, lineHeight = 17.sp)
    }
}

@Composable
private fun VoicePicker(voices: List<NezukoVoice>, selectedVoiceId: String, onVoice: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val selected = voices.firstOrNull { it.id == selectedVoiceId }
    Box {
        OutlinedButton(onClick = { expanded = true }, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.RecordVoiceOver, null, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(8.dp))
            Text(selected?.let { listOf(it.name, it.language.uppercase(), it.category).filter(String::isNotBlank).joinToString(" · ") } ?: "Choose a voice", modifier = Modifier.weight(1f), textAlign = TextAlign.Start)
            Icon(Icons.Default.ArrowDropDown, null)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            voices.forEach { voice ->
                DropdownMenuItem(
                    text = { Column { Text(voice.name, color = MainText); Text(listOf(voice.language.uppercase(), voice.category, voice.gender).filter(String::isNotBlank).joinToString(" · "), color = SubText, fontSize = 10.sp) } },
                    onClick = { onVoice(voice.id); expanded = false }
                )
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(title: String, detail: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, color = MainText, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(detail, color = SubText, fontSize = 11.sp, lineHeight = 16.sp)
        }
        Switch(checked = checked, onCheckedChange = onChecked)
    }
}

@Composable
private fun PersonalizationPage(
    name: String, onName: (String) -> Unit,
    style: String, onStyle: (String) -> Unit,
    language: String, onLanguage: (String) -> Unit,
    onSave: () -> Unit
) {
    Column(Modifier.fillMaxSize().padding(top = 24.dp)) {
        Text("Personalization", color = MainText, fontSize = 25.sp, fontWeight = FontWeight.SemiBold)
        Text("Choose how CLOSE AI should address and respond to you.", color = SubText, fontSize = 13.sp)
        Spacer(Modifier.height(20.dp))
        Text("WHAT SHOULD WE CALL YOU?", color = SubText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(7.dp))
        OutlinedTextField(name, onName, modifier = Modifier.fillMaxWidth(), placeholder = { Text("Your name") }, singleLine = true)
        Spacer(Modifier.height(18.dp))
        Text("RESPONSE STYLE", color = SubText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        listOf("Concise", "Balanced", "Detailed").forEach { option ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onStyle(option) }
                .padding(vertical = 10.dp, horizontal = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = style == option, onClick = { onStyle(option) })
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(option, color = MainText, fontSize = 14.sp)
                    Text(when (option) {
                        "Concise" -> "Short and direct answers"
                        "Detailed" -> "More explanation and examples"
                        else -> "A balance between clarity and detail"
                    }, color = SubText, fontSize = 11.sp)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Text("RESPONSE LANGUAGE", color = SubText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        listOf("Auto", "English", "العربية", "Darija").forEach { option ->
            Row(Modifier.fillMaxWidth().clickable { onLanguage(option) }.padding(vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = language == option, onClick = { onLanguage(option) })
                Text(option, color = MainText, fontSize = 13.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("Your selected style and language are applied to new CLOSE AI replies.",
            color = SubText, fontSize = 11.sp, lineHeight = 17.sp)
        Spacer(Modifier.height(18.dp))
        Button(onClick = onSave, modifier = Modifier.fillMaxWidth().height(52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Dark), shape = RoundedCornerShape(14.dp)) {
            Icon(Icons.Default.Save, contentDescription = null, tint = OnDark)
            Spacer(Modifier.width(8.dp))
            Text("Save personalization", color = OnDark, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun HelpPage(onSubmit: (String) -> Unit) {
    var suggestion by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 26.dp)) {
        Text("Help center", color = MainText, fontSize = 25.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(7.dp))
        Text("We are still improving CLOSE AI. Tell us what should be better.", color = SubText, fontSize = 13.sp, lineHeight = 19.sp)
        Spacer(Modifier.height(20.dp))
        Text("SEND A SUGGESTION", color = MainText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = suggestion, onValueChange = { suggestion = it },
            modifier = Modifier.fillMaxWidth().heightIn(min = 150.dp), placeholder = { Text("Write your idea or report a problem...") },
            minLines = 5, maxLines = 7)
        Spacer(Modifier.height(12.dp))
        Button(onClick = { if (suggestion.isNotBlank()) { onSubmit(suggestion.trim()); suggestion = "" } },
            enabled = suggestion.isNotBlank(), colors = ButtonDefaults.buttonColors(containerColor = Dark),
            shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Send, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Submit suggestion")
        }
        Spacer(Modifier.height(12.dp))
        Text("Your feedback is sent to the CLOSE AI feedback database when connected.",
            color = SubText, fontSize = 11.sp, lineHeight = 17.sp)
    }
}

@Composable
private fun AboutPage() {
    Column(Modifier.fillMaxSize().padding(top = 24.dp)) {
        Image(painter = painterResource(R.drawable.mascot), contentDescription = "CLOSE AI crowned robot mascot", modifier = Modifier.size(112.dp))
        Spacer(Modifier.height(10.dp))
        Text("CLOSE AI", color = MainText, fontSize = 27.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        Text("Your AI assistant", color = SubText, fontSize = 13.sp)
        Spacer(Modifier.height(20.dp))
        AboutRow("Application", "CLOSE AI for Android")
        AboutRow("Version", "1.0 · Early access")
        AboutRow("Owner", "SNOOZE")
        AboutRow("AI service", "DeepSeek Chat · Copilot · Anime TTS")
        AboutRow("Platform", "Android")
        AboutRow("Design", "Minimal black & white interface")
        Spacer(Modifier.height(18.dp))
        Text("ABOUT THIS APP", color = SubText, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        Spacer(Modifier.height(7.dp))
        Text("CLOSE AI is an independent AI chat application built to provide a simple space for asking questions, learning, brainstorming and getting help with everyday tasks. The Android app uses DeepSeek for chat, Nezuko APIs for voice and image understanding, and NanoBanana for image editing.",
            color = MainText, fontSize = 13.sp, lineHeight = 20.sp)
        Spacer(Modifier.height(16.dp))
        Text("DEVELOPMENT", color = SubText, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        Spacer(Modifier.height(7.dp))
        Text("Owned by SNOOZE. Built with Android and Jetpack Compose. This project is independent and is not affiliated with OpenAI.",
            color = MainText, fontSize = 13.sp, lineHeight = 20.sp)
        Spacer(Modifier.height(20.dp))
        Text("© 2026 SNOOZE · CLOSE AI", color = SubText, fontSize = 10.sp)
    }
}

@Composable
private fun AboutRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = SubText, fontSize = 12.sp, modifier = Modifier.weight(1f))
        Text(value, color = MainText, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
    HorizontalDivider(color = Line)
}

// ✦ JA3FAR DEVELOPER ✦
// ⏤͟͟͞͞⸙ְ̻࠭🐤ᩙ 𝐉3𝐈𝐅𝐀𝐑 𑂘⃘۪〬🫐ᩙ⸙ְ̻࠭
// https://whatsapp.com/channel/0029Vb7s0xvGJP8DmjzHGb2L
