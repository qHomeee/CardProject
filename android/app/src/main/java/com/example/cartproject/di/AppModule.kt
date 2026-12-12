package com.example.cartproject.di

import android.content.Context
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import com.example.cartproject.data.local.ZapomniDatabase
import com.example.cartproject.data.settings.DataStoreSettingsStore
import com.example.cartproject.data.settings.StudyReminderController
import com.example.cartproject.data.study.AndroidStudyGestureSource
import com.example.cartproject.domain.decks.CatalogReader
import com.example.cartproject.domain.decks.DeleteOwnMaterial
import com.example.cartproject.domain.decks.DownloadDeck
import com.example.cartproject.domain.decks.LocalDeckStore
import com.example.cartproject.domain.decks.ObserveMyDecks
import com.example.cartproject.domain.decks.ReadDeck
import com.example.cartproject.domain.decks.RemoveDownloadedDeck
import com.example.cartproject.domain.decks.SaveOwnCard
import com.example.cartproject.domain.decks.SaveOwnDeck
import com.example.cartproject.domain.decks.SearchCatalog
import com.example.cartproject.domain.settings.ObserveSettings
import com.example.cartproject.domain.settings.SetStudyGestures
import com.example.cartproject.domain.settings.SetThemePreference
import com.example.cartproject.domain.settings.SettingsStore
import com.example.cartproject.domain.settings.UpdateSettings
import com.example.cartproject.domain.study.GestureSource
import com.example.cartproject.domain.study.GradeCard
import com.example.cartproject.domain.study.ObserveStudyGestures
import com.example.cartproject.domain.study.ReadStatistics
import com.example.cartproject.domain.study.ReviewStore
import com.example.cartproject.domain.study.StartStudy
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Связывает сценарии приложения с хранилищами и Android-службами. */
@Module
@InstallIn(SingletonComponent::class)
internal object AppModule {
    @Provides
    fun observeMyDecks(store: LocalDeckStore): ObserveMyDecks = ObserveMyDecks(store)

    @Provides
    fun searchCatalog(reader: CatalogReader): SearchCatalog = SearchCatalog(reader)

    @Provides
    fun readDeck(store: LocalDeckStore, reader: CatalogReader): ReadDeck = ReadDeck(store, reader)

    @Provides
    fun downloadDeck(reader: CatalogReader, store: LocalDeckStore): DownloadDeck =
        DownloadDeck(reader, store)

    @Provides
    fun saveOwnDeck(store: LocalDeckStore): SaveOwnDeck = SaveOwnDeck(store)

    @Provides
    fun saveOwnCard(store: LocalDeckStore): SaveOwnCard = SaveOwnCard(store)

    @Provides
    fun deleteOwnMaterial(store: LocalDeckStore): DeleteOwnMaterial = DeleteOwnMaterial(store)

    @Provides
    fun removeDownloadedDeck(store: LocalDeckStore): RemoveDownloadedDeck =
        RemoveDownloadedDeck(store)

    @Provides
    fun startStudy(store: ReviewStore): StartStudy = StartStudy(store)

    @Provides
    fun gradeCard(store: ReviewStore): GradeCard = GradeCard(store)

    @Provides
    fun readStatistics(store: ReviewStore): ReadStatistics = ReadStatistics(store)

    @Provides
    fun observeSettings(store: SettingsStore): ObserveSettings = ObserveSettings(store)

    @Provides
    fun setStudyGestures(store: SettingsStore): SetStudyGestures = SetStudyGestures(store)

    @Provides
    fun setThemePreference(store: SettingsStore): SetThemePreference = SetThemePreference(store)

    @Provides
    fun observeStudyGestures(source: GestureSource): ObserveStudyGestures =
        ObserveStudyGestures(source)

    @Provides
    @Singleton
    fun provideReminderController(
        @ApplicationContext context: Context,
        store: DataStoreSettingsStore,
        database: ZapomniDatabase,
    ): StudyReminderController = StudyReminderController(context, store, database)

    @Provides
    fun updateSettings(store: SettingsStore, reminders: StudyReminderController): UpdateSettings =
        UpdateSettings(store, reminders)

    @Provides
    @Singleton
    fun provideGestureSource(@ApplicationContext context: Context): GestureSource =
        AndroidStudyGestureSource(
            context.getSystemService(SensorManager::class.java),
            context.getSystemService(DisplayManager::class.java),
        )
}
