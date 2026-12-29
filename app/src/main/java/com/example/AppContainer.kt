package com.example

import android.content.Context
import com.example.data.local.GitPulseDatabase
import com.example.data.local.PreferencesStore
import com.example.data.remote.GitHubApiFactory
import com.example.data.remote.GitHubTokenHolder
import com.example.data.repository.GitHubRepository

class AppContainer(context: Context) {
    private val tokenHolder = GitHubTokenHolder()
    private val api = GitHubApiFactory.create(tokenHolder)
    private val preferencesStore = PreferencesStore(context.applicationContext)
    private val database = GitPulseDatabase.getInstance(context.applicationContext)

    val gitHubRepository = GitHubRepository(
        api = api,
        tokenHolder = tokenHolder,
        preferencesStore = preferencesStore,
        stagedChangeDao = database.stagedChangeDao(),
    )
}
