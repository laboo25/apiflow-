package com.example

import android.app.Application
import com.example.core.data.local.ApiDatabase
import com.example.core.data.local.ThemePreferences
import com.example.core.data.repository.ApiWorkspaceRepository
import com.example.core.network.HttpExecutor

class AppContainer(application: Application) {
    private val database: ApiDatabase by lazy { ApiDatabase.getInstance(application) }
    private val themePreferences: ThemePreferences by lazy { ThemePreferences(application) }
    private val httpExecutor: HttpExecutor by lazy { HttpExecutor() }

    val repository: ApiWorkspaceRepository by lazy {
        ApiWorkspaceRepository(
            dao = database.apiDao(),
            prefs = themePreferences,
            httpExecutor = httpExecutor,
        )
    }
}

class ApiClientApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
