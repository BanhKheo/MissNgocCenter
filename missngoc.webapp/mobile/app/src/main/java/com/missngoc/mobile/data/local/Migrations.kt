package com.missngoc.mobile.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Version 1 → 2: waiting photos get an owner, plus the student's name and the exam's title for messages.
 * A destructive migration would delete photos that exist nowhere else, so every schema change needs one of these.
 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE pending_uploads ADD COLUMN user_id TEXT")
        db.execSQL("ALTER TABLE pending_uploads ADD COLUMN student_name TEXT")
        db.execSQL("ALTER TABLE pending_uploads ADD COLUMN exam_title TEXT")
    }
}

val ALL_MIGRATIONS = arrayOf(MIGRATION_1_2)
