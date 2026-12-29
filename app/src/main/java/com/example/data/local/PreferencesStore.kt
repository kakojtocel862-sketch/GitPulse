package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.security.EncryptedPayload
import com.example.data.security.TokenCipher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val useDynamicColor: Boolean = false,
    val lastRepoFullName: String? = null,
    val lastBranchName: String? = null,
)

private val Context.authDataStore: DataStore<Preferences> by preferencesDataStore(name = "gitpulse_auth")

class PreferencesStore(private val context: Context) {
    private object Keys {
        val TOKEN_CIPHER = stringPreferencesKey("token_cipher")
        val TOKEN_IV = stringPreferencesKey("token_iv")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val LAST_REPO = stringPreferencesKey("last_repo")
        val LAST_BRANCH = stringPreferencesKey("last_branch")
    }

    val preferencesFlow: Flow<UserPreferences> = context.authDataStore.data.map { prefs ->
        val theme = prefs[Keys.THEME_MODE]?.let { raw ->
            runCatching { ThemeMode.valueOf(raw) }.getOrNull()
        } ?: ThemeMode.DARK
        UserPreferences(
            themeMode = theme,
            useDynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
            lastRepoFullName = prefs[Keys.LAST_REPO],
            lastBranchName = prefs[Keys.LAST_BRANCH],
        )
    }

    suspend fun saveToken(rawToken: String) {
        val encrypted = TokenCipher.encrypt(rawToken.trim())
        context.authDataStore.edit { prefs ->
            prefs[Keys.TOKEN_CIPHER] = encrypted.cipherTextBase64
            prefs[Keys.TOKEN_IV] = encrypted.ivBase64
        }
    }

    suspend fun readToken(): String? {
        val prefs = context.authDataStore.data.first()
        val cipher = prefs[Keys.TOKEN_CIPHER] ?: return null
        val iv = prefs[Keys.TOKEN_IV] ?: return null
        return TokenCipher.decrypt(EncryptedPayload(cipher, iv))
    }

    suspend fun clearToken() {
        context.authDataStore.edit { prefs ->
            prefs.remove(Keys.TOKEN_CIPHER)
            prefs.remove(Keys.TOKEN_IV)
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.authDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.authDataStore.edit { prefs ->
            prefs[Keys.DYNAMIC_COLOR] = enabled
        }
    }

    suspend fun saveLastSelection(repoFullName: String, branchName: String) {
        context.authDataStore.edit { prefs ->
            prefs[Keys.LAST_REPO] = repoFullName
            prefs[Keys.LAST_BRANCH] = branchName
        }
    }
}
