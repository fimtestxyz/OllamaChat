package com.ollamachat.data.model
import com.ollamachat.domain.model.*
fun MessageData.toDomain() = Message(id, when(role.lowercase()) {"user"->MessageRole.USER;"assistant"->MessageRole.ASSISTANT;"system"->MessageRole.SYSTEM;else->MessageRole.USER}, content, timestamp)
fun Message.toData() = MessageData(id, when(role){MessageRole.USER->"user";MessageRole.ASSISTANT->"assistant";MessageRole.SYSTEM->"system"}, content, timestamp)
fun ChatSessionData.toDomain() = ChatSession(id, title, modelName, systemPrompt, messages.map{it.toDomain()}, createdAt, updatedAt)
fun ChatSession.toData() = ChatSessionData(id, title, modelName, systemPrompt, messages.map{it.toData()}, createdAt, updatedAt)
fun com.ollamachat.data.remote.ModelInfo.toDomain() = OllamaModel(name, size, digest, modifiedAt)
