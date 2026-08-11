package com.tubeview.data.extractor

import okhttp3.OkHttpClient
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import java.io.IOException

/**
 * Shared OkHttp-backed NewPipe Downloader.
 * Used both by NewPipeExtractor (stream resolution) and by the BotGuard PoToken
 * WebView requests (Create / GenerateIT endpoints).
 */
object TubeViewDownloader : Downloader() {

    private val client = OkHttpClient.Builder().build()

    @Throws(IOException::class)
    override fun execute(request: Request): Response {
        val httpMethod = request.httpMethod()
        val url = request.url()
        val headers = request.headers()
        val dataToSend = request.dataToSend()
        val builder = okhttp3.Request.Builder()
            .url(url)
            .method(httpMethod, dataToSend?.let { okhttp3.RequestBody.create(null, it) })
        headers.forEach { (k, v) -> v.forEach { builder.addHeader(k, it) } }
        // Signed-in session cookies for NewPipe extractor + BotGuard requests
        com.tubeview.data.auth.SessionManager.cookies?.takeIf { it.isNotBlank() }?.let {
            builder.addHeader("Cookie", it)
        }
        val resp = client.newCall(builder.build()).execute()
        val body = resp.body?.string() ?: ""
        return Response(resp.code, body, resp.headers.toMultimap(), body, resp.request.url.toString())
    }
}
