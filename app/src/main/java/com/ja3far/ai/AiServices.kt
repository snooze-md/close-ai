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
data class NezukoVoice(val id: String, val name: String, val language: String, val category: String, val gender: String, val description: String = "")
data class NezukoImageResult(val imageUri: String, val description: String)
data class EditedImage(val imageUri: String, val description: String)

object CloseAiServices {
    @Volatile private var activePlayer: MediaPlayer? = null

    private const val FAST_CHAT_URL = "https://api.nezuko-wa.web.id/api/ai/fast-chat"
    private const val DEEPSEEK_CHAT_URL = "https://api.nezuko-wa.web.id/api/ai/deepseek-chat"
    private const val HUMAN_VOICE_LIST_URL = "https://api.nezuko-wa.web.id/api/ai/human-voice-list"
    private const val ANIME_TTS_URL = "https://api.nezuko-wa.web.id/api/ai/anime-tts"
    private const val VOICE_TO_TEXT_URL = "https://api.nezuko-wa.web.id/api/tools/voice-to-text"
    private const val IMAGE_CREATE_URL = "https://api.nezuko-wa.web.id/api/aiimg/nanobanana-Create-images"
    private const val IMAGE_EDIT_URL = "https://api.nezuko-wa.web.id/api/aiimg/ai-image-edit"
    private const val IMAGE_PROMPT_URL = "https://api.nezuko-wa.web.id/api/ai/image-to-prompt"

    // ✦ محادثات CLOSE AI النصية عبر DeepSeek Chat API باستخدام سجل الرسائل الحقيقي. //
    suspend fun deepSeekChat(prompt: String, history: List<JSONObject> = emptyList()): String = withContext(Dispatchers.IO) {
        val messages = JSONArray()
        history.filter { it.optString("role") == "system" }.take(2).forEach { messages.put(JSONObject(it.toString())) }
        history.filter { it.optString("role") != "system" }.takeLast(18).forEach { item ->
            val role = item.optString("role", "user")
            val content = item.optString("content")
            if ((role == "user" || role == "assistant") && content.isNotBlank()) {
                messages.put(JSONObject().put("role", role).put("content", content.take(6000)))
            }
        }
        // ✦ نضيف السؤال الحالي فقط إذا لم يكن موجوداً في آخر رسالة. //
        val last = if (messages.length() > 0) messages.optJSONObject(messages.length() - 1) else null
        if (last?.optString("role") != "user" || last.optString("content") != prompt) {
            messages.put(JSONObject().put("role", "user").put("content", prompt))
        }
        val body = JSONObject()
            .put("messages", messages)
            .put("temperature", 0.7)
            .put("max_tokens", 2048)
        val raw = runInterruptible { postJson(DEEPSEEK_CHAT_URL, body.toString()) }
        val json = try { JSONObject(raw) } catch (_: Exception) {
            return@withContext raw.trim().takeIf { it.isNotBlank() }
                ?: throw IllegalStateException("DeepSeek API returned an empty response.")
        }
        if (json.has("success") && !json.optBoolean("success", true)) {
            throw IllegalStateException(json.optString("message", json.optString("error", "DeepSeek API request failed")))
        }
        val direct = findString(json, listOf("reply", "response", "answer", "result", "text", "content", "message", "data"))
        val choice = json.optJSONArray("choices")?.optJSONObject(0)
        val message = choice?.optJSONObject("message")?.optString("content").orEmpty()
        (message.ifBlank { direct }).takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("DeepSeek API returned no text: " + raw.take(400))
    }

    // ✦ قائمة الأصوات من human-voice-list مع دعم البحث والفلاتر والصفحات. //
    suspend fun humanVoiceList(
        query: String = "", lang: String = "", category: String = "",
        gender: String = "", sort: String = "", page: Int = 1, limit: Int = 30
    ): List<NezukoVoice> = withContext(Dispatchers.IO) {
        // ✦ نجمع كل صفحات الأصوات حتى تظهر القائمة كاملة داخل التطبيق. //
        fun pageUrl(pageNumber: Int): String {
            val params = listOf(
                "q" to query, "lang" to lang, "category" to category,
                "gender" to gender, "sort" to sort, "page" to pageNumber.toString(), "limit" to limit.toString()
            ).filter { it.second.isNotBlank() }
                .joinToString("&") { it.first + "=" + URLEncoder.encode(it.second, "UTF-8") }
            return HUMAN_VOICE_LIST_URL + "?" + params
        }
        fun parsePage(raw: String): Pair<List<NezukoVoice>, Int> {
            val root = JSONObject(raw)
            if (root.has("success") && !root.optBoolean("success", true)) {
                throw IllegalStateException(root.optString("message", "Unable to load voice catalogue."))
            }
            val array = findVoiceArray(root)
                ?: throw IllegalStateException("Voice catalogue response did not contain a voices list.")
            val voices = buildList {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val id = firstValue(item, listOf("voiceId", "voice_id", "id", "key"))
                    if (id.isBlank()) continue
                    add(NezukoVoice(
                        id = id,
                        name = firstValue(item, listOf("name", "title", "displayName")).ifBlank { id },
                        language = firstValue(item, listOf("language", "lang", "locale")),
                        category = firstValue(item, listOf("category", "type")),
                        gender = firstValue(item, listOf("gender")),
                        description = firstValue(item, listOf("description", "details"))
                    ))
                }
            }
            val pagination = root.optJSONObject("pagination") ?: root.optJSONObject("meta")
                ?: root.optJSONObject("data")?.optJSONObject("pagination")
            val totalPages = root.optInt("totalPages",
                root.optInt("total_pages", pagination?.optInt("totalPages", pagination?.optInt("total_pages", 1) ?: 1) ?: 1)
            ).coerceAtLeast(1)
            return voices to totalPages
        }
        val firstPage = parsePage(runInterruptible { getText(pageUrl(page), 45000) })
        val all = firstPage.first.toMutableList()
        val lastPage = (page + firstPage.second - 1).coerceAtMost(page + 19)
        for (pageNumber in (page + 1)..lastPage) {
            val next = parsePage(runInterruptible { getText(pageUrl(pageNumber), 45000) }).first
            all.addAll(next)
        }
        all.distinctBy { it.id }
    }

    // ✦ البحث عن مصفوفة الأصوات حتى لو كانت داخل data أو result. //
    private fun findVoiceArray(value: Any?): JSONArray? {
        if (value is JSONObject) {
            listOf("voices", "items", "results", "data").forEach { key ->
                value.optJSONArray(key)?.let { return it }
            }
            listOf("data", "result", "payload").forEach { key ->
                findVoiceArray(value.opt(key))?.let { return it }
            }
        }
        return null
    }

    private fun firstValue(item: JSONObject, keys: List<String>): String =
        keys.firstNotNullOfOrNull { key -> item.optString(key).takeIf { it.isNotBlank() && it != "null" } }.orEmpty()

    // ✦ محادثة الصوت تستخدم Copilot ثم تولّد الرد بصوت المستخدم المختار. //
    suspend fun voiceChat(prompt: String, voice: String = "722523118ee94709b661502c76b016b7", lang: String = "ar", speed: String = "1"): NezukoVoiceResult = withContext(Dispatchers.IO) {
        val closeAiPrompt = "You are CLOSE AI, an independent AI assistant. Identify yourself only as CLOSE AI. Reply naturally and concisely in language code " + lang + ".\nUser: " + prompt
        val query = "prompt=" + URLEncoder.encode(closeAiPrompt, "UTF-8") + "&model=Copilot"
        val chatRaw = runInterruptible { getText(FAST_CHAT_URL + "?" + query, 90000) }
        val chatJson = try { JSONObject(chatRaw) } catch (_: Exception) { JSONObject().put("reply", chatRaw) }
        if (chatJson.has("success") && !chatJson.optBoolean("success", true)) {
            throw IllegalStateException(chatJson.optString("message", chatJson.optString("error", "Copilot voice chat failed")))
        }
        val reply = findString(chatJson, listOf("reply", "response", "answer", "result", "text", "content", "message", "data"))
            .ifBlank { chatRaw.trim() }
        if (reply.isBlank()) throw IllegalStateException("Copilot returned an empty reply.")
        val audioUrl = animeTts(reply, voice, speed, "0.7")
        NezukoVoiceResult(reply, audioUrl)
    }

    // ✦ تحويل نص رد CLOSE AI إلى ملف صوتي عبر Anime TTS. //
    private suspend fun animeTts(text: String, voiceId: String, speed: String, temperature: String): String {
        val query = listOf(
            "text" to text, "voiceId" to voiceId, "speed" to speed, "temperature" to temperature
        ).joinToString("&") { it.first + "=" + URLEncoder.encode(it.second, "UTF-8") }
        val raw = runInterruptible { getText(ANIME_TTS_URL + "?" + query, 120000) }
        val json = try { JSONObject(raw) } catch (_: Exception) {
            val direct = raw.trim()
            if (direct.startsWith("http://") || direct.startsWith("https://")) return direct
            throw IllegalStateException("Anime TTS returned an unsupported response: " + direct.take(300))
        }
        if (json.has("success") && !json.optBoolean("success", true)) {
            throw IllegalStateException(json.optString("message", json.optString("error", "Text-to-speech failed")))
        }
        val audio = findString(json, listOf("audio_url", "audioUrl", "url", "audio", "audio_base64", "audioBase64", "base64", "data", "file", "download_url", "downloadUrl"))
        if (audio.isBlank()) throw IllegalStateException("Anime TTS returned no audio data: " + raw.take(350))
        return when {
            audio.startsWith("http://") || audio.startsWith("https://") || audio.startsWith("data:audio/") -> audio
            audio.length > 256 && audio.matches(Regex("[A-Za-z0-9_+/=\\-\\r\\n]+")) -> "data:audio/mpeg;base64," + audio
            else -> throw IllegalStateException("Anime TTS returned an unsupported audio format.")
        }
    }

    // ✦ الحفاظ على دالة تحويل التسجيل إلى نص للتوافق مع أي شاشة أو تدفق قديم. //
    suspend fun voiceToText(bytes: ByteArray, mimeType: String, fileName: String, language: String): String = withContext(Dispatchers.IO) {
        val uploadName = if (fileName.contains(".")) fileName else fileName + "." + extensionFor(mimeType)
        val parts = mutableListOf(MultipartPart("file", uploadName, mimeType, bytes))
        if (language.isNotBlank() && language != "auto") {
            parts.add(MultipartPart("language", null, null, language.toByteArray(Charsets.UTF_8)))
        }
        val raw = postMultipart(VOICE_TO_TEXT_URL, parts)
        val json = try { JSONObject(raw) } catch (_: Exception) {
            return@withContext raw.trim().takeIf { it.isNotBlank() }
                ?: throw IllegalStateException("Voice transcription returned an empty response.")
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


    suspend fun playAudio(url: String) = withContext(Dispatchers.IO) {
        val player = MediaPlayer()
        activePlayer = player
        var audioFile: File? = null
        try {
            val source = if (url.startsWith("data:audio/")) {
                val encoded = url.substringAfter(",", "")
                if (encoded.isBlank()) throw IllegalStateException("Audio data is empty.")
                val bytes = Base64.decode(encoded, Base64.DEFAULT or Base64.URL_SAFE)
                val file = File.createTempFile("close-ai-voice-", ".mp3")
                file.writeBytes(bytes)
                audioFile = file
                file.absolutePath
            } else url
            player.setDataSource(source)
            player.prepare()
            player.start()
            while (player.isPlaying && activePlayer === player) Thread.sleep(180)
        } finally {
            if (activePlayer === player) activePlayer = null
            try { player.stop() } catch (_: Exception) { }
            try { player.release() } catch (_: Exception) { }
            try { audioFile?.delete() } catch (_: Exception) { }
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