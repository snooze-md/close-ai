package com.ja3far.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

// ✦ JA3FAR DEVELOPER ✦ اتصال آمن بقاعدة CLOSE AI باستخدام جلسة المستخدم وسياسات RLS.
private const val CloseAiProjectUrl = "https://kmnunwifxsgmwrkzxxof.supabase.co"
private const val CloseAiPublicKey = "sb_publishable_CUd3Jn4txQ810QKqv4Nqlw_JJ4REsOg"

private suspend fun cloudRequest(token: String, path: String, method: String = "GET", body: String? = null, prefer: String? = null): String =
    withContext(Dispatchers.IO) {
        val connection = (URL("$CloseAiProjectUrl/rest/v1/$path").openConnection() as HttpURLConnection)
        try {
            connection.requestMethod = method
            connection.connectTimeout = 15000
            connection.readTimeout = 20000
            connection.setRequestProperty("apikey", CloseAiPublicKey)
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("Content-Type", "application/json")
            if (prefer != null) connection.setRequestProperty("Prefer", prefer)
            if (body != null) {
                connection.doOutput = true
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val result = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw IllegalStateException("Cloud request failed ($code): $result")
            result
        } finally { connection.disconnect() }
    }

data class CloudConversation(val id: String, val title: String, val updatedAt: String)
data class CloudAd(val id: String, val title: String, val body: String, val placement: String)
data class CloudChatMessage(val id: String, val role: String, val content: String, val createdAt: String)

object CloseAiCloud {
    // ✦ JA3FAR DEVELOPER ✦ جلب الإعلانات النشطة من لوحة المالك وعرض إعلانات الصفحة الرئيسية.
    suspend fun activeAds(token: String): List<CloudAd> {
        val json = JSONArray(cloudRequest(token, "app_ads?select=id,title,body,placement,priority&active=eq.true&order=priority.desc"))
        return List(json.length()) { i ->
            val item = json.getJSONObject(i)
            CloudAd(item.getString("id"), item.optString("title"), item.optString("body"), item.optString("placement", "home"))
        }
    }

    suspend fun chatCompletion(token: String, prompt: String, imageBase64: String? = null, mimeType: String = "image/jpeg"): String = withContext(Dispatchers.IO) {
        val connection = (URL("$CloseAiProjectUrl/functions/v1/close-ai-chat").openConnection() as HttpURLConnection)
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 20000
            connection.readTimeout = 90000
            connection.setRequestProperty("apikey", CloseAiPublicKey)
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("Accept", "application/json")
            connection.doOutput = true
            val request = JSONObject()
                .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", prompt)))
            if (!imageBase64.isNullOrBlank()) {
                request.put("imageBase64", imageBase64)
                request.put("mimeType", mimeType)
            }
            val body = request.toString()
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw IllegalStateException("AI server HTTP $code: ${raw.take(300)}")
            val json = JSONObject(raw)
            val choices = json.optJSONArray("choices")
            val content = choices?.optJSONObject(0)?.optJSONObject("message")?.optString("content").orEmpty()
            if (content.isBlank()) throw IllegalStateException(json.optString("error", "AI returned an empty response"))
            content
        } finally { connection.disconnect() }
    }

    suspend fun conversations(token: String): List<CloudConversation> {
        val json = JSONArray(cloudRequest(token, "conversations?select=id,title,updated_at&order=updated_at.desc"))
        return List(json.length()) { i ->
            val item = json.getJSONObject(i)
            CloudConversation(item.getString("id"), item.optString("title", "New chat"), item.optString("updated_at"))
        }
    }

    suspend fun createConversation(token: String, title: String): CloudConversation {
        val body = JSONObject().put("title", title).toString()
        val json = JSONArray(cloudRequest(token, "conversations?select=id,title,updated_at", "POST", body, "return=representation"))
        val item = json.getJSONObject(0)
        return CloudConversation(item.getString("id"), item.optString("title", title), item.optString("updated_at"))
    }

    suspend fun renameConversation(token: String, id: String, title: String) {
        cloudRequest(token, "conversations?id=eq.$id", "PATCH", JSONObject().put("title", title).toString(), "return=minimal")
    }

    suspend fun deleteConversation(token: String, id: String) {
        cloudRequest(token, "conversations?id=eq.$id", "DELETE")
    }

    suspend fun messages(token: String, conversationId: String): List<CloudChatMessage> {
        val json = JSONArray(cloudRequest(token, "messages?conversation_id=eq.$conversationId&select=id,role,content,created_at&order=created_at.asc"))
        return List(json.length()) { i ->
            val item = json.getJSONObject(i)
            CloudChatMessage(item.getString("id"), item.getString("role"), item.optString("content"), item.optString("created_at"))
        }
    }

    suspend fun addMessage(token: String, conversationId: String, role: String, content: String) {
        val body = JSONObject().put("conversation_id", conversationId).put("role", role).put("content", content).toString()
        cloudRequest(token, "messages", "POST", body, "return=minimal")
    }

    suspend fun savePreferences(token: String, userId: String, name: String, style: String, language: String, enter: Boolean, history: Boolean, notifications: Boolean, haptics: Boolean) {
        val body = JSONObject().put("user_id", userId).put("display_name", name).put("response_style", style)
            .put("response_language", language).put("enter_to_send", enter)
            .put("save_history", history).put("notifications", notifications).put("haptics", haptics).toString()
        cloudRequest(token, "user_preferences", "POST", body, "resolution=merge-duplicates,return=minimal")
    }

    suspend fun saveSuggestion(token: String, suggestion: String) {
        cloudRequest(token, "suggestions", "POST", JSONObject().put("content", suggestion).toString(), "return=minimal")
    }
}

// ✦ JA3FAR DEVELOPER ✦
// ⏤͟͟͞͞⸙ְ̻࠭🐤ᩙ 𝐉3𝐈𝐅𝐀𝐑 𑂘⃘۪〬🫐ᩙ⸙ְ̻࠭
// https://whatsapp.com/channel/0029Vb7s0xvGJP8DmjzHGb2L
