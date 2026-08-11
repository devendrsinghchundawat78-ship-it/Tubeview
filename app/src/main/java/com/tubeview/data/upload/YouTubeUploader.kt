package com.tubeview.data.upload

import com.tubeview.data.auth.SessionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import java.io.File
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Uploads a video to YouTube using the signed-in web session (cookies from
 * SessionManager). This is the same "web upload" flow yt-dlp uses — no Google
 * Cloud API key required.
 *
 * Flow:
 *  1. GET youtube.com/upload  -> extract XSRF token
 *  2. POST metadata_upload    -> scottyResourceId
 *  3. PUT resumable_upload    -> upload the video bytes (with progress)
 *  4. POST finalize_upload    -> get the new videoId
 *
 * NOTE: YouTube's web upload endpoints are internal and can change. Every step
 * is guarded with try/catch so a failure shows a clear message instead of a crash.
 */
class YouTubeUploader {

    data class UploadResult(val videoId: String?, val message: String)

    suspend fun upload(
        file: File,
        title: String,
        description: String,
        privacy: String, // "public" | "unlisted" | "private"
        onProgress: (Int) -> Unit
    ): Result<UploadResult> = withContext(Dispatchers.IO) {
        try {
            val cookies = SessionManager.cookies
            if (cookies.isNullOrBlank()) {
                return@withContext Result.failure(IllegalStateException("Not signed in to YouTube"))
            }
            val client = OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(180, TimeUnit.SECONDS)
                .writeTimeout(600, TimeUnit.SECONDS)
                .build()

            onProgress(5)

            // 1. XSRF token
            val token = fetchXSRFToken(client, cookies)
                ?: return@withContext Result.failure(IllegalStateException("Could not get upload session token (session may be expired — sign out and sign in again)"))
            onProgress(10)

            // 2. metadata
            val scotty = metadataUpload(client, cookies, token, title, description, privacy)
                ?: return@withContext Result.failure(IllegalStateException("YouTube rejected the upload metadata (session may be expired)"))
            onProgress(20)

            // 3. video bytes
            val resourceId = resumableUpload(client, cookies, scotty, file, onProgress)
                ?: return@withContext Result.failure(IllegalStateException("Video upload failed — check your connection and try again"))

            // 4. finalize
            val videoId = finalizeUpload(client, cookies, token, resourceId)
            Result.success(
                UploadResult(
                    videoId,
                    if (videoId != null) "Upload complete! youtube.com/watch?v=$videoId" else "Upload finalized"
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ---- step 1 ----
    private fun fetchXSRFToken(client: OkHttpClient, cookies: String): String? {
        val req = Request.Builder()
            .url("https://www.youtube.com/upload")
            .header("User-Agent", UA)
            .header("Cookie", cookies)
            .build()
        client.newCall(req).execute().use { resp ->
            val html = resp.body?.string() ?: return null
            return Regex("\"XSRF_TOKEN\"\\s*:\\s*\"([^\"]+)\"").find(html)?.groupValues?.get(1)
        }
    }

    // ---- step 2 ----
    private fun metadataUpload(
        client: OkHttpClient,
        cookies: String,
        token: String,
        title: String,
        description: String,
        privacy: String
    ): String? {
        val privacyKey = when (privacy) {
            "unlisted" -> "unlisted"
            "private" -> "private"
            else -> "public"
        }
        val bodyJson = buildString {
            append("{")
            append("\"client\":{\"clientName\":\"WEB\",\"clientVersion\":\"$CLIENT_VERSION\"},")
            append("\"title\":").append(Json.encodeToJsonElement(title).toString()).append(",")
            append("\"description\":").append(Json.encodeToJsonElement(description).toString()).append(",")
            append("\"language\":\"en\",\"category\":22,\"tags\":[],")
            append("\"privacy\":{\"$privacyKey\":{}}")
            append("}")
        }
        val req = Request.Builder()
            .url("$UPLOAD_BASE?action=metadata_upload")
            .post(bodyJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .header("User-Agent", UA)
            .header("Cookie", cookies)
            .header("Origin", "https://www.youtube.com")
            .header("Referer", "https://www.youtube.com/upload")
            .build()
        client.newCall(req).execute().use { resp ->
            val text = resp.body?.string() ?: return null
            if (resp.code != 200) return null
            return try {
                val root = Json.parseToJsonElement(text).jsonObject
                val scotty = root["scottyResourceId"]?.jsonObject ?: return null
                scotty["scottyResourceId"]?.jsonPrimitive?.content
                    ?: scotty["uploadUrl"]?.jsonPrimitive?.content
            } catch (_: Exception) { null }
        }
    }

    // ---- step 3 ----
    private fun resumableUpload(
        client: OkHttpClient,
        cookies: String,
        scotty: String,
        file: File,
        onProgress: (Int) -> Unit
    ): String? {
        val url = if (scotty.startsWith("http")) scotty else {
            "$UPLOAD_BASE?action=resumable_upload&scottyResourceId=${URLEncoder.encode(scotty, "UTF-8")}"
        }
        val mime = guessMime(file)
        val body = ProgressRequestBody(file, mime.toMediaType()) { sent, total ->
            val pct = if (total > 0) (20 + (sent * 70 / total)).toInt().coerceIn(20, 90) else 20
            onProgress(pct)
        }
        val req = Request.Builder()
            .url(url)
            .put(body)
            .header("User-Agent", UA)
            .header("Cookie", cookies)
            .header("Origin", "https://www.youtube.com")
            .header("Referer", "https://www.youtube.com/upload")
            .build()
        client.newCall(req).execute().use { resp ->
            val text = resp.body?.string() ?: return null
            if (resp.code !in 200..299) return null
            return try {
                val root = Json.parseToJsonElement(text).jsonObject
                root["resourceId"]?.jsonPrimitive?.content
                    ?: root["resourceId"]?.jsonObject?.get("resourceId")?.jsonPrimitive?.content
                    ?: root["scottyResourceId"]?.jsonPrimitive?.content
            } catch (_: Exception) { null }
        }
    }

    // ---- step 4 ----
    private fun finalizeUpload(
        client: OkHttpClient,
        cookies: String,
        token: String,
        resourceId: String
    ): String? {
        val bodyJson = buildString {
            append("{\"resourceId\":{\"resourceId\":").append(Json.encodeToJsonElement(resourceId).toString()).append("},")
            append("\"frontendUploadId\":\"tubeview_upload_${System.currentTimeMillis()}\"}")
        }
        val req = Request.Builder()
            .url("$UPLOAD_BASE?action=finalize_upload")
            .post(bodyJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .header("User-Agent", UA)
            .header("Cookie", cookies)
            .header("Origin", "https://www.youtube.com")
            .header("Referer", "https://www.youtube.com/upload")
            .build()
        client.newCall(req).execute().use { resp ->
            val text = resp.body?.string() ?: return null
            return try {
                Json.parseToJsonElement(text).jsonObject["videoId"]?.jsonPrimitive?.content
            } catch (_: Exception) { null }
        }
    }

    private fun guessMime(file: File): String {
        val name = file.name.lowercase()
        return when {
            name.endsWith(".mp4") || name.endsWith(".m4v") -> "video/mp4"
            name.endsWith(".mkv") -> "video/x-matroska"
            name.endsWith(".webm") -> "video/webm"
            name.endsWith(".mov") -> "video/quicktime"
            name.endsWith(".avi") -> "video/x-msvideo"
            name.endsWith(".3gp") -> "video/3gpp"
            else -> "video/mp4"
        }
    }

    private class ProgressRequestBody(
        private val file: File,
        private val contentType: MediaType,
        private val onProgress: (sent: Long, total: Long) -> Unit
    ) : RequestBody() {
        override fun contentType(): MediaType = contentType
        override fun contentLength(): Long = file.length()

        override fun writeTo(sink: BufferedSink) {
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            var sent = 0L
            file.inputStream().use { input ->
                var read = input.read(buffer)
                while (read != -1) {
                    sent += read
                    sink.write(buffer, 0, read)
                    onProgress(sent, contentLength())
                    read = input.read(buffer)
                }
            }
        }
    }

    companion object {
        private const val UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
        private const val UPLOAD_BASE = "https://upload.youtube.com/upload_web"
        private const val CLIENT_VERSION = "2.20260120.01.00"
    }
}
