package com.tubeview.data.network

import io.ktor.client.*
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.*
import io.ktor.client.request.get
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.json.*
import kotlinx.serialization.Serializable

/**
 * Standalone Innertube client adapted from Echo Music reference.
 * Uses YouTube WEB client for general video content (not WEB_REMIX music-only).
 * Handles search, browse, player requests, visitorData, and cipher via NewPipe for signature.
 */
object InnerTubeClient {
    private const val API_BASE = "https://www.youtube.com/youtubei/v1/"
    private const val WEB_CLIENT_VERSION = "2.20260120.01.00"
    private const val WEB_CLIENT_NAME = "1"
    private const val ANDROID_CLIENT_VERSION = "21.03.36"
    private const val ANDROID_CLIENT_NAME = "3"
    private const val USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    var visitorData: String? = null

    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        encodeDefaults = true
        isLenient = true
    }

    private val client = HttpClient(OkHttp) {
        install(ContentNegotiation) { json(json) }
        install(HttpTimeout) {
            requestTimeoutMillis = 30000
            connectTimeoutMillis = 15000
        }
        expectSuccess = false
    }

    private fun contextMap(clientName: String, clientVersion: String): JsonObject = buildJsonObject {
        putJsonObject("context") {
            putJsonObject("client") {
                put("clientName", clientName)
                put("clientVersion", clientVersion)
                put("hl", "en")
                put("gl", "US")
                put("utcOffsetMinutes", 0)
                visitorData?.let { put("visitorData", it) }
                put("userAgent", USER_AGENT)
            }
            putJsonObject("user") { put("lockedSafetyMode", false) }
            putJsonObject("request") { put("useSsl", true) }
        }
    }

    private suspend fun post(endpoint: String, body: JsonObject): JsonObject {
        val resp = client.post(API_BASE + endpoint) {
            contentType(ContentType.Application.Json)
            header("X-Goog-Api-Format-Version", "1")
            header("X-YouTube-Client-Name", WEB_CLIENT_NAME)
            header("X-YouTube-Client-Version", WEB_CLIENT_VERSION)
            header("User-Agent", USER_AGENT)
            header("Origin", "https://www.youtube.com")
            header("Referer", "https://www.youtube.com/")
            visitorData?.let { header("X-Goog-Visitor-Id", it) }
            // Signed-in account: SAPISIDHASH auth + cookies (personalized feed, subscriptions,
            // age-restricted videos)
            com.tubeview.data.auth.SessionManager.authHeaders().forEach { (k, v) -> header(k, v) }
            setBody(body)
            parameter("prettyPrint", false)
        }
        val text = resp.body<JsonObject>()
        return text
    }

    suspend fun ensureVisitorData() {
        if (visitorData != null) return
        // Since 2025 YouTube no longer serves the legacy visitor_id endpoint reliably.
        // Fresh visitorData is extracted from the youtube.com homepage HTML instead.
        visitorData = fetchVisitorDataFromHomePage() ?: fetchVisitorDataFromLegacyEndpoint()
    }

    private suspend fun fetchVisitorDataFromHomePage(): String? = try {
        val resp = client.get("https://www.youtube.com/") {
            header("User-Agent", USER_AGENT)
            header("Accept-Language", "en-US,en;q=0.9")
        }
        val html = resp.body<String>()
        Regex("\"visitorData\":\"([^\"]+)\"").find(html)?.groupValues?.get(1)
    } catch (_: Exception) {
        null
    }

    private suspend fun fetchVisitorDataFromLegacyEndpoint(): String? = try {
        val body = contextMap("WEB", WEB_CLIENT_VERSION)
        val res = post("visitor_id", body)
        res["responseContext"]?.jsonObject?.get("visitorData")?.jsonPrimitive?.contentOrNull
    } catch (_: Exception) {
        null
    }

    suspend fun search(query: String, continuation: String? = null, params: String? = null): JsonObject {
        ensureVisitorData()
        val ctx = contextMap("WEB", WEB_CLIENT_VERSION)
        val body = buildJsonObject {
            ctx.forEach { (k,v) -> put(k,v) }
            put("query", query)
            params?.let { put("params", it) }
            continuation?.let { put("continuation", it) }
        }
        return post("search", body)
    }

    suspend fun browse(browseId: String, params: String? = null, continuation: String? = null): JsonObject {
        ensureVisitorData()
        val ctx = contextMap("WEB", WEB_CLIENT_VERSION)
        val body = buildJsonObject {
            ctx.forEach { (k,v) -> put(k,v) }
            put("browseId", browseId)
            params?.let { put("params", it) }
            continuation?.let { put("continuation", it) }
        }
        return post("browse", body)
    }

    suspend fun next(videoId: String): JsonObject {
        ensureVisitorData()
        val ctx = contextMap("WEB", WEB_CLIENT_VERSION)
        val body = buildJsonObject {
            ctx.forEach { (k,v) -> put(k,v) }
            put("videoId", videoId)
        }
        return post("next", body)
    }

    // Player with multiple client fallbacks: WEB, ANDROID, TVHTML5
    suspend fun player(videoId: String, clientType: String = "WEB"): JsonObject {
        ensureVisitorData()
        val (cName, cVer) = when(clientType) {
            "ANDROID" -> "ANDROID" to ANDROID_CLIENT_VERSION
            "IOS" -> "IOS" to "20.10.38"
            else -> "WEB" to WEB_CLIENT_VERSION
        }
        val ctx = contextMap(cName, cVer)
        val body = buildJsonObject {
            ctx.forEach { (k,v) -> put(k,v) }
            put("videoId", videoId)
            put("contentCheckOk", true)
            put("racyCheckOk", true)
        }
        return post("player", body)
    }

    suspend fun getTrending(): JsonObject = browse("FEtrending")
    suspend fun getExplore(): JsonObject = browse("FEexplore")
}
