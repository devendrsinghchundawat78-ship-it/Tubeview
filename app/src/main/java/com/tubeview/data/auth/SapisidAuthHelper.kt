package com.tubeview.data.auth

import com.tubeview.data.local.CookieEntry
import java.security.MessageDigest

/**
 * Generates the `SAPISIDHASH <timestamp>_<sha1>` Authorization value required by
 * YouTube InnerTube requests when signed in (same scheme yt-dlp uses).
 */
object SapisidAuthHelper {
    fun hash(
        sapisid: String,
        origin: String = "https://www.youtube.com",
        timestampSec: Long = System.currentTimeMillis() / 1000
    ): String {
        val input = "$timestampSec $sapisid $origin"
        val digest = MessageDigest.getInstance("SHA-1").digest(input.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }
        return "${timestampSec}_$hex"
    }
}
