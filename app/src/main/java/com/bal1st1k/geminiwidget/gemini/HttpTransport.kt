package com.bal1st1k.geminiwidget.gemini

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

data class HttpResponse(
    val statusCode: Int,
    val body: String
)

/**
 * Minimal HTTP POST abstraction so the Gemini client can be tested without real network calls.
 */
interface HttpTransport {
    fun postJson(
        url: String,
        headers: Map<String, String>,
        body: String
    ): HttpResponse
}

/**
 * Minimal HTTP GET abstraction for read-only REST clients such as Open-Meteo.
 */
interface HttpGetTransport {
    fun get(
        url: String,
        headers: Map<String, String> = emptyMap()
    ): HttpResponse
}

/**
 * Zero-dependency [HttpTransport] and [HttpGetTransport] backed by [HttpURLConnection].
 */
class UrlConnectionHttpTransport(
    private val connectTimeoutMs: Int = 15_000,
    private val readTimeoutMs: Int = 30_000
) : HttpTransport, HttpGetTransport {

    override fun postJson(
        url: String,
        headers: Map<String, String>,
        body: String
    ): HttpResponse = execute(
        url = url,
        method = "POST",
        headers = headers,
        requestBody = body
    )

    override fun get(
        url: String,
        headers: Map<String, String>
    ): HttpResponse = execute(
        url = url,
        method = "GET",
        headers = headers,
        requestBody = null
    )

    private fun execute(
        url: String,
        method: String,
        headers: Map<String, String>,
        requestBody: String?
    ): HttpResponse {
        val parsedUrl = URL(url)
        val protocol = parsedUrl.protocol.lowercase()
        if (protocol != "https" && protocol != "http") {
            throw IOException("Unsupported URL scheme: $protocol")
        }
        val connection = (parsedUrl.openConnection() as HttpURLConnection)
        return try {
            connection.instanceFollowRedirects = false
            connection.requestMethod = method
            connection.connectTimeout = connectTimeoutMs
            connection.readTimeout = readTimeoutMs
            for ((key, value) in headers) {
                connection.setRequestProperty(key, value)
            }

            if (requestBody != null) {
                connection.doOutput = true
                connection.outputStream.use { output ->
                    output.write(requestBody.toByteArray(Charsets.UTF_8))
                    output.flush()
                }
            }

            val status = connection.responseCode
            val stream = if (status in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }
            val responseBody = readStream(stream)
            HttpResponse(statusCode = status, body = responseBody)
        } finally {
            connection.disconnect()
        }
    }

    private fun readStream(stream: InputStream?): String {
        if (stream == null) return ""
        return stream.use { input ->
            val buffer = ByteArray(8192)
            val output = ByteArrayOutputStream()
            var totalRead = 0
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                totalRead += read
                if (totalRead > MAX_RESPONSE_BYTES) {
                    throw IOException("HTTP response exceeded maximum allowed size ($MAX_RESPONSE_BYTES bytes)")
                }
                output.write(buffer, 0, read)
            }
            output.toString(Charsets.UTF_8.name())
        }
    }

    private companion object {
        private const val MAX_RESPONSE_BYTES = 4 * 1024 * 1024
    }
}
