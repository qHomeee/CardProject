package com.example.cartproject.domain.decks

import com.example.cartproject.domain.Outcome

const val MIN_GENERATION_NOTE_LENGTH = 20
const val MAX_GENERATION_NOTE_LENGTH = 4_000
const val MAX_GENERATED_CARDS = 5

/** Преобразует учебный конспект в черновики карточек. */
fun interface CardDraftGenerator {
    /** Возвращает предложения для проверки пользователем. */
    suspend fun generate(note: String): Outcome<List<CardText>>
}
