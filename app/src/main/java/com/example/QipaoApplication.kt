package com.example

import android.app.Application
import com.example.data.local.DspPreferencesStore
import com.example.data.local.QipaoDatabase
import com.example.data.repository.MusicRepository

/**
 * Lightweight, reflection-free dependency container following modern open-source
 * Android architecture best practices.
 */
class AppContainer(application: Application) {
    val database: QipaoDatabase = QipaoDatabase.getInstance(application)
    val musicRepository: MusicRepository = MusicRepository(application, database.musicDao())
    val dspPreferences: DspPreferencesStore = DspPreferencesStore(application)
}

class QipaoApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
