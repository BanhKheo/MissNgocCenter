package com.missngoc.mobile

import android.content.Context
import com.missngoc.mobile.data.local.MissNgocDatabase
import com.missngoc.mobile.data.local.SessionStore
import com.missngoc.mobile.data.remote.ApiClient
import com.missngoc.mobile.data.remote.MissNgocApi
import com.missngoc.mobile.data.remote.SessionEvents
import com.missngoc.mobile.data.repository.AuthRepository
import com.missngoc.mobile.data.repository.ClassRepository
import com.missngoc.mobile.data.repository.SubmissionRepository
import com.missngoc.mobile.data.repository.UserMessages
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async

/** One instance of each long-lived object, shared by every screen and the upload worker (manual dependency injection). */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    /** Work that outlives a screen: session events, start-up recovery. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val sessionStore = SessionStore(appContext)
    val session = SessionEvents()
    val api: MissNgocApi = ApiClient.create(BuildConfig.API_BASE_URL, sessionStore, session)
    val database: MissNgocDatabase = MissNgocDatabase.getInstance(appContext)

    /**
     * Photos left UPLOADING by a process that was killed mid-upload go back to the queue. Uploaders wait for this
     * before claiming anything, so a photo being sent right now is never reset.
     */
    val uploadRecovery: Deferred<Int> = appScope.async { database.pendingUploadDao().resetUploading() }

    val messages = UserMessages()
    val authRepository = AuthRepository(api, sessionStore, database, session, appScope)
    val classRepository = ClassRepository(api, database)
    val submissionRepository = SubmissionRepository(appContext, api, database, sessionStore)
}
