package com.tubeview.data.ota

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.net.URL

@Serializable
data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val changelog: String = "",
    val forceUpdate: Boolean = false
)

class UpdateManager(private val context: Context) {
    // Change this URL to your own JSON hosting (GitHub releases, Firebase, etc.)
    var updateJsonUrl: String = "https://raw.githubusercontent.com/EchoMusicApp/Echo-Music/main/update.json"
    // For TubeView, host your own: e.g. https://yourdomain.com/tubeview_update.json

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun checkForUpdate(currentVersionCode: Int): Result<UpdateInfo?> = withContext(Dispatchers.IO) {
        try {
            val text = URL(updateJsonUrl).readText()
            val info = json.decodeFromString<UpdateInfo>(text)
            if (info.versionCode > currentVersionCode) Result.success(info) else Result.success(null)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun downloadAndInstall(apkUrl: String, onProgress: (Int) -> Unit = {}) = withContext(Dispatchers.IO) {
        try {
            val file = File(context.getExternalFilesDir(null), "update.apk")
            URL(apkUrl).openStream().use { input ->
                file.outputStream().use { output ->
                    val total = input.available()
                    val buffer = ByteArray(8192)
                    var read: Int
                    var downloaded = 0
                    while (input.read(buffer).also { read = it } != -1) {
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (total > 0) onProgress((downloaded * 100 / total).coerceIn(0, 100))
                    }
                }
            }
            withContext(Dispatchers.Main) {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(intent)
            }
        } catch (e: Exception) {
            throw e
        }
    }
}
