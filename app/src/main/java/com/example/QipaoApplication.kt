package com.example

import android.app.Activity
import android.app.Application
import android.os.Bundle
import com.example.core.lyrics.LiveLyricsBus
import com.example.data.local.DspPreferencesStore
import com.example.data.local.QipaoDatabase
import com.example.data.remote.NeteaseRepository
import com.example.data.repository.MusicRepository

/**
 * Lightweight, reflection-free dependency container following modern open-source
 * Android architecture best practices.
 */
class AppContainer(application: Application) {
    val database: QipaoDatabase = QipaoDatabase.getInstance(application)
    val dspPreferences: DspPreferencesStore = DspPreferencesStore(application)
    val musicRepository: MusicRepository = MusicRepository(application, database.musicDao(), dspPreferences)
    val neteaseRepository: NeteaseRepository = NeteaseRepository(application, database.musicDao(), dspPreferences)
}

class QipaoApplication : Application() {
    lateinit var container: AppContainer
        private set

    private var startedActivityCount = 0

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)

        // Track foreground/background state globally so desktop floating lyrics
        // ONLY displays outside the app and disappears immediately on return.
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit

            override fun onActivityStarted(activity: Activity) {
                startedActivityCount++
                LiveLyricsBus.setAppInForeground(startedActivityCount > 0)
            }

            override fun onActivityResumed(activity: Activity) {
                LiveLyricsBus.setAppInForeground(true)
            }

            override fun onActivityPaused(activity: Activity) = Unit

            override fun onActivityStopped(activity: Activity) {
                startedActivityCount = (startedActivityCount - 1).coerceAtLeast(0)
                LiveLyricsBus.setAppInForeground(startedActivityCount > 0)
            }

            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit

            override fun onActivityDestroyed(activity: Activity) = Unit
        })
    }
}
