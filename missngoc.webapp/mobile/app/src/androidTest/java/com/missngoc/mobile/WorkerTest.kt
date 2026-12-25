package com.missngoc.mobile

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.workDataOf
import com.missngoc.mobile.work.GradingWatchWorker
import com.missngoc.mobile.work.UploadWorker
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The workers' paths that need no server: signed out, or a request without its inputs. The error rules are in
 * WorkerRulesTest (JVM).
 */
@RunWith(AndroidJUnit4::class)
class WorkerTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun signOut() = runBlocking { context.appContainer.sessionStore.clear() }

    @Test
    fun uploadDoesNothingWhileSignedOut() = runBlocking {
        val worker = TestListenableWorkerBuilder<UploadWorker>(context).build()
        assertEquals(ListenableWorker.Result.success(), worker.doWork())
    }

    @Test
    fun gradingWatchFailsWithoutExam() = runBlocking {
        val worker = TestListenableWorkerBuilder<GradingWatchWorker>(context).build()
        assertEquals(ListenableWorker.Result.failure(), worker.doWork())
    }

    @Test
    fun gradingWatchStopsWhileSignedOut() = runBlocking {
        val worker = TestListenableWorkerBuilder<GradingWatchWorker>(context)
            .setInputData(workDataOf(GradingWatchWorker.EXAM_ID to "e1", GradingWatchWorker.RUN_ID to "r1"))
            .build()
        assertEquals(ListenableWorker.Result.success(), worker.doWork())
    }
}
