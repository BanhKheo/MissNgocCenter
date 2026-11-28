package com.missngoc.mobile

import android.content.Context
import com.missngoc.mobile.data.local.MissNgocDatabase
import com.missngoc.mobile.data.local.TokenStore
import com.missngoc.mobile.data.remote.ApiClient
import com.missngoc.mobile.data.remote.MissNgocApi
import com.missngoc.mobile.data.remote.SessionEvents
import com.missngoc.mobile.data.repository.AuthRepository
import com.missngoc.mobile.data.repository.ClassRepository
import com.missngoc.mobile.data.repository.SubmissionRepository

/** One instance of each long-lived object, shared by every screen and the upload worker. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val tokenStore = TokenStore(appContext)
    val session = SessionEvents()
    val api: MissNgocApi = ApiClient.create(BuildConfig.API_BASE_URL, tokenStore, session)
    val database: MissNgocDatabase = MissNgocDatabase.getInstance(appContext)

    val authRepository = AuthRepository(api, tokenStore, database)
    val classRepository = ClassRepository(api, database)
    val submissionRepository = SubmissionRepository(appContext, api, database)
}
