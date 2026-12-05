package com.missngoc.mobile.data.local.dao

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.missngoc.mobile.data.local.entity.ExamEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ExamDao {
    @Query("SELECT * FROM exams WHERE class_id = :classId AND status = 'OPEN' ORDER BY exam_date DESC")
    fun getByClass(classId: String): LiveData<List<ExamEntity>>

    /** Open exams of a class, newest first, as the server orders them. */
    @Query("SELECT * FROM exams WHERE class_id = :classId AND status = 'OPEN' ORDER BY exam_date DESC")
    fun observeByClass(classId: String): Flow<List<ExamEntity>>

    @Query("SELECT * FROM exams WHERE id = :id")
    fun observe(id: String): Flow<ExamEntity?>

    @Query("SELECT * FROM exams WHERE id = :id")
    suspend fun get(id: String): ExamEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(vararg exams: ExamEntity)

    @Query("DELETE FROM exams WHERE class_id = :classId")
    suspend fun clearClass(classId: String)

    @Query("DELETE FROM exams")
    suspend fun clear()
}
