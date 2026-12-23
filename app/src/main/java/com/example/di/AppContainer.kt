package com.example.di

import android.content.Context
import com.example.ai.MultiProviderAiClient
import com.example.data.db.FlipaclipDatabase
import com.example.data.prefs.AppPreferencesStore
import com.example.data.repository.AiRepository
import com.example.data.repository.ProjectRepository
import com.example.data.security.ApiKeyVault
import com.example.data.storage.ProjectFileStore

class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val database: FlipaclipDatabase = FlipaclipDatabase.getInstance(appContext)
    val fileStore: ProjectFileStore = ProjectFileStore(appContext)
    val preferencesStore: AppPreferencesStore = AppPreferencesStore(appContext)
    val apiKeyVault: ApiKeyVault = ApiKeyVault(appContext)
    val aiClient: MultiProviderAiClient = MultiProviderAiClient()

    val projectRepository: ProjectRepository = ProjectRepository(
        context = appContext,
        db = database,
        fileStore = fileStore
    )
    val aiRepository: AiRepository = AiRepository(
        db = database,
        keyVault = apiKeyVault,
        client = aiClient
    )
}
