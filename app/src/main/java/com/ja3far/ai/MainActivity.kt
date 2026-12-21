package com.ja3far.ai

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

// ╔══════════════════════════════════════════════════════════════════╗
// ║  ✦ JA3FAR DEVELOPER ✦                                           ║
// ║  ⏤͟͟͞͞⸙ְ̻࠭🐤ᩙ 𝐉3𝐈𝐅𝐀𝐑 𑂘⃘۪〬🫐ᩙ⸙ְ̻࠭                      ║
// ║  https://whatsapp.com/channel/0029Vb7s0xvGJP8DmjzHGb2L          ║
// ╚══════════════════════════════════════════════════════════════════╝

// ✦ ألوان الواجهة الأساسية: أبيض وأسود زي التصميم الأصلي.
private val AppBg = Color(0xFFFFFFFF)
private val MainText = Color(0xFF171717)
private val SubText = Color(0xFF777777)
private val Soft = Color(0xFFF5F5F5)
private val Line = Color(0xFFE9E9E9)
private val Dark = Color(0xFF171717)

data class ChatMessage(val text: String, val fromUser: Boolean)

private enum class MenuPage { CHAT, SEARCH, LIBRARY, SETTINGS, PERSONALIZE, HELP, ABOUT }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // ✦ شريط الحالة أسود وأيقونات البطارية والواي فاي بيضاء وواضحة.
        window.statusBarColor = android.graphics.Color.BLACK
        window.navigationBarColor = android.graphics.Color.BLACK
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = 0

        setContent { CloseAiApp() }
    }
}

private fun hasInternetConnection(context: Context): Boolean {
    return try {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(network) ?: return false
        capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    } catch (_: Exception) {
        false
    }
}

@Composable
private fun LoadingSkeleton() {
    val transition = rememberInfiniteTransition(label = "skeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.30f,
        targetValue = 0.78f,
        animationSpec = infiniteRepeatable(
            animation = tween(650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "skeletonAlpha"
    )
    val shimmer = Color(0xFFE8E8E8).copy(alpha = alpha)

    Column(Modifier.fillMaxWidth().padding(horizontal = 26.dp)) {
        Box(Modifier.fillMaxWidth(0.58f).height(15.dp).background(shimmer, RoundedCornerShape(8.dp)))
        Spacer(Modifier.height(13.dp))
        Box(Modifier.fillMaxWidth(0.88f).height(12.dp).background(shimmer, RoundedCornerShape(8.dp)))
        Spacer(Modifier.height(28.dp))
        repeat(3) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 15.dp)) {
                Box(Modifier.size(34.dp).background(shimmer, CircleShape))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Box(Modifier.fillMaxWidth(0.72f).height(11.dp).background(shimmer, RoundedCornerShape(8.dp)))
                    Spacer(Modifier.height(8.dp))
                    Box(Modifier.fillMaxWidth(0.48f).height(9.dp).background(shimmer, RoundedCornerShape(8.dp)))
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
        // ✦ لوجو CLOSE AI ظاهر من غير خلفية أو مربع.
        Icon(
            Icons.Default.AutoAwesome,
            contentDescription = "CLOSE AI logo",
            tint = Dark,
            modifier = Modifier.size(76.dp)
        )
        Spacer(Modifier.height(18.dp))
        Text("CLOSE AI", color = MainText, fontSize = 25.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
        Spacer(Modifier.height(7.dp))
        Text("Your AI assistant", color = SubText, fontSize = 13.sp)
        Spacer(Modifier.height(34.dp))
        LoadingSkeleton()
        Spacer(Modifier.height(30.dp))
        CircularProgressIndicator(
            modifier = Modifier.size(22.dp),
            color = MainText,
            strokeWidth = 2.dp
        )
    }
}

@Composable
fun CloseAiApp() {
    val context = androidx.compose.ui.platform.LocalContext.current
    var showStartup by remember { mutableStateOf(true) }
    var input by remember { mutableStateOf("") }
    var showMenu by remember { mutableStateOf(false) }
    var page by remember { mutableStateOf(MenuPage.CHAT) }
    var searchText by remember { mutableStateOf("") }
    var messages by remember { mutableStateOf(emptyList<ChatMessage>()) }

    // ✦ شاشة البداية تظهر بس لو الجهاز متصل بالإنترنت، وبعدها تختفي بسرعة.
    LaunchedEffect(Unit) {
        val online = hasInternetConnection(context)
        if (online) delay(1250)
        showStartup = false
    }

    if (showStartup) {
        StartupScreen()
        return
    }

    Column(Modifier.fillMaxSize().background(AppBg).imePadding().navigationBarsPadding().padding(horizontal = 18.dp)) {
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(42.dp).clip(CircleShape).background(Soft).clickable(onClick = { showMenu = !showMenu }),
                Alignment.Center
            ) {
                Icon(Icons.Default.Menu, contentDescription = "Open menu", tint = MainText)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("CLOSE AI", color = MainText, fontSize = 19.sp, fontWeight = FontWeight.Bold, letterSpacing = .5.sp)
                Text(
                    when (page) {
                        MenuPage.CHAT -> "Your AI assistant"
                        MenuPage.SEARCH -> "Search"
                        MenuPage.LIBRARY -> "Library"
                        MenuPage.SETTINGS -> "Settings"
                        MenuPage.PERSONALIZE -> "Personalization"
                        MenuPage.HELP -> "Help center"
                        MenuPage.ABOUT -> "About CLOSE AI"
                    },
                    color = SubText, fontSize = 11.sp
                )
            }
            Box(
                Modifier.size(42.dp).clip(CircleShape).border(1.dp, Line, CircleShape)
                    .clickable { page = MenuPage.CHAT; messages = emptyList(); input = ""; showMenu = false },
                Alignment.Center
            ) {
                Icon(Icons.Default.Add, contentDescription = "New chat", tint = MainText)
            }
        }

        AnimatedVisibility(visible = showMenu) {
            Surface(
                color = Color.White,
                shape = RoundedCornerShape(18.dp),
                shadowElevation = 5.dp,
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
                    .border(1.dp, Line, RoundedCornerShape(18.dp))
            ) {
                Column(Modifier.padding(vertical = 7.dp)) {
                    Text("  CLOSE AI", color = SubText, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp, modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp))
                    MenuRow(Icons.Default.Add, "New chat") {
                        page = MenuPage.CHAT; messages = emptyList(); input = ""; showMenu = false
                    }
                    MenuRow(Icons.Default.Search, "Search conversations") { page = MenuPage.SEARCH; showMenu = false }
                    MenuRow(Icons.Default.BookmarkBorder, "Library") { page = MenuPage.LIBRARY; showMenu = false }
                    HorizontalDivider(color = Line, modifier = Modifier.padding(vertical = 5.dp))
                    MenuRow(Icons.Default.Settings, "Settings") { page = MenuPage.SETTINGS; showMenu = false }
                    MenuRow(Icons.Default.Tune, "Personalization") { page = MenuPage.PERSONALIZE; showMenu = false }
                    MenuRow(Icons.Default.HelpOutline, "Help center") { page = MenuPage.HELP; showMenu = false }
                    MenuRow(Icons.Default.Info, "About CLOSE AI") { page = MenuPage.ABOUT; showMenu = false }
                }
            }
        }

        when (page) {
            MenuPage.CHAT -> ChatContent(messages, input, onInput = { input = it }, onSend = {
                val clean = input.trim()
                if (clean.isNotEmpty()) {
                    messages = messages + ChatMessage(clean, true) +
                        ChatMessage("واجهة CLOSE AI جاهزة، لكن خدمة الذكاء الاصطناعي الحقيقية لم يتم ربطها بعد.", false)
                    input = ""
                }
            })
            MenuPage.SEARCH -> SimplePage("Search conversations", "ابحث في محادثاتك المحفوظة.", searchText,
                { searchText = it }, "ميزة البحث هتشتغل مع حفظ المحادثات في التحديث القادم.")
            MenuPage.LIBRARY -> InfoPage("Your library", "هنا هتلاقي الملفات والعناصر اللي تحفظها داخل CLOSE AI.")
            MenuPage.SETTINGS -> InfoPage("Settings", "إعدادات التطبيق الأساسية هتكون هنا. تقدر تبدأ محادثة جديدة من زر +.")
            MenuPage.PERSONALIZE -> InfoPage("Personalization", "خصص طريقة عرض CLOSE AI وتجربة استخدامك. خيارات التخصيص الإضافية قادمة.")
            MenuPage.HELP -> InfoPage("How can we help?", "للمساعدة والدعم، تابع قناة المطور أو راجع تحديثات التطبيق.")
            MenuPage.ABOUT -> InfoPage("CLOSE AI", "نسخة تجريبية من مساعد CLOSE AI.\n\nDeveloped by JA3FAR DEVELOPER.")
        }
    }
}

@Composable
private fun MenuRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 15.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MainText, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(13.dp))
        Text(title, color = MainText, fontSize = 13.sp)
    }
}

@Composable
private fun ChatContent(
    messages: List<ChatMessage>,
    input: String,
    onInput: (String) -> Unit,
    onSend: () -> Unit
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val listState = rememberLazyListState()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }
    Column(Modifier.fillMaxSize()) {
        if (messages.isEmpty()) {
            Column(
                Modifier.weight(1f).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(Modifier.size(58.dp).background(Dark, RoundedCornerShape(20.dp)), Alignment.Center) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(27.dp))
                }
                Spacer(Modifier.height(22.dp))
                Text("What can I help with?", color = MainText, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text("اسأل CLOSE AI عن أي حاجة", color = SubText, fontSize = 13.sp)
                Spacer(Modifier.height(26.dp))
                listOf("شرح ليا موضوع بطريقة بسيطة", "ساعدني نكتب كود", "اقترح عليا أفكار جديدة").forEach { suggestion ->
                    Surface(
                        color = Color.White, shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)
                            .border(1.dp, Line, RoundedCornerShape(14.dp)).clickable { onInput(suggestion) }
                    ) {
                        Text(suggestion, Modifier.padding(horizontal = 15.dp, vertical = 14.dp), color = MainText, fontSize = 13.sp)
                    }
                }
            }
        } else {
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                state = listState,
                contentPadding = PaddingValues(vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                items(messages) { message ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = if (message.fromUser) Arrangement.End else Arrangement.Start
                    ) {
                        Surface(
                            color = if (message.fromUser) Soft else Color.White,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.widthIn(max = 310.dp)
                                .border(1.dp, if (message.fromUser) Line else Color.Transparent, RoundedCornerShape(16.dp))
                        ) {
                            Text(message.text, Modifier.padding(14.dp), color = MainText, fontSize = 14.sp, lineHeight = 21.sp)
                        }
                    }
                }
            }
        }

        Surface(
            color = Color.White, shape = RoundedCornerShape(26.dp),
            modifier = Modifier.fillMaxWidth().border(1.dp, Color(0xFFDCDCDC), RoundedCornerShape(26.dp))
        ) {
            Row(
                Modifier.padding(start = 17.dp, end = 7.dp, top = 7.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicTextField(
                    value = input, onValueChange = onInput,
                    modifier = Modifier.weight(1f).padding(vertical = 11.dp),
                    textStyle = androidx.compose.ui.text.TextStyle(color = MainText, fontSize = 14.sp, lineHeight = 20.sp),
                    maxLines = 5,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { onSend(); keyboard?.hide() }),
                    decorationBox = { inner ->
                        if (input.isEmpty()) Text("Message CLOSE AI...", color = SubText, fontSize = 14.sp)
                        inner()
                    }
                )
                Box(
                    Modifier.size(42.dp).clip(CircleShape).background(Dark).clickable { onSend(); keyboard?.hide() },
                    Alignment.Center
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
        }
        Spacer(Modifier.height(9.dp))
        Text(
            "CLOSE AI  ·  JA3FAR DEVELOPER",
            Modifier.fillMaxWidth().padding(bottom = 8.dp),
            color = Color(0xFF999999), fontSize = 9.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center, letterSpacing = 1.sp
        )
    }
}

@Composable
private fun SimplePage(title: String, subtitle: String, value: String, onValue: (String) -> Unit, note: String) {
    Column(Modifier.fillMaxSize().padding(top = 30.dp)) {
        Text(title, color = MainText, fontSize = 23.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Text(subtitle, color = SubText, fontSize = 13.sp)
        Spacer(Modifier.height(22.dp))
        BasicTextField(
            value = value, onValueChange = onValue,
            modifier = Modifier.fillMaxWidth().background(Soft, RoundedCornerShape(14.dp)).padding(16.dp),
            textStyle = androidx.compose.ui.text.TextStyle(color = MainText, fontSize = 14.sp),
            decorationBox = { inner -> if (value.isEmpty()) Text("Search...", color = SubText); inner() }
        )
        Spacer(Modifier.height(20.dp))
        Text(note, color = SubText, fontSize = 12.sp, lineHeight = 19.sp)
    }
}

@Composable
private fun InfoPage(title: String, description: String) {
    Column(
        Modifier.fillMaxSize().padding(top = 34.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Text(title, color = MainText, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(12.dp))
        Text(description, color = SubText, fontSize = 14.sp, lineHeight = 22.sp)
        Spacer(Modifier.height(25.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
        Spacer(Modifier.height(18.dp))
        Text("CLOSE AI  ·  JA3FAR DEVELOPER", color = Color(0xFF999999), fontSize = 10.sp, letterSpacing = .8.sp)
    }
}
