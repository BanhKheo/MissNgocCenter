package com.missngoc.mobile.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

private val Context.sessionStore by preferencesDataStore(name = "session")

/** Login token in DataStore Preferences, with an in-memory copy so each request doesn't read disk. */
class TokenStore(private val context: Context) {
    private val tokenKey = stringPreferencesKey("access_token")

    @Volatile private var cached: String? = null
    @Volatile private var loaded = false

    suspend fun token(): String? {
        if (!loaded) {
            cached = context.sessionStore.data.first()[tokenKey]
            loaded = true
        }
        return cached
    }

    /** For OkHttp interceptors, which run on a background thread and can't suspend. */
    fun tokenBlocking(): String? = if (loaded) cached else runBlocking { token() }

    /**
     * [persist] = false keeps the token in memory only: an account that must change its password
     * shouldn't skip that screen by restarting the app.
     */
    suspend fun save(token: String, persist: Boolean = true) {
        cached = token
        loaded = true
        if (persist) persist()
    }

    suspend fun persist() {
        val token = cached ?: return
        context.sessionStore.edit { it[tokenKey] = token }
    }

    suspend fun clear() {
        context.sessionStore.edit { it.clear() }
        cached = null
        loaded = true
    }
}
