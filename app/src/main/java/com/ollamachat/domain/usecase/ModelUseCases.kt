package com.ollamachat.domain.usecase
import com.ollamachat.domain.model.OllamaModel
import com.ollamachat.domain.repository.ModelRepository
class GetInstalledModelsUseCase(private val modelRepository: ModelRepository) { suspend operator fun invoke(): List<OllamaModel> = modelRepository.getInstalledModels() }
class GetAvailableModelsUseCase(private val modelRepository: ModelRepository) { suspend operator fun invoke(): List<String> = modelRepository.getAvailableModels() }
class PullModelUseCase(private val modelRepository: ModelRepository) { suspend operator fun invoke(modelName: String, onProgress: (Float) -> Unit): Result<Unit> = modelRepository.pullModel(modelName, onProgress) }
class DeleteModelUseCase(private val modelRepository: ModelRepository) { suspend operator fun invoke(modelName: String): Result<Unit> = modelRepository.deleteModel(modelName) }
class TestConnectionUseCase(private val modelRepository: ModelRepository) { suspend operator fun invoke() = modelRepository.testConnection() }
