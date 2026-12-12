package com.example.cartproject.presentation.catalog

/** Сообщает, подключено ли устройство к сети. */
internal fun interface CatalogConnection {
    fun isAvailable(): Boolean
}
