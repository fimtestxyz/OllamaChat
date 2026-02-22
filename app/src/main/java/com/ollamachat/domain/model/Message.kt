package com.ollamachat.domain.model
import java.util.UUID
data class Message(val id: String = UUID.randomUUID().toString(), val role: MessageRole, val content: String, val timestamp: Long = System.currentTimeMillis())
enum class MessageRole { USER, ASSISTANT, SYSTEM }
