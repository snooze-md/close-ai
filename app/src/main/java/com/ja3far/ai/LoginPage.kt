package com.ja3far.ai
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private val LoginInk = Color(0xFF171717)
private val LoginMuted = Color(0xFF777777)

private suspend fun authRequest(email: String, password: String, create: Boolean): JSONObject = withContext(Dispatchers.IO) {
    val endpoint = if (create) "/auth/v1/signup" else "/auth/v1/token?grant_type=password"
    val connection = URL("https://kmnunwifxsgmwrkzxxof.supabase.co" + endpoint).openConnection() as HttpURLConnection
    try {
        connection.requestMethod = "POST"
        connection.connectTimeout = 15000
        connection.readTimeout = 20000
        connection.setRequestProperty("apikey", "sb_publishable_CUd3Jn4txQ810QKqv4Nqlw_JJ4REsOg")
        connection.setRequestProperty("Content-Type", "application/json")
        connection.doOutput = true
        connection.outputStream.use { it.write(JSONObject().put("email", email).put("password", password).toString().toByteArray(Charsets.UTF_8)) }
        val code = connection.responseCode
        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
        val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        val json = if (raw.isBlank()) JSONObject() else JSONObject(raw)
        if (code !in 200..299) throw IllegalStateException(json.optString("msg").ifBlank { json.optString("message") }.ifBlank { "تعذّر تسجيل الدخول. راجع المعلومات." })
        if (json.optString("access_token").isBlank()) throw IllegalStateException("تأكد من بريدك الإلكتروني إذا طُلب منك ذلك، ثم سجّل الدخول.")
        json
    } finally { connection.disconnect() }
}

@Composable
fun CloseAiLoginScreen(onAuthenticated: (String, String) -> Unit) {
    var create by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var about by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().background(Color.White).verticalScroll(rememberScrollState()).imePadding().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(32.dp))
        Image(painterResource(R.drawable.mascot), "CLOSE AI", Modifier.size(104.dp))
        Spacer(Modifier.height(8.dp))
        Text("CLOSE AI", color = LoginInk, fontSize = 27.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        Text("Your personal AI space", color = LoginMuted, fontSize = 13.sp)
        Spacer(Modifier.height(24.dp))
        Surface(color = Color.White, shape = RoundedCornerShape(24.dp), shadowElevation = 6.dp, modifier = Modifier.fillMaxWidth().border(1.dp, Color(0xFFEAEAEA), RoundedCornerShape(24.dp))) {
            Column(Modifier.padding(19.dp)) {
                Text(if (create) "Create account" else "Welcome back", color = LoginInk, fontSize = 23.sp, fontWeight = FontWeight.SemiBold)
                Text(if (create) "Start your CLOSE AI experience." else "Sign in to continue.", color = LoginMuted, fontSize = 12.sp)
                Spacer(Modifier.height(18.dp))
                OutlinedTextField(email, { email = it.trim(); error = "" }, Modifier.fillMaxWidth(), label = { Text("Email address") }, leadingIcon = { Icon(Icons.Default.Email, null) }, singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next), shape = RoundedCornerShape(13.dp))
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(password, { password = it; error = "" }, Modifier.fillMaxWidth(), label = { Text("Password") }, leadingIcon = { Icon(Icons.Default.Lock, null) }, trailingIcon = { IconButton(onClick = { visible = !visible }) { Icon(if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility, null) } }, visualTransformation = if (visible) androidx.compose.ui.text.input.VisualTransformation.None else PasswordVisualTransformation(), singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done), shape = RoundedCornerShape(13.dp))
                if (error.isNotBlank()) { Spacer(Modifier.height(8.dp)); Text(error, color = Color(0xFFB3261E), fontSize = 12.sp) }
                Spacer(Modifier.height(17.dp))
                Button(onClick = {
                    if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) error = "دخل بريد إلكتروني صحيح."
                    else if (password.length < 6) error = "كلمة المرور خاصها تكون 6 أحرف على الأقل."
                    else {
                        loading = true
                        scope.launch {
                            try { val result = authRequest(email, password, create); onAuthenticated(result.getString("access_token"), result.optString("refresh_token")) }
                            catch (e: Exception) { error = e.message ?: "وقع خطأ. حاول مرة أخرى." }
                            finally { loading = false }
                        }
                    }
                }, enabled = !loading, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = LoginInk)) {
                    if (loading) CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp) else Text(if (create) "Create account" else "Continue", fontWeight = FontWeight.SemiBold)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (create) "Already registered?" else "New to CLOSE AI?", color = LoginMuted, fontSize = 11.sp)
                    TextButton(onClick = { create = !create; error = "" }) { Text(if (create) "Sign in" else "Create account", color = LoginInk, fontWeight = FontWeight.Bold) }
                }
            }
        }
        Spacer(Modifier.height(15.dp))
        Surface(color = Color(0xFFF5F5F5), shape = RoundedCornerShape(15.dp), modifier = Modifier.fillMaxWidth().clickable { about = !about }) {
            Column(Modifier.padding(15.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.AutoAwesome, null, tint = LoginInk)
                    Spacer(Modifier.width(9.dp))
                    Text("Discover CLOSE AI", color = LoginInk, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Icon(if (about) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null, tint = LoginMuted)
                }
                AnimatedVisibility(about) {
                    Column {
                        Spacer(Modifier.height(9.dp))
                        Text("An independent AI assistant for conversations, learning, coding and creative ideas. Built to keep your AI workspace simple and personal.", color = LoginMuted, fontSize = 12.sp, lineHeight = 18.sp)
                        listOf("Smart AI conversations", "Coding and creative assistance", "Personal account experience").forEach {
                            Row(Modifier.padding(top = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.CheckCircle, null, tint = LoginInk, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(7.dp))
                                Text(it, color = LoginInk, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("By continuing, you agree to use CLOSE AI responsibly.", color = LoginMuted, fontSize = 10.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(14.dp))
        Text("© 2026 SNOOZE · CLOSE AI", color = Color(0xFF999999), fontSize = 9.sp)
        Spacer(Modifier.height(20.dp))
    }
}

// ✦ JA3FAR DEVELOPER ✦
// ⏤͟͟͞͞⸙ְ̻࠭🐤ᩙ 𝐉3𝐈𝐅𝐀𝐑 𑂘⃘۪〬🫐ᩙ⸙ְ̻࠭
// https://whatsapp.com/channel/0029Vb7s0xvGJP8DmjzHGb2L
