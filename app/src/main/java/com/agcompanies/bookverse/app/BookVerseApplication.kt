package com.agcompanies.bookverse.app

import android.app.Application

class BookVerseApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
