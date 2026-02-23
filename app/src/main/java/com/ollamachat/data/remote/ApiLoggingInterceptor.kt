package com.ollamachat.data.remote

import com.ollamachat.logging.ApiLogger
import com.ollamachat.logging.ApiLogEntry
import okhttp3.Interceptor
import okhttp3.RequestBody
import okio.Buffer
import java.io.IOException
import java.util.concurrent.TimeUnit

class ApiLoggingInterceptor : Interceptor {
    @Throws(IOException::class)
    override fun intercept(chain: Interceptor.Chain): okhttp3.Response {
        val request = chain.request()
        val startMs = System.nanoTime()
        val requestBodyText = request.body?.let { bodyToString(it) } ?: ""
        val response = chain.proceed(request)
        val durationMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startMs)
        val path = request.url.encodedPath
        if (path.contains("/api/chat")) {
            return response
        }

        val responseBodyText = response.peekBody(Long.MAX_VALUE).string()
        ApiLogger.log(
            ApiLogEntry(
                method = request.method,
                url = request.url.toString(),
                requestPayload = requestBodyText,
                responsePayload = responseBodyText,
                statusCode = response.code,
                durationMs = durationMs
            )
        )
        return response
    }

    private fun bodyToString(body: RequestBody): String {
        return try {
            val buffer = Buffer()
            body.writeTo(buffer)
            buffer.readUtf8()
        } catch (e: Exception) {
            ""
        }
    }
}
