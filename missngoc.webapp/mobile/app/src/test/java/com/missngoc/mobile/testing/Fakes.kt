package com.missngoc.mobile.testing

import okhttp3.ResponseBody.Companion.toResponseBody
import android.net.Uri
import com.missngoc.mobile.core.util.CropRect
import com.missngoc.mobile.data.local.entity.StudentEntity
import com.missngoc.mobile.data.remote.ClassDto
import com.missngoc.mobile.data.remote.ExamDto
import com.missngoc.mobile.data.remote.GradingRunDto
import com.missngoc.mobile.data.remote.OptionDto
import com.missngoc.mobile.data.remote.Paged
import com.missngoc.mobile.data.remote.SubmissionDetailDto
import com.missngoc.mobile.data.remote.SubmissionRowDto
import com.missngoc.mobile.data.repository.ClassFilter
import com.missngoc.mobile.data.repository.ClassSource
import com.missngoc.mobile.data.repository.ExamFilter
import com.missngoc.mobile.data.repository.ExamListSource
import com.missngoc.mobile.data.repository.GradingSource
import com.missngoc.mobile.data.repository.PaperSource
import com.missngoc.mobile.data.repository.PhotoSender
import com.missngoc.mobile.data.repository.PhotoTarget
import com.missngoc.mobile.data.repository.PreparedPhoto
import com.missngoc.mobile.data.repository.SendResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.IOException

class FakeClassSource(private val all: List<ClassDto>) : ClassSource {
    val calls = mutableListOf<Pair<ClassFilter, Int>>()
    var fail = false

    override suspend fun listClasses(filter: ClassFilter, page: Int, pageSize: Int): Paged<ClassDto> {
        calls += filter to page
        if (fail) throw IOException("offline")
        val chosen = all.filter { filter.keyword.isEmpty() || it.name.contains(filter.keyword, ignoreCase = true) }
        return Paged(chosen.drop((page - 1) * pageSize).take(pageSize), chosen.size, page, pageSize)
    }

    override suspend fun teacherOptions() = listOf(OptionDto("t1", "Nguyễn Lan"))
}

class FakeExamSource(private val all: List<ExamDto>) : ExamListSource {
    val calls = mutableListOf<Pair<ExamFilter, Int>>()

    override suspend fun listExams(filter: ExamFilter, page: Int, pageSize: Int): Paged<ExamDto> {
        calls += filter to page
        val chosen = all.filter { it.status == filter.status }
        return Paged(chosen.drop((page - 1) * pageSize).take(pageSize), chosen.size, page, pageSize)
    }

    override suspend fun classOptions() = listOf(OptionDto("c1", "Lớp 6A"))
}

class FakePapers(initial: List<SubmissionRowDto>) : PaperSource {
    val rows = MutableStateFlow<List<SubmissionRowDto>?>(null)
    var server = initial
    val absentCalls = mutableListOf<Pair<String, Boolean>>()
    val cleared = mutableListOf<String>()
    var refreshFails = false

    override fun rows(examId: String): Flow<List<SubmissionRowDto>?> = rows

    override suspend fun refreshRows(examId: String, classId: String?): List<SubmissionRowDto> {
        if (refreshFails) throw IOException("offline")
        rows.value = server
        return server
    }

    override suspend fun savedStudents(classId: String): List<StudentEntity> = emptyList()

    override suspend fun setAbsent(examId: String, studentId: String, absent: Boolean) {
        absentCalls += studentId to absent
    }

    override suspend fun detail(submissionId: String) = SubmissionDetailDto(submissionId, "UPLOADED", 1, emptyList())

    override suspend fun deleteImage(imageId: String) = Unit

    override suspend fun moveImage(imageId: String, toStudentId: String) = Unit

    override suspend fun clearImages(submissionId: String) {
        cleared += submissionId
    }
}

class FakeSender(var result: SendResult) : PhotoSender {
    val sent = mutableListOf<Pair<PhotoTarget, CropRect>>()
    val discarded = mutableListOf<String>()

    override suspend fun prepare(source: Uri): PreparedPhoto = error("not used")

    override suspend fun saveAndSend(photo: PreparedPhoto, crop: CropRect, target: PhotoTarget, onProgress: (Int) -> Unit): SendResult {
        sent += target to crop
        onProgress(50)
        return result
    }

    override fun discardPrepared(photo: PreparedPhoto) {
        discarded += photo.path
    }
}

class FakeGrading : GradingSource {
    val started = mutableListOf<Boolean>()
    val watched = mutableListOf<String>()
    var progressDone = 0

    private fun run(done: Int, total: Int = 3) = GradingRunDto("r1", "e1", false, "2026-10-16", total, done, done >= total, mapOf("GRADED" to done))

    override suspend fun start(examId: String, regrade: Boolean): GradingRunDto {
        started += regrade
        return run(0)
    }

    override suspend fun latest(examId: String): GradingRunDto? = null

    override suspend fun progress(examId: String, runId: String) = run(progressDone)

    override fun watch(examId: String, examTitle: String, runId: String) {
        watched += runId
    }
}

fun classDto(id: String, name: String = "Lớp $id") = ClassDto(id, name, null, "ACTIVE", 20, 2)

/** The server of Duyệt bài: papers by id, each change bumps the version; [conflictOnce] answers 412 once. */
class FakeReview(
    var papers: MutableMap<String, com.missngoc.mobile.data.remote.SubmissionDetailDto>,
    var serverRows: List<SubmissionRowDto> = emptyList(),
) : com.missngoc.mobile.data.repository.ReviewSource {
    val rows = MutableStateFlow<List<SubmissionRowDto>?>(null)
    val answers = mutableListOf<Triple<String, Int, String?>>()
    val confirmed = mutableListOf<String>()
    val sentVersions = mutableListOf<Int>()
    var conflictOnce = false
    var detailCalls = 0

    override fun rows(examId: String): Flow<List<SubmissionRowDto>?> = rows

    override suspend fun refreshRows(examId: String): List<SubmissionRowDto> {
        rows.value = serverRows
        return serverRows
    }

    override suspend fun detail(submissionId: String): com.missngoc.mobile.data.remote.SubmissionDetailDto {
        detailCalls++
        return papers.getValue(submissionId)
    }

    private fun change(id: String, version: Int, update: (com.missngoc.mobile.data.remote.SubmissionDetailDto) -> com.missngoc.mobile.data.remote.SubmissionDetailDto): com.missngoc.mobile.data.remote.SubmissionDetailDto {
        sentVersions += version
        val paper = papers.getValue(id)
        if (conflictOnce) {
            conflictOnce = false
            papers[id] = paper.copy(version = paper.version + 1) // someone else saved first
            throw retrofit2.HttpException(retrofit2.Response.error<Any>(412, "{\"message\":\"Bài này vừa được người khác sửa\"}".toResponseBody()))
        }
        if (version != paper.version) throw retrofit2.HttpException(retrofit2.Response.error<Any>(412, "{}".toResponseBody()))
        return update(paper).copy(version = paper.version + 1).also { papers[id] = it }
    }

    override suspend fun setAnswer(submissionId: String, version: Int, q: Int, choice: String?) = change(submissionId, version) { p ->
        answers += Triple(submissionId, q, choice)
        p.copy(answers = p.answers.map { if (it.q == q) it.copy(finalChoice = choice, reviewed = true, needsReview = false) else it })
    }

    override suspend fun setVersionCode(submissionId: String, version: Int, versionCode: String) =
        change(submissionId, version) { it.copy(versionCode = versionCode) }

    override suspend fun confirm(submissionId: String, version: Int) = change(submissionId, version) { p ->
        confirmed += submissionId
        serverRows = serverRows.map { if (it.submissionId == submissionId) it.copy(status = "GRADED") else it }
        p.copy(status = "GRADED", nameMismatch = false, answers = p.answers.map { if (it.needsReview) it.copy(needsReview = false, reviewed = true) else it })
    }
}

class FakeOpenExams(var list: List<ExamDto>) : com.missngoc.mobile.data.repository.OpenExamsSource {
    override val exams = MutableStateFlow<List<ExamDto>?>(null)
    var fail = false

    override suspend fun refresh(): List<ExamDto> {
        if (fail) throw IOException("offline")
        exams.value = list
        return list
    }
}
