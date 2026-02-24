package com.ollamachat.di

import android.content.Context
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.ollamachat.data.local.ChatDatabase
import com.ollamachat.data.local.PreferencesManager
import com.ollamachat.data.remote.ApiLoggingInterceptor
import com.ollamachat.data.remote.OllamaApi
import com.ollamachat.service.ConnectionStatusTracker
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
import okhttp3.HttpUrl.Companion.toHttpUrl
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
            .addInterceptor(ApiLoggingInterceptor())
            .retryOnConnectionFailure(true)
            .build()
    }

    @Provides
    @Singleton
    fun provideOllamaApi(
        okHttpClient: OkHttpClient,
        preferencesManager: PreferencesManager
    ): OllamaApi {
        // Interceptor that rewrites host/port based on the latest saved server URL
        val dynamicBaseUrlInterceptor = okhttp3.Interceptor { chain ->
            val original = chain.request()

            val serverUrl = runBlocking {
                preferencesManager.getServerUrl().let { url ->
                    val withScheme = if (url.startsWith("http://") || url.startsWith("https://")) url else "http://$url"
                    if (withScheme.isNotEmpty() && !withScheme.endsWith("/")) {
                        "$withScheme/"
                    } else {
                        withScheme.ifEmpty { "http://127.0.0.1:11434/" }
                    }
                }
            }

            val base = serverUrl.toHttpUrl()
            val newUrl = original.url.newBuilder()
                .scheme(base.scheme)
                .host(base.host)
                .port(base.port)
                .build()

            val newRequest = original.newBuilder().url(newUrl).build()
            chain.proceed(newRequest)
        }

        val clientWithDynamicBase = okHttpClient.newBuilder()
            .addInterceptor(dynamicBaseUrlInterceptor)
            .build()

        // Base URL here is a placeholder; actual host/port come from the interceptor
        return Retrofit.Builder()
            .baseUrl("http://127.0.0.1:11434/")
            .client(clientWithDynamicBase)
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

    @Provides
    @Singleton
    fun provideConnectionStatusTracker(): ConnectionStatusTracker = ConnectionStatusTracker()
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
