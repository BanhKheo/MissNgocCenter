package com.missngoc.mobile.data.local.dao

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.missngoc.mobile.data.local.entity.PendingUpload
import kotlinx.coroutines.flow.Flow

@Dao
interface PendingUploadDao {
    // Used by the old XML screens only (no longer opened). Phase 2 replaces them with Flow queries filtered by account.
    @Query("SELECT * FROM pending_uploads WHERE exam_id = :examId ORDER BY created_at")
    fun getByExam(examId: String): LiveData<List<PendingUpload>>

    @Query("SELECT * FROM pending_uploads WHERE exam_id = :examId AND student_id = :studentId ORDER BY created_at")
    fun getForStudent(examId: String, studentId: String): LiveData<List<PendingUpload>>

    /** Photos of one account that an uploader may send, oldest first. FAILED and UPLOADING rows are left alone. */
    @Query("SELECT * FROM pending_uploads WHERE status = 'PENDING' AND user_id = :userId ORDER BY created_at")
    suspend fun getWaiting(userId: String): List<PendingUpload>

    /** Every photo of the account still on the phone, waiting or refused: the logout warning counts them. */
    @Query("SELECT COUNT(*) FROM pending_uploads WHERE user_id = :userId")
    fun countForUser(userId: String): Flow<Int>

    /** Every photo of the account on the phone, oldest first: Chụp bài shows them, waiting or refused. */
    @Query("SELECT * FROM pending_uploads WHERE user_id = :userId ORDER BY created_at")
    fun observeForUser(userId: String): Flow<List<PendingUpload>>

    @Query("SELECT * FROM pending_uploads WHERE _id = :id")
    suspend fun get(id: Int): PendingUpload?

    /** "Thử ngay": refused photos of the account go back to the queue. */
    @Query("UPDATE pending_uploads SET status = 'PENDING', error = NULL WHERE user_id = :userId AND status = 'FAILED'")
    suspend fun retryFailed(userId: String): Int

    /**
     * Takes a photo for one uploader. Returns 1 if this caller got it, 0 if another uploader (the Capture screen or
     * [com.missngoc.mobile.work.UploadWorker]) already did, so the same photo is never sent twice at once.
     */
    @Query("UPDATE pending_uploads SET status = 'UPLOADING' WHERE _id = :id AND status = 'PENDING'")
    suspend fun claim(id: Int): Int

    /** Gives a claimed photo back to the queue after a network error, so a later run sends it. */
    @Query("UPDATE pending_uploads SET status = 'PENDING' WHERE _id = :id AND status = 'UPLOADING'")
    suspend fun release(id: Int)

    @Query("UPDATE pending_uploads SET status = 'FAILED', error = :error WHERE _id = :id")
    suspend fun markFailed(id: Int, error: String)

    /** At app start: a process that died during an upload left its photo claimed. Nothing else is running yet. */
    @Query("UPDATE pending_uploads SET status = 'PENDING' WHERE status = 'UPLOADING'")
    suspend fun resetUploading(): Int

    /** Rows from database version 1 have no owner: the first account signed in after the update takes them. */
    @Query("UPDATE pending_uploads SET user_id = :userId WHERE user_id IS NULL")
    suspend fun adoptOrphans(userId: String): Int

    @Insert
    suspend fun insert(vararg uploads: PendingUpload)

    /** Returns the new row's id. */
    @Insert
    suspend fun insertOne(upload: PendingUpload): Long

    @Update
    suspend fun update(upload: PendingUpload)

    @Delete
    suspend fun delete(upload: PendingUpload)

    @Query("DELETE FROM pending_uploads WHERE _id = :id")
    suspend fun deleteById(id: Int)
}
