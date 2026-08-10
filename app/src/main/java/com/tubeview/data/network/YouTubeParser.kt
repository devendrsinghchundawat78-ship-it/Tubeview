package com.tubeview.data.network

import com.tubeview.model.VideoItem
import kotlinx.serialization.json.*

/**
 * Parses Innertube JSON responses for general YouTube content.
 * Handles videoRenderer, reelItemRenderer, richItemRenderer etc.
 */
object YouTubeParser {

    fun parseSearchVideos(json: JsonObject): List<VideoItem> {
        val items = mutableListOf<VideoItem>()
        try {
            val contents = json["contents"]?.jsonObject
                ?.get("twoColumnSearchResultsRenderer")?.jsonObject
                ?.get("primaryContents")?.jsonObject
                ?.get("sectionListRenderer")?.jsonObject
                ?.get("contents")?.jsonArray ?: json["contents"]?.jsonObject
                ?.get("sectionListRenderer")?.jsonObject?.get("contents")?.jsonArray
                ?: buildJsonArray {}

            for (section in contents) {
                val secObj = section.jsonObject
                // itemSectionRenderer
                val itemSection = secObj["itemSectionRenderer"]?.jsonObject?.get("contents")?.jsonArray
                if (itemSection != null) {
                    for (it in itemSection) parseRenderer(it.jsonObject)?.let { items.add(it) }
                }
                // richGridRenderer for home
                val richContents = secObj["richGridRenderer"]?.jsonObject?.get("contents")?.jsonArray
                if (richContents != null) {
                    for (rc in richContents) {
                        val rich = rc.jsonObject["richItemRenderer"]?.jsonObject?.get("content")?.jsonObject
                        if (rich != null) parseRenderer(rich)?.let { items.add(it) }
                        // also handle richSection
                    }
                }
                // continuationItemRenderer ignore
                // Search may also have shelfRenderer
                val shelf = secObj["shelfRenderer"]?.jsonObject?.get("content")?.jsonObject
                if (shelf != null) {
                    val vert = shelf["verticalListRenderer"]?.jsonObject?.get("items")?.jsonArray
                    vert?.forEach { parseRenderer(it.jsonObject)?.let { v -> items.add(v) } }
                }
                val reel = secObj["reelShelfRenderer"]?.jsonObject?.get("items")?.jsonArray
                reel?.forEach { parseRenderer(it.jsonObject)?.let { v -> items.add(v) } }
            }

            // fallback: try to walk all videoRenderer in json
            if (items.isEmpty()) {
                walkForVideos(json, items)
            }
        } catch (e: Exception) {
            // fallback walk
            walkForVideos(json, items)
        }
        return items.distinctBy { it.videoId }
    }

    fun parseBrowseVideos(json: JsonObject): List<VideoItem> {
        val items = mutableListOf<VideoItem>()
        walkForVideos(json, items)
        return items.distinctBy { it.videoId }
    }

    private fun walkForVideos(element: JsonElement, out: MutableList<VideoItem>) {
        when (element) {
            is JsonObject -> {
                if (element.containsKey("videoRenderer")) {
                    parseVideoRenderer(element["videoRenderer"]!!.jsonObject)?.let { out.add(it) }
                } else if (element.containsKey("reelItemRenderer")) {
                    parseReelRenderer(element["reelItemRenderer"]!!.jsonObject)?.let { out.add(it) }
                } else if (element.containsKey("gridVideoRenderer")) {
                    parseGridRenderer(element["gridVideoRenderer"]!!.jsonObject)?.let { out.add(it) }
                } else if (element.containsKey("compactVideoRenderer")) {
                    parseCompactRenderer(element["compactVideoRenderer"]!!.jsonObject)?.let { out.add(it) }
                } else {
                    element.values.forEach { walkForVideos(it, out) }
                }
            }
            is JsonArray -> element.forEach { walkForVideos(it, out) }
            else -> {}
        }
    }

    private fun parseRenderer(obj: JsonObject): VideoItem? {
        return when {
            obj.containsKey("videoRenderer") -> parseVideoRenderer(obj["videoRenderer"]!!.jsonObject)
            obj.containsKey("compactVideoRenderer") -> parseCompactRenderer(obj["compactVideoRenderer"]!!.jsonObject)
            obj.containsKey("gridVideoRenderer") -> parseGridRenderer(obj["gridVideoRenderer"]!!.jsonObject)
            obj.containsKey("reelItemRenderer") -> parseReelRenderer(obj["reelItemRenderer"]!!.jsonObject)
            obj.containsKey("reelVideoRenderer") -> parseReelRenderer(obj["reelVideoRenderer"]!!.jsonObject)
            else -> null
        }
    }

    private fun parseVideoRenderer(r: JsonObject): VideoItem? {
        val videoId = r["videoId"]?.jsonPrimitive?.contentOrNull ?: return null
        val title = r["title"]?.jsonObject?.get("runs")?.jsonArray?.firstOrNull()?.jsonObject?.get("text")?.jsonPrimitive?.contentOrNull
            ?: r["title"]?.jsonObject?.get("simpleText")?.jsonPrimitive?.contentOrNull ?: "Untitled"
        val thumb = r["thumbnail"]?.jsonObject?.get("thumbnails")?.jsonArray?.lastOrNull()?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull
            ?: r["thumbnail"]?.jsonObject?.get("thumbnails")?.jsonArray?.firstOrNull()?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull ?: ""
        val channelName = r["ownerText"]?.jsonObject?.get("runs")?.jsonArray?.firstOrNull()?.jsonObject?.get("text")?.jsonPrimitive?.contentOrNull
            ?: r["longBylineText"]?.jsonObject?.get("runs")?.jsonArray?.firstOrNull()?.jsonObject?.get("text")?.jsonPrimitive?.contentOrNull
            ?: r["shortBylineText"]?.jsonObject?.get("runs")?.jsonArray?.firstOrNull()?.jsonObject?.get("text")?.jsonPrimitive?.contentOrNull
            ?: "Unknown"
        val channelId = r["ownerText"]?.jsonObject?.get("runs")?.jsonArray?.firstOrNull()?.jsonObject
            ?.get("navigationEndpoint")?.jsonObject?.get("browseEndpoint")?.jsonObject?.get("browseId")?.jsonPrimitive?.contentOrNull
            ?: r["longBylineText"]?.jsonObject?.get("runs")?.jsonArray?.firstOrNull()?.jsonObject
            ?.get("navigationEndpoint")?.jsonObject?.get("browseEndpoint")?.jsonObject?.get("browseId")?.jsonPrimitive?.contentOrNull
        val viewCount = r["viewCountText"]?.jsonObject?.get("simpleText")?.jsonPrimitive?.contentOrNull
            ?: r["viewCountText"]?.jsonObject?.get("runs")?.jsonArray?.joinToString("") { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull ?: "" }
        val published = r["publishedTimeText"]?.jsonObject?.get("simpleText")?.jsonPrimitive?.contentOrNull
        val duration = r["lengthText"]?.jsonObject?.get("simpleText")?.jsonPrimitive?.contentOrNull
            ?: r["lengthText"]?.jsonObject?.get("runs")?.jsonArray?.joinToString("") { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull ?: "" }
        val durationSec = parseDuration(duration)
        val isLive = r["badges"]?.jsonArray?.any {
            it.jsonObject["metadataBadgeRenderer"]?.jsonObject?.get("label")?.jsonPrimitive?.contentOrNull?.contains("LIVE", true) == true
        } == true
        return VideoItem(
            videoId = videoId, title = title, channelName = channelName, channelId = channelId,
            viewCountText = viewCount, thumbnailUrl = thumb, durationText = duration,
            durationSeconds = durationSec, publishedText = published, isLive = isLive
        )
    }

    private fun parseCompactRenderer(r: JsonObject): VideoItem? {
        val videoId = r["videoId"]?.jsonPrimitive?.contentOrNull ?: return null
        val title = r["title"]?.jsonObject?.get("simpleText")?.jsonPrimitive?.contentOrNull
            ?: r["title"]?.jsonObject?.get("runs")?.jsonArray?.firstOrNull()?.jsonObject?.get("text")?.jsonPrimitive?.contentOrNull ?: "Untitled"
        val thumb = r["thumbnail"]?.jsonObject?.get("thumbnails")?.jsonArray?.lastOrNull()?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull ?: ""
        val channel = r["longBylineText"]?.jsonObject?.get("runs")?.jsonArray?.firstOrNull()?.jsonObject?.get("text")?.jsonPrimitive?.contentOrNull ?: "Unknown"
        val viewCount = r["viewCountText"]?.jsonObject?.get("simpleText")?.jsonPrimitive?.contentOrNull
        val published = r["publishedTimeText"]?.jsonObject?.get("simpleText")?.jsonPrimitive?.contentOrNull
        val dur = r["lengthText"]?.jsonObject?.get("simpleText")?.jsonPrimitive?.contentOrNull
        return VideoItem(videoId=videoId, title=title, channelName=channel, thumbnailUrl=thumb, viewCountText=viewCount, publishedText=published, durationText=dur, durationSeconds=parseDuration(dur))
    }

    private fun parseGridRenderer(r: JsonObject): VideoItem? {
        val videoId = r["videoId"]?.jsonPrimitive?.contentOrNull ?: return null
        val title = r["title"]?.jsonObject?.get("runs")?.jsonArray?.firstOrNull()?.jsonObject?.get("text")?.jsonPrimitive?.contentOrNull
            ?: r["title"]?.jsonObject?.get("simpleText")?.jsonPrimitive?.contentOrNull ?: "Untitled"
        val thumb = r["thumbnail"]?.jsonObject?.get("thumbnails")?.jsonArray?.lastOrNull()?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull ?: ""
        val channel = r["shortBylineText"]?.jsonObject?.get("runs")?.jsonArray?.firstOrNull()?.jsonObject?.get("text")?.jsonPrimitive?.contentOrNull ?: "Unknown"
        val viewCount = r["viewCountText"]?.jsonObject?.get("simpleText")?.jsonPrimitive?.contentOrNull
        val published = r["publishedTimeText"]?.jsonObject?.get("simpleText")?.jsonPrimitive?.contentOrNull
        val dur = r["thumbnailOverlays"]?.jsonArray?.firstOrNull()?.jsonObject
            ?.get("thumbnailOverlayTimeStatusRenderer")?.jsonObject?.get("text")?.jsonObject?.get("simpleText")?.jsonPrimitive?.contentOrNull
        return VideoItem(videoId=videoId, title=title, channelName=channel, thumbnailUrl=thumb, viewCountText=viewCount, publishedText=published, durationText=dur, durationSeconds=parseDuration(dur))
    }

    private fun parseReelRenderer(r: JsonObject): VideoItem? {
        val videoId = r["videoId"]?.jsonPrimitive?.contentOrNull ?: return null
        val title = r["headline"]?.jsonObject?.get("simpleText")?.jsonPrimitive?.contentOrNull
            ?: r["title"]?.jsonObject?.get("runs")?.jsonArray?.firstOrNull()?.jsonObject?.get("text")?.jsonPrimitive?.contentOrNull ?: "Short"
        val thumb = r["thumbnail"]?.jsonObject?.get("thumbnails")?.jsonArray?.lastOrNull()?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull ?: ""
        val channel = r["shortBylineText"]?.jsonObject?.get("runs")?.jsonArray?.firstOrNull()?.jsonObject?.get("text")?.jsonPrimitive?.contentOrNull ?: "Unknown"
        return VideoItem(videoId=videoId, title=title, channelName=channel, thumbnailUrl=thumb)
    }

    fun parseDuration(text: String?): Int? {
        if (text == null) return null
        val parts = text.split(":").mapNotNull { it.toIntOrNull() }
        return when(parts.size) {
            1 -> parts[0]
            2 -> parts[0]*60 + parts[1]
            3 -> parts[0]*3600 + parts[1]*60 + parts[2]
            else -> null
        }
    }

    fun parseContinuation(json: JsonObject): String? {
        // search for continuation token
        fun walk(e: JsonElement): String? {
            if (e is JsonObject) {
                if (e.containsKey("continuationCommand")) {
                    return e["continuationCommand"]?.jsonObject?.get("token")?.jsonPrimitive?.contentOrNull
                }
                if (e.containsKey("continuationItemRenderer")) {
                    return e["continuationItemRenderer"]?.jsonObject?.get("continuationEndpoint")?.jsonObject
                        ?.get("continuationCommand")?.jsonObject?.get("token")?.jsonPrimitive?.contentOrNull
                }
                for (v in e.values) { walk(v)?.let { return it } }
            } else if (e is JsonArray) {
                for (v in e) walk(v)?.let { return it }
            }
            return null
        }
        return walk(json)
    }
}
