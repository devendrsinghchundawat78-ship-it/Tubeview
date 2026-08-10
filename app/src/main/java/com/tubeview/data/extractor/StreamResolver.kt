package com.tubeview.data.extractor

import com.tubeview.data.network.InnerTubeClient
import com.tubeview.model.StreamInfo
import com.tubeview.model.VideoFormat
import kotlinx.serialization.json.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.services.youtube.YoutubeJavaScriptPlayerManager
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.StreamInfo as NPStreamInfo
import org.schabi.newpipe.extractor.stream.VideoStream
import okhttp3.OkHttpClient
import java.io.IOException

object StreamResolver {
    private var initialized = false
    private fun ensureInit() {
        if (initialized) return
        NewPipe.init(object : Downloader() {
            private val client = OkHttpClient.Builder().build()
            @Throws(IOException::class)
            override fun execute(request: Request): Response {
                val httpMethod = request.httpMethod()
                val url = request.url()
                val headers = request.headers()
                val dataToSend = request.dataToSend()
                val builder = okhttp3.Request.Builder().url(url).method(httpMethod, dataToSend?.let { okhttp3.RequestBody.create(null, it) })
                headers.forEach { (k, v) -> v.forEach { builder.addHeader(k, it) } }
                val resp = client.newCall(builder.build()).execute()
                val body = resp.body?.string() ?: ""
                return Response(resp.code, body, resp.headers.toMultimap(), body, resp.request.url.toString())
            }
        })
        initialized = true
    }

    suspend fun resolve(videoId: String): Result<StreamInfo> = withContext(Dispatchers.IO) {
        ensureInit()
        try {
            val info = NPStreamInfo.getInfo(NewPipe.getService(0), "https://www.youtube.com/watch?v=$videoId")
            val formats = mutableListOf<VideoFormat>()
            val allStreams = mutableListOf<org.schabi.newpipe.extractor.stream.Stream>()
            allStreams.addAll(info.videoStreams)
            allStreams.addAll(info.videoOnlyStreams)
            allStreams.addAll(info.audioStreams)
            for (s in allStreams) {
                val url = s.getContent() ?: continue
                val mime = s.getFormat()?.mimeType
                val isAudio = s is AudioStream
                val width = if (s is VideoStream) s.getWidth() else 0
                val height = if (s is VideoStream) s.getHeight() else 0
                val fps = if (s is VideoStream) s.getFps() else 0
                val bitrate = when (s) {
                    is AudioStream -> (if (s.getAverageBitrate() > 0) s.getAverageBitrate() else s.getBitrate())
                    is VideoStream -> s.getBitrate()
                    else -> 0
                }
                val itag = when (s) {
                    is AudioStream -> s.getItagItem()?.getId() ?: (if (s.getItag() > 0) s.getItag() else s.getId().toIntOrNull() ?: 0)
                    is VideoStream -> s.getItagItem()?.getId() ?: (if (s.getItag() > 0) s.getItag() else s.getId().toIntOrNull() ?: 0)
                    else -> s.getId().toIntOrNull() ?: 0
                }
                formats.add(
                    FormatParser.parseNewPipeFormat(
                        itag = itag,
                        url = url,
                        mimeType = mime,
                        width = width,
                        height = height,
                        fps = fps,
                        bitrate = bitrate,
                        isAudioStream = isAudio
                    )
                )
            }
            val hls = info.getHlsUrl()
            val dash = info.getDashMpdUrl()
            if (formats.isNotEmpty() || !hls.isNullOrBlank()) {
                if (!hls.isNullOrBlank() && formats.none { it.isHls }) {
                    formats.add(VideoFormat(itag = 0, url = hls, mimeType = "application/x-mpegURL", container = "m3u8", qualityLabel = "Auto(HLS)", isVideo = true, isHls = true))
                }
                val title = info.getName() ?: videoId
                val author = info.getUploaderName() ?: "Unknown"
                val isLive = info.getStreamType().toString().contains("LIVE")
                return@withContext Result.success(StreamInfo(videoId = videoId, title = title, author = author, formats = formats, hlsUrl = hls, dashUrl = dash, expiresInSeconds = 3600, isLive = isLive))
            }
        } catch (_: Exception) {}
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
            } catch (e: Exception) { lastErr = e }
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
