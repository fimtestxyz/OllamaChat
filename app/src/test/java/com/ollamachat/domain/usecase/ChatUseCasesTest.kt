package com.ollamachat.domain.usecase

import com.ollamachat.domain.model.ChatSession
import com.ollamachat.domain.model.Message
import com.ollamachat.domain.model.MessageRole
import com.ollamachat.domain.repository.ChatRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class SendMessageUseCaseTest {

    private lateinit var chatRepository: ChatRepository
    private lateinit var sendMessageUseCase: SendMessageUseCase

    @Before
    fun setup() {
        chatRepository = mockk()
        sendMessageUseCase = SendMessageUseCase(chatRepository)
    }

    @Test
    fun `invoke sends message and returns response`() = runTest {
        // Given
        val session = ChatSession(
            id = "test-session",
            title = "Test Chat",
            modelName = "llama3.2:latest",
            systemPrompt = "You are helpful",
            messages = emptyList()
        )
        val userMessage = "Hello"
        val expectedResponse = "Hello! How can I help?"

        coEvery { chatRepository.sendMessage(any(), any(), any()) } returns flowOf(Result.success(expectedResponse))

        // When
        val results = sendMessageUseCase(session, userMessage).toList()

        // Then
        assertEquals(1, results.size)
        assertTrue(results[0].isSuccess)
        assertEquals(expectedResponse, results[0].getOrNull())
    }

    @Test
    fun `invoke sends message with correct model name`() = runTest {
        // Given
        val session = ChatSession(
            id = "test-session",
            title = "Test Chat",
            modelName = "mistral:latest",
            messages = emptyList()
        )
        val userMessage = "Hi"

        coEvery { chatRepository.sendMessage(eq("mistral:latest"), any(), any()) } returns flowOf(Result.success("Response"))

        // When
        sendMessageUseCase(session, userMessage).toList()

        // Then
        coVerify { chatRepository.sendMessage(eq("mistral:latest"), any(), any()) }
    }

    @Test
    fun `invoke handles repository error`() = runTest {
        // Given
        val session = ChatSession(
            id = "test-session",
            title = "Test Chat",
            modelName = "llama3.2:latest",
            messages = emptyList()
        )
        val errorMessage = "Network error"

        coEvery { chatRepository.sendMessage(any(), any(), any()) } returns flowOf(Result.failure(Exception(errorMessage)))

        // When
        val results = sendMessageUseCase(session, "Hello").toList()

        // Then
        assertEquals(1, results.size)
        assertTrue(results[0].isFailure)
        assertEquals(errorMessage, results[0].exceptionOrNull()?.message)
    }

    @Test
    fun `invoke builds correct message list with system prompt`() = runTest {
        // Given
        val systemPrompt = "You are a coding assistant"
        val session = ChatSession(
            id = "test-session",
            title = "Test Chat",
            modelName = "llama3.2:latest",
            systemPrompt = systemPrompt,
            messages = listOf(
                Message(role = MessageRole.USER, content = "Previous message"),
                Message(role = MessageRole.ASSISTANT, content = "Previous response")
            )
        )

        coEvery { chatRepository.sendMessage(any(), any(), any()) } returns flowOf(Result.success("Response"))

        // When
        sendMessageUseCase(session, "New message").toList()

        // Then
        coVerify {
            chatRepository.sendMessage(
                eq("llama3.2:latest"),
                match { messages ->
                    messages.isNotEmpty() &&
                    messages.first().role == MessageRole.SYSTEM &&
                    messages.first().content == systemPrompt
                },
                any()
            )
        }
    }
}

class GetChatSessionsUseCaseTest {

    private lateinit var chatRepository: ChatRepository
    private lateinit var getChatSessionsUseCase: GetChatSessionsUseCase

    @Before
    fun setup() {
        chatRepository = mockk()
        getChatSessionsUseCase = GetChatSessionsUseCase(chatRepository)
    }

    @Test
    fun `invoke returns sessions from repository`() = runTest {
        // Given
        val sessions = listOf(
            ChatSession(id = "1", title = "Chat 1", modelName = "llama3.2:latest"),
            ChatSession(id = "2", title = "Chat 2", modelName = "mistral:latest")
        )

        coEvery { chatRepository.getAllSessions() } returns flowOf(sessions)

        // When
        val results = getChatSessionsUseCase().toList()

        // Then
        assertEquals(1, results.size)
        assertEquals(2, results[0].size)
        assertEquals("Chat 1", results[0][0].title)
    }

    @Test
    fun `invoke returns empty list when no sessions`() = runTest {
        // Given
        coEvery { chatRepository.getAllSessions() } returns flowOf(emptyList())

        // When
        val results = getChatSessionsUseCase().toList()

        // Then
        assertEquals(1, results.size)
        assertTrue(results[0].isEmpty())
    }
}

class CreateChatSessionUseCaseTest {

    private lateinit var chatRepository: ChatRepository
    private lateinit var createChatSessionUseCase: CreateChatSessionUseCase

    @Before
    fun setup() {
        chatRepository = mockk()
        createChatSessionUseCase = CreateChatSessionUseCase(chatRepository)
    }

    @Test
    fun `invoke creates session with given parameters`() = runTest {
        // Given
        val title = "New Chat"
        val modelName = "llama3.2:latest"
        val systemPrompt = "Custom prompt"

        val createdSession = ChatSession(
            id = "generated-id",
            title = title,
            modelName = modelName,
            systemPrompt = systemPrompt
        )

        coEvery { chatRepository.createSession(title, modelName, systemPrompt) } returns createdSession

        // When
        val result = createChatSessionUseCase(title, modelName, systemPrompt)

        // Then
        assertEquals(title, result.title)
        assertEquals(modelName, result.modelName)
        assertEquals(systemPrompt, result.systemPrompt)
    }

    @Test
    fun `invoke uses default system prompt when not provided`() = runTest {
        // Given
        val defaultSystemPrompt = "You are a helpful AI assistant."
        val createdSession = ChatSession(title = "Test", modelName = "llama3.2:latest")

        coEvery { chatRepository.createSession(any(), any(), any()) } returns createdSession

        // When
        createChatSessionUseCase("Test", "llama3.2:latest")

        // Then
        coVerify { chatRepository.createSession("Test", "llama3.2:latest", defaultSystemPrompt) }
    }
}

class DeleteChatSessionUseCaseTest {

    private lateinit var chatRepository: ChatRepository
    private lateinit var deleteChatSessionUseCase: DeleteChatSessionUseCase

    @Before
    fun setup() {
        chatRepository = mockk()
        deleteChatSessionUseCase = DeleteChatSessionUseCase(chatRepository)
    }

    @Test
    fun `invoke calls repository delete`() = runTest {
        // Given
        val sessionId = "session-to-delete"

        coEvery { chatRepository.deleteSession(sessionId) } returns Unit

        // When
        deleteChatSessionUseCase(sessionId)

        // Then
        coVerify { chatRepository.deleteSession(sessionId) }
    }
}
