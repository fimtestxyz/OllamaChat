package com.ollamachat.data.remote
import com.google.gson.annotations.SerializedName
data class TagsResponse(@SerializedName("models") val models: List<ModelInfo>)
data class ModelInfo(@SerializedName("name") val name: String, @SerializedName("size") val size: Long, @SerializedName("digest") val digest: String, @SerializedName("modified_at") val modifiedAt: String)
data class ChatRequest(@SerializedName("model") val model: String, @SerializedName("messages") val messages: List<MessageRequest>, @SerializedName("stream") val stream: Boolean = true, @SerializedName("options") val options: OptionsRequest? = null)
data class MessageRequest(@SerializedName("role") val role: String, @SerializedName("content") val content: String)
data class OptionsRequest(@SerializedName("temperature") val temperature: Float? = null)
data class PullRequest(@SerializedName("name") val name: String, @SerializedName("stream") val stream: Boolean = true)
data class DeleteRequest(@SerializedName("name") val name: String)
data class VersionResponse(@SerializedName("version") val version: String)
data class ChatResponseChunk(@SerializedName("model") val model: String?, @SerializedName("message") val message: MessageResponse?, @SerializedName("response") val response: String?, @SerializedName("done") val done: Boolean)
data class MessageResponse(@SerializedName("role") val role: String, @SerializedName("content") val content: String)
