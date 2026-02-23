package com.ollamachat.domain.repository
import com.ollamachat.domain.model.ConnectionResult
import com.ollamachat.domain.model.Message
import com.ollamachat.domain.model.OllamaModel
interface ModelRepository {
    suspend fun getInstalledModels(): List<OllamaModel>
    suspend fun getAvailableModels(): List<String>
    suspend fun pullModel(modelName: String, onProgress: (Float) -> Unit): Result<Unit>
    suspend fun deleteModel(modelName: String): Result<Unit>
    suspend fun testConnection(): ConnectionResult
}
