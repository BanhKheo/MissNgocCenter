package com.missngoc.mobile.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

// Server rows already have UUIDs, so their primary key is that string (not autoGenerate).

@Entity(tableName = "classes")
data class ClassEntity(
    @PrimaryKey val id: String,
    val name: String,
    val level: String?,
    val status: String,
    @ColumnInfo(name = "student_count") val studentCount: Int,
)

@Entity(tableName = "exams")
data class ExamEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "class_id") val classId: String,
    val title: String,
    @ColumnInfo(name = "exam_date") val examDate: String, // ISO date from the API
    @ColumnInfo(name = "grading_mode") val gradingMode: String, // AI or MANUAL
    @ColumnInfo(name = "question_count") val questionCount: Int,
    val status: String, // OPEN or ARCHIVED
    // Added in database version 3: score colors and the default exam on Chụp bài work offline too
    @ColumnInfo(name = "max_score", defaultValue = "10") val maxScore: Double = 10.0,
    @ColumnInfo(name = "graded_count", defaultValue = "0") val gradedCount: Int = 0,
    @ColumnInfo(name = "needs_review_count", defaultValue = "0") val needsReviewCount: Int = 0,
    /** Students without a photo (NO_IMAGE). */
    @ColumnInfo(name = "missing_count", defaultValue = "0") val missingCount: Int = 0,
    /** Photos uploaded and waiting to be graded (UPLOADED). */
    @ColumnInfo(name = "waiting_count", defaultValue = "0") val waitingCount: Int = 0,
)

// A student can be enrolled in several classes, so the key is (class_id, id)
@Entity(tableName = "students", primaryKeys = ["class_id", "id"])
data class StudentEntity(
    val id: String,
    @ColumnInfo(name = "class_id") val classId: String,
    @ColumnInfo(name = "student_code") val studentCode: String,
    @ColumnInfo(name = "full_name") val fullName: String,
    val position: Int = 0, // the server's order: Vietnamese names sort by given name, which SQL can't do
)

/**
 * A photo saved on the phone and waiting to be uploaded. Exists only on the phone, so its key is generated.
 * It belongs to the account that took it ([userId]): another account on the same phone neither sees nor sends it.
 */
@Entity(tableName = "pending_uploads")
data class PendingUpload(
    @PrimaryKey(autoGenerate = true) val _id: Int = 0,
    @ColumnInfo(name = "exam_id") val examId: String,
    @ColumnInfo(name = "student_id") val studentId: String,
    @ColumnInfo(name = "file_path") val filePath: String,
    val status: String = UploadStatus.PENDING,
    val error: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    // Added in database version 2. Rows from version 1 have no owner until the next signed-in account adopts them.
    @ColumnInfo(name = "user_id") val userId: String? = null,
    @ColumnInfo(name = "student_name") val studentName: String? = null, // for the banner and notifications
    @ColumnInfo(name = "exam_title") val examTitle: String? = null,
)

object UploadStatus {
    const val PENDING = "PENDING" // the upload worker will send it
    const val UPLOADING = "UPLOADING" // claimed by one uploader, so it is never sent twice at the same time
    const val FAILED = "FAILED" // the server refused it; the user retries or deletes it
}
