package com.ollamachat.domain.repository
import com.ollamachat.domain.model.ChatSession
import com.ollamachat.domain.model.Message
import kotlinx.coroutines.flow.Flow
interface ChatRepository { suspend fun sendMessage(model: String, messages: List<Message>, temperature: Float? = null): Flow<Result<String>>; fun getAllSessions(): Flow<List<ChatSession>>; suspend fun getSession(sessionId: String): ChatSession?; suspend fun saveSession(session: ChatSession); suspend fun deleteSession(sessionId: String); suspend fun createSession(title: String, modelName: String, systemPrompt: String = "You are a helpful AI assistant."): ChatSession }
