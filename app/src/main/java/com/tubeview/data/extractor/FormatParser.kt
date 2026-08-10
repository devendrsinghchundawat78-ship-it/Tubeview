package com.tubeview.data.extractor

import com.tubeview.model.VideoFormat
import kotlinx.serialization.json.*

/**
 * FormatParser - pure parsing of Innertube PlayerResponse and NewPipe stream objects
 * into unified VideoFormat models. No network calls.
 * Adapted from Echo's PlayerResponse.StreamingData.Format parsing.
 */
object FormatParser {

    fun parseInnertubeFormat(obj: JsonObject, resolvedUrl: String): VideoFormat {
        val itag = obj["itag"]?.jsonPrimitive?.intOrNull ?: 0
        val mimeType = obj["mimeType"]?.jsonPrimitive?.contentOrNull ?: "video/mp4"
        val container = mimeType.substringBefore(";").substringAfter("/", "").trim().ifEmpty { null }
        val codecsRaw = mimeType.substringAfter("codecs=\"", "").substringBefore("\"").takeIf { it != mimeType }
        val (vCodec, aCodec) = parseCodecs(codecsRaw)

        val isHls = resolvedUrl.contains("m3u8") || mimeType.contains("mpegURL") || mimeType.contains("application/x-mpegURL")
        // YouTube adaptive: audio has no width/height
        val width = obj["width"]?.jsonPrimitive?.intOrNull
        val height = obj["height"]?.jsonPrimitive?.intOrNull
        val isVideo = width != null || mimeType.contains("video")
        // audio if no width/height and mime contains audio, or explicit audio fields
        val isAudio = when {
            mimeType.contains("audio") && !mimeType.contains("video") -> true
            width == null && height == null && obj["audioQuality"] != null -> true
            width == null && height == null && obj["audioSampleRate"] != null -> true
            else -> mimeType.contains("audio")
        }

        return VideoFormat(
            itag = itag,
            url = resolvedUrl,
            mimeType = mimeType,
            container = container,
            codecs = codecsRaw,
            videoCodec = vCodec,
            audioCodec = aCodec,
            width = width,
            height = height,
            fps = obj["fps"]?.jsonPrimitive?.intOrNull,
            bitrate = obj["bitrate"]?.jsonPrimitive?.intOrNull ?: obj["averageBitrate"]?.jsonPrimitive?.intOrNull ?: 0,
            audioBitrate = obj["averageBitrate"]?.jsonPrimitive?.intOrNull,
            audioSampleRate = obj["audioSampleRate"]?.jsonPrimitive?.intOrNull,
            qualityLabel = obj["qualityLabel"]?.jsonPrimitive?.contentOrNull,
            quality = obj["quality"]?.jsonPrimitive?.contentOrNull,
            isVideo = isVideo || (height != null),
            isAudio = isAudio || mimeType.contains("audio"),
            isHls = isHls,
            approxDurationMs = obj["approxDurationMs"]?.jsonPrimitive?.contentOrNull?.toLongOrNull(),
            contentLength = obj["contentLength"]?.jsonPrimitive?.contentOrNull?.toLongOrNull(),
            lastModified = obj["lastModified"]?.jsonPrimitive?.longOrNull
        )
    }

    fun parseNewPipeFormat(
        itag: Int,
        url: String,
        mimeType: String?,
        width: Int,
        height: Int,
        fps: Int,
        bitrate: Int,
        isAudioStream: Boolean
    ): VideoFormat {
        val mime = mimeType ?: if (isAudioStream) "audio/mp4" else "video/mp4"
        val container = mime.substringBefore(";").substringAfter("/","").trim().ifEmpty { null }
        val codecsRaw = mime.substringAfter("codecs=\"","").substringBefore("\"").takeIf { it != mime }
        val (vCodec, aCodec) = parseCodecs(codecsRaw)
        val isHls = url.contains("m3u8") || mime.contains("mpegURL")
        val qLabel = if (height > 0) "${height}p" else null
        return VideoFormat(
            itag = itag,
            url = url,
            mimeType = mime,
            container = container,
            codecs = codecsRaw,
            videoCodec = vCodec,
            audioCodec = aCodec,
            width = width.takeIf { it > 0 },
            height = height.takeIf { it > 0 },
            fps = fps.takeIf { it > 0 },
            bitrate = bitrate,
            qualityLabel = qLabel,
            isVideo = !isAudioStream,
            isAudio = isAudioStream,
            isHls = isHls
        )
    }

    private fun parseCodecs(raw: String?): Pair<String?, String?> {
        if (raw == null) return null to null
        // codecs="avc1.640028, mp4a.40.2"  or single
        val parts = raw.split(",").map { it.trim() }
        var v: String? = null
        var a: String? = null
        for (p in parts) {
            when {
                p.startsWith("avc") || p.startsWith("vp9") || p.startsWith("vp09") || p.startsWith("av01") -> v = p
                p.startsWith("mp4a") || p.startsWith("opus") || p.startsWith("vorbis") -> a = p
                else -> if (v == null) v = p else a = p
            }
        }
        return v to a
    }
}
