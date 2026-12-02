package com.example.cartproject

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso.closeSoftKeyboard
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.cartproject.data.local.RoomLocalDeckStore
import com.example.cartproject.data.local.RoomReviewStore
import com.example.cartproject.data.local.openZapomniDatabase
import com.example.cartproject.domain.AppError
import com.example.cartproject.domain.Outcome
import com.example.cartproject.domain.decks.CatalogCard
import com.example.cartproject.domain.decks.CatalogCardId
import com.example.cartproject.domain.decks.CatalogDeckContent
import com.example.cartproject.domain.decks.CatalogDeckId
import com.example.cartproject.domain.decks.CatalogDeckSummary
import com.example.cartproject.domain.decks.CatalogReader
import com.example.cartproject.domain.decks.DownloadDeck
import com.example.cartproject.domain.decks.ObserveMyDecks
import com.example.cartproject.domain.decks.ReadDeck
import com.example.cartproject.domain.decks.RemoveDownloadedDeck
import com.example.cartproject.domain.decks.SearchCatalog
import com.example.cartproject.domain.settings.ObserveSettings
import com.example.cartproject.domain.study.GradeCard
import com.example.cartproject.domain.study.ObserveStudyGestures
import com.example.cartproject.domain.study.ReadStatistics
import com.example.cartproject.domain.study.ReviewStore
import com.example.cartproject.domain.study.ReviewWrite
import com.example.cartproject.domain.study.SavedReview
import com.example.cartproject.domain.study.StartStudy
import com.example.cartproject.presentation.catalog.CatalogViewModel
import com.example.cartproject.presentation.decks.DeckDetailViewModel
import com.example.cartproject.presentation.decks.MyDecksViewModel
import com.example.cartproject.presentation.navigation.ZapomniApp
import com.example.cartproject.presentation.statistics.StatisticsViewModel
import com.example.cartproject.presentation.study.StudyViewModel
import com.example.cartproject.presentation.theme.ZapomniTheme
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.compose.KoinIsolatedContext
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.koinApplication
import org.koin.dsl.module

@RunWith(AndroidJUnit4::class)
class CatalogStudyJourneyTest {
    @get:Rule
    val rule = createEmptyComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val databaseName = "journey-${UUID.randomUUID()}.db"
    private val catalog = TestCatalog()

    @Test
    fun downloadsStudiesOfflineAndRestoresHistoryAfterReopeningDatabase() {
        try {
            withApp {
                val search = rule.onNodeWithContentDescription("Поиск наборов")
                search.performTextReplacement("Нет совпадений")
                expect("Ничего не найдено")
                search.performTextReplacement("  сТоЛиЦы  ")
                closeSoftKeyboard()
                expect("Результаты поиска")
                tap(catalog.deck.title)
                expect("Не удалось открыть набор")
                tap("Повторить")
                expect(catalog.deck.description)
                rule.onNodeWithText("Редактировать").assertDoesNotExist()
                tap("Скачать для офлайна")
                expect("Набор скачан")
                expect("Начать занятие")
            }

            catalog.online.set(false)
            withApp(simulateLocalFailure = true) {
                expect("Нет интернета")
                tap("Открыть мои наборы")
                expect("Не удалось прочитать наборы")
                tap("Повторить")
                tap(catalog.deck.title)
                expect("Набор скачан")
                tap("Начать занятие")
                expect("Жесты выключены")

                catalog.deck.cards.forEachIndexed { index, card ->
                    expect(card.question)
                    rule.onNodeWithText(card.answer).assertDoesNotExist()
                    tap("Показать ответ")
                    expect(card.answer)
                    tap(if (index < 3) "Вспомнил" else "Нужно повторить")
                    if (index == 0) {
                        expect("Оценка не сохранена")
                        expect(card.answer)
                        expect("Карточка 1 из 4")
                        tap("Повторить сохранение")
                    }
                }
                expect("Занятие завершено")
                expectSummary()
            }

            withApp {
                expect("Нет интернета")
                rule.onNode(hasText("Мои наборы") and isSelectable()).performClick()
                tap("Статистика")
                expect("История занятий")
                expectSummary()
            }
        } finally {
            context.deleteDatabase(databaseName)
        }
    }

    private fun withApp(simulateLocalFailure: Boolean = false, actions: () -> Unit) {
        val database = openZapomniDatabase(context, databaseName)
        try {
            val decks = RoomLocalDeckStore(database)
            val reviews = RoomReviewStore(database)
            val failListRead = AtomicBoolean(simulateLocalFailure)
            val failReviewWrite = AtomicBoolean(simulateLocalFailure)
            val reviewStore = object : ReviewStore by reviews {
                override suspend fun commitReview(write: ReviewWrite): Outcome<SavedReview> =
                    if (failReviewWrite.getAndSet(false)) {
                        Outcome.Failure(AppError.LocalWrite)
                    } else {
                        reviews.commitReview(write)
                    }
            }
            val dependencies = koinApplication {
                modules(
                    module {
                        viewModel {
                            CatalogViewModel(
                                SearchCatalog(catalog),
                                SavedStateHandle(),
                                catalog.online::get,
                            )
                        }
                        viewModel {
                            MyDecksViewModel(
                                ObserveMyDecks {
                                    if (failListRead.getAndSet(false)) {
                                        flowOf(Outcome.Failure(AppError.LocalRead))
                                    } else {
                                        decks.observeDecks()
                                    }
                                },
                            )
                        }
                        viewModel { params ->
                            DeckDetailViewModel(
                                params.get(),
                                ReadDeck(decks, catalog),
                                DownloadDeck(catalog, decks),
                                RemoveDownloadedDeck(decks),
                            )
                        }
                        viewModel { params ->
                            StudyViewModel(
                                params.get(),
                                StartStudy(reviewStore),
                                GradeCard(reviewStore),
                                ObserveSettings(JourneySettingsStore()),
                                ObserveStudyGestures { emptyFlow() },
                            )
                        }
                        viewModel { StatisticsViewModel(ReadStatistics(reviews)) }
                    },
                )
            }
            try {
                ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
                    scenario.onActivity { activity ->
                        activity.setContent {
                            KoinIsolatedContext(context = dependencies) {
                                ZapomniTheme {
                                    ZapomniApp(
                                        koinViewModel<CatalogViewModel>(),
                                        koinViewModel<MyDecksViewModel>(),
                                    )
                                }
                            }
                        }
                    }
                    actions()
                }
            } finally {
                dependencies.close()
            }
        } finally {
            database.close()
        }
    }

    private fun expectSummary() {
        expect("Всего оценок: 4")
        expect("75,0% оценок «Вспомнил»")
        expect("Вспомнил 3 из 4")
        expect("Нужно повторить 1 из 4")
    }

    private fun tap(text: String) {
        expect(text)
        rule.onNodeWithText(text).performClick()
    }

    private fun expect(text: String) {
        rule.waitUntil(5_000) { rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText(text).assertIsDisplayed()
    }

    private class TestCatalog : CatalogReader {
        val online = AtomicBoolean(true)
        private val failRead = AtomicBoolean(true)
        val deck = CatalogDeckContent(
            CatalogDeckId(UUID(0, 1)),
            "Столицы для проверки",
            "Четыре вопроса из каталога",
            listOf(
                CatalogCard(CatalogCardId(UUID(0, 2)), "Столица Италии?", "Рим"),
                CatalogCard(CatalogCardId(UUID(0, 3)), "Столица Франции?", "Париж"),
                CatalogCard(CatalogCardId(UUID(0, 4)), "Столица Испании?", "Мадрид"),
                CatalogCard(CatalogCardId(UUID(0, 5)), "Столица Польши?", "Варшава"),
            ),
        )

        override suspend fun search(query: String): Outcome<List<CatalogDeckSummary>> {
            check(online.get())
            val summary = CatalogDeckSummary(deck.id, deck.title, deck.description, deck.cards.size)
            return Outcome.Success(
                listOf(summary).filter {
                    it.title.contains(query, ignoreCase = true)
                },
            )
        }

        override suspend fun readDeck(id: CatalogDeckId): Outcome<CatalogDeckContent> {
            check(online.get())
            check(id == deck.id)
            return if (failRead.getAndSet(
                    false,
                )
            ) {
                Outcome.Failure(AppError.Network)
            } else {
                Outcome.Success(deck)
            }
        }
    }
}
