package com.missngoc.mobile.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.missngoc.mobile.data.remote.ApiClient
import com.missngoc.mobile.data.remote.AuthUser
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private val Context.sessionStore by preferencesDataStore(name = "session")

/**
 * Login token and the last profile (name, role, permissions) in DataStore Preferences, with an in-memory copy so
 * each request doesn't read disk. The profile lets the app open offline with the right bottom bar; the server still
 * checks every call.
 */
class SessionStore(private val context: Context) {
    private val tokenKey = stringPreferencesKey("access_token")
    private val profileKey = stringPreferencesKey("profile")
    private val profileAdapter = ApiClient.moshi.adapter(AuthUser::class.java)
    private val mutex = Mutex()

    @Volatile private var token: String? = null
    @Volatile private var profile: AuthUser? = null
    @Volatile private var onDisk = false
    @Volatile private var loaded = false

    private suspend fun load() {
        if (loaded) return
        mutex.withLock {
            if (loaded) return
            val prefs = context.sessionStore.data.first()
            token = prefs[tokenKey]
            profile = prefs[profileKey]?.let { runCatching { profileAdapter.fromJson(it) }.getOrNull() }
            onDisk = token != null
            loaded = true
        }
    }

    suspend fun token(): String? {
        load()
        return token
    }

    suspend fun profile(): AuthUser? {
        load()
        return profile
    }

    /** For OkHttp interceptors, which run on a background thread and can't suspend. */
    fun tokenBlocking(): String? = if (loaded) token else runBlocking { token() }

    /**
     * [persist] = false keeps the session in memory only: an account that must change its password
     * shouldn't skip that screen by restarting the app.
     */
    suspend fun save(token: String, user: AuthUser, persist: Boolean = true) {
        load()
        this.token = token
        this.profile = user
        onDisk = false
        if (persist) persist()
    }

    /** A newer profile from `auth/me`. Written to disk only if the token is. */
    suspend fun saveProfile(user: AuthUser) {
        load()
        profile = user
        if (onDisk) context.sessionStore.edit { it[profileKey] = profileAdapter.toJson(user) }
    }

    suspend fun persist() {
        val token = token ?: return
        val profile = profile
        context.sessionStore.edit {
            it[tokenKey] = token
            if (profile != null) it[profileKey] = profileAdapter.toJson(profile)
        }
        onDisk = true
    }

    suspend fun clear() {
        context.sessionStore.edit { it.clear() }
        token = null
        profile = null
        onDisk = false
        loaded = true
    }
}
