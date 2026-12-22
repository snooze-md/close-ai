package com.ja3far.ai

import android.content.Context
import android.content.ContentValues
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.media.MediaPlayer
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

// ╔══════════════════════════════════════════════════════════════════╗
// ║  ✦ JA3FAR DEVELOPER ✦                                           ║
// ║  ⏤͟͟͞͞⸙ְ̻࠭🐤ᩙ 𝐉3𝐈𝐅𝐀𝐑 𑂘⃘۪〬🫐ᩙ⸙ְ̻࠭                      ║
// ║  https://whatsapp.com/channel/0029Vb7s0xvGJP8DmjzHGb2L          ║
// ╚══════════════════════════════════════════════════════════════════╝

data class NezukoVoiceResult(val reply: String, val audioUrl: String)
data class NezukoImageResult(val imageUri: String, val description: String)
data class EditedImage(val imageUri: String, val description: String)

object CloseAiServices {
    @Volatile private var activePlayer: MediaPlayer? = null

    private const val FAST_CHAT_URL = "https://api.nezuko-wa.web.id/api/ai/fast-chat"
    private const val VOICE_TO_TEXT_URL = "https://api.nezuko-wa.web.id/api/tools/voice-to-text"
    private const val IMAGE_CREATE_URL = "https://api.nezuko-wa.web.id/api/aiimg/nanobanana-Create-images"
    private const val IMAGE_EDIT_URL = "https://api.nezuko-wa.web.id/api/aiimg/ai-image-edit"
    private const val IMAGE_PROMPT_URL = "https://api.nezuko-wa.web.id/api/ai/image-to-prompt"
    private const val VOICE_URL = "https://api.nezuko-wa.web.id/api/ai/voice-chat"

    // ✦ ربط المحادثة السريعة بخدمة ChatGPT وإرجاع الرد فور وصوله من الـAPI.
    suspend fun deepSeekChat(prompt: String, history: List<JSONObject> = emptyList()): String = withContext(Dispatchers.IO) {
        val contextPrompt = buildString {
            history.filter { it.optString("role") == "system" }.forEach { item ->
                val content = item.optString("content")
                if (content.isNotBlank()) append("system: ").append(content.take(4000)).append("\\n")
            }
            history.filter { it.optString("role") != "system" }.takeLast(12).forEach { item ->
                val role = item.optString("role", "user")
                val content = item.optString("content")
                if (content.isNotBlank()) append(role).append(": ").append(content.take(2500)).append("\\n")
            }
            append("user: ").append(prompt)
        }.takeLast(18000)
        val query = "prompt=" + URLEncoder.encode(contextPrompt, "UTF-8") + "&model=chatgpt"
        val raw = runInterruptible { getText(FAST_CHAT_URL + "?" + query, 90000) }
        val json = try { JSONObject(raw) } catch (_: Exception) {
            return@withContext raw.trim().takeIf { it.isNotBlank() }
                ?: throw IllegalStateException("ChatGPT API returned an empty response.")
        }
        if (json.has("success") && !json.optBoolean("success", true)) {
            throw IllegalStateException(json.optString("message", json.optString("error", "ChatGPT API request failed")))
        }
        findString(json, listOf("reply", "response", "answer", "result", "text", "content", "message"))
            .takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("ChatGPT API returned no text: " + raw.take(400))
    }

    // ✦ تحويل التسجيل الصوتي إلى نص عبر Nezuko Voice-to-Text.
    suspend fun voiceToText(bytes: ByteArray, mimeType: String, fileName: String, language: String): String = withContext(Dispatchers.IO) {
        val uploadName = if (fileName.contains(".")) fileName else fileName + "." + extensionFor(mimeType)
        val parts = mutableListOf(MultipartPart("file", uploadName, mimeType, bytes))
        if (language.isNotBlank() && language != "auto") {
            parts.add(MultipartPart("language", null, null, language.toByteArray(Charsets.UTF_8)))
        }
        val raw = postMultipart(VOICE_TO_TEXT_URL, parts)
        val json = try { JSONObject(raw) } catch (_: Exception) {
            return@withContext raw.trim().takeIf { it.isNotBlank() }
                ?: throw IllegalStateException("Voice-to-text returned an empty response.")
        }
        if (json.has("success") && !json.optBoolean("success", true)) {
            throw IllegalStateException(json.optString("message", json.optString("error", "Voice transcription failed")))
        }
        findString(json, listOf("text", "transcript", "transcription", "result", "reply"))
            .takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Voice API returned no transcript: " + raw.take(400))
    }

    suspend fun imageToPrompt(bytes: ByteArray, mimeType: String, fileName: String): String = withContext(Dispatchers.IO) {
        val uploadName = if (fileName.contains(".")) fileName else fileName + "." + extensionFor(mimeType)
        val raw = postMultipart(IMAGE_PROMPT_URL, listOf(MultipartPart("file", uploadName, mimeType, bytes)))
        val json = try { JSONObject(raw) } catch (_: Exception) { return@withContext raw.take(4000) }
        if (json.has("success") && !json.optBoolean("success", true)) throw IllegalStateException(json.optString("message", json.optString("error", "Image analysis failed")))
        findString(json, listOf("prompt", "description", "result", "text", "caption", "reply", "output")).ifBlank { raw.take(4000) }
    }

    suspend fun imageToPromptFromUrl(imageUrl: String): String = withContext(Dispatchers.IO) {
        val raw = postMultipart(IMAGE_PROMPT_URL, listOf(
            MultipartPart("url", null, null, imageUrl.toByteArray(Charsets.UTF_8))
        ))
        val json = try { JSONObject(raw) } catch (_: Exception) { return@withContext raw.take(4000) }
        if (json.has("success") && !json.optBoolean("success", true)) throw IllegalStateException(json.optString("message", json.optString("error", "Image analysis failed")))
        findString(json, listOf("prompt", "description", "result", "text", "caption", "reply", "output")).ifBlank { raw.take(4000) }
    }

    // ✦ إنشاء صورة جديدة من وصف نصي عبر NanoBanana Create Images.
    suspend fun createImage(prompt: String, type: String = "default", ratio: String = "1:1", index: Int = 1): EditedImage = withContext(Dispatchers.IO) {
        val query = "prompt=" + URLEncoder.encode(prompt, "UTF-8") +
            "&type=" + URLEncoder.encode(type, "UTF-8") +
            "&ratio=" + URLEncoder.encode(ratio, "UTF-8") +
            "&index=" + index
        val raw = getText(IMAGE_CREATE_URL + "?" + query, 120000)
        parseImageResult(raw)
    }

    // ✦ تعديل صورة مرفوعة مع وصف التعديل المطلوب.
    suspend fun editImage(context: Context, bytes: ByteArray, mimeType: String, prompt: String, ratio: String): EditedImage = withContext(Dispatchers.IO) {
        val parts = listOf(
            MultipartPart("file", "close-ai-source." + extensionFor(mimeType), mimeType, bytes),
            MultipartPart("prompt", null, null, prompt.toByteArray(Charsets.UTF_8))
        )
        val raw = postMultipart(IMAGE_EDIT_URL, parts)
        parseImageResult(raw)
    }


    suspend fun voiceChat(prompt: String, voice: String = "omar", lang: String = "ar", speed: String = "1"): NezukoVoiceResult = withContext(Dispatchers.IO) {
        val closeAiPrompt = "You are CLOSE AI, an independent AI assistant. Identify yourself only as CLOSE AI. Reply naturally in the requested language.\nUser: " + prompt
        val query = listOf("prompt" to closeAiPrompt, "voice" to voice, "lang" to lang, "speed" to speed)
            .joinToString("&") { pair -> pair.first + "=" + URLEncoder.encode(pair.second, "UTF-8") }
        val json = JSONObject(getText(VOICE_URL + "?" + query, 90000))
        if (!json.optBoolean("success", false)) throw IllegalStateException(json.optString("message", json.optString("error", "Voice API failed")))
        val reply = json.optString("reply")
        val audio = json.optString("audio_url")
        val actualVoice = json.optString("voice").ifBlank {
            json.optString("voice_id").ifBlank { json.optString("voiceId") }
        }
        if (actualVoice.isNotBlank() && !actualVoice.equals(voice, ignoreCase = true)) {
            throw IllegalStateException("Voice provider selected '$actualVoice' instead of '$voice'.")
        }
        if (reply.isBlank() || audio.isBlank()) throw IllegalStateException("Voice API did not return both reply and audio.")
        NezukoVoiceResult(reply, audio)
    }

    suspend fun playAudio(url: String) = withContext(Dispatchers.IO) {
        val player = MediaPlayer()
        activePlayer = player
        try {
            player.setDataSource(url)
            player.prepare()
            player.start()
            while (player.isPlaying && activePlayer === player) Thread.sleep(180)
        } finally {
            if (activePlayer === player) activePlayer = null
            try { player.stop() } catch (_: Exception) { }
            try { player.release() } catch (_: Exception) { }
        }
    }

    // ✦ إيقاف تشغيل الرد الصوتي الحالي عند ضغط المستخدم على زر Stop.
    fun stopAudio() {
        val player = activePlayer ?: return
        activePlayer = null
        try { player.stop() } catch (_: Exception) { }
    }

    private fun postJson(url: String, body: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 20000
            connection.readTimeout = 120000
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("Accept", "application/json")
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw IllegalStateException("API HTTP $code: " + raw.take(500))
            return raw
        } finally { connection.disconnect() }
    }

    private fun getText(url: String, timeout: Int): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 20000
            connection.readTimeout = timeout
            connection.setRequestProperty("Accept", "application/json")
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw IllegalStateException("API HTTP $code: " + raw.take(500))
            return raw
        } finally { connection.disconnect() }
    }

    private data class MultipartPart(val name: String, val fileName: String?, val mime: String?, val bytes: ByteArray)

    private fun postMultipart(url: String, parts: List<MultipartPart>): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        val boundary = "----CloseAi" + System.currentTimeMillis()
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 30000
            connection.readTimeout = 180000
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            connection.setRequestProperty("Accept", "application/json")
            connection.outputStream.use { output ->
                parts.forEach { part -> writePart(output, boundary, part.name, part.fileName, part.mime, part.bytes) }
                output.write("--$boundary--\r\n".toByteArray(Charsets.UTF_8))
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw IllegalStateException("API HTTP $code: " + raw.take(500))
            return raw
        } finally { connection.disconnect() }
    }

    private fun writePart(output: java.io.OutputStream, boundary: String, name: String, fileName: String?, mime: String?, bytes: ByteArray) {
        output.write("--$boundary\r\n".toByteArray(Charsets.UTF_8))
        val file = if (fileName == null) "" else "; filename=\"$fileName\""
        output.write("Content-Disposition: form-data; name=\"$name\"$file\r\n".toByteArray(Charsets.UTF_8))
        if (mime != null) output.write("Content-Type: $mime\r\n".toByteArray(Charsets.UTF_8))
        output.write("\r\n".toByteArray(Charsets.UTF_8))
        output.write(bytes)
        output.write("\r\n".toByteArray(Charsets.UTF_8))
    }


    // ✦ حفظ الصورة الناتجة داخل معرض الصور على الجهاز.
    suspend fun saveImageToGallery(context: Context, source: String): Uri = withContext(Dispatchers.IO) {
        val bytes = when {
            source.startsWith("data:image/") -> {
                val encoded = source.substringAfter(",", "")
                if (encoded.isBlank()) throw IllegalStateException("Image data is empty.")
                Base64.decode(encoded, Base64.DEFAULT)
            }
            source.startsWith("content://") || source.startsWith("file://") -> {
                context.contentResolver.openInputStream(Uri.parse(source))?.use { it.readBytes() }
                    ?: throw IllegalStateException("Unable to read the generated image.")
            }
            source.startsWith("https://") || source.startsWith("http://") -> {
                val connection = URL(source).openConnection() as HttpURLConnection
                try {
                    connection.connectTimeout = 20000
                    connection.readTimeout = 90000
                    val status = connection.responseCode
                    if (status !in 200..299) throw IllegalStateException("Image download failed (HTTP $status).")
                    connection.inputStream.use { it.readBytes() }
                } finally { connection.disconnect() }
            }
            else -> throw IllegalStateException("Unsupported generated image format.")
        }
        if (bytes.isEmpty()) throw IllegalStateException("Downloaded image is empty.")
        val fileName = "CLOSE_AI_${System.currentTimeMillis()}.png"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/CLOSE AI")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Could not create a gallery image.")
            try {
                context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                    ?: throw IllegalStateException("Could not write the image to your gallery.")
                val completed = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
                context.contentResolver.update(uri, completed, null, null)
                uri
            } catch (error: Exception) {
                context.contentResolver.delete(uri, null, null)
                throw error
            }
        } else {
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                ?: throw IllegalStateException("The generated file is not a valid image.")
            val saved = MediaStore.Images.Media.insertImage(context.contentResolver, bitmap, fileName, "Created with CLOSE AI")
                ?: throw IllegalStateException("Could not save the image. Check storage permission.")
            Uri.parse(saved)
        }
    }

    // ✦ استخراج رابط الصورة أو بياناتها من استجابة NanoBanana.
    private fun parseImageResult(raw: String): EditedImage {
        val json = try { JSONObject(raw) } catch (_: Exception) {
            val direct = raw.trim()
            if (direct.startsWith("http://") || direct.startsWith("https://") || direct.startsWith("data:image/")) {
                return EditedImage(direct, "")
            }
            throw IllegalStateException("Image API returned an unsupported response: " + direct.take(350))
        }
        if ((json.has("success") && !json.optBoolean("success", true)) ||
            (json.has("status") && (json.opt("status") == false || json.optString("status").equals("error", true) || json.optString("status").equals("false", true)))) {
            throw IllegalStateException(
                json.optString("message").ifBlank { json.optString("error").ifBlank { "Image generation failed." } }
            )
        }
        val image = findImageUri(json)
            ?: throw IllegalStateException(
                "Image API returned no usable image URL. Response: " + raw.take(500)
            )
        val description = findString(json, listOf("description", "prompt", "message", "caption"))
        return EditedImage(image, description)
    }

    // ✦ استخراج الصورة من استجابات JSON المتداخلة سواء كانت Object أو Array.
    private fun findImageUri(value: Any?): String? {
        val acceptedKeys = listOf("image_url", "imageUrl", "url", "image", "src", "output", "result", "data")
        if (value is JSONObject) {
            acceptedKeys.forEach { key ->
                val found = findImageUri(value.opt(key))
                if (found != null) return found
            }
            val keys = value.keys()
            while (keys.hasNext()) {
                val found = findImageUri(value.opt(keys.next()))
                if (found != null) return found
            }
        } else if (value is JSONArray) {
            for (index in 0 until value.length()) {
                val found = findImageUri(value.opt(index))
                if (found != null) return found
            }
        } else if (value is String) {
            val candidate = value.trim()
            if (candidate.startsWith("https://") || candidate.startsWith("http://") || candidate.startsWith("data:image/")) {
                return candidate
            }
        }
        return null
    }

    private fun findString(json: JSONObject, keys: List<String>): String {
        keys.forEach { key ->
            val value = json.opt(key)
            if (value is String && value.isNotBlank()) return value
        }
        val names = json.keys()
        while (names.hasNext()) {
            val value = json.opt(names.next())
            if (value is JSONObject) {
                val nested = findString(value, keys)
                if (nested.isNotBlank()) return nested
            } else if (value is JSONArray) {
                for (i in 0 until value.length()) {
                    val nestedValue = value.opt(i)
                    if (nestedValue is JSONObject) {
                        val nested = findString(nestedValue, keys)
                        if (nested.isNotBlank()) return nested
                    }
                }
            }
        }
        return ""
    }

    private fun extensionFor(mime: String): String = when {
        mime.contains("png", true) -> "png"
        mime.contains("webp", true) -> "webp"
        mime.contains("gif", true) -> "gif"
        else -> "jpg"
    }
}

// ✦ JA3FAR DEVELOPER ✦