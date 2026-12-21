package com.ja3far.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ╔══════════════════════════════════════════════════════════════╗
// ║  ✦ JA3FAR DEVELOPER ✦                                       ║
// ║  قناة المطور: https://whatsapp.com/channel/0029Vb7s0xvGJP8DmjzHGb2L ║
// ╚══════════════════════════════════════════════════════════════╝

private val AppBg = Color(0xFFFFFFFF)
private val MainText = Color(0xFF171717)
private val SubText = Color(0xFF777777)
private val Soft = Color(0xFFF5F5F5)
private val Line = Color(0xFFE9E9E9)
private val Dark = Color(0xFF171717)

data class ChatMessage(val text: String, val fromUser: Boolean)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { CloseAiApp() }
    }
}

@Composable
fun CloseAiApp() {
    var input by remember { mutableStateOf("") }
    var showMenu by remember { mutableStateOf(false) }
    var messages by remember { mutableStateOf(emptyList<ChatMessage>()) }

    Column(Modifier.fillMaxSize().background(AppBg).padding(horizontal = 18.dp)) {
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).background(Soft, CircleShape).clickable { showMenu = !showMenu }, Alignment.Center) {
                Icon(Icons.Default.Menu, contentDescription = "Menu", tint = MainText)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("CLOSE AI", color = MainText, fontSize = 19.sp, fontWeight = FontWeight.Bold, letterSpacing = .5.sp)
                Text("Your AI assistant", color = SubText, fontSize = 11.sp)
            }
            Box(Modifier.size(42.dp).border(1.dp, Line, CircleShape).clickable { messages = emptyList(); input = "" }, Alignment.Center) {
                Icon(Icons.Default.Add, contentDescription = "New chat", tint = MainText)
            }
        }

        if (showMenu) {
            Spacer(Modifier.height(10.dp))
            Surface(color = Soft, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().clickable { showMenu = false }) {
                Text("الإعدادات — قريباً", Modifier.padding(15.dp), color = MainText, fontSize = 13.sp)
            }
        }

        if (messages.isEmpty()) {
            Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center) {
                Box(Modifier.size(58.dp).background(Dark, RoundedCornerShape(20.dp)), Alignment.Center) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(27.dp))
                }
                Spacer(Modifier.height(22.dp))
                Text("What can I help with?", color = MainText, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text("اسأل CLOSE AI عن أي حاجة", color = SubText, fontSize = 13.sp)
                Spacer(Modifier.height(26.dp))
                listOf("شرح ليا موضوع بطريقة بسيطة", "ساعدني نكتب كود", "اقترح عليا أفكار جديدة").forEach { suggestion ->
                    Surface(color = Color.White, shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp).border(1.dp, Line, RoundedCornerShape(14.dp))
                            .clickable { input = suggestion }) {
                        Text(suggestion, Modifier.padding(horizontal = 15.dp, vertical = 14.dp), color = MainText, fontSize = 13.sp)
                    }
                }
            }
        } else {
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)) {
                items(messages) { message ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (message.fromUser) Arrangement.End else Arrangement.Start) {
                        Surface(color = if (message.fromUser) Soft else Color.White,
                            shape = RoundedCornerShape(16.dp), modifier = Modifier.widthIn(max = 310.dp)
                                .border(1.dp, if (message.fromUser) Line else Color.Transparent, RoundedCornerShape(16.dp))) {
                            Text(message.text, Modifier.padding(14.dp), color = MainText, fontSize = 14.sp, lineHeight = 21.sp)
                        }
                    }
                }
            }
        }

        Surface(color = Color.White, shape = RoundedCornerShape(26.dp), modifier = Modifier.fillMaxWidth()
            .border(1.dp, Color(0xFFDCDCDC), RoundedCornerShape(26.dp))) {
            Row(Modifier.padding(start = 17.dp, end = 7.dp, top = 7.dp, bottom = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                BasicTextField(value = input, onValueChange = { input = it }, modifier = Modifier.weight(1f).padding(vertical = 11.dp),
                    textStyle = androidx.compose.ui.text.TextStyle(color = MainText, fontSize = 14.sp),
                    decorationBox = { inner -> if (input.isEmpty()) Text("Message CLOSE AI...", color = SubText, fontSize = 14.sp); inner() })
                Box(Modifier.size(42.dp).background(Dark, CircleShape).clickable {
                    val clean = input.trim()
                    if (clean.isNotEmpty()) {
                        messages = messages + ChatMessage(clean, true) + ChatMessage("الواجهة ديال CLOSE AI ما زالت تجريبية. غادي نربطو الذكاء الاصطناعي الحقيقي من بعد.", false)
                        input = ""
                    }
                }, Alignment.Center) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
        }
        Spacer(Modifier.height(9.dp))
        Text("CLOSE AI  ·  JA3FAR DEVELOPER", Modifier.fillMaxWidth().padding(bottom = 8.dp),
            color = Color(0xFF999999), fontSize = 9.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center, letterSpacing = 1.sp)
    }
}
