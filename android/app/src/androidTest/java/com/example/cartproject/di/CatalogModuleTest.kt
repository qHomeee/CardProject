package com.example.cartproject.di

import com.example.cartproject.data.api.KtorZapomniApi
import com.example.cartproject.data.api.ZapomniApi
import com.example.cartproject.data.catalog.RemoteCatalogReader
import com.example.cartproject.data.generation.RemoteCardDraftGenerator
import com.example.cartproject.domain.decks.CardDraftGenerator
import com.example.cartproject.domain.decks.CatalogReader
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import io.ktor.client.HttpClient
import javax.inject.Inject
import javax.inject.Provider
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Проверяет сетевые зависимости в графе Hilt. */
@HiltAndroidTest
class CatalogModuleTest {
    @get:Rule
    val hilt = HiltAndroidRule(this)

    @Inject
    lateinit var client: HttpClient

    @Inject
    lateinit var clients: Provider<HttpClient>

    @Inject
    internal lateinit var api: ZapomniApi

    @Inject
    internal lateinit var apis: Provider<ZapomniApi>

    @Inject
    lateinit var reader: CatalogReader

    @Inject
    lateinit var generator: CardDraftGenerator

    /** Проверяет сетевые привязки и повторное получение общих API и HTTP-клиента. */
    @Test
    fun providesRemoteApisAndASharedClient() {
        hilt.inject()
        try {
            assertSame(client, clients.get())
            assertSame(api, apis.get())
            assertTrue(api is KtorZapomniApi)
            assertTrue(reader is RemoteCatalogReader)
            assertTrue(generator is RemoteCardDraftGenerator)
        } finally {
            client.close()
        }
    }
}
