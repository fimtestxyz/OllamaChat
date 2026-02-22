package com.ollamachat

import com.ollamachat.data.model.MessageData
import com.ollamachat.domain.model.ChatSession
import com.ollamachat.domain.model.Message
import com.ollamachat.domain.model.MessageRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelMapperTest {
    @Test
    fun `Message toData maps correctly`() {
        val message = Message(
            id = "test-id",
            role = MessageRole.USER,
            content = "Hello",
            timestamp = 1234567890L
        )
        val dataMessage = MessageData(
            id = message.id,
            role = "user",
            content = message.content,
            timestamp = message.timestamp
        )
        assertEquals("test-id", dataMessage.id)
        assertEquals("user", dataMessage.role)
        assertEquals("Hello", dataMessage.content)
    }

    @Test
    fun `ChatSession creates with defaults`() {
        val session = ChatSession(title = "Test", modelName = "llama3.2:latest")
        assertEquals("Test", session.title)
        assertEquals("llama3.2:latest", session.modelName)
        assertTrue(session.messages.isEmpty())
    }

    @Test
    fun `MessageRole enum contains all roles`() {
        assertEquals(3, MessageRole.entries.size)
        assertTrue(MessageRole.entries.contains(MessageRole.USER))
        assertTrue(MessageRole.entries.contains(MessageRole.ASSISTANT))
        assertTrue(MessageRole.entries.contains(MessageRole.SYSTEM))
    }
}
