package com.ollamachat.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.gson.Gson
import com.ollamachat.data.model.ChatDatabaseData
import com.ollamachat.data.model.ChatSessionData
import com.ollamachat.data.model.MessageData
import com.ollamachat.domain.model.ChatSession
import com.ollamachat.domain.model.Message
import com.ollamachat.domain.model.MessageRole
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

private val Context.chatDataStore: DataStore<Preferences> by preferencesDataStore(name = "chat_db")

@Singleton
class ChatDatabase @Inject constructor(
    @ApplicationContext private val context: Context,
    private val gson: Gson
) {
    private val CHAT_DATA_KEY = stringPreferencesKey("chat_data")

    val sessions: Flow<List<ChatSession>> = context.chatDataStore.data.map { prefs ->
        try {
            val json = prefs[CHAT_DATA_KEY] ?: "{}"
            val data = parseChatData(json)
            val sessionsList = data.sessions ?: emptyList()
            sessionsList.mapNotNull { sessionData ->
                try {
                    sessionData.toDomain()
                } catch (e: Exception) {
                    null
                }
            }.sortedByDescending { it.updatedAt }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun saveSession(session: ChatSession) {
        context.chatDataStore.edit { prefs ->
            try {
                val currentJson = prefs[CHAT_DATA_KEY] ?: "{}"
                val current = parseChatData(currentJson)
                val sessionsList = current.sessions ?: emptyList()
                val updatedSessions = sessionsList
                    .filter { it.id != session.id }
                    .plus(session.toData())
                    .sortedByDescending { it.updatedAt }
                prefs[CHAT_DATA_KEY] = gson.toJson(current.copy(sessions = updatedSessions))
            } catch (e: Exception) {
                // Ignore save errors
            }
        }
    }

    suspend fun deleteSession(sessionId: String) {
        context.chatDataStore.edit { prefs ->
            try {
                val currentJson = prefs[CHAT_DATA_KEY] ?: "{}"
                val current = parseChatData(currentJson)
                val sessionsList = current.sessions ?: emptyList()
                val filteredSessions = sessionsList.filter { it.id != sessionId }
                prefs[CHAT_DATA_KEY] = gson.toJson(current.copy(sessions = filteredSessions))
            } catch (e: Exception) {
                // Ignore delete errors
            }
        }
    }

    suspend fun getSession(sessionId: String): ChatSession? {
        return try {
            val json = context.chatDataStore.data.first()[CHAT_DATA_KEY] ?: "{}"
            val data = parseChatData(json)
            val sessionsList = data.sessions ?: emptyList()
            sessionsList.find { it.id == sessionId }?.toDomain()
        } catch (e: Exception) {
            null
        }
    }

    suspend fun createSession(
        title: String,
        modelName: String,
        systemPrompt: String
    ): ChatSession {
        val session = ChatSession(
            id = UUID.randomUUID().toString(),
            title = title,
            modelName = modelName,
            systemPrompt = systemPrompt
        )
        saveSession(session)
        return session
    }

    private fun parseChatData(json: String): ChatDatabaseData {
        return try {
            gson.fromJson(json, ChatDatabaseData::class.java) ?: ChatDatabaseData(emptyList(), null)
        } catch (e: Exception) {
            ChatDatabaseData(emptyList(), null)
        }
    }

    private fun ChatSessionData.toDomain(): ChatSession {
        return ChatSession(
            id = id,
            title = title,
            modelName = modelName,
            systemPrompt = systemPrompt,
            messages = (messages ?: emptyList()).map { it.toDomain() },
            createdAt = createdAt,
            updatedAt = updatedAt
        )
    }

    private fun MessageData.toDomain(): Message {
        return Message(
            id = id,
            role = when (role?.lowercase()) {
                "user" -> MessageRole.USER
                "assistant" -> MessageRole.ASSISTANT
                "system" -> MessageRole.SYSTEM
                else -> MessageRole.USER
            },
            content = content ?: "",
            images = images,
            imageUris = imageUris,
            timestamp = timestamp ?: 0,
            responseLatencyMs = responseLatencyMs
        )
    }

    private fun ChatSession.toData(): ChatSessionData {
        return ChatSessionData(
            id = id,
            title = title,
            modelName = modelName,
            systemPrompt = systemPrompt,
            messages = messages.map { it.toData() },
            createdAt = createdAt,
            updatedAt = updatedAt
        )
    }

    private fun Message.toData(): MessageData {
        return MessageData(
            id = id,
            role = when (role) {
                MessageRole.USER -> "user"
                MessageRole.ASSISTANT -> "assistant"
                MessageRole.SYSTEM -> "system"
            },
            content = content,
            images = images,
            imageUris = imageUris,
            timestamp = timestamp,
            responseLatencyMs = responseLatencyMs
        )
    }
}
