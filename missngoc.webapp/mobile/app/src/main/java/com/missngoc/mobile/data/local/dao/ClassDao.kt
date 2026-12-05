package com.missngoc.mobile.data.local.dao

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.missngoc.mobile.data.local.entity.ClassEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ClassDao {
    @Query("SELECT * FROM classes ORDER BY name")
    fun getAll(): LiveData<List<ClassEntity>>

    /** Classes saved for Chụp bài (active ones, from the last refresh). */
    @Query("SELECT * FROM classes ORDER BY name")
    fun observeAll(): Flow<List<ClassEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(vararg classes: ClassEntity)

    @Query("DELETE FROM classes")
    suspend fun clear()
}
