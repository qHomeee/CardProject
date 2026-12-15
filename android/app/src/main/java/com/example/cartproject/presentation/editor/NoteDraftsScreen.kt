package com.example.cartproject.presentation.editor

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.cartproject.R
import com.example.cartproject.domain.AppError
import com.example.cartproject.domain.decks.GenerationMode
import com.example.cartproject.domain.decks.MaterialField
import com.example.cartproject.presentation.components.StatusKind
import com.example.cartproject.presentation.components.StatusMessage
import com.example.cartproject.presentation.components.SubscreenTopBar
import com.example.cartproject.presentation.components.ZapomniButton
import com.example.cartproject.presentation.components.ZapomniTextField
import com.example.cartproject.presentation.theme.ZapomniSize
import com.example.cartproject.presentation.theme.ZapomniTheme

/** Показывает тему или конспект и редактируемые предложения для своего набора. */
@Composable
internal fun NoteDraftsScreen(
    viewModel: NoteDraftsViewModel,
    state: NoteDraftsState,
    onBack: () -> Unit,
) {
    val focus = LocalFocusManager.current
    val isTopic = state.mode == GenerationMode.Topic
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxSize()) {
            SubscreenTopBar(R.string.generation_title, onBack)
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(ZapomniSize.space16),
                verticalArrangement = Arrangement.spacedBy(ZapomniSize.space12),
            ) {
                item {
                    Text(
                        stringResource(R.string.generation_help),
                        style = MaterialTheme.typography.bodyMedium,
                        color = ZapomniTheme.colors.textMuted,
                    )
                }
                item {
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        GenerationMode.entries.forEachIndexed { index, mode ->
                            SegmentedButton(
                                selected = state.mode == mode,
                                onClick = { viewModel.changeMode(mode) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index,
                                    GenerationMode.entries.size,
                                ),
                                enabled = !state.busy,
                            ) {
                                Text(
                                    stringResource(
                                        if (mode ==
                                            GenerationMode.Topic
                                        ) {
                                            R.string.generation_from_topic
                                        } else {
                                            R.string.generation_from_notes
                                        },
                                    ),
                                )
                            }
                        }
                    }
                }
                item {
                    ZapomniTextField(
                        value = state.text,
                        onValueChange = viewModel::updateText,
                        label = stringResource(
                            if (isTopic) R.string.generation_topic else R.string.generation_note,
                        ),
                        errorMessage = if (state.invalidText) {
                            val message = if (isTopic) {
                                R.string.generation_topic_length
                            } else {
                                R.string.generation_note_length
                            }
                            stringResource(message)
                        } else {
                            null
                        },
                        enabled = !state.busy,
                        singleLine = isTopic,
                    )
                }
                item {
                    val label = if (state.generating) {
                        R.string.generation_running
                    } else {
                        R.string.generation_start
                    }
                    ZapomniButton(
                        label = stringResource(label),
                        onClick = {
                            focus.clearFocus()
                            viewModel.generate()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !state.busy,
                    )
                }
                state.generationError?.let { error ->
                    item { StatusMessage(StatusKind.Error, stringResource(generationError(error))) }
                }
                if (state.drafts?.isEmpty() == true) {
                    item {
                        StatusMessage(StatusKind.Empty, stringResource(R.string.generation_empty))
                    }
                }
                itemsIndexed(state.drafts.orEmpty()) { index, draft ->
                    DraftEditor(
                        index,
                        draft,
                        enabled = !state.busy && !draft.saved,
                        saving = state.savingIndex == index,
                        onEdit = { field, value -> viewModel.edit(index, field, value) },
                        onSave = {
                            focus.clearFocus()
                            viewModel.save(index)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun DraftEditor(
    index: Int,
    draft: EditableDraft,
    enabled: Boolean,
    saving: Boolean,
    onEdit: (MaterialField, String) -> Unit,
    onSave: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(ZapomniSize.space8)) {
        HorizontalDivider(color = ZapomniTheme.colors.border)
        Text(
            text = stringResource(R.string.generation_draft_number, index + 1),
            style = MaterialTheme.typography.titleMedium,
            color = ZapomniTheme.colors.text,
        )
        ZapomniTextField(
            value = draft.question,
            onValueChange = { onEdit(MaterialField.Question, it) },
            label = stringResource(R.string.editor_question),
            errorMessage = editorFieldError(
                MaterialField.Question,
                draft.invalidFields[MaterialField.Question],
            ),
            enabled = enabled,
            singleLine = false,
        )
        ZapomniTextField(
            value = draft.answer,
            onValueChange = { onEdit(MaterialField.Answer, it) },
            label = stringResource(R.string.editor_answer),
            errorMessage = editorFieldError(
                MaterialField.Answer,
                draft.invalidFields[MaterialField.Answer],
            ),
            enabled = enabled,
            singleLine = false,
        )
        if (draft.saveFailed) {
            StatusMessage(StatusKind.Error, stringResource(R.string.editor_save_failed))
        }
        if (draft.saved) {
            StatusMessage(StatusKind.Success, stringResource(R.string.generation_card_saved))
        } else {
            ZapomniButton(
                label = stringResource(
                    if (saving) R.string.editor_saving else R.string.editor_save_card,
                ),
                modifier = Modifier.fillMaxWidth(),
                onClick = onSave,
                enabled = enabled,
            )
        }
    }
}

@StringRes
private fun generationError(error: AppError): Int = when (error) {
    AppError.Network -> R.string.generation_network
    AppError.Generation.Busy -> R.string.generation_busy
    AppError.Generation.Timeout -> R.string.generation_timeout
    AppError.Generation.InvalidResponse -> R.string.generation_invalid
    else -> R.string.generation_unavailable
}
