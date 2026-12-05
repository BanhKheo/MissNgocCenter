package com.missngoc.mobile.data.repository

import androidx.lifecycle.LiveData
import androidx.room.withTransaction
import com.missngoc.mobile.core.util.SubmissionStatus
import com.missngoc.mobile.data.local.MissNgocDatabase
import com.missngoc.mobile.data.local.entity.ClassEntity
import com.missngoc.mobile.data.local.entity.ExamEntity
import com.missngoc.mobile.data.remote.ClassDto
import com.missngoc.mobile.data.remote.ExamDto
import com.missngoc.mobile.data.remote.MissNgocApi
import com.missngoc.mobile.data.remote.OptionDto
import com.missngoc.mobile.data.remote.Paged
import com.missngoc.mobile.data.remote.requireData
import kotlinx.coroutines.flow.Flow

/** Filters of Quản lý lớp học, sent to the server as on the web. [status] null: every status ("ALL"). */
data class ClassFilter(
    val keyword: String = "",
    val teacherId: String? = null,
    val status: String? = null,
    val todayOnly: Boolean = false,
)

/** What Quản lý lớp học needs; an interface so its ViewModel can be tested without a server. */
interface ClassSource {
    suspend fun listClasses(filter: ClassFilter, page: Int, pageSize: Int = PAGE_SIZE): Paged<ClassDto>
    suspend fun teacherOptions(): List<OptionDto>

    companion object {
        /** Server-paged lists load 20 at a time (UI-SCREENS.md section 3). */
        const val PAGE_SIZE = 20
    }
}

/**
 * Classes and exams for Chụp bài are kept in Room (the offline set); refresh…() downloads fresh copies into Room.
 * Quản lý lớp học and the class screen read the server directly.
 */
class ClassRepository(
    private val api: MissNgocApi,
    private val db: MissNgocDatabase,
) : ClassSource {
    /** For the old XML screens. */
    val classes: LiveData<List<ClassEntity>> = db.classDao().getAll()

    /** For the old XML screens. */
    fun exams(classId: String): LiveData<List<ExamEntity>> = db.examDao().getByClass(classId)

    fun observeClasses(): Flow<List<ClassEntity>> = db.classDao().observeAll()

    fun observeExams(classId: String): Flow<List<ExamEntity>> = db.examDao().observeByClass(classId)

    /** Active classes of the account, as the web's capture picker (`classes/options` lists the same ones). */
    suspend fun refreshClasses() {
        val fresh = api.classes().requireData().items.map { it.toEntity() }
        db.withTransaction {
            db.classDao().clear()
            db.classDao().insert(*fresh.toTypedArray())
        }
    }

    suspend fun refreshExams(classId: String) {
        val fresh = api.exams(classId).requireData().items.map { it.toEntity(classId) }
        db.withTransaction {
            db.examDao().clearClass(classId)
            db.examDao().insert(*fresh.toTypedArray())
        }
    }

    override suspend fun listClasses(filter: ClassFilter, page: Int, pageSize: Int): Paged<ClassDto> =
        api.classes(
            page = page,
            pageSize = pageSize,
            keyword = filter.keyword.trim().ifEmpty { null },
            status = filter.status ?: "ALL",
            teacherId = filter.teacherId,
            todayOnly = if (filter.todayOnly) true else null,
        ).requireData()

    override suspend fun teacherOptions(): List<OptionDto> = api.userOptions().requireData()

    suspend fun classOptions(): List<OptionDto> = api.classOptions().requireData()

    suspend fun classDetail(id: String): ClassDto = api.classDetail(id).requireData()

    /** Tổng quan: active classes, 100 at most, as the web asks. */
    suspend fun activeClasses(): Paged<ClassDto> = api.classes(page = 1, pageSize = 100, status = "ACTIVE").requireData()
}

fun ClassDto.toEntity() = ClassEntity(id, name, level, status, studentCount)

fun ExamDto.toEntity(classId: String) = ExamEntity(
    id = id,
    classId = classId,
    title = title,
    examDate = examDate,
    gradingMode = gradingMode,
    questionCount = questionCount,
    status = status,
    maxScore = maxScore,
    gradedCount = counts[SubmissionStatus.GRADED] ?: 0,
    needsReviewCount = counts[SubmissionStatus.NEEDS_REVIEW] ?: 0,
    missingCount = counts[SubmissionStatus.NO_IMAGE] ?: 0,
    waitingCount = counts[SubmissionStatus.UPLOADED] ?: 0,
)
