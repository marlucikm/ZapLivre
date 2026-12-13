package com.example

import android.app.Activity
import android.app.Application
import android.os.Bundle
import com.example.calls.CallCoordinator
import com.example.calls.CallNotificationHelper
import com.example.data.ZapRepository
import com.example.data.local.SessionPreferences
import com.example.data.local.ZapDatabase

class ZapLivreApp : Application() {
    lateinit var database: ZapDatabase
        private set
    lateinit var sessionPreferences: SessionPreferences
        private set
    lateinit var repository: ZapRepository
        private set

    private var startedActivityCount = 0

    override fun onCreate() {
        super.onCreate()
        database = ZapDatabase.getInstance(this)
        sessionPreferences = SessionPreferences(this)
        repository = ZapRepository(database.zapDao(), sessionPreferences)

        CallNotificationHelper.ensureChannels(this)
        CallCoordinator.init(this, repository)

        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
            override fun onActivityStarted(activity: Activity) {
                startedActivityCount++
                if (startedActivityCount == 1) {
                    CallCoordinator.onAppForegroundChanged(true)
                }
            }
            override fun onActivityResumed(activity: Activity) {}
            override fun onActivityPaused(activity: Activity) {}
            override fun onActivityStopped(activity: Activity) {
                startedActivityCount = (startedActivityCount - 1).coerceAtLeast(0)
                if (startedActivityCount == 0) {
                    CallCoordinator.onAppForegroundChanged(false)
                }
            }
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {}
        })
    }
}
