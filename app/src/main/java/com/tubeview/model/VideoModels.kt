package com.tubeview.model

data class VideoItem(
    val videoId: String,
    val title: String,
    val channelName: String,
    val channelId: String? = null,
    val viewCountText: String? = null,
    val viewCount: Long? = null,
    val durationText: String? = null,
    val durationSeconds: Int? = null,
    val thumbnailUrl: String,
    val channelAvatarUrl: String? = null,
    val publishedText: String? = null,
    val isLive: Boolean = false,
    val category: String? = null
)

data class ChannelInfo(
    val id: String,
    val name: String,
    val avatarUrl: String? = null,
    val subscriberCount: String? = null
)

data class SearchResult(
    val items: List<VideoItem>,
    val continuation: String? = null
)

data class VideoDetails(
    val videoId: String,
    val title: String,
    val channelName: String,
    val channelId: String,
    val description: String? = null,
    val viewCount: String? = null,
    val likeCount: String? = null,
    val publishedDate: String? = null,
    val thumbnailUrl: String,
    val durationSeconds: Int? = null,
    val isLive: Boolean = false
)

/**
 * Expanded format model - only populated with actually available fields.
 * Mirrors Echo's PlayerResponse.StreamingData.Format + NewPipe ItagItem details.
 */
data class VideoFormat(
    val itag: Int,
    val url: String,
    val mimeType: String,
    val container: String? = null,          // mp4, webm, m3u8
    val codecs: String? = null,             // raw codecs string
    val videoCodec: String? = null,
    val audioCodec: String? = null,
    val width: Int? = null,
    val height: Int? = null,
    val fps: Int? = null,
    val bitrate: Int = 0,
    val audioBitrate: Int? = null,
    val audioSampleRate: Int? = null,
    val qualityLabel: String? = null,       // 1080p, 720p
    val quality: String? = null,            // hd1080, medium
    val isVideo: Boolean = false,
    val isAudio: Boolean = false,
    val isHls: Boolean = false,
    val approxDurationMs: Long? = null,
    val contentLength: Long? = null,
    val lastModified: Long? = null
)

/**
 * StreamInfo represents all playable variants for a video.
 * Handles progressive, separate video+audio, and HLS.
 */
data class StreamInfo(
    val videoId: String,
    val title: String,
    val author: String,
    val formats: List<VideoFormat>,
    val hlsUrl: String? = null,
    val dashUrl: String? = null,
    val expiresInSeconds: Int = 3600,
    val isLive: Boolean = false,
    val fetchedAtMs: Long = System.currentTimeMillis()
) {
    val isExpired: Boolean get() = System.currentTimeMillis() - fetchedAtMs > (expiresInSeconds - 60) * 1000L

    fun availableQualities(): List<String> {
        val labels = formats.filter { it.isVideo && it.qualityLabel != null }.mapNotNull { it.qualityLabel }.distinct()
        val sorted = labels.sortedByDescending { it.filter { c -> c.isDigit() }.toIntOrNull() ?: 0 }
        return listOf("Auto") + sorted
    }

    fun videoOnlyFormats(): List<VideoFormat> = formats.filter { it.isVideo && !it.isAudio && !it.isHls }
    fun audioOnlyFormats(): List<VideoFormat> = formats.filter { it.isAudio && !it.isVideo }
    fun progressiveFormats(): List<VideoFormat> = formats.filter { it.isVideo && it.isAudio }
    fun hlsFormats(): List<VideoFormat> = formats.filter { it.isHls }

    fun bestAudio(): VideoFormat? = audioOnlyFormats().maxByOrNull { it.bitrate }
        ?: formats.filter { it.isAudio }.maxByOrNull { it.bitrate }
}

enum class VideoCategory(val displayName: String, val query: String) {
    All("All", ""),
    Trending("Trending", "trending"),
    Gaming("Gaming", "gaming"),
    Music("Music", "music"),
    Technology("Technology", "technology"),
    Movies("Movies", "movie trailers"),
    Sports("Sports", "sports highlights"),
    News("News", "breaking news"),
    Comedy("Comedy", "comedy"),
    Education("Education", "education tutorial"),
    Entertainment("Entertainment", "entertainment"),
    Vlogs("Vlogs", "vlogs")
}
