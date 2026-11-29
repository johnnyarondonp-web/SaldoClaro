package com.example

import android.app.Application
import com.example.di.AppContainer

class SaldoClaroApplication : Application() {
    val appContainer: AppContainer by lazy {
        AppContainer(applicationContext)
    }
}
