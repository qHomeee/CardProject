package com.example.cartproject.presentation.decks

import androidx.lifecycle.viewModelScope
import com.example.cartproject.domain.AppError
import com.example.cartproject.domain.Outcome
import com.example.cartproject.domain.decks.Deck
import com.example.cartproject.domain.decks.LocalDeckId
import com.example.cartproject.domain.decks.LocalDeckList
import com.example.cartproject.domain.decks.ObserveMyDecks
import com.example.cartproject.presentation.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule

@OptIn(ExperimentalCoroutinesApi::class)
class MyDecksViewModelTest {
    @get:Rule
    val mainDispatcher: TestRule = MainDispatcherRule()

    @Test
    fun retryReconnectsToLiveDecksAfterReadFailure() = runTest {
        val decks = MutableStateFlow<Outcome<List<Deck>>>(Outcome.Success(emptyList()))
        var reads = 0
        val store = LocalDeckList {
            reads++
            if (reads == 1) flowOf(Outcome.Failure(AppError.LocalRead)) else decks
        }
        val model = MyDecksViewModel(ObserveMyDecks(store))

        try {
            assertEquals(MyDecksUiState.Loading, model.uiState.value)
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                model.uiState.collect {}
            }
            runCurrent()
            assertEquals(MyDecksUiState.Error, model.uiState.value)

            model.retry()
            runCurrent()
            assertEquals(MyDecksUiState.Content(emptyList()), model.uiState.value)

            val created = Deck(LocalDeckId(7), "География", "")
            decks.value = Outcome.Success(listOf(created))
            runCurrent()
            assertEquals(MyDecksUiState.Content(listOf(created)), model.uiState.value)
            assertEquals(2, reads)
        } finally {
            model.viewModelScope.cancel()
        }
    }
}
