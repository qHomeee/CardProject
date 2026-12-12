package com.example.cartproject.di

import android.content.Context
import com.example.cartproject.data.local.RoomLocalDeckStore
import com.example.cartproject.data.local.RoomReviewStore
import com.example.cartproject.data.local.ZapomniDatabase
import com.example.cartproject.data.local.openZapomniDatabase
import com.example.cartproject.data.settings.DataStoreSettingsStore
import com.example.cartproject.data.settings.openSettingsStore
import com.example.cartproject.domain.decks.LocalDeckStore
import com.example.cartproject.domain.settings.SettingsStore
import com.example.cartproject.domain.study.ReviewStore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Предоставляет общие для процесса приложения Room и DataStore. */
@Module
@InstallIn(SingletonComponent::class)
internal object StorageModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): ZapomniDatabase =
        openZapomniDatabase(context)

    @Provides
    @Singleton
    fun provideLocalDeckStore(database: ZapomniDatabase): LocalDeckStore =
        RoomLocalDeckStore(database)

    @Provides
    @Singleton
    fun provideReviewStore(database: ZapomniDatabase): ReviewStore = RoomReviewStore(database)

    @Provides
    @Singleton
    fun provideDataStore(@ApplicationContext context: Context): DataStoreSettingsStore =
        openSettingsStore(context)

    @Provides
    fun provideSettingsStore(store: DataStoreSettingsStore): SettingsStore = store
}
