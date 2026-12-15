package com.example.cartproject.domain.decks

import com.example.cartproject.domain.Outcome

const val MAX_GENERATED_CARDS = 5

/** Определяет ограничения для темы или конспекта. */
enum class GenerationMode(val minLength: Int, val maxLength: Int) {
    Topic(1, 160),
    Notes(20, 12_000),
}

/** Формирует черновики по теме или конспекту. */
fun interface CardDraftGenerator {
    /** Возвращает предложения для проверки пользователем. */
    suspend fun generate(text: String, mode: GenerationMode): Outcome<List<CardText>>
}
