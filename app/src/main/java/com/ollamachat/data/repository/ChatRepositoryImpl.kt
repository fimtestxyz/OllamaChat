package com.ollamachat.data.repository

import android.util.Log
import com.google.gson.Gson
import com.ollamachat.data.local.ChatDatabase
import com.ollamachat.data.local.PreferencesManager
import com.ollamachat.data.remote.ChatRequest
import com.ollamachat.data.remote.MessageRequest
import com.ollamachat.data.remote.OllamaApi
import com.ollamachat.domain.model.ChatSession
import com.ollamachat.domain.model.Message
import com.ollamachat.domain.model.MessageRole
import com.ollamachat.domain.repository.ChatRepository
import com.ollamachat.logging.ApiLogEntry
import com.ollamachat.logging.ApiLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSource
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "ChatRepositoryImpl"

@Singleton
class ChatRepositoryImpl @Inject constructor(
    private val ollamaApi: OllamaApi,
    private val okHttpClient: OkHttpClient,
    private val chatDatabase: ChatDatabase,
    private val preferencesManager: PreferencesManager,
    private val gson: Gson
) : ChatRepository {

    private fun getServerUrl(): String {
        return runBlocking {
            preferencesManager.getServerUrl().let { url ->
                if (url.isNotEmpty() && !url.endsWith("/")) {
                    "$url/"
                } else {
                    url.ifEmpty { "http://192.168.0.75:11434/" }
                }
            }
        }
    }

    override suspend fun sendMessage(
        model: String,
        messages: List<Message>,
        temperature: Float?
    ): Flow<Result<String>> = flow {
        try {
            // Build the request manually for streaming
            val requestBody = ChatRequest(
                model = model,
                messages = messages.map { msg ->
                    val role = when (msg.role) {
                        MessageRole.USER -> "user"
                        MessageRole.ASSISTANT -> "assistant"
                        MessageRole.SYSTEM -> "system"
                    }
                    // For vision models, include base64 images.
                    val images = if ((model.startsWith("qwen2-vl") || model.startsWith("qwen3-vl"))
                        && msg.images.isNotEmpty()
                    ) msg.images else null

                    MessageRequest(
                        role = role,
                        content = msg.content,
                        images = images
                    )
                },
                stream = true,
                options = temperature?.let { temp ->
                    com.ollamachat.data.remote.OptionsRequest(temperature = temp)
                }
            )

            val jsonBody = gson.toJson(requestBody)
            val mediaType = "application/json".toMediaType()
            val requestBodyObj = jsonBody.toRequestBody(mediaType)

            val baseUrl = getServerUrl()
            val logStart = System.currentTimeMillis()
            val request = Request.Builder()
                .url("${baseUrl}api/chat")
                .post(requestBodyObj)
                .addHeader("Content-Type", "application/json")
                .build()

            Log.d(TAG, "Sending request to ${request.url}")

            val response = okHttpClient.newCall(request).execute()

            Log.d(TAG, "Response code: ${response.code}")

            if (!response.isSuccessful) {
                val errorBody = response.body?.string() ?: "Unknown error"
                Log.e(TAG, "HTTP Error: ${response.code} - $errorBody")
                ApiLogger.log(
                    ApiLogEntry(
                        method = request.method,
                        url = request.url.toString(),
                        requestPayload = jsonBody,
                        responsePayload = errorBody,
                        statusCode = response.code,
                        durationMs = System.currentTimeMillis() - logStart
                    )
                )
                emit(Result.failure(Exception("HTTP ${response.code}: ${response.message}")))
                return@flow
            }

            val responseBody = response.body ?: throw Exception("Empty response body")
            val responseContent = parseStreamingResponse(responseBody)

            Log.d(TAG, "Parsed response: '$responseContent'")

            ApiLogger.log(
                ApiLogEntry(
                    method = request.method,
                    url = request.url.toString(),
                    requestPayload = jsonBody,
                    responsePayload = responseContent,
                    statusCode = response.code,
                    durationMs = System.currentTimeMillis() - logStart
                )
            )

            if (responseContent.isNotEmpty()) {
                emit(Result.success(responseContent))
            } else {
                emit(Result.failure(Exception("Empty response from server")))
            }
        } catch (e: Exception) {
            Log.e(TAG, "Exception in sendMessage", e)
            emit(Result.failure(e))
        }
    }.flowOn(Dispatchers.IO)

    override fun getAllSessions(): Flow<List<ChatSession>> {
        return chatDatabase.sessions
    }

    override suspend fun getSession(sessionId: String): ChatSession? {
        return chatDatabase.getSession(sessionId)
    }

    override suspend fun saveSession(session: ChatSession) {
        chatDatabase.saveSession(session)
    }

    override suspend fun deleteSession(sessionId: String) {
        chatDatabase.deleteSession(sessionId)
    }

    override suspend fun createSession(
        title: String,
        modelName: String,
        systemPrompt: String
    ): ChatSession {
        return chatDatabase.createSession(title, modelName, systemPrompt)
    }

    private fun parseStreamingResponse(body: okhttp3.ResponseBody): String {
        return try {
            val source: BufferedSource = body.source()
            val responseBuilder = StringBuilder()

            Log.d(TAG, "Starting to parse streaming response")

            var lineCount = 0
            var line: String?
            while (true) {
                line = source.readUtf8Line()
                if (line == null) {
                    Log.d(TAG, "Reached end of stream after $lineCount lines")
                    break
                }

                if (line.isEmpty()) {
                    continue
                }

                lineCount++

                // Ollama returns raw JSON, NOT SSE with "data: " prefix
                // Each line is: {"model":"...", "message":{"role":"assistant","content":"..."},"done":false}
                val json = if (line.startsWith("data: ")) {
                    line.removePrefix("data: ")
                } else {
                    line
                }

                Log.d(TAG, "Line $lineCount: $json")

                if (json == "[DONE]") {
                    Log.d(TAG, "Received [DONE] signal")
                    break
                }

                try {
                    val chunk = gson.fromJson(json, com.ollamachat.data.remote.ChatResponseChunk::class.java)
                    val content = chunk.message?.content ?: ""

                    if (content.isNotEmpty()) {
                        responseBuilder.append(content)
                        Log.d(TAG, "Added content: '$content'")
                    }

                    if (chunk.done == true) {
                        Log.d(TAG, "Done flag received")
                        break
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to parse chunk: $json", e)
                }
            }

            Log.d(TAG, "Total parsed: '${responseBuilder.toString()}'")
            responseBuilder.toString()
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing response", e)
            ""
        }
    }
}
