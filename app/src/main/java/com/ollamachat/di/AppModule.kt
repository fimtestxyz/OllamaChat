package com.ollamachat.di

import android.content.Context
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.ollamachat.data.local.ChatDatabase
import com.ollamachat.data.local.PreferencesManager
import com.ollamachat.data.remote.OllamaApi
import com.ollamachat.data.repository.ChatRepositoryImpl
import com.ollamachat.data.repository.ModelRepositoryImpl
import com.ollamachat.domain.repository.ChatRepository
import com.ollamachat.domain.repository.ModelRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideGson(): Gson = GsonBuilder().create()

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient {
        val loggingInterceptor = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }

        return OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .addInterceptor(loggingInterceptor)
            .retryOnConnectionFailure(true)
            .build()
    }

    @Provides
    @Singleton
    fun provideOllamaApi(
        okHttpClient: OkHttpClient,
        preferencesManager: PreferencesManager
    ): OllamaApi {
        // Get server URL from preferences
        val serverUrl = runBlocking {
            preferencesManager.getServerUrl().let { url ->
                if (url.isNotEmpty() && !url.endsWith("/")) {
                    "$url/"
                } else {
                    url.ifEmpty { "http://192.168.1.100:11434/" }
                }
            }
        }

        return Retrofit.Builder()
            .baseUrl(serverUrl)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(OllamaApi::class.java)
    }

    @Provides
    @Singleton
    fun providePreferencesManager(
        @ApplicationContext context: Context,
        gson: Gson
    ): PreferencesManager = PreferencesManager(context, gson)

    @Provides
    @Singleton
    fun provideChatDatabase(
        @ApplicationContext context: Context,
        gson: Gson
    ): ChatDatabase = ChatDatabase(context, gson)
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindChatRepository(
        chatRepositoryImpl: ChatRepositoryImpl
    ): ChatRepository

    @Binds
    @Singleton
    abstract fun bindModelRepository(
        modelRepositoryImpl: ModelRepositoryImpl
    ): ModelRepository
}
