package com.missngoc.mobile.data.repository

import com.missngoc.mobile.data.remote.ExamDto
import com.missngoc.mobile.data.remote.MissNgocApi
import com.missngoc.mobile.data.remote.SubmissionDetailDto
import com.missngoc.mobile.data.remote.SubmissionRowDto
import com.missngoc.mobile.data.remote.VersionCodeRequest
import com.missngoc.mobile.data.remote.answerBody
import com.missngoc.mobile.data.remote.requireData
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * What Bài cần duyệt and Duyệt bài need; an interface so their ViewModels can be tested without a server. Every
 * change sends the paper's `version` as If-Match; the server answers 412 when someone else changed it first.
 */
interface ReviewSource {
    fun rows(examId: String): Flow<List<SubmissionRowDto>?>
    suspend fun refreshRows(examId: String): List<SubmissionRowDto>
    suspend fun detail(submissionId: String): SubmissionDetailDto
    suspend fun setAnswer(submissionId: String, version: Int, q: Int, choice: String?): SubmissionDetailDto
    suspend fun setVersionCode(submissionId: String, version: Int, versionCode: String): SubmissionDetailDto
    suspend fun confirm(submissionId: String, version: Int): SubmissionDetailDto
}

/** Review data comes only from the server; the paper rows are shared with Bài làm through [SubmissionRepository]. */
class ReviewRepository(
    private val api: MissNgocApi,
    private val papers: SubmissionRepository,
    private val openExams: OpenExamsStore,
) : ReviewSource {
    override fun rows(examId: String) = papers.rows(examId)

    override suspend fun refreshRows(examId: String) = papers.refreshRows(examId)

    override suspend fun detail(submissionId: String) = api.submission(submissionId).requireData()

    override suspend fun setAnswer(submissionId: String, version: Int, q: Int, choice: String?) =
        api.setAnswer(submissionId, q, version.toString(), answerBody(choice)).requireData()

    override suspend fun setVersionCode(submissionId: String, version: Int, versionCode: String) =
        api.setVersionCode(submissionId, version.toString(), VersionCodeRequest(versionCode)).requireData()

    override suspend fun confirm(submissionId: String, version: Int): SubmissionDetailDto {
        val done = api.confirm(submissionId, version.toString()).requireData()
        runCatching { openExams.refresh() } // the badge and Cần duyệt count one paper less
        return done
    }
}

/** Open exams (the web's bell and Tổng quan ask `GET exams?status=OPEN` with 100 a page). */
interface OpenExamsSource {
    val exams: StateFlow<List<ExamDto>?>
    suspend fun refresh(): List<ExamDto>
}

class OpenExamsStore(private val api: MissNgocApi) : OpenExamsSource {
    private val _exams = MutableStateFlow<List<ExamDto>?>(null)
    private val _total = MutableStateFlow<Int?>(null)

    /** The last list downloaded; null before the first download. Kept when a refresh fails. */
    override val exams: StateFlow<List<ExamDto>?> = _exams.asStateFlow()

    /** "Bài kiểm tra đang mở": the server's total, which may be above the 100 listed. */
    val total: StateFlow<Int?> = _total.asStateFlow()

    override suspend fun refresh(): List<ExamDto> {
        val page = api.exams(classId = null, pageSize = 100, page = 1, status = "OPEN").requireData()
        _exams.value = page.items
        _total.value = page.total
        return page.items
    }

    fun clear() {
        _exams.value = null
        _total.value = null
    }
}
