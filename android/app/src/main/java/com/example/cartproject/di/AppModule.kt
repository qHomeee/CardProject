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
    /** Подключает наблюдение за наборами к локальному хранилищу. */
    @Provides
    fun observeMyDecks(store: LocalDeckStore): ObserveMyDecks = ObserveMyDecks(store)

    /** Подключает поиск к клиенту публичного каталога. */
    @Provides
    fun searchCatalog(reader: CatalogReader): SearchCatalog = SearchCatalog(reader)

    /** Даёт сценарию чтения доступ к локальным наборам и каталогу. */
    @Provides
    fun readDeck(store: LocalDeckStore, reader: CatalogReader): ReadDeck = ReadDeck(store, reader)

    /** Связывает загрузку набора из каталога с сохранением в Room. */
    @Provides
    fun downloadDeck(reader: CatalogReader, store: LocalDeckStore): DownloadDeck =
        DownloadDeck(reader, store)

    /** Подключает создание и редактирование наборов к локальному хранилищу. */
    @Provides
    fun saveOwnDeck(store: LocalDeckStore): SaveOwnDeck = SaveOwnDeck(store)

    /** Подключает создание и редактирование карточек к локальному хранилищу. */
    @Provides
    fun saveOwnCard(store: LocalDeckStore): SaveOwnCard = SaveOwnCard(store)

    /** Предоставляет сценарий удаления пользовательских материалов. */
    @Provides
    fun deleteOwnMaterial(store: LocalDeckStore): DeleteOwnMaterial = DeleteOwnMaterial(store)

    /** Предоставляет сценарий удаления локальной копии набора. */
    @Provides
    fun removeDownloadedDeck(store: LocalDeckStore): RemoveDownloadedDeck =
        RemoveDownloadedDeck(store)

    /** Готовит сценарий занятия на основе сохранённых расписаний. */
    @Provides
    fun startStudy(store: ReviewStore): StartStudy = StartStudy(store)

    /** Связывает оценку карточки с записью истории и нового расписания. */
    @Provides
    fun gradeCard(store: ReviewStore): GradeCard = GradeCard(store)

    /** Предоставляет чтение итогов из истории оценок. */
    @Provides
    fun readStatistics(store: ReviewStore): ReadStatistics = ReadStatistics(store)

    /** Подключает наблюдение за настройками к общему хранилищу. */
    @Provides
    fun observeSettings(store: SettingsStore): ObserveSettings = ObserveSettings(store)

    /** Предоставляет сохранение настройки жестов. */
    @Provides
    fun setStudyGestures(store: SettingsStore): SetStudyGestures = SetStudyGestures(store)

    /** Предоставляет сохранение выбранной темы. */
    @Provides
    fun setThemePreference(store: SettingsStore): SetThemePreference = SetThemePreference(store)

    /** Связывает распознавание жестов с показаниями датчиков. */
    @Provides
    fun observeStudyGestures(source: GestureSource): ObserveStudyGestures =
        ObserveStudyGestures(source)

    /** Создаёт общий контроллер напоминаний для Activity и системного получателя. */
    @Provides
    @Singleton
    fun provideReminderController(
        @ApplicationContext context: Context,
        store: DataStoreSettingsStore,
        database: ZapomniDatabase,
    ): StudyReminderController = StudyReminderController(context, store, database)

    /** Связывает изменение настроек напоминаний с обновлением расписания. */
    @Provides
    fun updateSettings(store: SettingsStore, reminders: StudyReminderController): UpdateSettings =
        UpdateSettings(store, reminders)

    /** Подключает датчики и ориентацию дисплея через контекст приложения. */
    @Provides
    @Singleton
    fun provideGestureSource(@ApplicationContext context: Context): GestureSource =
        AndroidStudyGestureSource(
            context.getSystemService(SensorManager::class.java),
            context.getSystemService(DisplayManager::class.java),
        )
}
