package com.ollamachat.domain.model

import java.util.UUID

/**
 * Represents a chat session with a specific model
 */
data class ChatSession(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val modelName: String,
    val systemPrompt: String = "You are a helpful AI assistant.",
    val messages: List<Message> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    val messageCount: Int get() = messages.size

    val lastMessage: Message? get() = messages.lastOrNull()

    val preview: String get() = lastMessage?.content?.take(100)?.replace("\n", " ")
        ?: title
}
