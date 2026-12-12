package com.example.cartproject

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

/** Запускает граф зависимостей при создании процесса приложения. */
@HiltAndroidApp
class ZapomniApplication : Application()
