package com.ollamachat.data.repository
import com.google.gson.Gson; import com.ollamachat.data.local.PreferencesManager; import com.ollamachat.data.model.toDomain; import com.ollamachat.data.remote.*; import com.ollamachat.domain.model.*; import com.ollamachat.domain.repository.ModelRepository; import kotlinx.coroutines.Dispatchers; import kotlinx.coroutines.withContext; import javax.inject.Inject; import javax.inject.Singleton
@Singleton class ModelRepositoryImpl @Inject constructor(private val ollamaApi: OllamaApi, private val preferencesManager: PreferencesManager, private val gson: Gson) : ModelRepository {
    override suspend fun getInstalledModels() = withContext(Dispatchers.IO){ try{ ollamaApi.getTags().body()?.models?.map{it.toDomain()} ?: emptyList() } catch(e: Exception){ emptyList() } }
    override suspend fun pullModel(modelName: String, onProgress: (Float) -> Unit) = withContext(Dispatchers.IO) {
        try {
            // Streamed pull: Ollama sends JSON lines with status updates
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
                    val trimmed = line!!.trim()
                    if (trimmed.isEmpty()) continue
                    // Try to parse { "status": "..." }
                    try {
                        val node = gson.fromJson(trimmed, Map::class.java)
                        val status = node["status"]?.toString()
                        if (status != null) {
                            lastStatus = status
                            // crude progress: treat non-success statuses as 0.5, success as 1.0
                            val progress = if (status.equals("success", ignoreCase = true)) 1f else 0.5f
                            onProgress(progress)
                        }
                    } catch (_: Exception) {
                        // ignore parse errors; this is just for UI feedback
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
    override suspend fun deleteModel(modelName: String) = withContext(Dispatchers.IO){ try{ val response = ollamaApi.deleteModel(DeleteRequest(modelName)); if(response.isSuccessful) Result.success(Unit) else Result.failure(Exception("HTTP ${response.code()}")) } catch(e: Exception){ Result.failure(e) } }
    override suspend fun testConnection() = withContext(Dispatchers.IO){ try{ val response = ollamaApi.getVersion(); if(response.isSuccessful) ConnectionResult.Success(response.body()?.version ?: "Unknown") else ConnectionResult.Error("HTTP ${response.code()}") } catch(e: Exception){ ConnectionResult.Error(e.message ?: "Unknown error") } }
    override fun getAvailableModels() = listOf("llama3.2:latest","llama3.2:1b","llama3.1:latest","llama3.1:8b","mistral:latest","codellama:latest","phi3:latest","gemma2:latest","qwen2:latest","llava:latest")
}
