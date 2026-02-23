package com.ollamachat.domain.model
import java.util.UUID
data class Message(
    val id: String = UUID.randomUUID().toString(),
    val role: MessageRole,
    val content: String,
    // Base64-encoded images for sending to Ollama (vision models)
    val images: List<String> = emptyList(),
    // Local URIs for thumbnails in the UI
    val imageUris: List<String> = emptyList(),
    val timestamp: Long = System.currentTimeMillis(),
    val responseLatencyMs: Long? = null
)
enum class MessageRole { USER, ASSISTANT, SYSTEM }
