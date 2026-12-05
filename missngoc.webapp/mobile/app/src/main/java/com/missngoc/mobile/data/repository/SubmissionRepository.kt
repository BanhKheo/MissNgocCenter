package com.missngoc.mobile.data.repository

import android.net.Uri
import androidx.lifecycle.LiveData
import androidx.room.withTransaction
import com.missngoc.mobile.data.local.MissNgocDatabase
import com.missngoc.mobile.data.local.entity.PendingUpload
import com.missngoc.mobile.data.local.entity.StudentEntity
import com.missngoc.mobile.data.remote.AbsentRequest
import com.missngoc.mobile.data.remote.GradingRunDto
import com.missngoc.mobile.data.remote.GradingRunRequest
import com.missngoc.mobile.data.remote.MissNgocApi
import com.missngoc.mobile.data.remote.MoveImageRequest
import com.missngoc.mobile.data.remote.SubmissionDetailDto
import com.missngoc.mobile.data.remote.SubmissionRowDto
import com.missngoc.mobile.data.remote.requireData
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import retrofit2.HttpException
import retrofit2.Response

/** What Chụp một học sinh needs from the papers; an interface so its ViewModel can be tested without a server. */
interface PaperSource {
    fun rows(examId: String): Flow<List<SubmissionRowDto>?>
    suspend fun refreshRows(examId: String, classId: String? = null): List<SubmissionRowDto>
    suspend fun savedStudents(classId: String): List<StudentEntity>
    suspend fun setAbsent(examId: String, studentId: String, absent: Boolean)
    suspend fun detail(submissionId: String): SubmissionDetailDto
    suspend fun deleteImage(imageId: String)
    suspend fun moveImage(imageId: String, toStudentId: String)
    suspend fun clearImages(submissionId: String)
}

/**
 * Papers of an exam: one row per student with the paper's status (online data, kept in memory while the app runs,
 * so Chụp bài and Chụp một học sinh share it). The class's names are also kept in Room, so capturing works offline.
 */
class SubmissionRepository(
    private val api: MissNgocApi,
    private val db: MissNgocDatabase,
    private val uploads: UploadRepository,
) : PaperSource {
    private val rowsByExam = MutableStateFlow<Map<String, List<SubmissionRowDto>>>(emptyMap())

    /** The last rows downloaded for [examId]; null before the first download. */
    override fun rows(examId: String): Flow<List<SubmissionRowDto>?> = rowsByExam.map { it[examId] }

    /** Downloads the rows; with [classId], also saves the class's students for offline capture. */
    override suspend fun refreshRows(examId: String, classId: String?): List<SubmissionRowDto> {
        val rows = api.submissions(examId).requireData()
        rowsByExam.update { it + (examId to rows) }
        if (classId != null) saveStudents(classId, rows)
        return rows
    }

    /** Names saved for offline capture, in the server's order. */
    override suspend fun savedStudents(classId: String): List<StudentEntity> = db.studentDao().listByClass(classId)

    private suspend fun saveStudents(classId: String, rows: List<SubmissionRowDto>) {
        val students = rows.filter { it.inClass }.mapIndexed { index, row ->
            StudentEntity(row.studentId, classId, row.studentCode, row.fullName, position = index)
        }
        db.withTransaction {
            db.studentDao().clearClass(classId)
            db.studentDao().insert(*students.toTypedArray())
        }
    }

    /** Vắng / Bỏ đánh vắng. The server refuses while the student has photos. */
    override suspend fun setAbsent(examId: String, studentId: String, absent: Boolean) {
        api.setAbsent(examId, studentId, AbsentRequest(absent)).orThrow()
    }

    override suspend fun detail(submissionId: String): SubmissionDetailDto = api.submission(submissionId).requireData()

    override suspend fun deleteImage(imageId: String) {
        api.deleteImage(imageId).orThrow()
    }

    /** "Gắn nhầm học sinh? Chuyển ảnh sang em khác". */
    override suspend fun moveImage(imageId: String, toStudentId: String) {
        api.moveImage(imageId, MoveImageRequest(toStudentId)).orThrow()
    }

    /** "Xoá ảnh bài làm": every photo of the paper, one by one, as the web does. The paper's result goes too. */
    override suspend fun clearImages(submissionId: String) {
        detail(submissionId).images.forEach { deleteImage(it.id) }
    }

    /** On sign-out: the rows belong to the account. */
    fun clearMemory() {
        rowsByExam.value = emptyMap()
    }

    private fun <T> Response<T>.orThrow() {
        if (!isSuccessful) throw HttpException(this)
    }

    // ───── Used by the old XML screens, which are no longer opened ─────

    fun students(classId: String): LiveData<List<StudentEntity>> = db.studentDao().getByClass(classId)

    fun pendingForExam(examId: String): LiveData<List<PendingUpload>> = db.pendingUploadDao().getByExam(examId)

    fun pendingForStudent(examId: String, studentId: String): LiveData<List<PendingUpload>> =
        db.pendingUploadDao().getForStudent(examId, studentId)

    suspend fun submissions(examId: String, classId: String): List<SubmissionRowDto> = refreshRows(examId, classId)

    suspend fun submissionRows(examId: String): List<SubmissionRowDto> = refreshRows(examId)

    suspend fun addPhoto(source: Uri, examId: String, studentId: String, studentName: String? = null, examTitle: String? = null) {
        val photo = uploads.prepare(source)
        uploads.saveAndSend(photo, com.missngoc.mobile.core.util.CropRect.FULL, PhotoTarget(examId, examTitle, studentId, studentName.orEmpty())) { }
    }

    suspend fun retry(upload: PendingUpload) = uploads.retry(upload)

    suspend fun discard(upload: PendingUpload) = uploads.discard(upload)

    fun enqueueUploads() = uploads.enqueueUploads()

    suspend fun startGrading(examId: String, regrade: Boolean): GradingRunDto =
        api.startGrading(examId, GradingRunRequest(regrade)).requireData()

    suspend fun latestRun(examId: String): GradingRunDto? = api.latestRun(examId).data
}
