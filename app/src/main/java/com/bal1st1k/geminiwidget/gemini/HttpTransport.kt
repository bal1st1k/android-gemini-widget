package com.bal1st1k.geminiwidget.gemini

import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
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
 * Zero-dependency [HttpTransport] backed by [HttpURLConnection].
 */
class UrlConnectionHttpTransport(
    private val connectTimeoutMs: Int = 15_000,
    private val readTimeoutMs: Int = 30_000
) : HttpTransport {

    override fun postJson(
        url: String,
        headers: Map<String, String>,
        body: String
    ): HttpResponse {
        val connection = (URL(url).openConnection() as HttpURLConnection)
        return try {
            connection.requestMethod = "POST"
            connection.connectTimeout = connectTimeoutMs
            connection.readTimeout = readTimeoutMs
            connection.doOutput = true
            for ((key, value) in headers) {
                connection.setRequestProperty(key, value)
            }

            connection.outputStream.use { output ->
                output.write(body.toByteArray(Charsets.UTF_8))
                output.flush()
            }

            val status = connection.responseCode
            val stream = if (status in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream ?: connection.inputStream
            }
            val responseBody = readStream(stream)
            HttpResponse(statusCode = status, body = responseBody)
        } finally {
            connection.disconnect()
        }
    }

    private fun readStream(stream: InputStream?): String {
        if (stream == null) return ""
        return BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { reader ->
            reader.readText()
        }
    }
}
