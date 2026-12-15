package com.example.cartproject.presentation.editor

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.example.cartproject.domain.AppError
import com.example.cartproject.domain.Outcome
import com.example.cartproject.domain.decks.CardDraftGenerator
import com.example.cartproject.domain.decks.GenerationMode
import com.example.cartproject.domain.decks.LocalDeckId
import com.example.cartproject.domain.decks.MaterialField
import com.example.cartproject.domain.decks.MaterialIssue
import com.example.cartproject.domain.decks.SaveOwnCard
import com.example.cartproject.presentation.navigation.NoteDraftsRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Одна предложенная карточка до или после сохранения в набор. */
internal data class EditableDraft(
    val question: String,
    val answer: String,
    val saved: Boolean = false,
    val invalidFields: Map<MaterialField, MaterialIssue> = emptyMap(),
    val saveFailed: Boolean = false,
)

/** Состояние исходного текста, запроса и предложенных карточек. */
internal data class NoteDraftsState(
    val text: String = "",
    val mode: GenerationMode = GenerationMode.Topic,
    val invalidText: Boolean = false,
    val generationError: AppError? = null,
    val generating: Boolean = false,
    val drafts: List<EditableDraft>? = null,
    val savingIndex: Int? = null,
) {
    val busy: Boolean get() = generating || savingIndex != null
}

/** Запрашивает предложения и сохраняет выбранную отредактированную карточку. */
@HiltViewModel
internal class NoteDraftsViewModel(
    private val deckId: LocalDeckId,
    private val generator: CardDraftGenerator,
    private val saveOwnCard: SaveOwnCard,
) : ViewModel() {
    /** Получает идентификатор набора из аргументов экрана генерации. */
    @Inject
    constructor(
        state: SavedStateHandle,
        generator: CardDraftGenerator,
        saveOwnCard: SaveOwnCard,
    ) : this(LocalDeckId(state.toRoute<NoteDraftsRoute>().deckId), generator, saveOwnCard)

    private val state = MutableStateFlow(NoteDraftsState())
    val uiState = state.asStateFlow()

    /** Меняет исходный текст между запросами. */
    fun updateText(text: String) {
        val current = state.value
        if (!current.busy) state.value = current.copy(text = text, invalidText = false)
    }

    /** Переключает тип исходного текста, сохраняя введённое содержимое. */
    fun changeMode(mode: GenerationMode) {
        val current = state.value
        if (!current.busy && current.mode != mode) {
            state.value = current.copy(mode = mode, invalidText = false, generationError = null)
        }
    }

    /** Проверяет длину и запрашивает новые черновики. */
    fun generate() {
        val current = state.value
        if (current.busy) return
        val text = current.text.trim()
        if (text.codePointCount(0, text.length) !in
            current.mode.minLength..current.mode.maxLength
        ) {
            state.value = current.copy(invalidText = true)
            return
        }
        state.value = current.copy(generating = true, generationError = null)
        viewModelScope.launch {
            val result = generator.generate(text, current.mode)
            state.value = when (result) {
                is Outcome.Success -> current.copy(
                    invalidText = false,
                    generationError = null,
                    drafts = result.value.map { EditableDraft(it.question, it.answer) },
                )
                is Outcome.Failure -> current.copy(
                    invalidText = false,
                    generationError = result.error,
                )
            }
        }
    }

    /** Исправляет поле карточки перед сохранением. */
    fun edit(index: Int, field: MaterialField, value: String) {
        val current = state.value
        val draft = current.drafts?.getOrNull(index) ?: return
        if (current.busy || draft.saved) return
        val edited = when (field) {
            MaterialField.Question -> draft.copy(question = value)
            MaterialField.Answer -> draft.copy(answer = value)
            else -> return
        }
        state.value =
            current.withDraft(index, edited.copy(invalidFields = draft.invalidFields - field))
    }

    /** Записывает одну карточку с обычной проверкой и начальным сроком повторения. */
    fun save(index: Int) {
        val current = state.value
        val draft = current.drafts?.getOrNull(index) ?: return
        if (current.busy || draft.saved) return
        state.value =
            current.withDraft(index, draft.copy(saveFailed = false)).copy(savingIndex = index)
        viewModelScope.launch {
            val result = saveOwnCard(deckId, null, draft.question, draft.answer)
            val updated = when (result) {
                is Outcome.Success -> draft.copy(
                    saved = true,
                    invalidFields = emptyMap(),
                    saveFailed = false,
                )
                is Outcome.Failure -> {
                    val fields = (result.error as? AppError.InvalidFields)?.fields
                    draft.copy(invalidFields = fields.orEmpty(), saveFailed = fields == null)
                }
            }
            state.value = current.withDraft(index, updated)
        }
    }

    private fun NoteDraftsState.withDraft(index: Int, draft: EditableDraft): NoteDraftsState =
        copy(drafts = requireNotNull(drafts).toMutableList().apply { set(index, draft) })
}
