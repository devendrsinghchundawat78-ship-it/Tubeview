package com.tubeview.data.extractor

import com.tubeview.data.network.InnerTubeClient
import com.tubeview.model.StreamInfo
import com.tubeview.model.VideoFormat
import kotlinx.serialization.json.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.services.youtube.YoutubeJavaScriptPlayerManager
import org.schabi.newpipe.extractor.stream.StreamInfo as NPStreamInfo
import okhttp3.OkHttpClient
import java.io.IOException

/**
 * StreamResolver - ONLY responsible for resolving playable media formats.
 * Adapted from Echo's NewPipeExtractor + InnerTube player fallback chain.
 * No search/browse logic here.
 */
object StreamResolver {

    private var initialized = false

    private fun ensureInit() {
        if (initialized) return
        NewPipe.init(object : Downloader() {
            private val client = OkHttpClient.Builder().build()
            override fun get(url: String?, headers: MutableMap<String, MutableList<String>>?): String = throw IOException("Use download")
            override fun post(url: String?, headers: MutableMap<String, MutableList<String>>?, data: ByteArray?): String = throw IOException("Use download")
            override fun download(url: String?, headers: MutableMap<String, MutableList<String>>?): org.schabi.newpipe.extractor.downloader.Response {
                val req = okhttp3.Request.Builder().url(url!!)
                headers?.forEach { (k, v) -> v.forEach { req.addHeader(k, it) } }
                val resp = client.newCall(req.build()).execute()
                val body = resp.body?.string() ?: ""
                return org.schabi.newpipe.extractor.downloader.Response(resp.code, body, resp.headers.toMultimap(), "", "")
            }
        })
        initialized = true
    }

    suspend fun resolve(videoId: String): Result<StreamInfo> = withContext(Dispatchers.IO) {
        ensureInit()

        // 1) Primary: NewPipe extractor (most reliable for signature + throttling)
        try {
            val info = NPStreamInfo.getInfo(NewPipe.getService(0), "https://www.youtube.com/watch?v=$videoId")
            val formats = mutableListOf<VideoFormat>()
            val allStreams = info.videoStreams + info.videoOnlyStreams + info.audioStreams
            for (s in allStreams) {
                val url = s.content ?: continue
                val mime = s.getFormat()?.mimeType
                val isAudio = s is org.schabi.newpipe.extractor.stream.AudioStream
                formats.add(
                    FormatParser.parseNewPipeFormat(
                        itag = s.itagItem?.id ?: 0,
                        url = url,
                        mimeType = mime,
                        width = s.width,
                        height = s.height,
                        fps = s.fps,
                        bitrate = (s.averageBitrate * 1000).toInt().takeIf { it > 0 } ?: s.bitrate.takeIf { it > 0 } ?: 0,
                        isAudioStream = isAudio
                    )
                )
            }
            val hls = info.hlsUrl
            val dash = info.dashMpdUrl
            if (formats.isNotEmpty() || !hls.isNullOrBlank()) {
                if (!hls.isNullOrBlank() && formats.none { it.isHls }) {
                    formats.add(VideoFormat(itag = 0, url = hls, mimeType = "application/x-mpegURL", container = "m3u8", qualityLabel = "Auto(HLS)", isVideo = true, isHls = true))
                }
                val title = info.name ?: videoId
                val author = info.uploaderName ?: "Unknown"
                return@withContext Result.success(
                    StreamInfo(videoId = videoId, title = title, author = author, formats = formats, hlsUrl = hls, dashUrl = dash, expiresInSeconds = 3600, isLive = info.streamType.toString().contains("LIVE"))
                )
            }
        } catch (e: Exception) {
            // fall through to Innertube
        }

        // 2) Fallback: Innertube player API (WEB + ANDROID)
        val clients = listOf("WEB", "ANDROID")
        var lastErr: Exception? = null
        for (client in clients) {
            try {
                val playerJson = InnerTubeClient.player(videoId, client)
                val status = playerJson["playabilityStatus"]?.jsonObject?.get("status")?.jsonPrimitive?.contentOrNull
                if (status != "OK") {
                    lastErr = Exception("Playability $status: ${playerJson["playabilityStatus"]?.jsonObject?.get("reason")?.jsonPrimitive?.contentOrNull}")
                    continue
                }
                val streamingData = playerJson["streamingData"]?.jsonObject ?: continue
                val expires = streamingData["expiresInSeconds"]?.jsonPrimitive?.intOrNull ?: 3600
                val title = playerJson["videoDetails"]?.jsonObject?.get("title")?.jsonPrimitive?.contentOrNull ?: videoId
                val author = playerJson["videoDetails"]?.jsonObject?.get("author")?.jsonPrimitive?.contentOrNull ?: "Unknown"
                val hlsUrl = streamingData["hlsManifestUrl"]?.jsonPrimitive?.contentOrNull
                val dashUrl = streamingData["dashManifestUrl"]?.jsonPrimitive?.contentOrNull

                val formatsJson = mutableListOf<JsonObject>()
                streamingData["formats"]?.jsonArray?.forEach { formatsJson.add(it.jsonObject) }
                streamingData["adaptiveFormats"]?.jsonArray?.forEach { formatsJson.add(it.jsonObject) }

                val formats = formatsJson.mapNotNull { obj ->
                    var url = obj["url"]?.jsonPrimitive?.contentOrNull
                    if (url == null) {
                        val cipher = obj["signatureCipher"]?.jsonPrimitive?.contentOrNull ?: obj["cipher"]?.jsonPrimitive?.contentOrNull
                        if (cipher != null) url = deobfuscateCipher(cipher, videoId)
                    }
                    if (url == null) return@mapNotNull null
                    try { url = YoutubeJavaScriptPlayerManager.getUrlWithThrottlingParameterDeobfuscated(videoId, url) } catch (_: Exception) {}
                    FormatParser.parseInnertubeFormat(obj, url)
                }

                val all = if (!hlsUrl.isNullOrBlank() && formats.none { it.isHls }) {
                    formats + VideoFormat(0, hlsUrl, "application/x-mpegURL", "m3u8", isVideo = true, isHls = true, qualityLabel = "Auto(HLS)")
                } else formats

                if (all.isEmpty()) continue
                return@withContext Result.success(StreamInfo(videoId, title, author, all, hlsUrl, dashUrl, expires))
            } catch (e: Exception) {
                lastErr = e
            }
        }
        Result.failure(lastErr ?: Exception("Unable to resolve stream for $videoId"))
    }

    private fun deobfuscateCipher(cipher: String, videoId: String): String? = try {
        val params = cipher.split("&").associate {
            val kv = it.split("=", limit = 2)
            kv[0] to java.net.URLDecoder.decode(kv.getOrNull(1) ?: "", "UTF-8")
        }
        val s = params["s"] ?: return null
        val sp = params["sp"] ?: "sig"
        var url = params["url"] ?: return null
        url = java.net.URLDecoder.decode(url, "UTF-8")
        val deob = YoutubeJavaScriptPlayerManager.deobfuscateSignature(videoId, s)
        val sep = if (url.contains("?")) "&" else "?"
        "$url$sep$sp=$deob"
    } catch (_: Exception) { null }
}
