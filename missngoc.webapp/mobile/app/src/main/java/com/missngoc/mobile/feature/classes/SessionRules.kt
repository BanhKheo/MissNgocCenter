package com.missngoc.mobile.feature.classes

import com.missngoc.mobile.core.util.matches
import com.missngoc.mobile.data.remote.GradebookTemplateDto
import com.missngoc.mobile.data.remote.SessionStudent
import com.missngoc.mobile.data.repository.AttendanceItem

// Rules of Buổi học, ported from the web's SessionPage.tsx. An edit map holds a student's new code; a key with a
// null value clears the code; a student who is not a key keeps what the server has.

/** The code a student shows now: the edit if there is one, else the saved code. */
fun codeOf(saved: String?, edits: Map<String, String?>, studentId: String): String? =
    if (edits.containsKey(studentId)) edits[studentId] else saved

data class AttendanceCounts(val total: Int, val here: Int, val away: Int, val none: Int)

/** Sĩ số, Có mặt, Vắng, Chưa ghi nhận, with the edits. "Còn lại: Có mặt" is not counted, as on the web. */
fun attendanceCounts(students: List<SessionStudent>, statusEdits: Map<String, String?>, template: GradebookTemplateDto): AttendanceCounts {
    val present = template.attendanceCodes.filter { it.present }.map { it.code }.toSet()
    var here = 0
    var away = 0
    var none = 0
    for (st in students) {
        val v = codeOf(st.status, statusEdits, st.studentId)
        when {
            v == null -> none++
            v in present -> here++
            else -> away++
        }
    }
    return AttendanceCounts(students.size, here, away, none)
}

/** "Còn lại: Có mặt" fills in the first code that counts as present. */
fun presentCode(template: GradebookTemplateDto): String? = template.attendanceCodes.firstOrNull { it.present }?.code

/** "Còn lại: {label}" fills in the first homework code. */
fun doneCode(template: GradebookTemplateDto): String? = template.homeworkCodes.firstOrNull()?.code

/**
 * Students whose codes differ from the saved ones, with what "Lưu" sends: the edit, else "Còn lại: …" for a
 * student with no code yet, else the saved code. Only these are sent.
 */
fun attendanceChanges(
    students: List<SessionStudent>,
    statusEdits: Map<String, String?>,
    homeworkEdits: Map<String, String?>,
    restPresent: Boolean,
    restHomework: Boolean,
    template: GradebookTemplateDto,
): List<AttendanceItem> {
    val present = presentCode(template)
    val done = doneCode(template)
    return students.mapNotNull { st ->
        val status = codeOf(st.status, statusEdits, st.studentId) ?: if (restPresent && present != null) present else null
        val homework = codeOf(st.homework, homeworkEdits, st.studentId) ?: if (restHomework && done != null) done else null
        if (status != st.status || homework != st.homework) AttendanceItem(st.studentId, status, homework) else null
    }
}

/** The row has an edit of its own: the 3dp line and "Đã sửa" (web: `edits[studentId]` exists). */
fun isEdited(studentId: String, statusEdits: Map<String, String?>, homeworkEdits: Map<String, String?>): Boolean =
    statusEdits.containsKey(studentId) || homeworkEdits.containsKey(studentId)

/** Tapping a code: the selected one clears, another one is chosen. */
fun tapCode(current: String?, tapped: String): String? = if (current == tapped) null else tapped

/** "Tìm tên hoặc mã học sinh trong lớp". */
fun shownStudents(students: List<SessionStudent>, keyword: String): List<SessionStudent> =
    students.filter { matches(keyword, it.fullName, it.studentCode) }
