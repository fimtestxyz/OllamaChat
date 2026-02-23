package com.ollamachat.data.remote

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.HTTP

/**
 * Retrofit interface for Ollama REST API
 */
interface OllamaApi {

    /**
     * List installed models
     * GET /api/tags
     */
    @GET("api/tags")
    suspend fun getTags(): Response<TagsResponse>

    /**
     * Pull (download) a model
     * POST /api/pull
     */
    @POST("api/pull")
    suspend fun pullModel(@Body request: PullRequest): Response<ResponseBody>

    /**
     * Delete a model
     * DELETE /api/delete
     * Body: { "model": "name" }
     */
    @HTTP(method = "DELETE", path = "api/delete", hasBody = true)
    suspend fun deleteModel(@Body request: DeleteRequest): Response<ResponseBody>

    /**
     * Chat with a model (streaming)
     * POST /api/chat
     */
    @POST("api/chat")
    suspend fun chat(@Body request: ChatRequest): Response<ResponseBody>

    /**
     * Generate response (non-streaming)
     * POST /api/generate
     */
    @POST("api/generate")
    suspend fun generate(@Body request: ChatRequest): Response<ResponseBody>

    /**
     * List running processes (ps)
     * GET /api/ps
     */
    @GET("api/ps")
    suspend fun getProcesses(): Response<List<PsProcess>>

    /**
     * Get Ollama version
     * GET /api/version
     */
    @GET("api/version")
    suspend fun getVersion(): Response<VersionResponse>
}
