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
    version = 2,
    exportSchema = true, // schemas/ keeps every version for the migration test
)
abstract class MissNgocDatabase : RoomDatabase() {
    abstract fun classDao(): ClassDao
    abstract fun examDao(): ExamDao
    abstract fun studentDao(): StudentDao
    abstract fun pendingUploadDao(): PendingUploadDao

    companion object {
        const val NAME = "missngoc_database"

        @Volatile
        private var INSTANCE: MissNgocDatabase? = null

        fun getInstance(context: Context): MissNgocDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MissNgocDatabase::class.java, NAME
                )
                    // Real migrations keep photos that are not uploaded yet. A missing migration fails loudly
                    // instead of wiping them; only installing an older build over a newer one starts empty.
                    .addMigrations(*ALL_MIGRATIONS)
                    .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
