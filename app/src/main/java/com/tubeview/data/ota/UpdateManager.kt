package com.tubeview.data.ota

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

@Serializable
data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val changelog: String = "",
    val forceUpdate: Boolean = false
)

/**
 * Real OTA update manager:
 *  - checkForUpdate() compares versionCode against a hosted update.json
 *  - downloadApk() downloads the APK with a progress callback
 *  - installApk() installs it via FileProvider (system install dialog shows once)
 *  - force updates: if update.json sets forceUpdate=true the app blocks until updated
 *
 * No Firebase / Play Store required — host update.json + APK on GitHub Releases.
 */
class UpdateManager(private val context: Context) {
    // TubeView's own update manifest. Host this file (e.g. via GitHub Releases / Pages):
    //   https://raw.githubusercontent.com/devendrsinghchundawat78-ship-it/Tubeview/main/update.json
    var updateJsonUrl: String =
        "https://raw.githubusercontent.com/devendrsinghchundawat78-ship-it/Tubeview/main/update.json"

    private val json = Json { ignoreUnknownKeys = true }

    val apkFile: File get() = File(context.getExternalFilesDir(null), "tubeview_update.apk")

    /** Returns the update info if a newer version exists, else null. */
    suspend fun checkForUpdate(currentVersionCode: Int): Result<UpdateInfo?> = withContext(Dispatchers.IO) {
        try {
            val conn = URL(updateJsonUrl).openConnection() as HttpURLConnection
            conn.connectTimeout = 10000
            conn.readTimeout = 10000
            conn.requestMethod = "GET"
            val code = conn.responseCode
            if (code != 200) {
                Result.failure(Exception("Update server returned $code"))
            } else {
                val text = conn.inputStream.bufferedReader().use { it.readText() }
                val info = json.decodeFromString<UpdateInfo>(text)
                if (info.versionCode > currentVersionCode) Result.success(info) else Result.success(null)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Downloads the APK to [apkFile] and reports progress 0..100.
     * Returns the file on success.
     */
    suspend fun downloadApk(apkUrl: String, onProgress: (Int) -> Unit = {}): Result<File> = withContext(Dispatchers.IO) {
        try {
            val conn = URL(apkUrl).openConnection() as HttpURLConnection
            conn.connectTimeout = 20000
            conn.readTimeout = 30000
            conn.instanceFollowRedirects = true
            val code = conn.responseCode
            if (code !in 200..299) {
                return@withContext Result.failure(Exception("Download failed (HTTP $code)"))
            }
            val total = conn.contentLengthLong
            apkFile.parentFile?.mkdirs()
            apkFile.outputStream().use { output ->
                conn.inputStream.use { input ->
                    val buffer = ByteArray(8192)
                    var downloaded = 0L
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (total > 0) onProgress((downloaded * 100 / total).toInt().coerceIn(0, 100))
                    }
                }
            }
            if (apkFile.length() > 0) Result.success(apkFile) else Result.failure(Exception("Empty download"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** Whether the app is allowed to install unknown apps (needed once on Android 8+). */
    fun canInstallUnknownApps(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            context.packageManager.canRequestPackageInstalls()
    }

    /** Opens the system screen where the user allows "Install unknown apps" for TubeView. */
    fun requestInstallPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val intent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                )
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
            } catch (_: Exception) {}
        }
    }

    /** Installs the downloaded APK via the system package installer. */
    fun installApk(): Boolean {
        if (!apkFile.exists() || apkFile.length() == 0L) return false
        return try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", apkFile)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            false
        }
    }
}
