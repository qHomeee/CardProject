package com.example.cartproject.di

import android.content.Context
import android.net.ConnectivityManager
import com.example.cartproject.data.catalog.RemoteCatalogReader
import com.example.cartproject.data.generation.RemoteCardDraftGenerator
import com.example.cartproject.domain.decks.CardDraftGenerator
import com.example.cartproject.domain.decks.CatalogReader
import com.example.cartproject.presentation.catalog.CatalogConnection
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Связывает доменные интерфейсы с сетевыми адаптерами FastAPI. */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class CatalogModule {
    /** Подключает чтение публичных наборов к общему API. */
    @Binds
    @Singleton
    abstract fun bindCatalogReader(reader: RemoteCatalogReader): CatalogReader

    /** Подключает генерацию черновиков к общему API. */
    @Binds
    @Singleton
    abstract fun bindCardDraftGenerator(generator: RemoteCardDraftGenerator): CardDraftGenerator

    /** Предоставляет зависимость, создаваемую из системной службы Android. */
    companion object {
        /** Определяет наличие активной сети средствами Android. */
        @Provides
        fun provideCatalogConnection(@ApplicationContext context: Context): CatalogConnection {
            val connectivity = context.getSystemService(ConnectivityManager::class.java)
            return CatalogConnection { connectivity.activeNetwork != null }
        }
    }
}
