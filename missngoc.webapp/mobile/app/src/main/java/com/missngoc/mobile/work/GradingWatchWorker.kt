package com.missngoc.mobile.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.missngoc.mobile.appContainer
import com.missngoc.mobile.core.util.SubmissionStatus
import com.missngoc.mobile.data.remote.httpCode
import java.util.concurrent.TimeUnit

/**
 * Watches one grading run after "Chấm bài mới" or "Chấm lại tất cả" (README section 6). While the run goes on it
 * schedules itself again in about 30 s; when it ends it posts "Đã chấm xong", unless Bài làm of that exam is on screen.
 */
class GradingWatchWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val examId = inputData.getString(EXAM_ID) ?: return Result.failure()
        val runId = inputData.getString(RUN_ID) ?: return Result.failure()
        val title = inputData.getString(EXAM_TITLE).orEmpty()
        val container = applicationContext.appContainer
        if (container.sessionStore.token() == null) return Result.success() // signed out: nobody to tell

        val run = try {
            container.gradingRepository.progress(examId, runId)
        } catch (e: Exception) {
            return if (stopsWatching(e.httpCode())) Result.success() else Result.retry()
        }
        if (!run.finished) {
            again(examId, title, runId)
            return Result.success()
        }
        container.notifier.gradingFinished(
            examId = examId,
            examTitle = title,
            graded = (run.counts[SubmissionStatus.GRADED] ?: 0) + (run.counts[SubmissionStatus.NEEDS_REVIEW] ?: 0),
            total = run.total,
            needsReview = run.counts[SubmissionStatus.NEEDS_REVIEW] ?: 0,
        )
        return Result.success()
    }

    /** A new request after 30 s, under the same unique name, so there is only ever one watcher per exam. */
    private fun again(examId: String, title: String, runId: String) {
        val request = OneTimeWorkRequestBuilder<GradingWatchWorker>()
            .setInitialDelay(POLL_SECONDS, TimeUnit.SECONDS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setInputData(inputData)
            .build()
        WorkManager.getInstance(applicationContext)
            .enqueueUniqueWork(nameFor(examId), ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }

    companion object {
        const val EXAM_ID = "examId"
        const val EXAM_TITLE = "examTitle"
        const val RUN_ID = "runId"
        const val POLL_SECONDS = 30L

        fun nameFor(examId: String) = "grading-watch-$examId"

        /** 401, 403, 404…: the run or the account is gone, stop. No code (network) or 5xx: try again later. */
        fun stopsWatching(httpCode: Int?): Boolean = httpCode in 400..499
    }
}
