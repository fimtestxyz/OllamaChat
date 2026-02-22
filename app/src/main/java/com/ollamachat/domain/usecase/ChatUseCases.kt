package com.ollamachat.domain.usecase
import com.ollamachat.domain.model.ChatSession
import com.ollamachat.domain.model.Message
import com.ollamachat.domain.model.MessageRole
import com.ollamachat.domain.repository.ChatRepository
import kotlinx.coroutines.flow.Flow
class SendMessageUseCase(private val chatRepository: ChatRepository) {
    suspend operator fun invoke(
        session: ChatSession,
        userMessage: String,
        images: List<String> = emptyList()
    ): Flow<Result<String>> {
        val userMsg = Message(
            role = MessageRole.USER,
            content = userMessage,
            images = images
        )
        val messages = buildList {
            add(Message(role = MessageRole.SYSTEM, content = session.systemPrompt))
            addAll(session.messages.takeLast(19))
            add(userMsg)
        }
        return chatRepository.sendMessage(session.modelName, messages, null)
    }
}
class GetChatSessionsUseCase(private val chatRepository: ChatRepository) { operator fun invoke(): Flow<List<ChatSession>> = chatRepository.getAllSessions() }
class GetChatSessionUseCase(private val chatRepository: ChatRepository) { suspend operator fun invoke(sessionId: String): ChatSession? = chatRepository.getSession(sessionId) }
class CreateChatSessionUseCase(private val chatRepository: ChatRepository) { suspend operator fun invoke(title: String, modelName: String, systemPrompt: String = "You are a helpful AI assistant."): ChatSession = chatRepository.createSession(title, modelName, systemPrompt) }
class DeleteChatSessionUseCase(private val chatRepository: ChatRepository) { suspend operator fun invoke(sessionId: String) = chatRepository.deleteSession(sessionId) }
