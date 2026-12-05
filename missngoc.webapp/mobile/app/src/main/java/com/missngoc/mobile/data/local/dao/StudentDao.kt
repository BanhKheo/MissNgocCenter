package com.missngoc.mobile.data.local.dao

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.missngoc.mobile.data.local.entity.StudentEntity

@Dao
interface StudentDao {
    @Query("SELECT * FROM students WHERE class_id = :classId ORDER BY position")
    fun getByClass(classId: String): LiveData<List<StudentEntity>>

    @Query("SELECT * FROM students WHERE class_id = :classId ORDER BY position")
    suspend fun listByClass(classId: String): List<StudentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(vararg students: StudentEntity)

    @Query("DELETE FROM students WHERE class_id = :classId")
    suspend fun clearClass(classId: String)

    @Query("DELETE FROM students")
    suspend fun clear()
}
