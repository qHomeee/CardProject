package com.example.cartproject.di

import com.example.cartproject.BuildConfig
import com.example.cartproject.data.api.KtorZapomniApi
import com.example.cartproject.data.api.ZapomniApi
import com.example.cartproject.data.api.createZapomniHttpClient
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.ktor.client.HttpClient
import io.ktor.http.Url
import javax.inject.Singleton

/** Собирает общий HTTP-клиент и реализацию API FastAPI. */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class NetworkModule {
    /** Предоставляет сетевым адаптерам общий API на базе Ktor. */
    @Binds
    @Singleton
    abstract fun bindApi(api: KtorZapomniApi): ZapomniApi

    /** Предоставляет зависимости, создаваемые из конфигурации приложения. */
    companion object {
        /** Создаёт Ktor-клиент с общими настройками HTTPS и JSON. */
        @Provides
        @Singleton
        fun provideHttpClient(): HttpClient = createZapomniHttpClient()

        /** Читает базовый адрес FastAPI из конфигурации сборки. */
        @Provides
        @Singleton
        fun provideApiOrigin(): Url = Url(BuildConfig.CATALOG_BASE_URL)
    }
}
