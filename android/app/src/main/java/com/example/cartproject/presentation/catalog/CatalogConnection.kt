package com.example.cartproject.presentation.catalog

/** Сообщает, подключено ли устройство к сети. */
internal fun interface CatalogConnection {
    /** Возвращает признак активного сетевого подключения. */
    fun isAvailable(): Boolean
}
