package com.missngoc.mobile.data.remote

import com.missngoc.mobile.data.local.SessionStore
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Adds "Authorization: Bearer <token>" to every request. A 401 on an authenticated request means the
 * account was locked or the 30-day token expired: forget the token and send the user back to Login.
 */
class AuthInterceptor(
    private val sessionStore: SessionStore,
    private val session: SessionEvents,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val token = sessionStore.tokenBlocking()
        val request = if (token != null) {
            chain.request().newBuilder().header("Authorization", "Bearer $token").build()
        } else {
            chain.request()
        }
        val response = chain.proceed(request)
        if (response.code == 401 && token != null) {
            runBlocking { sessionStore.clear() }
            session.onExpired()
        }
        return response
    }
}
