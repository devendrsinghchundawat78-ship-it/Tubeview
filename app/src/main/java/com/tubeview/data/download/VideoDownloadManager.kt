package com.tubeview.data.download

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.widget.Toast
import com.tubeview.model.StreamInfo
import com.tubeview.model.VideoFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class VideoDownloadManager(private val context: Context) {

    data class DownloadOption(
        val format: VideoFormat,
        val label: String,
        val isProgressive: Boolean,
        val isAudioOnly: Boolean = false
    )

    fun getVideoOptions(stream: StreamInfo): List<DownloadOption> {
        val progressive = stream.progressiveFormats()
        return progressive.distinctBy { it.qualityLabel }.sortedByDescending { it.height ?: 0 }.map { fmt ->
            val sizeText = fmt.contentLength?.let { "${it / (1024*1024)} MB" } ?: "${fmt.bitrate/1000} kbps"
            DownloadOption(fmt, "${fmt.qualityLabel} • ${fmt.container} • $sizeText • with audio", true, false)
        }
    }

    fun getAudioOptions(stream: StreamInfo): List<DownloadOption> {
        return stream.audioOnlyFormats().distinctBy { it.itag }.sortedByDescending { it.bitrate }.map { fmt ->
            val kbps = fmt.bitrate / 1000
            val codec = fmt.audioCodec ?: fmt.container ?: "m4a"
            DownloadOption(fmt, "Audio $codec • ${kbps} kbps • ${fmt.mimeType}", false, true)
        }.ifEmpty {
            stream.formats.filter { it.isAudio }.distinctBy { it.itag }.map { fmt ->
                DownloadOption(fmt, "Audio ${fmt.mimeType} • ${fmt.bitrate/1000} kbps", false, true)
            }
        }
    }

    // Backward compat for old UI
    fun getDownloadOptions(stream: StreamInfo): List<DownloadOption> = getVideoOptions(stream)

    suspend fun enqueueDownload(stream: StreamInfo, format: VideoFormat) = withContext(Dispatchers.Main) {
        try {
            val safeTitle = stream.title.replace(Regex("[\\\\/:*?\"<>|]"), "_").take(80)
            val ext = when {
                format.isAudio && !format.isVideo || format.isAudio && !format.isVideo -> if (format.mimeType.contains("webm") || format.container == "webm") "webm" else "m4a"
                format.container != null -> format.container!!
                format.mimeType.contains("webm") -> "webm"
                else -> "mp4"
            }
            val qualitySuffix = when {
                format.isAudio && !format.isVideo || (format.isAudio && !format.isVideo) -> "audio_${format.itag}"
                else -> format.qualityLabel?.replace("p","p") ?: "itag${format.itag}"
            }
            val fileName = "${safeTitle}_${qualitySuffix}.$ext"
            val request = DownloadManager.Request(Uri.parse(format.url)).apply {
                setTitle(safeTitle)
                setDescription(if (format.isAudio) "Audio download • $qualitySuffix" else "Video download • $qualitySuffix")
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "TubeView/$fileName")
                setAllowedOverMetered(true)
                setAllowedOverRoaming(true)
                addRequestHeader("User-Agent", "Mozilla/5.0")
            }
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            dm.enqueue(request)
            Toast.makeText(context, "Download started: $fileName", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(context, "Download failed: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }
}
