package com.ollamachat.domain.usecase

import com.ollamachat.domain.model.ConnectionResult
import com.ollamachat.domain.model.OllamaModel
import com.ollamachat.domain.repository.ModelRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class GetInstalledModelsUseCaseTest {

    private lateinit var modelRepository: ModelRepository
    private lateinit var getInstalledModelsUseCase: GetInstalledModelsUseCase

    @Before
    fun setup() {
        modelRepository = mockk()
        getInstalledModelsUseCase = GetInstalledModelsUseCase(modelRepository)
    }

    @Test
    fun `invoke returns installed models from repository`() = runTest {
        // Given
        val models = listOf(
            OllamaModel(name = "llama3.2:latest", size = 4_000_000_000, digest = "abc123", modifiedAt = "2024-01-01"),
            OllamaModel(name = "mistral:latest", size = 4_100_000_000, digest = "def456", modifiedAt = "2024-01-02")
        )

        coEvery { modelRepository.getInstalledModels() } returns models

        // When
        val result = getInstalledModelsUseCase()

        // Then
        assertEquals(2, result.size)
        assertEquals("llama3.2:latest", result[0].name)
        assertEquals("mistral:latest", result[1].name)
    }

    @Test
    fun `invoke returns empty list when no models installed`() = runTest {
        // Given
        coEvery { modelRepository.getInstalledModels() } returns emptyList()

        // When
        val result = getInstalledModelsUseCase()

        // Then
        assertTrue(result.isEmpty())
    }
}

class PullModelUseCaseTest {

    private lateinit var modelRepository: ModelRepository
    private lateinit var pullModelUseCase: PullModelUseCase

    @Before
    fun setup() {
        modelRepository = mockk()
        pullModelUseCase = PullModelUseCase(modelRepository)
    }

    @Test
    fun `invoke pulls model successfully`() = runTest {
        // Given
        val modelName = "llama3.2:latest"

        coEvery { modelRepository.pullModel(eq(modelName), any()) } returns Result.success(Unit)

        // When
        val result = pullModelUseCase(modelName) { }

        // Then
        assertTrue(result.isSuccess)
        coVerify { modelRepository.pullModel(eq(modelName), any()) }
    }

    @Test
    fun `invoke returns failure when pull fails`() = runTest {
        // Given
        val modelName = "llama3.2:latest"
        val error = Exception("Download failed")

        coEvery { modelRepository.pullModel(eq(modelName), any()) } returns Result.failure(error)

        // When
        val result = pullModelUseCase(modelName) { }

        // Then
        assertTrue(result.isFailure)
        assertEquals("Download failed", result.exceptionOrNull()?.message)
    }

    @Test
    fun `invoke calls onProgress callback`() = runTest {
        // Given
        val modelName = "llama3.2:latest"
        val progressValues = mutableListOf<Float>()

        coEvery { modelRepository.pullModel(eq(modelName), any()) } answers {
            val callback = arg<(Float) -> Unit>(1)
            callback(0.25f)
            callback(0.50f)
            callback(0.75f)
            callback(1.0f)
            Result.success(Unit)
        }

        // When
        pullModelUseCase(modelName) { progress ->
            progressValues.add(progress)
        }

        // Then
        assertEquals(4, progressValues.size)
        assertEquals(0.25f, progressValues[0])
        assertEquals(1.0f, progressValues[3])
    }
}

class DeleteModelUseCaseTest {

    private lateinit var modelRepository: ModelRepository
    private lateinit var deleteModelUseCase: DeleteModelUseCase

    @Before
    fun setup() {
        modelRepository = mockk()
        deleteModelUseCase = DeleteModelUseCase(modelRepository)
    }

    @Test
    fun `invoke deletes model successfully`() = runTest {
        // Given
        val modelName = "llama3.2:latest"

        coEvery { modelRepository.deleteModel(eq(modelName)) } returns Result.success(Unit)

        // When
        val result = deleteModelUseCase(modelName)

        // Then
        assertTrue(result.isSuccess)
        coVerify { modelRepository.deleteModel(eq(modelName)) }
    }

    @Test
    fun `invoke returns failure when delete fails`() = runTest {
        // Given
        val modelName = "llama3.2:latest"
        val error = Exception("Model not found")

        coEvery { modelRepository.deleteModel(eq(modelName)) } returns Result.failure(error)

        // When
        val result = deleteModelUseCase(modelName)

        // Then
        assertTrue(result.isFailure)
        assertEquals("Model not found", result.exceptionOrNull()?.message)
    }
}

class TestConnectionUseCaseTest {

    private lateinit var modelRepository: ModelRepository
    private lateinit var testConnectionUseCase: TestConnectionUseCase

    @Before
    fun setup() {
        modelRepository = mockk()
        testConnectionUseCase = TestConnectionUseCase(modelRepository)
    }

    @Test
    fun `invoke returns success when connection successful`() = runTest {
        // Given
        val version = "0.5.0"
        coEvery { modelRepository.testConnection() } returns ConnectionResult.Success(version)

        // When
        val result = testConnectionUseCase()

        // Then
        assertTrue(result is ConnectionResult.Success)
        assertEquals(version, (result as ConnectionResult.Success).version)
    }

    @Test
    fun `invoke returns error when connection fails`() = runTest {
        // Given
        val errorMessage = "Connection refused"
        coEvery { modelRepository.testConnection() } returns ConnectionResult.Error(errorMessage)

        // When
        val result = testConnectionUseCase()

        // Then
        assertTrue(result is ConnectionResult.Error)
        assertEquals(errorMessage, (result as ConnectionResult.Error).message)
    }
}
