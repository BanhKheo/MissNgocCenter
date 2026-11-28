package com.missngoc.mobile.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.missngoc.mobile.data.local.dao.ClassDao
import com.missngoc.mobile.data.local.dao.ExamDao
import com.missngoc.mobile.data.local.dao.PendingUploadDao
import com.missngoc.mobile.data.local.dao.StudentDao
import com.missngoc.mobile.data.local.entity.ClassEntity
import com.missngoc.mobile.data.local.entity.ExamEntity
import com.missngoc.mobile.data.local.entity.PendingUpload
import com.missngoc.mobile.data.local.entity.StudentEntity

@Database(
    entities = [ClassEntity::class, ExamEntity::class, StudentEntity::class, PendingUpload::class],
    version = 1,
    exportSchema = false,
)
abstract class MissNgocDatabase : RoomDatabase() {
    abstract fun classDao(): ClassDao
    abstract fun examDao(): ExamDao
    abstract fun studentDao(): StudentDao
    abstract fun pendingUploadDao(): PendingUploadDao

    companion object {
        @Volatile
        private var INSTANCE: MissNgocDatabase? = null

        fun getInstance(context: Context): MissNgocDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MissNgocDatabase::class.java, "missngoc_database"
                )
                    // Bumping version wipes every table, including photos not uploaded yet
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
