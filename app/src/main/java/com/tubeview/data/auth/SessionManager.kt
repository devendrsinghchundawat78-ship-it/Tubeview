package com.tubeview.data.auth

import com.tubeview.data.local.CookieEntry

/**
 * In-memory bridge for the signed-in YouTube session.
 *
 * - [update] is called after WebView login and on app startup (from persisted cookies).
 * - [authHeaders] signs InnerTube requests with `SAPISIDHASH` + cookies.
 * - TubeViewDownloader also injects the Cookie header into NewPipe extractor requests,
 *   which unlocks age-restricted videos and personalized streams.
 */
object SessionManager {
    @Volatile
    var cookies: String? = null
        private set

    @Volatile
    var sapisid: String? = null
        private set

    fun isLoggedIn(): Boolean = sapisid != null

    fun update(entries: List<CookieEntry>) {
        cookies = entries.joinToString("; ") { "${it.name}=${it.value}" }.takeIf { it.isNotBlank() }
        val map = entries.associate { it.name to it.value }
        sapisid = map["SAPISID"] ?: map["__Secure-1PAPISID"]
    }

    fun clear() {
        cookies = null
        sapisid = null
    }

    /** Headers to add to InnerTube (youtubei) requests when signed in. */
    fun authHeaders(): Map<String, String> {
        val s = sapisid ?: return emptyMap()
        return mapOf(
            "Authorization" to "SAPISIDHASH ${SapisidAuthHelper.hash(s)}",
            "X-Goog-AuthUser" to "0",
            "Cookie" to cookies.orEmpty()
        )
    }
}
