package com.missngoc.mobile.data.remote

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assume.assumeFalse
import org.junit.Assume.assumeTrue
import org.junit.BeforeClass
import org.junit.Test
import retrofit2.HttpException
import java.util.concurrent.TimeUnit

/**
 * Reads the real API with the app's own DTOs, so a field renamed or made nullable on the server fails here instead
 * of as a Moshi "Required value … missing" on a phone. Read-only: it never changes data.
 *
 * Skipped unless these are set (CI without a server skips it):
 *   MISSNGOC_CONTRACT_URL       e.g. http://localhost:3000/api/v1/
 *   MISSNGOC_CONTRACT_USER      an Admin account, so every screen's list is allowed
 *   MISSNGOC_CONTRACT_PASSWORD
 *
 * Run: ./gradlew :app:testDebugUnitTest --tests "*ApiContractTest*"
 */
class ApiContractTest {

    companion object {
        private lateinit var api: MissNgocApi

        @JvmStatic
        @BeforeClass
        fun signIn() {
            val url = System.getenv("MISSNGOC_CONTRACT_URL")
            val user = System.getenv("MISSNGOC_CONTRACT_USER")
            val password = System.getenv("MISSNGOC_CONTRACT_PASSWORD")
            assumeTrue("MISSNGOC_CONTRACT_* not set: no server to check", !url.isNullOrBlank() && !user.isNullOrBlank() && !password.isNullOrBlank())

            val anonymous = ApiClient.create(url!!, OkHttpClient())
            val login = runBlocking { anonymous.login(LoginRequest(user!!, password!!)) }.requireData()
            assumeFalse("The account must change its password first", login.user.mustChangePassword)

            val signed = OkHttpClient.Builder()
                .addInterceptor { chain ->
                    chain.proceed(chain.request().newBuilder().header("Authorization", "Bearer ${login.accessToken}").build())
                }
                .readTimeout(60, TimeUnit.SECONDS)
                .build()
            api = ApiClient.create(url, signed)
        }
    }

    /** A 403 means the account lacks that permission: not a contract problem. */
    private fun <T> read(call: suspend () -> T): T? = runBlocking {
        try {
            call()
        } catch (e: HttpException) {
            if (e.code() == 403) null else throw e
        }
    }

    @Test
    fun profile() {
        read { api.me() }!!.requireData()
    }

    @Test
    fun classesAndTheirDetails() {
        val classes = read { api.classes(status = "ALL") }?.requireData() ?: return
        read { api.classOptions() }
        read { api.userOptions() }
        classes.items.take(3).forEach { c ->
            read { api.classDetail(c.id) }
            read { api.students(c.id) }
            read { api.sessions(c.id) }?.requireData()?.firstOrNull()?.let { s -> read { api.session(s.id) } }
            read { api.gradebook(c.id, null, null) }
        }
    }

    @Test
    fun examsAndSubmissions() {
        val exams = read { api.exams(classId = null, status = "ALL") }?.requireData() ?: return
        exams.items.take(3).forEach { e ->
            read { api.exam(e.id) }
            read { api.answerKeys(e.id) }
            read { api.stats(e.id) }
            read { api.report(e.id) }
            read { api.latestRun(e.id) }
            read { api.submissions(e.id) }?.requireData()?.firstNotNullOfOrNull { it.submissionId }?.let { id -> read { api.submission(id) } }
        }
    }

    @Test
    fun settingsAndAdmin() {
        read { api.categories() }
        read { api.gradebookTemplate() }
        read { api.reportTemplate() }
        read { api.aiSettings() }
        read { api.aiUsage(null) }
        read { api.assistantStatus() }
        read { api.users(page = 1) }
        read { api.roles() }?.requireData()?.firstOrNull()?.let { r -> read { api.role(r.id) } }
        read { api.roleOptions() }
        read { api.permissions() }
        read { api.importSpec("students", classId = null, examId = null) }
    }

    @Test
    fun feedback() {
        read { api.feedbackUnread() }
        val list = read { api.feedback(scope = "all", page = 1) }?.requireData() ?: read { api.feedback(scope = "mine", page = 1) }?.requireData()
        list?.items?.firstOrNull()?.let { f -> read { api.feedbackItem(f.id) } }
    }
}
