package com.missngoc.mobile.data.local.dao

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.missngoc.mobile.data.local.entity.PendingUpload

@Dao
interface PendingUploadDao {
    @Query("SELECT * FROM pending_uploads WHERE exam_id = :examId ORDER BY created_at")
    fun getByExam(examId: String): LiveData<List<PendingUpload>>

    @Query("SELECT * FROM pending_uploads WHERE exam_id = :examId AND student_id = :studentId ORDER BY created_at")
    fun getForStudent(examId: String, studentId: String): LiveData<List<PendingUpload>>

    @Query("SELECT * FROM pending_uploads WHERE status = 'PENDING' ORDER BY created_at")
    suspend fun getWaiting(): List<PendingUpload>

    @Insert
    suspend fun insert(vararg uploads: PendingUpload)

    @Update
    suspend fun update(upload: PendingUpload)

    @Delete
    suspend fun delete(upload: PendingUpload)
}
