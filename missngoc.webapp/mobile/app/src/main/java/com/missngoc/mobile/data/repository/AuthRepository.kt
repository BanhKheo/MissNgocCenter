package com.missngoc.mobile.data.repository

import androidx.room.withTransaction
import com.missngoc.mobile.data.local.MissNgocDatabase
import com.missngoc.mobile.data.local.TokenStore
import com.missngoc.mobile.data.remote.AuthUser
import com.missngoc.mobile.data.remote.ChangePasswordRequest
import com.missngoc.mobile.data.remote.LoginRequest
import com.missngoc.mobile.data.remote.MissNgocApi
import com.missngoc.mobile.data.remote.requireData
import retrofit2.HttpException

class AuthRepository(
    private val api: MissNgocApi,
    private val tokenStore: TokenStore,
    private val db: MissNgocDatabase,
) {
    suspend fun hasSession(): Boolean = tokenStore.token() != null

    suspend fun login(username: String, password: String): AuthUser {
        val result = api.login(LoginRequest(username.trim(), password)).requireData()
        tokenStore.save(result.accessToken, persist = !result.user.mustChangePassword)
        return result.user
    }

    suspend fun changePassword(currentPassword: String, newPassword: String) {
        val response = api.changePassword(ChangePasswordRequest(currentPassword, newPassword))
        if (!response.isSuccessful) throw HttpException(response)
        tokenStore.persist()
    }

    /** Forget the token and the cached lists. Photos not uploaded yet stay and upload after the next login. */
    suspend fun logout() {
        tokenStore.clear()
        db.withTransaction {
            db.classDao().clear()
            db.examDao().clear()
            db.studentDao().clear()
        }
    }
}
