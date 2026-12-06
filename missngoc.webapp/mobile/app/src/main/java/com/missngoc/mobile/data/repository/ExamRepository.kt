package com.missngoc.mobile.data.repository

import com.missngoc.mobile.data.local.MissNgocDatabase
import com.missngoc.mobile.data.local.entity.ExamEntity
import com.missngoc.mobile.data.remote.ExamDto
import com.missngoc.mobile.data.remote.MissNgocApi
import com.missngoc.mobile.data.remote.OptionDto
import com.missngoc.mobile.data.remote.Paged
import com.missngoc.mobile.data.remote.requireData
import kotlinx.coroutines.flow.Flow

/** Filters of Danh sách bài kiểm tra, as the web: keyword, class, status (OPEN or ARCHIVED). */
data class ExamFilter(
    val keyword: String = "",
    val classId: String? = null,
    val status: String = "OPEN",
)

/** What the exam list needs; an interface so its ViewModel can be tested without a server. */
interface ExamListSource {
    suspend fun listExams(filter: ExamFilter, page: Int, pageSize: Int = ClassSource.PAGE_SIZE): Paged<ExamDto>
    suspend fun classOptions(): List<OptionDto>
}

/** Exams are online data, except the copy kept in Room for Chụp bài, which every fresh exam also updates. */
class ExamRepository(
    private val api: MissNgocApi,
    private val db: MissNgocDatabase,
) : ExamListSource {
    override suspend fun listExams(filter: ExamFilter, page: Int, pageSize: Int): Paged<ExamDto> =
        api.exams(
            classId = filter.classId,
            pageSize = pageSize,
            page = page,
            keyword = filter.keyword.trim().ifEmpty { null },
            status = filter.status,
        ).requireData()

    override suspend fun classOptions(): List<OptionDto> = api.classOptions().requireData()

    /** Open exams of a class for its Kiểm tra tab; the server leaves archived ones out by default, as on the web. */
    suspend fun examsOfClass(classId: String): Paged<ExamDto> = api.exams(classId, pageSize = 100).requireData()

    /** One exam; the saved copy (if Chụp bài saved one) gets the new counts. */
    suspend fun exam(id: String): ExamDto = api.exam(id).requireData().also { remember(it) }

    /** Updates the copy Chụp bài saved of [exam], if there is one. */
    suspend fun remember(exam: ExamDto) {
        val classId = exam.classRef?.id
        if (classId != null && db.examDao().get(exam.id) != null) db.examDao().insert(exam.toEntity(classId))
    }

    fun observeSaved(id: String): Flow<ExamEntity?> = db.examDao().observe(id)
}
