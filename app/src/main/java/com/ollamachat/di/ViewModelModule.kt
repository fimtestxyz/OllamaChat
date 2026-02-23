package com.ollamachat.di

import com.ollamachat.domain.repository.ChatRepository
import com.ollamachat.domain.repository.ModelRepository
import com.ollamachat.domain.usecase.CreateChatSessionUseCase
import com.ollamachat.domain.usecase.DeleteChatSessionUseCase
import com.ollamachat.domain.usecase.DeleteModelUseCase
import com.ollamachat.domain.usecase.GetChatSessionUseCase
import com.ollamachat.domain.usecase.GetChatSessionsUseCase
import com.ollamachat.domain.usecase.GetInstalledModelsUseCase
import com.ollamachat.domain.usecase.GetAvailableModelsUseCase
import com.ollamachat.domain.usecase.PullModelUseCase
import com.ollamachat.domain.usecase.SendMessageUseCase
import com.ollamachat.domain.usecase.TestConnectionUseCase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ViewModelComponent
import dagger.hilt.android.scopes.ViewModelScoped

@Module
@InstallIn(ViewModelComponent::class)
object ViewModelModule {

    @Provides
    @ViewModelScoped
    fun provideGetChatSessionsUseCase(
        chatRepository: ChatRepository
    ): GetChatSessionsUseCase = GetChatSessionsUseCase(chatRepository)

    @Provides
    @ViewModelScoped
    fun provideCreateChatSessionUseCase(
        chatRepository: ChatRepository
    ): CreateChatSessionUseCase = CreateChatSessionUseCase(chatRepository)

    @Provides
    @ViewModelScoped
    fun provideDeleteChatSessionUseCase(
        chatRepository: ChatRepository
    ): DeleteChatSessionUseCase = DeleteChatSessionUseCase(chatRepository)

    @Provides
    @ViewModelScoped
    fun provideGetChatSessionUseCase(
        chatRepository: ChatRepository
    ): GetChatSessionUseCase = GetChatSessionUseCase(chatRepository)

    @Provides
    @ViewModelScoped
    fun provideSendMessageUseCase(
        chatRepository: ChatRepository
    ): SendMessageUseCase = SendMessageUseCase(chatRepository)

    @Provides
    @ViewModelScoped
    fun provideGetInstalledModelsUseCase(
        modelRepository: ModelRepository
    ): GetInstalledModelsUseCase = GetInstalledModelsUseCase(modelRepository)

    @Provides
    @ViewModelScoped
    fun provideGetAvailableModelsUseCase(
        modelRepository: ModelRepository
    ): GetAvailableModelsUseCase = GetAvailableModelsUseCase(modelRepository)

    @Provides
    @ViewModelScoped
    fun providePullModelUseCase(
        modelRepository: ModelRepository
    ): PullModelUseCase = PullModelUseCase(modelRepository)

    @Provides
    @ViewModelScoped
    fun provideDeleteModelUseCase(
        modelRepository: ModelRepository
    ): DeleteModelUseCase = DeleteModelUseCase(modelRepository)

    @Provides
    @ViewModelScoped
    fun provideTestConnectionUseCase(
        modelRepository: ModelRepository
    ): TestConnectionUseCase = TestConnectionUseCase(modelRepository)
}
