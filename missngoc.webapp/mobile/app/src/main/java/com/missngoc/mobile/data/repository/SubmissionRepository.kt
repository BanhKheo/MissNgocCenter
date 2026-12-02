package com.missngoc.mobile.data.repository

import android.content.Context
import android.net.Uri
import androidx.lifecycle.LiveData
import androidx.room.withTransaction
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.missngoc.mobile.data.local.MissNgocDatabase
import com.missngoc.mobile.data.local.SessionStore
import com.missngoc.mobile.data.local.entity.PendingUpload
import com.missngoc.mobile.data.local.entity.StudentEntity
import com.missngoc.mobile.data.local.entity.UploadStatus
import com.missngoc.mobile.data.remote.GradingRunDto
import com.missngoc.mobile.data.remote.GradingRunRequest
import com.missngoc.mobile.data.remote.MissNgocApi
import com.missngoc.mobile.data.remote.SubmissionRowDto
import com.missngoc.mobile.data.remote.requireData
import com.missngoc.mobile.util.ImageUtils
import com.missngoc.mobile.work.UploadWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

class SubmissionRepository(
    private val context: Context,
    private val api: MissNgocApi,
    private val db: MissNgocDatabase,
    private val sessionStore: SessionStore,
) {
    private val uploadDao = db.pendingUploadDao()
    private val capturesDir = File(context.filesDir, "captures")

    fun students(classId: String): LiveData<List<StudentEntity>> = db.studentDao().getByClass(classId)

    fun pendingForExam(examId: String): LiveData<List<PendingUpload>> = uploadDao.getByExam(examId)

    fun pendingForStudent(examId: String, studentId: String): LiveData<List<PendingUpload>> =
        uploadDao.getForStudent(examId, studentId)

    /** Downloads each student's submission state and keeps the class's student list in Room for offline use. */
    suspend fun submissions(examId: String, classId: String): List<SubmissionRowDto> {
        val rows = submissionRows(examId)
        val students = rows.filter { it.inClass }.mapIndexed { index, row ->
            StudentEntity(row.studentId, classId, row.studentCode, row.fullName, position = index)
        }
        db.withTransaction {
            db.studentDao().clearClass(classId)
            db.studentDao().insert(*students.toTypedArray())
        }
        return rows
    }

    suspend fun submissionRows(examId: String): List<SubmissionRowDto> = api.submissions(examId).requireData()

    /** Every photo of [userId] still on the phone, waiting or refused. */
    fun countForUser(userId: String): Flow<Int> = uploadDao.countForUser(userId)

    /** Photos saved by a build before database version 2 have no owner; [userId] is the first account signed in since. */
    suspend fun adoptOrphanPhotos(userId: String): Int = uploadDao.adoptOrphans(userId)

    /** Shrinks the photo, keeps it in app-specific storage and queues it for upload, for the signed-in account. */
    suspend fun addPhoto(
        source: Uri,
        examId: String,
        studentId: String,
        studentName: String? = null,
        examTitle: String? = null,
    ) {
        val userId = checkNotNull(sessionStore.profile()?.id) { "Not signed in" }
        val bytes = withContext(Dispatchers.Default) { ImageUtils.resizeAndCompress(context, source) } // CPU work
        val file = withContext(Dispatchers.IO) { // disk work
            File(capturesDir, "${UUID.randomUUID()}.jpg").apply {
                parentFile?.mkdirs()
                writeBytes(bytes)
            }
        }
        uploadDao.insert(
            PendingUpload(
                examId = examId, studentId = studentId, filePath = file.path,
                userId = userId, studentName = studentName, examTitle = examTitle,
            )
        )
        enqueueUploads()
    }

    suspend fun retry(upload: PendingUpload) {
        uploadDao.update(upload.copy(status = UploadStatus.PENDING, error = null))
        enqueueUploads()
    }

    suspend fun discard(upload: PendingUpload) {
        withContext(Dispatchers.IO) { File(upload.filePath).delete() }
        uploadDao.delete(upload)
    }

    fun enqueueUploads() {
        val request = OneTimeWorkRequestBuilder<UploadWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS)
            .build()
        // APPEND_OR_REPLACE: a photo saved while the worker is running still gets its own run afterwards
        WorkManager.getInstance(context)
            .enqueueUniqueWork(UploadWorker.NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }

    suspend fun startGrading(examId: String, regrade: Boolean): GradingRunDto =
        api.startGrading(examId, GradingRunRequest(regrade)).requireData()

    suspend fun latestRun(examId: String): GradingRunDto? = api.latestRun(examId).data
}
