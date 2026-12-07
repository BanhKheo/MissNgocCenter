package com.missngoc.mobile.testing

import com.missngoc.mobile.data.remote.AttendanceCode
import com.missngoc.mobile.data.remote.CategoryDto
import com.missngoc.mobile.data.remote.ClassDto
import com.missngoc.mobile.data.remote.ClassRef
import com.missngoc.mobile.data.remote.ExamDto
import com.missngoc.mobile.data.remote.GenerateResult
import com.missngoc.mobile.data.remote.GradebookTemplateDto
import com.missngoc.mobile.data.remote.HomeworkCode
import com.missngoc.mobile.data.remote.OptionDto
import com.missngoc.mobile.data.remote.SessionDetailDto
import com.missngoc.mobile.data.remote.SessionDto
import com.missngoc.mobile.data.remote.SessionStudent
import com.missngoc.mobile.data.remote.StudentDto
import com.missngoc.mobile.data.repository.AttendanceItem
import com.missngoc.mobile.data.repository.ClassInput
import com.missngoc.mobile.data.repository.ClassroomSource
import com.missngoc.mobile.data.repository.ExamInput
import com.missngoc.mobile.data.repository.StudentInput
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.IOException

/** The web's gradebook template codes: P and L count as present, A does not; homework D, N. */
val TEMPLATE = GradebookTemplateDto(
    attendanceCodes = listOf(
        AttendanceCode("P", "Có mặt", present = true, fill = "#D9F7BE"),
        AttendanceCode("L", "Đi muộn", present = true),
        AttendanceCode("A", "Vắng", present = false, fill = "#FFCCC7", font = "#A8071A"),
    ),
    homeworkCodes = listOf(HomeworkCode("D", "Đã làm"), HomeworkCode("N", "Chưa làm")),
)

fun student(id: String, name: String = "HS $id", left: Boolean = false) =
    StudentDto(id, id.uppercase(), name, joinedAt = "2026-09-01T00:00:00.000Z", leftAt = if (left) "2026-10-01T00:00:00.000Z" else null)

fun session(id: String, date: String, number: Int, attendance: Int = 0) = SessionDto(id, "${date}T00:00:00.000Z", number = number, attendanceCount = attendance)

fun sessionStudent(id: String, name: String = "HS $id", status: String? = null, homework: String? = null) =
    SessionStudent(id, id.uppercase(), name, status, homework)

/**
 * The server of Lớp, Buổi học and the forms, in memory. Every write is recorded and bumps [changes], as the
 * repository does; [fail] makes the next write refuse with the server's words.
 */
class FakeClassroom(
    var cls: ClassDto = classDto("c1", "Starters 3A").copy(code = "ST3A", scheduleDays = listOf(2, 4), scheduleStart = "18:00", scheduleEnd = "19:30"),
    var studentList: List<StudentDto> = listOf(student("s1", "Nguyễn Văn An"), student("s2", "Trần Thị Bình"), student("s3", "Lê Minh Châu", left = true)),
    var sessionList: List<SessionDto> = emptyList(),
    var detail: SessionDetailDto? = null,
    var examList: List<ExamDto> = emptyList(),
    var categoryList: List<CategoryDto> = listOf(CategoryDto("k2", "Giữa kỳ", 2.0, sortOrder = 2), CategoryDto("k1", "Thường xuyên", 1.0, sortOrder = 1)),
) : ClassroomSource {
    private val _changes = MutableStateFlow(0)
    override val changes: StateFlow<Int> = _changes

    val writes = mutableListOf<String>()
    val classInputs = mutableListOf<ClassInput>()
    val studentInputs = mutableListOf<Pair<String, StudentInput>>()
    val schedules = mutableListOf<Triple<List<Int>, String?, String?>>()
    val attendance = mutableListOf<List<AttendanceItem>>()
    val examInputs = mutableListOf<Triple<String, String?, ExamInput>>()
    var generated = GenerateResult(0, 0)
    var fail: String? = null
    var classDetailFails = false
    var studentsCalls = 0

    private fun write(what: String) {
        fail?.let { fail = null; throw IOException(it) }
        writes += what
        _changes.value++
    }

    override suspend fun classDetail(id: String): ClassDto = if (classDetailFails) throw IOException("offline") else cls
    override suspend fun teacherOptions() = listOf(OptionDto("t1", "Nguyễn Lan"), OptionDto("t2", "Phạm Hà"))
    override suspend fun classOptions() = listOf(OptionDto("c1", "Starters 3A"), OptionDto("c2", "Movers 2B"))

    override suspend fun createClass(input: ClassInput): ClassDto {
        classInputs += input
        write("createClass")
        return cls.copy(id = "new", name = input.name)
    }

    override suspend fun updateClass(id: String, input: ClassInput): ClassDto {
        classInputs += input
        write("updateClass $id")
        cls = cls.copy(name = input.name, code = input.code, scheduleDays = input.days, scheduleStart = input.start, scheduleEnd = input.end)
        return cls
    }

    override suspend fun setClassArchived(id: String, archived: Boolean) {
        write("archive $id $archived")
        cls = cls.copy(status = if (archived) "ARCHIVED" else "ACTIVE")
    }

    override suspend fun saveSchedule(id: String, days: List<Int>, start: String?, end: String?) {
        schedules += Triple(days, start, end)
        write("schedule")
        cls = cls.copy(scheduleDays = days, scheduleStart = start, scheduleEnd = end)
    }

    override suspend fun students(classId: String): List<StudentDto> {
        studentsCalls++
        return studentList
    }

    override suspend fun addStudent(classId: String, input: StudentInput) {
        studentInputs += "add" to input
        write("addStudent")
    }

    override suspend fun updateStudent(id: String, input: StudentInput) {
        studentInputs += id to input
        write("updateStudent $id")
    }

    override suspend fun transferStudent(classId: String, studentId: String, toClassId: String) = write("transfer $studentId $toClassId")

    override suspend fun removeStudent(classId: String, studentId: String) {
        write("remove $studentId")
        studentList = studentList.map { if (it.id == studentId) it.copy(leftAt = "2026-11-20T00:00:00.000Z") else it }
    }

    override suspend fun sessions(classId: String) = sessionList

    override suspend fun generateSessions(classId: String, mode: String): GenerateResult {
        write("generate $mode")
        return generated
    }

    override suspend fun addSession(classId: String, date: String, note: String?) = write(if (note == null) "addSession $date" else "addSession $date $note")
    override suspend fun deleteSession(id: String) = write("deleteSession $id")
    override suspend fun session(id: String): SessionDetailDto = detail ?: throw IOException("offline")
    override suspend fun template() = TEMPLATE

    override suspend fun saveAttendance(sessionId: String, items: List<AttendanceItem>) {
        write("attendance")
        attendance += items
        // The server now has the sent codes
        detail = detail?.let { d ->
            d.copy(students = d.students.map { st -> items.firstOrNull { it.studentId == st.studentId }?.let { st.copy(status = it.status, homework = it.homework) } ?: st })
        }
    }

    override suspend fun examsOfClass(classId: String) = examList
    override suspend fun exam(id: String): ExamDto = examList.first { it.id == id }
    override suspend fun categories() = categoryList

    override suspend fun createExam(classId: String, gradingMode: String, input: ExamInput): ExamDto {
        examInputs += Triple(classId, gradingMode, input)
        write("createExam")
        return exam().copy(id = "e-new", title = input.title, classRef = ClassRef(classId, cls.name))
    }

    override suspend fun updateExam(id: String, input: ExamInput): ExamDto {
        examInputs += Triple(id, null, input)
        write("updateExam $id")
        return examList.first { it.id == id }.copy(title = input.title)
    }

    override suspend fun setExamArchived(id: String, archived: Boolean) = write("archiveExam $id $archived")
}
