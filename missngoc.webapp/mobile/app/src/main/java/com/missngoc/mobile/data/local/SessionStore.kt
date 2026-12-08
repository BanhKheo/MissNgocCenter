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
 * each request doesn't read disk. The token is encrypted with a Keystore key ([TokenCipher]) before it is written.
 * The profile lets the app open offline with the right bottom bar; the server still checks every call.
 */
class SessionStore(private val context: Context) {
    /** Builds before encryption saved the token in plain text here; read once, then moved to [sealedTokenKey]. */
    private val plainTokenKey = stringPreferencesKey("access_token")
    private val sealedTokenKey = stringPreferencesKey("access_token_sealed")
    private val cipher = TokenCipher()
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
            val plain = prefs[plainTokenKey]
            token = prefs[sealedTokenKey]?.let(cipher::decrypt) ?: plain
            if (plain != null) {
                // Seal a token left by an older build, and drop the plain copy
                val sealed = token?.let { runCatching { cipher.encrypt(it) }.getOrNull() }
                context.sessionStore.edit {
                    it.remove(plainTokenKey)
                    if (sealed != null) it[sealedTokenKey] = sealed
                }
            }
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
        val sealed = cipher.encrypt(token)
        context.sessionStore.edit {
            it[sealedTokenKey] = sealed
            if (profile != null) it[profileKey] = profileAdapter.toJson(profile)
        }
        onDisk = true
    }

    suspend fun clear() {
        mutex.withLock { clearLocked() }
    }

    /**
     * Clears the session only if [sentToken] is still the current one. A 401 from a request sent with an old token
     * (several requests failing together, or one finishing after a new login) must not sign out the new session.
     * Returns true when this call cleared it.
     */
    suspend fun clearIfCurrent(sentToken: String): Boolean = mutex.withLock {
        if (token != sentToken) return@withLock false
        clearLocked()
        true
    }

    private suspend fun clearLocked() {
        context.sessionStore.edit { it.clear() }
        token = null
        profile = null
        onDisk = false
        loaded = true
    }
}
