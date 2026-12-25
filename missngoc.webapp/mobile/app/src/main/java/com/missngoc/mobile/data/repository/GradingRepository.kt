package com.missngoc.mobile.data.repository

import android.content.Context
import androidx.lifecycle.LiveData
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.missngoc.mobile.data.remote.GradingRunDto
import com.missngoc.mobile.data.remote.GradingRunRequest
import com.missngoc.mobile.data.remote.MissNgocApi
import com.missngoc.mobile.data.remote.requireData
import com.missngoc.mobile.work.GradingWatchWorker

/** What Bài làm needs for grading; an interface so its ViewModel can be tested without a server. */
interface GradingSource {
    suspend fun start(examId: String, regrade: Boolean): GradingRunDto
    suspend fun latest(examId: String): GradingRunDto?
    suspend fun progress(examId: String, runId: String): GradingRunDto

    /** Watches the run in the background and posts "Đã chấm xong" when it ends. */
    fun watch(examId: String, examTitle: String, runId: String)
}

/** Grading runs (web: GeneratePanel.tsx): start, progress every 2 s while Bài làm is open, a watcher when it is not. */
class GradingRepository(
    private val context: Context,
    private val api: MissNgocApi,
) : GradingSource {
    override suspend fun start(examId: String, regrade: Boolean): GradingRunDto =
        api.startGrading(examId, GradingRunRequest(regrade)).requireData()

    override suspend fun latest(examId: String): GradingRunDto? = api.latestRun(examId).data

    override suspend fun progress(examId: String, runId: String): GradingRunDto = api.gradingRun(examId, runId).requireData()

    override fun watch(examId: String, examTitle: String, runId: String) {
        val request = OneTimeWorkRequestBuilder<GradingWatchWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setInputData(
                workDataOf(
                    GradingWatchWorker.EXAM_ID to examId,
                    GradingWatchWorker.EXAM_TITLE to examTitle,
                    GradingWatchWorker.RUN_ID to runId,
                )
            )
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(GradingWatchWorker.nameFor(examId), ExistingWorkPolicy.REPLACE, request)
    }

    /** Whether a watcher is waiting for this exam's run to end, as LiveData from WorkManager. */
    fun watchStatus(examId: String): LiveData<List<WorkInfo>> =
        WorkManager.getInstance(context).getWorkInfosForUniqueWorkLiveData(GradingWatchWorker.nameFor(examId))
}
