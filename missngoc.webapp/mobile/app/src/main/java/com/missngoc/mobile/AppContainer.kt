package com.missngoc.mobile

import android.content.Context
import coil.ImageLoader
import com.missngoc.mobile.core.notifications.Notifier
import com.missngoc.mobile.data.local.MissNgocDatabase
import com.missngoc.mobile.data.local.PreferencesStore
import com.missngoc.mobile.data.local.SessionStore
import com.missngoc.mobile.data.remote.ApiClient
import com.missngoc.mobile.data.remote.MissNgocApi
import com.missngoc.mobile.data.remote.SessionEvents
import com.missngoc.mobile.data.repository.AnswerKeyRepository
import com.missngoc.mobile.data.repository.AuthRepository
import com.missngoc.mobile.data.repository.ClassRepository
import com.missngoc.mobile.data.repository.ClassroomRepository
import com.missngoc.mobile.data.repository.ExamRepository
import com.missngoc.mobile.data.repository.GradebookRepository
import com.missngoc.mobile.data.repository.GradingRepository
import com.missngoc.mobile.data.repository.OpenExamsStore
import com.missngoc.mobile.data.repository.ReviewRepository
import com.missngoc.mobile.data.repository.SubmissionRepository
import com.missngoc.mobile.data.repository.UploadRepository
import com.missngoc.mobile.data.repository.UserMessages
import com.missngoc.mobile.data.repository.AssistantRepository
import com.missngoc.mobile.data.repository.FeedbackRepository
import com.missngoc.mobile.data.repository.IamRepository
import com.missngoc.mobile.data.repository.SessionState
import com.missngoc.mobile.data.remote.DslApi
import com.missngoc.mobile.data.remote.DslClient
import com.missngoc.mobile.data.repository.AdminSettingsRepository
import com.missngoc.mobile.data.repository.ExamDslRepository
import com.missngoc.mobile.core.navigation.AppLinks
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import okhttp3.OkHttpClient

/** One instance of each long-lived object, shared by every screen and the workers (manual dependency injection). */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    /** Work that outlives a screen: session events, start-up recovery. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val sessionStore = SessionStore(appContext)
    val preferences = PreferencesStore(appContext)
    val session = SessionEvents()
    val httpClient: OkHttpClient = ApiClient.httpClient(sessionStore, session)
    val api: MissNgocApi = ApiClient.create(BuildConfig.API_BASE_URL, httpClient)
    /** The ExamDSL compiler, on its own unsigned client (BuildConfig.DSL_URL). */
    val dslApi: DslApi by lazy { DslClient.create() }
    val database: MissNgocDatabase = MissNgocDatabase.getInstance(appContext)

    /**
     * Photos on the server need the token, so Coil uses the signed-in client. They show student names, so they are
     * kept in memory only, never in a disk cache.
     */
    val imageLoader: ImageLoader = ImageLoader.Builder(appContext)
        .okHttpClient(httpClient)
        .diskCache(null)
        .respectCacheHeaders(false)
        .build()

    /**
     * Photos left UPLOADING by a process that was killed mid-upload go back to the queue. Uploaders wait for this
     * before claiming anything, so a photo being sent right now is never reset.
     */
    val uploadRecovery: Deferred<Int> = appScope.async { database.pendingUploadDao().resetUploading() }

    val messages = UserMessages()
    val notifier = Notifier(appContext)
    val links = AppLinks()
    val classRepository = ClassRepository(api, database)
    val examRepository = ExamRepository(api, database)
    val classroomRepository = ClassroomRepository(api, examRepository)
    val gradebookRepository = GradebookRepository(api, classroomRepository, appContext.cacheDir)
    val answerKeyRepository = AnswerKeyRepository(api, classroomRepository, examRepository, appContext.contentResolver, appContext.cacheDir)
    val uploadRepository = UploadRepository(appContext, api, database, sessionStore, uploadRecovery)
    val submissionRepository = SubmissionRepository(api, database, uploadRepository)
    val gradingRepository = GradingRepository(appContext, api)
    val openExams = OpenExamsStore(api)
    val reviewRepository = ReviewRepository(api, submissionRepository, openExams)
    val feedbackRepository = FeedbackRepository(api, appContext.contentResolver)
    val assistantRepository = AssistantRepository(api)
    val examDslRepository by lazy { ExamDslRepository(api, dslApi, examRepository, answerKeyRepository, appContext.cacheDir) }
    val adminSettingsRepository = AdminSettingsRepository(api, assistantRepository, classroomRepository)
    val authRepository = AuthRepository(
        api, sessionStore, database, session, appScope,
        onSignedOut = {
            preferences.clearChoices()
            submissionRepository.clearMemory()
            openExams.clear()
            feedbackRepository.clear()
            assistantRepository.clear()
        },
    )
    val iamRepository = IamRepository(
        api,
        meId = { (authRepository.state.value as? SessionState.SignedIn)?.user?.id },
        reloadProfile = authRepository::refreshProfile,
    )
}
