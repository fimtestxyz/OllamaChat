package com.ollamachat.data.repository

import com.google.gson.Gson
import com.ollamachat.data.model.toDomain
import com.ollamachat.data.remote.DeleteRequest
import com.ollamachat.data.remote.OllamaApi
import com.ollamachat.data.remote.PullRequest
import com.ollamachat.data.remote.PsProcess
import com.ollamachat.domain.model.ConnectionResult
import com.ollamachat.domain.model.OllamaModel
import com.ollamachat.domain.repository.ModelRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ModelRepositoryImpl @Inject constructor(
    private val ollamaApi: OllamaApi,
    private val gson: Gson
) : ModelRepository {

    override suspend fun getInstalledModels(): List<OllamaModel> = withContext(Dispatchers.IO) {
        try {
            val response = ollamaApi.getTags()
            if (response.isSuccessful) {
                response.body()?.models?.map { it.toDomain() } ?: emptyList()
            } else {
                emptyList()
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    override suspend fun getAvailableModels(): List<String> = withContext(Dispatchers.IO) {
        try {
            val response = ollamaApi.getProcesses()
            if (response.isSuccessful) {
                val models = response.body()?.mapNotNull { it.model ?: it.image }?.distinct() ?: emptyList()
                if (models.isNotEmpty()) {
                    models
                } else {
                    getInstalledModels().map { it.name }
                }
            } else {
                getInstalledModels().map { it.name }
            }
        } catch (e: Exception) {
            getInstalledModels().map { it.name }
        }
    }

    override suspend fun pullModel(modelName: String, onProgress: (Float) -> Unit) = withContext(Dispatchers.IO) {
        try {
            val response = ollamaApi.pullModel(PullRequest(model = modelName, stream = true))
            if (!response.isSuccessful) {
                return@withContext Result.failure(Exception("HTTP ${response.code()}"))
            }

            val body = response.body() ?: return@withContext Result.failure(Exception("Empty response"))
            body.byteStream().bufferedReader().use { reader ->
                var line: String?
                var lastStatus: String? = null
                while (true) {
                    line = reader.readLine() ?: break
                    val trimmed = line.trim()
                    if (trimmed.isEmpty()) continue
                    try {
                        val node = gson.fromJson(trimmed, Map::class.java)
                        val status = node["status"]?.toString()
                        if (status != null) {
                            lastStatus = status
                            val progress = if (status.equals("success", ignoreCase = true)) 1f else 0.5f
                            onProgress(progress)
                        }
                    } catch (_: Exception) {
                        // ignore parse errors
                    }
                }
                if (lastStatus?.equals("success", ignoreCase = true) == true) {
                    Result.success(Unit)
                } else {
                    Result.failure(Exception(lastStatus ?: "Pull failed"))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun deleteModel(modelName: String) = withContext(Dispatchers.IO) {
        try {
            val response = ollamaApi.deleteModel(DeleteRequest(modelName))
            if (response.isSuccessful) Result.success(Unit) else Result.failure(Exception("HTTP ${response.code()}"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun testConnection() = withContext(Dispatchers.IO) {
        try {
            val response = ollamaApi.getVersion()
            if (response.isSuccessful) ConnectionResult.Success(response.body()?.version ?: "Unknown") else ConnectionResult.Error("HTTP ${response.code()}")
        } catch (e: Exception) {
            ConnectionResult.Error(e.message ?: "Unknown error")
        }
    }
}
