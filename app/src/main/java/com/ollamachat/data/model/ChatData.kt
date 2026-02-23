package com.ollamachat.data.model
import com.google.gson.annotations.SerializedName
data class ChatSessionData(val id: String, val title: String, val modelName: String, val systemPrompt: String, val messages: List<MessageData>, val createdAt: Long, val updatedAt: Long)
data class MessageData(
    val id: String,
    val role: String,
    val content: String,
    val images: List<String> = emptyList(),
    val imageUris: List<String> = emptyList(),
    val timestamp: Long,
    val responseLatencyMs: Long? = null
)
data class ChatDatabaseData(@SerializedName("sessions") val sessions: List<ChatSessionData>, @SerializedName("currentSessionId") val currentSessionId: String?)
