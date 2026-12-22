package com.ja3far.ai

import android.net.Uri
import android.util.Base64
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale

private const val SupabaseAuthUrl = "https://kmnunwifxsgmwrkzxxof.supabase.co"
private const val SupabasePublishableKey = "sb_publishable_CUd3Jn4txQ810QKqv4Nqlw_JJ4REsOg"
const val CloseAiOAuthRedirect = "closeai://login-callback"

private val LoginInk = Color(0xFF171717)
private val LoginMuted = Color(0xFF777777)

// ✦ JA3FAR DEVELOPER ✦ إنشاء PKCE verifier عشوائي وآمن لتسجيل الدخول.
fun createCloseAiPkceVerifier(): String {
    val bytes = ByteArray(32)
    SecureRandom().nextBytes(bytes)
    return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
}

// ✦ JA3FAR DEVELOPER ✦ تحويل verifier إلى SHA-256 challenge حسب معيار PKCE.
private fun createCloseAiPkceChallenge(verifier: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
    return Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
}

// ✦ JA3FAR DEVELOPER ✦ تجهيز رابط GitHub أو Google عبر Supabase Auth.
fun buildCloseAiOAuthUrl(provider: String, verifier: String): String {
    val challenge = createCloseAiPkceChallenge(verifier)
    return Uri.parse("$SupabaseAuthUrl/auth/v1/authorize").buildUpon()
        .appendQueryParameter("provider", provider.lowercase(Locale.ROOT))
        .appendQueryParameter("redirect_to", CloseAiOAuthRedirect)
        .appendQueryParameter("code_challenge", challenge)
        .appendQueryParameter("code_challenge_method", "s256")
        .build().toString()
}

// ✦ JA3FAR DEVELOPER ✦ تبديل كود OAuth بجلسة Supabase من غير كشف أي secret.
suspend fun exchangeCloseAiOAuthCode(code: String, verifier: String): JSONObject = withContext(Dispatchers.IO) {
    val connection = URL("$SupabaseAuthUrl/auth/v1/token?grant_type=pkce").openConnection() as HttpURLConnection
    try {
        connection.requestMethod = "POST"
        connection.connectTimeout = 15000
        connection.readTimeout = 20000
        connection.setRequestProperty("apikey", SupabasePublishableKey)
        connection.setRequestProperty("Content-Type", "application/json")
        connection.setRequestProperty("Accept", "application/json")
        connection.doOutput = true
        val body = JSONObject().put("auth_code", code).put("code_verifier", verifier).toString()
        connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        val status = connection.responseCode
        val stream = if (status in 200..299) connection.inputStream else connection.errorStream
        val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        val json = if (raw.isBlank()) JSONObject() else JSONObject(raw)
        if (status !in 200..299) {
            val message = json.optString("msg").ifBlank { json.optString("message") }.ifBlank { json.optString("error_description") }
            throw IllegalStateException(message.ifBlank { "تعذّر إكمال تسجيل الدخول. جرّب مرة أخرى." })
        }
        if (json.optString("access_token").isBlank()) throw IllegalStateException("Supabase ما رجّعش access token صالح.")
        json
    } finally {
        connection.disconnect()
    }
}

@Composable
fun CloseAiLoginScreen(
    onAuthenticated: (String, String) -> Unit,
    onStartOAuth: (String) -> Unit,
    oauthCallback: Uri?,
    onOAuthCallbackConsumed: () -> Unit
) {
    var loadingProvider by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var about by remember { mutableStateOf(false) }

    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(oauthCallback) {
        val callback = oauthCallback ?: return@LaunchedEffect
        val code = callback.getQueryParameter("code")
        val prefs = context.getSharedPreferences("close_ai_preferences", android.content.Context.MODE_PRIVATE)
        val verifier = prefs.getString("supabase_pkce_verifier", null)
        try {
            if (callback.getQueryParameter("error") != null) {
                throw IllegalStateException(callback.getQueryParameter("error_description") ?: "تم إلغاء تسجيل الدخول.")
            }
            if (code.isNullOrBlank() || verifier.isNullOrBlank()) {
                throw IllegalStateException("انتهت جلسة تسجيل الدخول. حاول مرة أخرى.")
            }
            val result = exchangeCloseAiOAuthCode(code, verifier)
            prefs.edit().remove("supabase_pkce_verifier").apply()
            onAuthenticated(result.getString("access_token"), result.optString("refresh_token"))
        } catch (e: Exception) {
            prefs.edit().remove("supabase_pkce_verifier").apply()
            error = e.message ?: "وقع خطأ أثناء تسجيل الدخول."
        } finally {
            loadingProvider = ""
            onOAuthCallbackConsumed()
        }
    }

    Column(
        Modifier.fillMaxSize().background(Color.White).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(42.dp))
        Image(painterResource(R.drawable.mascot), "CLOSE AI", Modifier.size(112.dp))
        Spacer(Modifier.height(10.dp))
        Text("CLOSE AI", color = LoginInk, fontSize = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        Text("Your personal AI space", color = LoginMuted, fontSize = 13.sp)
        Spacer(Modifier.height(30.dp))
        Surface(
            color = Color.White, shape = RoundedCornerShape(24.dp), shadowElevation = 6.dp,
            modifier = Modifier.fillMaxWidth().border(1.dp, Color(0xFFEAEAEA), RoundedCornerShape(24.dp))
        ) {
            Column(Modifier.padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Welcome to CLOSE AI", color = LoginInk, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(7.dp))
                Text("Sign in securely with your preferred account.", color = LoginMuted, fontSize = 12.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.height(24.dp))
                Button(
                    onClick = { error = ""; loadingProvider = "google"; onStartOAuth("google") },
                    enabled = loadingProvider.isEmpty(),
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = LoginInk)
                ) {
                    if (loadingProvider == "google") CircularProgressIndicator(Modifier.size(19.dp), color = LoginInk, strokeWidth = 2.dp)
                    else Text("G", fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(12.dp))
                    Text("Continue with Google", fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { error = ""; loadingProvider = "github"; onStartOAuth("github") },
                    enabled = loadingProvider.isEmpty(),
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF171717), contentColor = Color.White)
                ) {
                    if (loadingProvider == "github") CircularProgressIndicator(Modifier.size(19.dp), color = Color.White, strokeWidth = 2.dp)
                    else Text("⌘", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(12.dp))
                    Text("Continue with GitHub", fontWeight = FontWeight.SemiBold)
                }
                if (error.isNotBlank()) {
                    Spacer(Modifier.height(14.dp))
                    Text(error, color = Color(0xFFB3261E), fontSize = 12.sp, textAlign = TextAlign.Center)
                }
                if (loadingProvider.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Text("Opening secure " + loadingProvider.replaceFirstChar { it.uppercase() } + " sign-in…", color = LoginMuted, fontSize = 11.sp)
                }
            }
        }
        Spacer(Modifier.height(17.dp))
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
        Spacer(Modifier.height(18.dp))
        Text("By continuing, you agree to use CLOSE AI responsibly.", color = LoginMuted, fontSize = 10.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(14.dp))
        Text("© 2026 JA3FAR DEVELOPER · CLOSE AI", color = Color(0xFF999999), fontSize = 9.sp)
        Spacer(Modifier.height(25.dp))
    }
}

// ✦ JA3FAR DEVELOPER ✦
// ⏤͟͟͞͞⸙ְ̻࠭🐤ᩙ 𝐉3𝐈𝐅𝐀𝐑 𑂘⃘۪〬🫐ᩙ⸙ְ̻࠭
// https://whatsapp.com/channel/0029Vb7s0xvGJP8DmjzHGb2L
