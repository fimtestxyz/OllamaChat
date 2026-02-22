package com.ollamachat.domain.model

import org.junit.Assert.*
import org.junit.Test

class ChatSessionTest {

    @Test
    fun `messageCount returns correct count`() {
        val messages = listOf(
            Message(role = MessageRole.USER, content = "Hello"),
            Message(role = MessageRole.ASSISTANT, content = "Hi"),
            Message(role = MessageRole.USER, content = "How are you?")
        )
        val session = ChatSession(title = "Test", modelName = "llama3.2:latest", messages = messages)

        assertEquals(3, session.messageCount)
    }

    @Test
    fun `messageCount returns zero for empty messages`() {
        val session = ChatSession(title = "Test", modelName = "llama3.2:latest")

        assertEquals(0, session.messageCount)
    }

    @Test
    fun `lastMessage returns last message in list`() {
        val lastMessage = Message(role = MessageRole.ASSISTANT, content = "Goodbye!")
        val messages = listOf(
            Message(role = MessageRole.USER, content = "Hello"),
            lastMessage
        )
        val session = ChatSession(title = "Test", modelName = "llama3.2:latest", messages = messages)

        assertEquals(lastMessage, session.lastMessage)
    }

    @Test
    fun `lastMessage returns null for empty messages`() {
        val session = ChatSession(title = "Test", modelName = "llama3.2:latest")

        assertNull(session.lastMessage)
    }

    @Test
    fun `preview returns last message content truncated to 100 chars`() {
        val longContent = "A".repeat(150)
        val messages = listOf(
            Message(role = MessageRole.USER, content = longContent)
        )
        val session = ChatSession(title = "Test", modelName = "llama3.2:latest", messages = messages)

        assertEquals(100, session.preview.length)
        assertFalse(session.preview.contains("A".repeat(101)))
    }

    @Test
    fun `preview replaces newlines with spaces`() {
        val messages = listOf(
            Message(role = MessageRole.USER, content = "Hello\nWorld\nTest")
        )
        val session = ChatSession(title = "Test", modelName = "llama3.2:latest", messages = messages)

        assertFalse(session.preview.contains("\n"))
    }

    @Test
    fun `preview returns title when no messages`() {
        val session = ChatSession(title = "My Chat", modelName = "llama3.2:latest")

        assertEquals("My Chat", session.preview)
    }

    @Test
    fun `default system prompt is set correctly`() {
        val session = ChatSession(title = "Test", modelName = "llama3.2:latest")

        assertEquals("You are a helpful AI assistant.", session.systemPrompt)
    }
}

class MessageTest {

    @Test
    fun `message creates with correct properties`() {
        val id = "msg-123"
        val role = MessageRole.USER
        val content = "Hello"
        val timestamp = 1234567890L

        val message = Message(id = id, role = role, content = content, timestamp = timestamp)

        assertEquals(id, message.id)
        assertEquals(role, message.role)
        assertEquals(content, message.content)
        assertEquals(timestamp, message.timestamp)
    }

    @Test
    fun `message generates UUID when not provided`() {
        val message = Message(role = MessageRole.USER, content = "Test")

        assertNotNull(message.id)
        assertTrue(message.id.isNotEmpty())
    }
}

class OllamaModelTest {

    @Test
    fun `sizeFormatted formats bytes correctly`() {
        val model = OllamaModel(name = "test", size = 500, digest = "abc", modifiedAt = "2024-01-01")

        assertEquals("500 B", model.sizeFormatted)
    }

    @Test
    fun `sizeFormatted formats megabytes correctly`() {
        val model = OllamaModel(name = "test", size = 10_000_000, digest = "abc", modifiedAt = "2024-01-01")

        assertTrue(model.sizeFormatted.contains("MB"))
    }

    @Test
    fun `sizeFormatted formats gigabytes correctly`() {
        val model = OllamaModel(name = "test", size = 4_000_000_000, digest = "abc", modifiedAt = "2024-01-01")

        assertTrue(model.sizeFormatted.contains("GB"))
    }

    @Test
    fun `sizeFormatted formats terabytes correctly`() {
        val model = OllamaModel(name = "test", size = 1_500_000_000_000, digest = "abc", modifiedAt = "2024-01-01")

        assertTrue(model.sizeFormatted.contains("TB"))
    }

    @Test
    fun `shortName extracts name before colon`() {
        val model = OllamaModel(name = "llama3.2:latest", size = 4_000_000_000, digest = "abc", modifiedAt = "2024-01-01")

        assertEquals("llama3.2", model.shortName)
    }

    @Test
    fun `shortName returns full name when no colon`() {
        val model = OllamaModel(name = "mistral", size = 4_000_000_000, digest = "abc", modifiedAt = "2024-01-01")

        assertEquals("mistral", model.shortName)
    }

    @Test
    fun `isDownloading defaults to false`() {
        val model = OllamaModel(name = "test", size = 1000, digest = "abc", modifiedAt = "2024-01-01")

        assertFalse(model.isDownloading)
    }

    @Test
    fun `downloadProgress defaults to zero`() {
        val model = OllamaModel(name = "test", size = 1000, digest = "abc", modifiedAt = "2024-01-01")

        assertEquals(0f, model.downloadProgress)
    }
}

class ConnectionResultTest {

    @Test
    fun `Success contains version`() {
        val result = ConnectionResult.Success("0.5.0")

        assertEquals("0.5.0", result.version)
    }

    @Test
    fun `Error contains message`() {
        val result = ConnectionResult.Error("Connection refused")

        assertEquals("Connection refused", result.message)
    }
}
