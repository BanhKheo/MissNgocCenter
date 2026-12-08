package com.missngoc.mobile.data.repository

import com.missngoc.mobile.data.remote.CategoryDto
import com.missngoc.mobile.data.remote.ClassDto
import com.missngoc.mobile.data.remote.ExamDto
import com.missngoc.mobile.data.remote.GenerateResult
import com.missngoc.mobile.data.remote.GradebookTemplateDto
import com.missngoc.mobile.data.remote.MissNgocApi
import com.missngoc.mobile.data.remote.OptionDto
import com.missngoc.mobile.data.remote.SessionDetailDto
import com.missngoc.mobile.data.remote.SessionDto
import com.missngoc.mobile.data.remote.StudentDto
import com.missngoc.mobile.data.remote.jsonBody
import com.missngoc.mobile.data.remote.requireData
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import retrofit2.HttpException
import retrofit2.Response

/** "Thêm lớp học" / "Sửa lớp", as the web's ClassFormModal body. Hours are "HH:mm"; both or neither. */
data class ClassInput(
    val code: String,
    val name: String,
    val teacherId: String?,
    val days: List<Int>,
    val start: String?,
    val end: String?,
)

/** The student form, as the web's StudentFormModal body. Dates are "yyyy-MM-dd". */
data class StudentInput(val code: String, val fullName: String, val dob: String?, val parentPhone: String?)

/** One student's codes in "Lưu": null clears a code. */
data class AttendanceItem(val studentId: String, val status: String?, val homework: String?)

/** "Tạo bài kiểm tra" / "Sửa bài kiểm tra", as the web's ExamFormModal body. */
data class ExamInput(
    val title: String,
    val examDate: String,
    val maxScore: Double,
    val sessionId: String?,
    val categoryId: String?,
    /** Only when editing an AI exam. */
    val questionCount: Int? = null,
    val options: String? = null,
)

/**
 * What the class screens, Buổi học and the forms need from the server; an interface so their ViewModels can be
 * tested without one. Every write bumps [changes], so screens showing the same data reload (the web invalidates
 * its queries the same way).
 */
interface ClassroomSource {
    val changes: StateFlow<Int>

    suspend fun classDetail(id: String): ClassDto
    suspend fun teacherOptions(): List<OptionDto>
    suspend fun classOptions(): List<OptionDto>
    suspend fun createClass(input: ClassInput): ClassDto
    suspend fun updateClass(id: String, input: ClassInput): ClassDto
    suspend fun setClassArchived(id: String, archived: Boolean)
    suspend fun saveSchedule(id: String, days: List<Int>, start: String?, end: String?)

    suspend fun students(classId: String): List<StudentDto>
    suspend fun addStudent(classId: String, input: StudentInput)
    suspend fun updateStudent(id: String, input: StudentInput)
    suspend fun transferStudent(classId: String, studentId: String, toClassId: String)
    suspend fun removeStudent(classId: String, studentId: String)

    suspend fun sessions(classId: String): List<SessionDto>
    /** [mode]: "create" adds missing sessions; "sync" also removes future ones outside the schedule. */
    suspend fun generateSessions(classId: String, mode: String): GenerateResult
    /** "Thêm buổi học"; [note] is Ghi chú (Sổ điểm), left out when empty. */
    suspend fun addSession(classId: String, date: String, note: String? = null)
    suspend fun deleteSession(id: String)
    suspend fun session(id: String): SessionDetailDto
    suspend fun template(): GradebookTemplateDto
    suspend fun saveAttendance(sessionId: String, items: List<AttendanceItem>)

    suspend fun examsOfClass(classId: String): List<ExamDto>
    suspend fun exam(id: String): ExamDto
    suspend fun categories(): List<CategoryDto>
    suspend fun createExam(classId: String, gradingMode: String, input: ExamInput): ExamDto
    suspend fun updateExam(id: String, input: ExamInput): ExamDto
    suspend fun setExamArchived(id: String, archived: Boolean)
}

/** Online data, read and written through the API like the web; exams saved for Chụp bài get the new values. */
class ClassroomRepository(
    private val api: MissNgocApi,
    private val exams: ExamRepository,
) : ClassroomSource {
    private val _changes = MutableStateFlow(0)
    override val changes: StateFlow<Int> = _changes.asStateFlow()

    /** Also called by [GradebookRepository], whose writes change what Lớp and Buổi học show. */
    fun changed() = _changes.update { it + 1 }

    override suspend fun classDetail(id: String): ClassDto = api.classDetail(id).requireData()

    override suspend fun teacherOptions(): List<OptionDto> = api.userOptions().requireData()

    override suspend fun classOptions(): List<OptionDto> = api.classOptions().requireData()

    override suspend fun createClass(input: ClassInput): ClassDto =
        api.createClass(jsonBody(input.toBody())).requireData().also { changed() }

    override suspend fun updateClass(id: String, input: ClassInput): ClassDto =
        api.updateClass(id, jsonBody(input.toBody())).requireData().also { changed() }

    override suspend fun setClassArchived(id: String, archived: Boolean) {
        api.updateClass(id, jsonBody(mapOf("status" to if (archived) "ARCHIVED" else "ACTIVE")))
        changed()
    }

    override suspend fun saveSchedule(id: String, days: List<Int>, start: String?, end: String?) {
        api.updateClass(id, jsonBody(mapOf("scheduleDays" to days, "scheduleStart" to start, "scheduleEnd" to end)))
        changed()
    }

    override suspend fun students(classId: String): List<StudentDto> = api.students(classId, includeLeft = true).requireData()

    override suspend fun addStudent(classId: String, input: StudentInput) {
        api.createStudent(classId, jsonBody(input.toBody()))
        changed()
    }

    override suspend fun updateStudent(id: String, input: StudentInput) {
        api.updateStudent(id, jsonBody(input.toBody()))
        changed()
    }

    override suspend fun transferStudent(classId: String, studentId: String, toClassId: String) {
        api.transferStudent(classId, studentId, jsonBody(mapOf("toClassId" to toClassId))).orThrow()
        changed()
    }

    override suspend fun removeStudent(classId: String, studentId: String) {
        api.removeStudent(classId, studentId).orThrow()
        changed()
    }

    override suspend fun sessions(classId: String): List<SessionDto> = api.sessions(classId).requireData()

    override suspend fun generateSessions(classId: String, mode: String): GenerateResult =
        api.generateSessions(classId, jsonBody(mapOf("mode" to mode))).requireData().also { changed() }

    override suspend fun addSession(classId: String, date: String, note: String?) {
        val body = buildMap<String, Any?> {
            put("date", date)
            note?.trim()?.takeIf { it.isNotEmpty() }?.let { put("note", it) }
        }
        api.createSession(classId, jsonBody(body))
        changed()
    }

    override suspend fun deleteSession(id: String) {
        api.deleteSession(id).orThrow()
        changed()
    }

    override suspend fun session(id: String): SessionDetailDto = api.session(id).requireData()

    override suspend fun template(): GradebookTemplateDto = api.gradebookTemplate().requireData()

    override suspend fun saveAttendance(sessionId: String, items: List<AttendanceItem>) {
        val body = mapOf("items" to items.map { mapOf("studentId" to it.studentId, "status" to it.status, "homework" to it.homework) })
        api.setAttendance(sessionId, jsonBody(body)).orThrow()
        changed()
    }

    /** Open exams of the class, 100 at most, as the web's Kiểm tra tab asks. */
    override suspend fun examsOfClass(classId: String): List<ExamDto> = exams.examsOfClass(classId).items

    override suspend fun exam(id: String): ExamDto = exams.exam(id)

    override suspend fun categories(): List<CategoryDto> = api.categories().requireData()

    override suspend fun createExam(classId: String, gradingMode: String, input: ExamInput): ExamDto {
        val body = input.toBody() + mapOf("classId" to classId, "gradingMode" to gradingMode)
        return api.createExam(jsonBody(body)).requireData().also { changed() }
    }

    override suspend fun updateExam(id: String, input: ExamInput): ExamDto =
        api.updateExam(id, jsonBody(input.toBody())).requireData().also {
            exams.remember(it)
            changed()
        }

    override suspend fun setExamArchived(id: String, archived: Boolean) {
        val saved = api.updateExam(id, jsonBody(mapOf("status" to if (archived) "ARCHIVED" else "OPEN"))).data
        if (saved != null) exams.remember(saved)
        changed()
    }
}

/** 204 answers have no body to unwrap: a refusal still has to fail like the other calls. */
internal fun Response<Unit>.orThrow() {
    if (!isSuccessful) throw HttpException(this)
}

private fun ClassInput.toBody(): Map<String, Any?> = mapOf(
    "code" to code.trim(),
    "name" to name,
    "teacherId" to teacherId,
    "scheduleDays" to days,
    "scheduleStart" to start,
    "scheduleEnd" to end,
)

/** As the web: an empty code is left out, so the server makes one (or keeps the old one). */
private fun StudentInput.toBody(): Map<String, Any?> = buildMap {
    code.trim().takeIf { it.isNotEmpty() }?.let { put("studentCode", it) }
    put("fullName", fullName)
    put("dob", dob)
    put("parentPhone", parentPhone?.trim()?.ifEmpty { null })
}

private fun ExamInput.toBody(): Map<String, Any?> = buildMap {
    put("title", title)
    put("examDate", examDate)
    put("maxScore", maxScore)
    put("sessionId", sessionId)
    put("categoryId", categoryId)
    put("weight", null) // the weight follows the category
    if (questionCount != null) put("questionCount", questionCount)
    if (options != null) put("options", options)
}
